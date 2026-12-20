#!/usr/bin/env python3
"""Narrate every image (manga page) in a folder, in filename order, and build a video."""

import argparse
import asyncio
import base64
import os
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

import edge_tts

IMAGE_TYPES = {
    ".png": "image/png",
    ".jpg": "image/jpeg",
    ".jpeg": "image/jpeg",
    ".webp": "image/webp",
}
DEFAULT_MODEL = "claude-sonnet-4-5"
# Languages whose main locale is not simply "<lang>-<LANG>".
MAIN_LOCALES = {
    "en": "en-us", "zh": "zh-cn", "ja": "ja-jp", "ko": "ko-kr", "hi": "hi-in",
    "ar": "ar-sa", "uk": "uk-ua", "cs": "cs-cz", "da": "da-dk", "el": "el-gr",
    "sv": "sv-se", "he": "he-il", "vi": "vi-vn", "fa": "fa-ir", "nb": "nb-no",
}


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


def describe_image(client, model: str, image: Path, args, previous: list[str]) -> str:
    """Ask a vision model to write the narration for one manga page."""
    order = "left to right" if args.left_to_right else "right to left"
    prompt = (
        f"You are narrating a manga for a video. Write the voiceover for this page in the "
        f"language '{args.lang}', translating any text on the page. Follow the panels top to "
        f"bottom and {order}. Tell what happens like a storyteller, weaving in the dialogue and "
        "saying who speaks when it is clear; skip sound effects unless they matter. It will be "
        "read aloud by one voice, so write flowing spoken prose with no headings, lists, "
        "markdown, panel numbers or stage directions. Reply with the narration only."
    )
    if args.prompt:
        prompt += f"\nExtra guidance: {args.prompt}"
    if previous:
        prompt += (
            "\nThis page continues the story. Carry on smoothly from the narration so far, "
            "keeping names consistent and not repeating it:\n" + "\n".join(previous[-3:])
        )
    message = client.messages.create(
        model=model,
        max_tokens=1500,
        messages=[{
            "role": "user",
            "content": [
                {
                    "type": "image",
                    "source": {
                        "type": "base64",
                        "media_type": IMAGE_TYPES[image.suffix.lower()],
                        "data": base64.standard_b64encode(image.read_bytes()).decode(),
                    },
                },
                {"type": "text", "text": prompt},
            ],
        }],
    )
    return "".join(block.text for block in message.content if block.type == "text").strip()


def ffmpeg(*args: str) -> None:
    result = subprocess.run(["ffmpeg", "-v", "error", "-y", *args], capture_output=True, text=True)
    if result.returncode:
        sys.exit(f"ffmpeg failed:\n{result.stderr.strip()}")


def build_video(pages: list[tuple[Path, Path]], video: Path, size: str, pause: float) -> None:
    """Show each image for as long as its audio lasts, then join the pages into one video."""
    width, height = size.lower().split("x")
    fit = (
        f"scale={width}:{height}:force_original_aspect_ratio=decrease,"
        f"pad={width}:{height}:(ow-iw)/2:(oh-ih)/2,format=yuv420p"
    )
    with tempfile.TemporaryDirectory() as tmp:
        parts = []
        for index, (image, audio) in enumerate(pages):
            seconds = float(subprocess.run(
                ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(audio)],
                capture_output=True, text=True, check=True,
            ).stdout) + pause
            part = Path(tmp) / f"{index:05}.mp4"
            ffmpeg(
                "-loop", "1", "-framerate", "30", "-i", str(image), "-i", str(audio),
                "-vf", fit, "-af", "apad", "-t", f"{seconds:.3f}",
                "-c:v", "libx264", "-tune", "stillimage", "-c:a", "aac", "-ar", "48000", "-ac", "2",
                str(part),
            )
            parts.append(part)
        listing = Path(tmp) / "parts.txt"
        listing.write_text("".join(f"file '{part}'\n" for part in parts))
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
        sys.exit(f"No images ({', '.join(IMAGE_TYPES)}) found in {folder}")

    if not args.no_video and not (shutil.which("ffmpeg") and shutil.which("ffprobe")):
        sys.exit("ffmpeg is required to build the video (or pass --no-video for audio only).")
    if not re.fullmatch(r"\d+x\d+", args.size.lower()):
        sys.exit("--size must look like 1920x1080")

    out = Path(args.out).expanduser() if args.out else folder / "voiceover"
    out.mkdir(parents=True, exist_ok=True)
    voice = args.voice or await pick_voice(args.lang)
    print(f"{len(images)} images, voice {voice}, output in {out}")

    client = None
    previous: list[str] = []
    pages: list[tuple[Path, Path]] = []
    for image in images:
        script_file = out / f"{image.stem}.txt"
        own_script = image.with_suffix(".txt")
        if own_script.exists():
            text = own_script.read_text(encoding="utf-8").strip()
        elif script_file.exists() and not args.overwrite:
            text = script_file.read_text(encoding="utf-8").strip()
        else:
            if client is None:
                if not os.environ.get("ANTHROPIC_API_KEY"):
                    sys.exit(
                        f"{image.name} has no script ({own_script.name}). Set ANTHROPIC_API_KEY "
                        "to have narration written automatically, or add the script file."
                    )
                import anthropic

                client = anthropic.Anthropic()
            text = describe_image(client, args.model, image, args, previous)
        if not text:
            print(f"  {image.name}: empty script, skipped")
            continue
        previous.append(text)
        script_file.write_text(text + "\n", encoding="utf-8")

        audio = out / f"{image.stem}.mp3"
        pages.append((image, audio))
        if audio.exists() and not args.overwrite:
            print(f"  {image.name}: {audio.name} already exists, kept")
            continue
        await edge_tts.Communicate(text, voice, rate=args.rate).save(str(audio))
        print(f"  {image.name} -> {audio.name}")

    if pages and not args.no_video:
        video = out / "video.mp4"
        build_video(pages, video, args.size, args.pause)
        print(f"Video: {video}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", nargs="?", help="folder containing the images")
    parser.add_argument("--lang", default="en", help="language or locale, e.g. en, fr, pt-BR, ja (default: en)")
    parser.add_argument("--voice", help="exact voice name, overrides --lang voice choice (see --list-voices)")
    parser.add_argument("--rate", default="+0%", help="speaking speed, e.g. -10%% or +15%% (default: +0%%)")
    parser.add_argument("--out", help="output folder (default: <folder>/voiceover)")
    parser.add_argument("--prompt", default="", help="extra guidance for the narration, e.g. tone or audience")
    parser.add_argument("--model", default=DEFAULT_MODEL, help=f"vision model that writes the narration (default: {DEFAULT_MODEL})")
    parser.add_argument("--left-to-right", action="store_true", help="panels read left to right (default: right to left, as in manga)")
    parser.add_argument("--size", default="1920x1080", help="video size; use 1080x1920 for a vertical video (default: 1920x1080)")
    parser.add_argument("--pause", type=float, default=0.6, help="silence after each page in seconds (default: 0.6)")
    parser.add_argument("--no-video", action="store_true", help="only write the audio files")
    parser.add_argument("--overwrite", action="store_true", help="regenerate scripts and audio that already exist")
    parser.add_argument("--list-voices", action="store_true", help="print all available voices and exit")
    asyncio.run(run(parser.parse_args()))


if __name__ == "__main__":
    main()
