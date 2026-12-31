# 用本地录音生成逐字歌词

每个录音版本分析一次。工具用同名 UTF-8 LRC 的句子定位音频片段，再按人声估计汉字、假名及英文单词的起止时间。伴奏、和声、长音和过密的歌词都可能造成偏差。现场版和录音室版需要分别处理。

## 准备环境

在 Halcyon 仓库根目录运行，以下示例使用 Python 3.13 和 PowerShell。

```powershell
python -m venv ..\align-env
$python = '..\align-env\Scripts\python.exe'
& $python -m pip install numpy scipy tokenizers onnxruntime soundfile
& $python -B -m unittest discover -s tools -p test_align_lyrics.py
```

将 [Qwen3 ForcedAligner](https://huggingface.co/Qwen/Qwen3-ForcedAligner-0.6B) 的 [ONNX 量化版](https://huggingface.co/valoomba/Qwen3-ForcedAligner-0.6B-ONNX/tree/261c9ed100c1b18a4a1fbc488e05625dc9a4ae5c) 中的 `model_q4.onnx`、`tokenizer.json` 和 `config.json` 放在同一目录。混音录音建议另备 [UVR 人声分离模型](https://github.com/TRvlvr/model_repo/releases/tag/all_public_uvr_models) 中的 `UVR-MDX-NET-Voc_FT.onnx`。模型不随应用分发。准备好模型后，推理和导出均在本机完成。

## 生成与检查

```powershell
& $python tools\align_lyrics.py 'D:\Music\Artist\Track.flac' --model 'D:\Models' --vocals 'D:\Models\UVR-MDX-NET-Voc_FT.onnx' --output 'D:\Review'
```

- 输入也可以是曲库目录，工具会逐首匹配 FLAC、WAV、MP3 与同名 LRC。输出目录应在曲库外，文件按原相对路径存放。已存在 TTML、ELRC 或审阅文件的歌曲会跳过。
- 只支持单层逐行歌词。有偏移量、无时间的译文或同时间的多行歌词应先单独整理。未找到可靠时间的行保留逐行显示，终端会列出需检查的行号。若全部失败则不输出。
- 试听开头、密集段落、停顿和尾音。确认后将选中的同名 TTML 放到对应录音旁，保留原 LRC。Navidrome 的 `LyricsPriority` 决定读取顺序，所有使用同一服务器的客户端都会受影响。索引更新后，若 Halcyon 仍沿用旧歌词，可完全退出后重新打开。
- 需要恢复时将新增 TTML 移出曲库，等待索引更新。手机上的逐行歌词模拟功能仍可使用。
