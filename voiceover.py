#!/usr/bin/env python3
"""Narrate every image (manga page) in a folder, in filename order, and build a video.

No API keys: the text on each page is read on this computer, translated with the
free Google Translate endpoint when needed, and spoken with Microsoft neural voices.
"""

import argparse
import asyncio
import json
import re
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.parse
import urllib.request
from pathlib import Path

import edge_tts

IMAGE_TYPES = {".png", ".jpg", ".jpeg", ".webp", ".bmp"}
# Languages whose main locale is not simply "<lang>-<LANG>".
MAIN_LOCALES = {
    "en": "en-us", "zh": "zh-cn", "ja": "ja-jp", "ko": "ko-kr", "hi": "hi-in",
    "ar": "ar-sa", "uk": "uk-ua", "cs": "cs-cz", "da": "da-dk", "el": "el-gr",
    "sv": "sv-se", "he": "he-il", "vi": "vi-vn", "fa": "fa-ir", "nb": "nb-no",
}
# Page languages the default reader does not cover, and the script-specific model to use.
OCR_MODELS = {
    "ko": "korean", "th": "th", "el": "el", "ar": "arabic", "fa": "arabic", "ur": "arabic",
    "ru": "eslav", "uk": "eslav", "be": "eslav",
    "bg": "cyrillic", "sr": "cyrillic", "mk": "cyrillic", "kk": "cyrillic", "mn": "cyrillic",
    "hi": "devanagari", "mr": "devanagari", "ne": "devanagari", "ta": "ta", "te": "te",
}
TRANSLATE_CODES = {"zh": "zh-CN", "he": "iw", "nb": "no", "fil": "tl"}
CJK = re.compile(r"[\u3040-\u30ff\u3400-\u9fff\uac00-\ud7af]")


def natural_key(path: Path):
    """Sort 2.png before 10.png."""
    return [int(p) if p.isdigit() else p.lower() for p in re.split(r"(\d+)", path.name)]


def find_images(folder: Path) -> list[Path]:
    return sorted(
        (p for p in folder.iterdir() if p.is_file() and p.suffix.lower() in IMAGE_TYPES),
        key=natural_key,
    )


async def pick_voice(lang: str) -> str:
    """Choose a neural voice for a language ("fr") or locale ("pt-BR")."""
    voices = await edge_tts.list_voices()
    wanted = lang.lower()
    matches = [
        v for v in voices
        if v["Locale"].lower() == wanted or v["Locale"].lower().split("-")[0] == wanted
    ]
    if not matches:
        known = sorted({v["Locale"].split("-")[0] for v in voices})
        sys.exit(f"No voice for language '{lang}'. Available: {', '.join(known)}")
    # For a bare language prefer its main regional variant (de -> de-DE), then the
    # newer "Multilingual" voices, which sound the most natural.
    main = MAIN_LOCALES.get(wanted, f"{wanted}-{wanted}")
    matches.sort(key=lambda v: (
        v["Locale"].lower() != wanted,
        v["Locale"].lower() != main,
        "Multilingual" not in v["ShortName"],
    ))
    return matches[0]["ShortName"]


def load_reader(page_lang: str):
    from rapidocr import LangRec, ModelType, OCRVersion, RapidOCR

    # The default model reads Chinese, Japanese and the Latin-alphabet languages.
    params = {"Global.log_level": "error"}
    if page_lang in OCR_MODELS:
        params.update({
            "Rec.ocr_version": OCRVersion.PPOCRV5,
            "Rec.model_type": ModelType.MOBILE,
            "Rec.lang_type": LangRec(OCR_MODELS[page_lang]),
        })
    return RapidOCR(params=params)


def join_lines(lines: list[str]) -> str:
    text = ""
    for line in lines:
        if not text or CJK.search(text[-1] + line[:1]):
            text += line
        elif text.endswith("-") and len(text) > 1 and text[-2].isalpha():
            text = text[:-1] + line  # word broken across two lines
        else:
            text += " " + line
    return text


def sentence_case(text: str) -> str:
    """Manga lettering is all capitals, which voices tend to shout or spell out."""
    letters = [c for c in text if c.isalpha()]
    if not letters or sum(c.isupper() for c in letters) < 0.8 * len(letters):
        return text
    text = re.sub(r"(^|[.!?…]\s+)(\w)", lambda m: m.group(1) + m.group(2).upper(), text.lower())
    return re.sub(r"\bi\b", "I", text)


def read_page(reader, image: Path, left_to_right: bool) -> str:
    """Read the speech bubbles of one page in reading order."""
    result = reader(str(image))
    if result.boxes is None:
        return ""
    lines = []
    for box, text, score in zip(result.boxes, result.txts, result.scores):
        text = text.strip()
        if score < 0.6 or not text:
            continue
        xs, ys = [p[0] for p in box], [p[1] for p in box]
        x0, y0, x1, y1 = min(xs), min(ys), max(xs), max(ys)
        lines.append({"x0": x0, "y0": y0, "x1": x1, "y1": y1, "text": text,
                      "size": min(x1 - x0, y1 - y0), "vertical": y1 - y0 > 1.5 * (x1 - x0)})

    # Lines that nearly touch belong to the same speech bubble.
    group = list(range(len(lines)))

    def root(i: int) -> int:
        while group[i] != i:
            group[i] = group[group[i]]
            i = group[i]
        return i

    for i, a in enumerate(lines):
        for j in range(i):
            b = lines[j]
            reach = 0.8 * (a["size"] + b["size"]) / 2
            gap_x = max(a["x0"], b["x0"]) - min(a["x1"], b["x1"])
            gap_y = max(a["y0"], b["y0"]) - min(a["y1"], b["y1"])
            if gap_x < reach and gap_y < reach:
                group[root(i)] = root(j)

    bubbles = []
    for g in {root(i) for i in range(len(lines))}:
        members = [line for i, line in enumerate(lines) if root(i) == g]
        if sum(m["vertical"] for m in members) * 2 > len(members):
            members.sort(key=lambda m: -m["x1"])  # vertical columns run right to left
        else:
            members.sort(key=lambda m: m["y0"])
        text = sentence_case(join_lines([m["text"] for m in members]))
        if sum(c.isalnum() for c in text) < 2:
            continue  # stray marks and most sound effects
        if text[-1].isalnum():
            text += "。" if CJK.search(text) else "."
        bubbles.append({
            "text": text,
            "x": (min(m["x0"] for m in members) + max(m["x1"] for m in members)) / 2,
            "y0": min(m["y0"] for m in members),
            "y1": max(m["y1"] for m in members),
        })

    # Reading order: rows from the top, and across each row in the page's direction.
    bubbles.sort(key=lambda b: b["y0"])
    ordered, row = [], []
    for bubble in bubbles:
        if row and (bubble["y0"] + bubble["y1"]) / 2 > row[0]["y1"]:
            ordered += sorted(row, key=lambda b: b["x"], reverse=not left_to_right)
            row = []
        row.append(bubble)
    ordered += sorted(row, key=lambda b: b["x"], reverse=not left_to_right)
    return "\n".join(b["text"] for b in ordered)


def translate(text: str, page_lang: str, lang: str) -> str:
    """Translate with Google Translate's free endpoint, which needs no key."""

    def code(name: str) -> str:
        return TRANSLATE_CODES.get(name.split("-")[0].lower(), name.split("-")[0].lower())

    query = urllib.parse.urlencode({"client": "gtx", "sl": code(page_lang), "tl": code(lang), "dt": "t"})

    def ask(part: str) -> str:
        request = urllib.request.Request(
            f"https://translate.googleapis.com/translate_a/single?{query}",
            data=urllib.parse.urlencode({"q": part}).encode(),
            headers={"User-Agent": "Mozilla/5.0"},
        )
        for attempt in range(4):
            try:
                with urllib.request.urlopen(request, timeout=30) as response:
                    return "".join(segment[0] or "" for segment in json.load(response)[0])
            except Exception as error:
                if attempt == 3:
                    sys.exit(f"Translation failed: {error}\nRun the same command again to continue.")
                time.sleep(3 * (attempt + 1))

    chunks, chunk = [], ""
    for line in text.split("\n"):
        if chunk and len(chunk) + len(line) > 3000:
            chunks.append(chunk)
            chunk = ""
        chunk += ("\n" if chunk else "") + line
    chunks.append(chunk)

    translated = []
    for chunk in chunks:
        before, after = chunk.split("\n"), ask(chunk).split("\n")
        if len(before) == len(after):
            # The endpoint occasionally hands a line back untranslated; ask again for those.
            after = [ask(b) if a.strip() == b.strip() else a for b, a in zip(before, after)]
        translated += after
    return "\n".join(line.strip() for line in translated).strip()


async def speak(text: str, voice: str, rate: str, audio: Path) -> None:
    """Synthesize speech, retrying because the voice service drops connections now and then."""
    partial = audio.with_suffix(".part")
    for attempt in range(4):
        try:
            await edge_tts.Communicate(text, voice, rate=rate).save(str(partial))
            partial.replace(audio)
            return
        except Exception as error:
            partial.unlink(missing_ok=True)
            if attempt == 3:
                sys.exit(f"The voice service failed for {audio.name}: {error}\nRun the same command again to continue.")
            await asyncio.sleep(3 * (attempt + 1))


def find_ffmpeg() -> str | None:
    """Use the system ffmpeg, or the copy that the imageio-ffmpeg package ships."""
    found = shutil.which("ffmpeg")
    if not found:
        try:
            import imageio_ffmpeg

            found = imageio_ffmpeg.get_ffmpeg_exe()
        except Exception:
            found = None
    return found


def ffmpeg(*args: str) -> None:
    result = subprocess.run(
        [find_ffmpeg(), "-v", "error", "-y", *args],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    if result.returncode:
        sys.exit(f"ffmpeg failed:\n{result.stderr.strip()}")


def audio_seconds(audio: Path) -> float:
    info = subprocess.run(
        [find_ffmpeg(), "-hide_banner", "-i", str(audio)],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stderr
    match = re.search(r"Duration: (\d+):(\d+):(\d+(?:\.\d+)?)", info)
    if not match:
        sys.exit(f"Could not read {audio}; delete it and run again.")
    hours, minutes, seconds = match.groups()
    return int(hours) * 3600 + int(minutes) * 60 + float(seconds)


def build_video(pages: list[tuple[Path, Path | None]], video: Path, size: str, pause: float, silent: float) -> None:
    """Show each image for as long as its audio lasts, then join the pages into one video."""
    width, height = size.lower().split("x")
    fit = (
        f"scale={width}:{height}:force_original_aspect_ratio=decrease,"
        f"pad={width}:{height}:(ow-iw)/2:(oh-ih)/2,format=yuv420p"
    )
    with tempfile.TemporaryDirectory() as tmp:
        parts = []
        for index, (image, audio) in enumerate(pages):
            if audio:
                sound = ["-i", str(audio)]
                seconds = audio_seconds(audio) + pause
            else:  # page without text: show it in silence
                sound = ["-f", "lavfi", "-i", "anullsrc=r=48000:cl=stereo"]
                seconds = silent
            part = Path(tmp) / f"{index:05}.mp4"
            ffmpeg(
                "-loop", "1", "-framerate", "30", "-i", str(image), *sound,
                "-vf", fit, "-af", "apad", "-t", f"{seconds:.3f}",
                "-c:v", "libx264", "-tune", "stillimage", "-c:a", "aac", "-ar", "48000", "-ac", "2",
                str(part),
            )
            parts.append(part)
            print(f"  video: page {index + 1} of {len(pages)}", flush=True)
        # Names relative to the list file, so odd characters in the temp path cannot break it.
        listing = Path(tmp) / "parts.txt"
        listing.write_text("".join(f"file '{part.name}'\n" for part in parts))
        ffmpeg("-f", "concat", "-safe", "0", "-i", str(listing), "-c", "copy", "-movflags", "+faststart", str(video))


async def run(args) -> None:
    if args.list_voices:
        for v in await edge_tts.list_voices():
            print(f"{v['ShortName']:45} {v['Locale']:10} {v['Gender']}")
        return
    if not args.folder:
        sys.exit("Please give the folder that contains your images.")

    folder = Path(args.folder).expanduser()
    if not folder.is_dir():
        sys.exit(f"Not a folder: {folder}")
    images = find_images(folder)
    if not images:
        sys.exit(f"No images ({', '.join(sorted(IMAGE_TYPES))}) found in {folder}")
    if not args.no_video and not find_ffmpeg():
        sys.exit("ffmpeg is required to build the video (or pass --no-video for audio only).")
    if not re.fullmatch(r"\d+x\d+", args.size.lower()):
        sys.exit("--size must look like 1920x1080")

    out = Path(args.out).expanduser() if args.out else folder / "voiceover"
    out.mkdir(parents=True, exist_ok=True)
    voice = args.voice or await pick_voice(args.lang)
    page_lang = (args.page_lang or args.lang).split("-")[0].lower()
    needs_translation = page_lang != args.lang.split("-")[0].lower()
    print(f"{len(images)} images, voice {voice}, output in {out}")

    reader = None
    pages: list[tuple[Path, Path | None]] = []
    for image in images:
        script_file = out / f"{image.stem}.txt"
        own_script = image.with_suffix(".txt")
        if own_script.exists():
            text = own_script.read_text(encoding="utf-8").strip()
        elif script_file.exists() and not args.overwrite:
            text = script_file.read_text(encoding="utf-8").strip()
        else:
            if reader is None:
                reader = load_reader(page_lang)
            text = read_page(reader, image, args.left_to_right)
            if text and needs_translation:
                text = translate(text, page_lang, args.lang)
        script_file.write_text(text + "\n" if text else "", encoding="utf-8")

        audio = out / f"{image.stem}.mp3"
        if not text:
            audio.unlink(missing_ok=True)
            pages.append((image, None))
            print(f"  {image.name}: no text found, shown without narration")
            continue
        pages.append((image, audio))
        if audio.exists() and audio.stat().st_size and not args.overwrite:
            print(f"  {image.name}: {audio.name} already exists, kept")
            continue
        await speak(text, voice, args.rate, audio)
        print(f"  {image.name} -> {audio.name}", flush=True)

    if not args.no_video:
        video = out / "video.mp4"
        build_video(pages, video, args.size, args.pause, args.silent_seconds)
        print(f"Video: {video}", flush=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("folder", nargs="?", help="folder containing the images")
    parser.add_argument("--lang", default="en", help="narration language or locale, e.g. en, fr, pt-BR, ja (default: en)")
    parser.add_argument("--page-lang", help="language printed on the pages, if different from --lang; the text is then translated")
    parser.add_argument("--voice", help="exact voice name, overrides --lang voice choice (see --list-voices)")
    parser.add_argument("--rate", default="+0%", help="speaking speed, e.g. -10%% or +15%% (default: +0%%)")
    parser.add_argument("--out", help="output folder (default: <folder>/voiceover)")
    parser.add_argument("--left-to-right", action="store_true", help="pages read left to right (default: right to left, as in manga)")
    parser.add_argument("--size", default="1920x1080", help="video size; use 1080x1920 for a vertical video (default: 1920x1080)")
    parser.add_argument("--pause", type=float, default=0.6, help="silence after each page in seconds (default: 0.6)")
    parser.add_argument("--silent-seconds", type=float, default=3.0, help="how long to show a page that has no text (default: 3)")
    parser.add_argument("--no-video", action="store_true", help="only write the audio files")
    parser.add_argument("--overwrite", action="store_true", help="re-read the pages and regenerate audio that already exists")
    parser.add_argument("--list-voices", action="store_true", help="print all available voices and exit")
    asyncio.run(run(parser.parse_args()))


if __name__ == "__main__":
    main()
