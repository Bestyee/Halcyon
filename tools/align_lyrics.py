"""Create reviewable word-timed TTML from a local recording and its matching LRC."""
import argparse
import json
import math
import re
from pathlib import Path
from xml.etree import ElementTree as ET

import numpy as np
import onnxruntime as ort
import soundfile as sf
from scipy.signal import resample_poly, stft, istft
from tokenizers import Tokenizer


STAMP = re.compile(r"\[(\d+):(\d{2})(?:[.:](\d{1,3}))?\]")
TOKEN = re.compile(r"[\u3040-\u30ff\u3400-\u9fff\uac00-\ud7af]|[a-zA-Z0-9À-ž]+(?:['’][a-zA-Z]+)*|[^\W_]")


def read_lrc(path):
    source = path.read_text(encoding="utf-8-sig")
    if re.search(r"<\d+:\d+|\[offset\s*:\s*[+-]?[1-9]", source, re.I):
        raise ValueError("Already timed or offset LRC. Review the source first.")
    rows = []
    for raw in source.splitlines():
        text = STAMP.sub("", raw).strip()
        if not text:
            continue
        if not STAMP.search(raw) and not re.fullmatch(r"\[[^]:]+:.*\]", text):
            raise ValueError("Untimed text found. Separate translations or notes first.")
        for minutes, seconds, sub in STAMP.findall(raw):
            ms = (int(minutes) * 60 + int(seconds)) * 1000 + int(sub.ljust(3, "0"))
            rows.append((ms, text))
    rows.sort()
    if not rows or len(set(t for t, _ in rows)) != len(rows):
        raise ValueError("Expected one vocal line per time. Separate translations or duets first.")
    return rows


def mel_features(pcm):
    # Whisper frontend used by the aligner: Slaney mel bands, 25 ms window, 10 ms stride.
    mel = np.linspace(0, 15 + np.log(8) * 27 / np.log(6.4), 130)
    hz = np.where(mel < 15, mel * 200 / 3, 1000 * np.exp((mel - 15) * np.log(6.4) / 27))
    slopes = (hz[:, None] - np.arange(201) * 40)
    widths = np.diff(hz)[:, None]
    filters = np.maximum(0, np.minimum(-slopes[:-2] / widths[:-1], slopes[2:] / widths[1:]))
    filters *= 2 / (widths[:-1] + widths[1:])
    frames = np.lib.stride_tricks.sliding_window_view(np.pad(pcm, 200, mode="reflect"), 400)[::160][:-1]
    power = np.abs(np.fft.rfft(frames * np.hanning(401)[:-1])) ** 2
    log = np.log10(np.maximum(1e-10, filters @ power.T))
    return ((np.maximum(log, log.max() - 8) + 4) / 4).astype(np.float32)


class Aligner:
    def __init__(self, model):
        options = ort.SessionOptions()
        options.intra_op_num_threads = 6
        self.session = ort.InferenceSession(str(model / "model_q4.onnx"), options, providers=["CPUExecutionProvider"])
        tokenizer = Tokenizer.from_file(str(model / "tokenizer.json"))
        self.tokenizer = tokenizer.compile() if hasattr(tokenizer, "compile") else tokenizer
        self.config = json.loads((model / "config.json").read_text())

    def scores(self, features, units):
        frames = features.shape[1]
        # Each full second is encoded separately, with three stride-two downsamplers.
        pads = frames // 100 * 13 + math.ceil(frames % 100 / 8)
        audio = "<|audio_start|>" + "<|audio_pad|>" * pads + "<|audio_end|>"
        text = "".join(unit + "<timestamp><timestamp>" for unit in units)
        ids = np.array([self.tokenizer.encode(audio + text).ids], dtype=np.int64)
        logits, = self.session.run(None, {
            "input_ids": ids, "input_features": features[None],
            "attention_mask": np.ones_like(ids),
            "feature_attention_mask": np.ones((1, frames), dtype=np.int32)
        })
        step = self.config["timestamp_segment_time"]
        slots = logits[ids == self.config["timestamp_token_id"]]
        return slots[:, :frames * 10 // step + 1], step


def isolate_vocals(stereo, model):
    options = ort.SessionOptions()
    options.intra_op_num_threads = 6
    session = ort.InferenceSession(str(model), options, providers=["CPUExecutionProvider"])
    key = session.get_inputs()[0].name
    fft, hop, bins = 7680, 1024, 3072
    # Reserve context on each side of the 256-frame window to discard edge artifacts.
    margin = 24 * hop
    step = 255 * hop - 2 * margin
    padded = np.pad(stereo, ((0, 0), (margin, margin + step)))
    vocals = np.empty(stereo.shape[1], dtype=np.float32)
    for start in range(0, len(vocals), step):
        chunk = padded[:, start:start + 255 * hop]
        _, _, spectrum = stft(chunk, nperseg=fft, noverlap=fft - hop)
        low = spectrum[:, :bins] * (fft / 2)
        planes = np.stack((low.real, low.imag), axis=1).reshape(1, 4, bins, 256)
        planes[:, :, :3] = 0
        estimate = session.run(None, {key: planes})[0][0]
        spectrum[:] = 0
        spectrum[:, :bins] = (estimate[::2] + 1j * estimate[1::2]) / (fft / 2)
        _, wave = istft(spectrum, nperseg=fft, noverlap=fft - hop)
        part = vocals[start:start + step]
        part[:] = wave[:, margin:margin + len(part)].mean(axis=0)
    return vocals


def load_audio(path, vocal_model=None):
    audio, rate = sf.read(path, dtype="float32", always_2d=True)
    if vocal_model:
        divisor = math.gcd(rate, 44100)
        stereo = resample_poly(audio.T, 44100 // divisor, rate // divisor, axis=1)
        if len(stereo) == 1:
            stereo = np.repeat(stereo, 2, axis=0)
        return resample_poly(isolate_vocals(stereo[:2], vocal_model), 160, 441)
    divisor = math.gcd(rate, 16000)
    return resample_poly(audio.mean(axis=1), 16000 // divisor, rate // divisor)


def best_path(scores, times, start, end, voice_integral=None):
    # A word must span at least one frame. Its end and the next start may coincide,
    # or the model can leave a rest of any length between them.
    valid = (times >= start - 700) & (times <= end)
    if valid.sum() <= len(scores) // 2:
        return [], "insufficient time"
    window = times[valid]
    relative = scores[:, valid] - scores.max(axis=1, keepdims=True)
    path = relative[0] - ((window - start) / 270) ** 2
    voice = voice_integral[window // 10] if voice_integral is not None else 0
    # Speech models can collapse several sung syllables into adjacent 80 ms frames.
    duration = window[None, :] - window[:, None]
    short = np.where(duration > 0, np.maximum(0, 165 - duration) * 0.031, np.inf)
    interior = short + np.maximum(0, duration - 600) * 0.003
    history = []
    for idx, row in enumerate(relative[1:], 1):
        if idx % 2:
            cost = short if idx == len(scores) - 1 else interior
            ranked = (path - voice)[:, None] - cost
            best = ranked.max(axis=0) + voice
            parent = ranked.argmax(axis=0)
        else:
            best = np.maximum.accumulate(path)
            parent = np.maximum.accumulate(np.where(best == path, np.arange(len(path)), 0))
        history.append(parent)
        path = best + row
    indices = [path.argmax()]
    for parent in reversed(history):
        indices.append(parent[indices[-1]])
    indices.reverse()
    penalty = -relative[np.arange(len(indices)), indices]
    if penalty.mean() > 2.2 or penalty.max() > 10:
        return [], "conflicting predictions"
    cues = window[indices].reshape(-1, 2)
    if cues[0, 0] > start + 1200 or cues[-1, 1] - cues[0, 0] < 105 * len(cues):
        return [], "implausible span"
    return cues.tolist(), ""


def align_lines(aligner, features, rows, isolated=False):
    duration = features.shape[1] * 10
    voice = None
    if isolated:
        power = np.sum(10 ** (4 * features - 4), axis=0)
        db = 10 * np.log10(power / np.percentile(power, 95))
        # A weak energy prior can distinguish a held note from a rest.
        voice = np.r_[0, np.cumsum(np.clip((db + 21) / 55, -0.35, 0.19) * 0.16)]
    if rows[-1][0] >= duration:
        raise ValueError("LRC extends beyond this recording")
    predictions = {}
    first = 0
    while first < len(rows):
        last = first + 1
        while last < len(rows) and rows[last][0] - rows[first][0] < 11000:
            last += 1
        start = max(0, rows[first][0] - 1200)
        boundary = rows[last][0] if last < len(rows) else duration
        stop = min(duration, rows[last - 1][0] + 11000, boundary + 900)
        groups = [TOKEN.findall(text) for _, text in rows[first:last]]
        units = [unit for group in groups for unit in group]
        if units:
            scores, step = aligner.scores(features[:, start // 10:stop // 10], units)
            times = start // 10 * 10 + np.arange(scores.shape[1]) * step
        cursor = 0
        for idx, group in enumerate(groups, first):
            if not group:
                continue
            count = 2 * len(group)
            predictions[idx] = (scores[cursor:cursor + count], times)
            cursor += count
        first = last

    # Work backwards so the following onset limits the whole path, not just its final word.
    results = []
    cutoff = duration
    for idx in reversed(range(len(rows))):
        start, text = rows[idx]
        cues, reason = [], "no vocal text"
        if idx in predictions:
            scores, times = predictions[idx]
            cues, reason = best_path(scores, times, start, cutoff, voice)
        results.append((start, text, cues, reason))
        cutoff = min(start + 200, cues[0][0]) if cues else start
    return results[::-1]


def clock(ms):
    seconds, millis = divmod(ms, 1000)
    minutes, seconds = divmod(seconds, 60)
    return f"{minutes // 60:02}:{minutes % 60:02}:{seconds:02}.{millis:03}"


def ttml(lines):
    root = ET.Element("tt", xmlns="http://www.w3.org/ns/ttml")
    section = ET.SubElement(ET.SubElement(root, "body"), "div")
    previous_end = 0
    for ms, text, cues, _ in lines:
        begin = cues[0][0] if cues else ms
        if begin < previous_end:
            raise ValueError("Overlapping lines. Review the original timestamps.")
        paragraph = ET.SubElement(section, "p", begin=clock(begin))
        previous_end = begin
        if not cues:
            paragraph.text = text
            continue
        paragraph.set("end", clock(cues[-1][1]))
        cuts = [0] + [m.start() for m in TOKEN.finditer(text)][1:] + [len(text)]
        for (start, end), left, right in zip(cues, cuts[:-1], cuts[1:], strict=True):
            if not previous_end <= start < end:
                raise ValueError("Invalid word timing.")
            previous_end = end
            span = ET.SubElement(paragraph, "span", begin=clock(start), end=clock(end))
            span.text = text[left:right]
    return ET.tostring(root, encoding="utf-8", xml_declaration=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="Audio file or library directory")
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--vocals", type=Path, help="Optional UVR-MDX-NET-Voc_FT.onnx for mixed recordings")
    parser.add_argument("--output", type=Path, required=True, help="Separate review directory")
    args = parser.parse_args()
    source = args.source.resolve()
    if not source.exists():
        parser.error("The input file or directory does not exist.")
    base = source if source.is_dir() else source.parent
    if args.output.resolve().is_relative_to(base):
        parser.error("Choose a review directory outside the input library.")
    files = [source] if source.is_file() else sorted(p for p in base.rglob("*") if p.suffix.lower() in {".flac", ".wav", ".mp3"})
    aligner = Aligner(args.model)
    for song in files:
        lrc = song.with_suffix(".lrc")
        dest = args.output / song.relative_to(base).with_suffix(".ttml")
        if not lrc.exists() or dest.exists() or any(song.with_suffix(ext).exists() for ext in (".ttml", ".elrc")):
            continue
        try:
            rows = read_lrc(lrc)
            lines = align_lines(aligner, mel_features(load_audio(song, args.vocals)), rows, bool(args.vocals))
            review = {i: note for i, (_, _, _, note) in enumerate(lines, 1) if note}
            print(song.name, len(rows) - len(review), "/", len(rows), "review:", review, flush=True)
            if len(review) == len(lines):
                continue
            data = ttml(lines)
            dest.parent.mkdir(parents=True, exist_ok=True)
            with dest.open("xb") as out:
                out.write(data)
        except (OSError, ValueError, sf.LibsndfileError) as error:
            print("Skipped", song.name, error, flush=True)


if __name__ == "__main__":
    main()
