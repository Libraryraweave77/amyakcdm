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

## Getting pages from a website

Instead of a folder you can give the web address of a manga. The pages are
downloaded into `Manga/<name>` in your user folder, numbered `001`, `002`, … and
then narrated as usual. Both kinds of reader work: all pages on one web page, or
one page per address (`…?page=2`, `…?page=3`); any page of the manga can be given.
Small pictures and banners are left out. Running again does not download twice.

Some sites check for a real browser (the Cloudflare "Just a moment…" screen) and
refuse downloads by a program. For those, open the manga in your browser in the
view that shows all pages, scroll to the end so every picture loads, press Ctrl+S
and save as **Webpage, complete**. Then choose the saved `.html` file with
**Saved web page…** and the pages are collected from it in the same way.

To only download, without narration: `python download.py <address or saved .html> [folder]`.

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
python voiceover.py --url https://example.com/manga.html --lang en
python voiceover.py --saved-page "Saved manga.html" --lang ru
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

## Auto-correction

The text the reader returns is corrected before it is spoken:

- look-alike letters and digits inside a word are put right (`HOMEP` → `НОМЕР`,
  `npabda` → `правда`, `ХОРОШ0` → `ХОРОШО`);
- a word the reader was unsure of is spell-checked against a dictionary: one wrong,
  missing or doubled letter, or two wrong letters in a long word (`ФОВОРЯ` → `ГОВОРЯ`);
- words torn in two are joined and words glued together are split;
- translator and site credit lines are left out.

Russian uses a full word-form dictionary and is corrected best; English, Spanish,
French, German, Italian, Portuguese and a few others use a smaller word list. A word
is only changed when the result is a real word, so a word that was read wrongly into
another real word, or not read at all, cannot be repaired this way.

Names and unusual words can be "corrected" by mistake. To protect them, create
`my_words.txt` next to the program with one word per line; those are never changed.

To correct a page, edit `voiceover/<name>.txt`, delete its `.mp3`, and run the same
command again; only that page is re-voiced and the video is rebuilt. You can also
write the narration yourself in `<name>.txt` next to the image (e.g. `1.txt` for
`1.png`), which is then used as is. `--overwrite` re-reads every page.
