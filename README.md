# Manga voiceover video

`voiceover.py` narrates every image in a folder, in filename order (`1.png`, `2.png`,
… `10.png`), and builds one video in which each page stays on screen while its
narration plays.

No API keys or accounts are needed:

- the text on each page is read on your own computer (the reading model, about
  100 MB, is downloaded once on first use);
- it is translated, if you ask for another language, through Google Translate's
  free endpoint (with two other free translators as stand-ins when it refuses);
- it is spoken with Microsoft's neural voices through `edge-tts` (70+ languages).

Translation and speech need an internet connection. These free services drop or
refuse requests now and then, so the program retries, and several pages are
voiced at once to save time. If the chosen voice keeps failing, a multilingual
voice stands in for that page and a note at the end tells you which `.mp3` to
delete if you want it redone. Pages that still fail are listed; running again
finishes only those.

## Windows: double-click

1. Install [Python](https://www.python.org/downloads/) 3.10 or newer, ticking
   "Add python.exe to PATH" in its installer.
2. Double-click `install.bat` once. It downloads the dependencies into a `.venv`
   folder next to the program, including a copy of ffmpeg.
3. Double-click `run.bat` to open the program. Choose the folder with your pages,
   the languages and the voice, then press **Create video**.

## Other systems and the command line

```
pip install -r requirements.txt
python gui.py
```

The window is a front end for `voiceover.py`, which can also be used directly:

```
python voiceover.py path/to/pages --lang en
python voiceover.py path/to/pages --lang en --page-lang ja
python voiceover.py path/to/pages --lang fr --page-lang en --size 1080x1920
python voiceover.py path/to/pages --voice de-DE-TanjaNeural --rate=-10%
python voiceover.py --list-voices
```

`--lang` is the language you want to hear. Add `--page-lang` when the pages are
printed in a different language (for example raw Japanese pages narrated in English).

The result is `voiceover/video.mp4` inside the image folder (change with `--out`),
next to one `<name>.mp3` and `<name>.txt` (the spoken text) per page.

## How pages are read

Speech bubbles are read from the top of the page down, right to left as in manga
(pass `--left-to-right` for western comics and webtoons); vertical Japanese text is
handled. The order is worked out from bubble positions, not panel borders, so an
unusual layout can come out in the wrong order. Pages without text are shown in
silence for a few seconds (`--silent-seconds`).

To correct a page, edit `voiceover/<name>.txt`, delete its `.mp3`, and run the same
command again; only that page is re-voiced and the video is rebuilt. You can also
write the narration yourself in `<name>.txt` next to the image (e.g. `1.txt` for
`1.png`), which is then used as is. `--overwrite` re-reads every page.
