# Manga voiceover video

`voiceover.py` narrates every image in a folder, in filename order (`1.png`, `2.png`,
… `10.png`), and builds one video in which each page stays on screen while its
narration plays. Speech uses Microsoft's neural voices through `edge-tts`, which
needs no account and covers 70+ languages.

## Setup

```
pip install -r requirements.txt
```

`ffmpeg` must be installed for the video.

## Usage

```
python voiceover.py path/to/pages --lang en
python voiceover.py path/to/pages --lang fr --prompt "dramatic, suspenseful tone"
python voiceover.py path/to/pages --voice de-DE-TanjaNeural --rate -10% --size 1080x1920
python voiceover.py --list-voices
```

The result is `voiceover/video.mp4` inside the image folder (change with `--out`),
next to one `<name>.mp3` and `<name>.txt` (the spoken text) per page.

What is said for a page comes from:

1. `<name>.txt` next to the image, if you wrote one (e.g. `1.txt` for `1.png`).
2. Otherwise a vision model reads the page and narrates it as a story in the chosen
   language, translating the dialogue. This needs `ANTHROPIC_API_KEY` in the
   environment; pick the model with `--model`. Panels are read right to left unless
   you pass `--left-to-right`.

Re-running keeps existing scripts and audio, so you can edit a generated
`voiceover/<name>.txt`, delete its `.mp3`, and run again to rebuild the video.
Use `--overwrite` to regenerate everything.
