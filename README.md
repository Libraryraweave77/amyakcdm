# Image voiceover

`voiceover.py` creates a spoken voiceover for every image in a folder, in filename
order (`1.png`, `2.png`, … `10.png`). Speech uses Microsoft's neural voices through
`edge-tts`, which needs no account and covers 70+ languages.

## Setup

```
pip install -r requirements.txt
```

## Usage

```
python voiceover.py path/to/images --lang en
python voiceover.py path/to/images --lang fr --prompt "warm, for children"
python voiceover.py path/to/images --voice de-DE-TanjaNeural --rate -10%
python voiceover.py --list-voices
```

For each image the result is `voiceover/<name>.mp3` plus the spoken text in
`voiceover/<name>.txt`, inside the image folder (change with `--out`).

What is said for an image comes from:

1. `<name>.txt` next to the image, if you wrote one (e.g. `1.txt` for `1.png`).
2. Otherwise a vision model describes the image in the chosen language. This needs
   `ANTHROPIC_API_KEY` in the environment; pick the model with `--model`.

Re-running keeps existing scripts and audio, so you can edit a generated
`voiceover/<name>.txt`, delete its `.mp3`, and run again. Use `--overwrite` to
regenerate everything.
