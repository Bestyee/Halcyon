import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

import numpy as np

from align_lyrics import align_lines, read_lrc, ttml


class AlignmentTest(unittest.TestCase):
    def test_vocals_distinguish_a_sustained_note_from_a_rest(self):
        class Prediction:
            def scores(self, features, units):
                scores = np.eye(31)[[4, 10]] * 20
                scores[1, 20] = 19
                return scores, 80

        features = np.zeros((128, 240))
        features[:, 32:160] = 1
        rows = [(320, "A")]
        self.assertEqual([[320, 1600]], align_lines(Prediction(), features, rows, True)[0][2])
        features[:, 80:160] = 0
        self.assertEqual([[320, 800]], align_lines(Prediction(), features, rows, True)[0][2])

    def test_early_next_onset_changes_previous_path_without_dropping_the_line(self):
        class Prediction:
            def scores(self, features, units):
                scores = np.eye(41)[[4, 20, 20, 25, 19, 30]] * 20
                scores[1, 15] = scores[2, 15] = scores[3, 19] = 19
                return scores, 80

        lines = align_lines(Prediction(), np.zeros((128, 320)), [(320, "A B"), (1760, "C")])
        self.assertEqual([[320, 1200], [1200, 1520]], lines[0][2])
        self.assertEqual([[1520, 2400]], lines[1][2])

    def test_silent_gap_and_punctuation_survive_export(self):
        class Prediction:
            def scores(self, features, units):
                return np.eye(501)[[48, 80, 155, 215, 330, 360, 364, 400]] * 20, 10

        lines = align_lines(Prediction(), np.zeros((128, 500)), [(350, "A, B!"), (3200, "早安")])
        root = ET.fromstring(ttml(lines))
        paragraphs = root.findall(".//{*}p")
        self.assertEqual(["A, B!", "早安"], ["".join(p.itertext()) for p in paragraphs])
        self.assertEqual("00:00:00.800", paragraphs[0][0].get("end"))
        self.assertEqual("00:00:01.550", paragraphs[0][1].get("begin"))
        self.assertEqual("00:00:03.300", paragraphs[1].get("begin"))

    def test_reversed_words_fall_back_to_the_original_line(self):
        class Prediction:
            def scores(self, features, units):
                return np.eye(301)[[180, 200, 25, 60]] * 20, 10

        lines = align_lines(Prediction(), np.zeros((128, 300)), [(100, "早安")])
        paragraph = ET.fromstring(ttml(lines)).find(".//{*}p")
        self.assertEqual("00:00:00.100", paragraph.get("begin"))
        self.assertEqual("早安", paragraph.text)
        self.assertEqual(0, len(paragraph))

    def test_export_rejects_overlapping_lines(self):
        with self.assertRaisesRegex(ValueError, "Overlapping"):
            ttml([(0, "A", [[0, 800]], ""), (700, "B", [], "no timing")])

    def test_preserves_multiple_timestamps_but_rejects_parallel_layers(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "track.lrc"
            path.write_text("[00:02.01][00:06.020]Test", encoding="utf-8")
            self.assertEqual([(2010, "Test"), (6020, "Test")], read_lrc(path))
            path.write_text("[00:02.01]Test\n[00:02.01]Translation", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "duets"):
                read_lrc(path)
            path.write_text("[00:02.01]Test\nTranslation", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Untimed"):
                read_lrc(path)
