#!/usr/bin/env python3
"""Generate a spoken voiceover for every image in a folder, in filename order."""

import argparse
import asyncio
import base64
import os
import re
import sys
from pathlib import Path

import edge_tts

IMAGE_TYPES = {
    ".png": "image/png",
    ".jpg": "image/jpeg",
    ".jpeg": "image/jpeg",
    ".webp": "image/webp",
    ".gif": "image/gif",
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


def describe_image(client, model: str, image: Path, lang: str, previous: list[str], hint: str) -> str:
    """Ask a vision model to write the narration for one image."""
    prompt = (
        f"Write the voiceover narration for this image in the language '{lang}'. "
        "It will be read aloud, so write two to four natural spoken sentences, "
        "with no headings, lists, markdown or stage directions. Reply with the narration only."
    )
    if hint:
        prompt += f"\nExtra guidance: {hint}"
    if previous:
        prompt += (
            "\nThis image follows others in a sequence. Continue smoothly from the narration "
            "so far without repeating it:\n" + "\n".join(previous[-3:])
        )
    message = client.messages.create(
        model=model,
        max_tokens=500,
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

    out = Path(args.out).expanduser() if args.out else folder / "voiceover"
    out.mkdir(parents=True, exist_ok=True)
    voice = args.voice or await pick_voice(args.lang)
    print(f"{len(images)} images, voice {voice}, output in {out}")

    client = None
    previous: list[str] = []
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
            text = describe_image(client, args.model, image, args.lang, previous, args.prompt)
        if not text:
            print(f"  {image.name}: empty script, skipped")
            continue
        previous.append(text)
        script_file.write_text(text + "\n", encoding="utf-8")

        audio = out / f"{image.stem}.mp3"
        if audio.exists() and not args.overwrite:
            print(f"  {image.name}: {audio.name} already exists, kept")
            continue
        await edge_tts.Communicate(text, voice, rate=args.rate).save(str(audio))
        print(f"  {image.name} -> {audio.name}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", nargs="?", help="folder containing the images")
    parser.add_argument("--lang", default="en", help="language or locale, e.g. en, fr, pt-BR, ja (default: en)")
    parser.add_argument("--voice", help="exact voice name, overrides --lang voice choice (see --list-voices)")
    parser.add_argument("--rate", default="+0%", help="speaking speed, e.g. -10%% or +15%% (default: +0%%)")
    parser.add_argument("--out", help="output folder (default: <folder>/voiceover)")
    parser.add_argument("--prompt", default="", help="extra guidance for the narration, e.g. tone or audience")
    parser.add_argument("--model", default=DEFAULT_MODEL, help=f"vision model that writes the narration (default: {DEFAULT_MODEL})")
    parser.add_argument("--overwrite", action="store_true", help="regenerate scripts and audio that already exist")
    parser.add_argument("--list-voices", action="store_true", help="print all available voices and exit")
    asyncio.run(run(parser.parse_args()))


if __name__ == "__main__":
    main()
