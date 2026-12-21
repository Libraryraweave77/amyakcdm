#!/usr/bin/env python3
"""Narrate every image (manga page) in a folder, in filename order, and build a video.

No API keys: the text on each page is read on this computer, translated with the
free Google Translate endpoint when needed, and spoken with Microsoft neural voices.
"""

import argparse
import asyncio
import functools
import itertools
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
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
# The free voice service throttles heavier use, so stay modest.
VOICES_AT_ONCE = 2
# Still pages need few frames; 10 per second encodes about three times faster than 30.
VIDEO_FPS = "10"


# Languages written in Cyrillic, where capitals are easily misread as Latin look-alikes.
CYRILLIC_LANGS = {"ru", "uk", "be", "bg", "sr", "mk", "kk", "mn"}
# What a misread character may really be, most likely first.
LOOKALIKES = {
    "A": "АД", "B": "В", "C": "С", "E": "Е", "H": "Н", "K": "К", "M": "М", "O": "О",
    "P": "Р", "T": "Т", "X": "Х", "Y": "У", "Z": "З", "b": "ь",
    "Α": "АД", "Β": "В", "Ε": "Е", "Η": "Н", "Κ": "К", "Μ": "М", "Ο": "О", "Ρ": "Р",
    "Τ": "Т", "Χ": "Х", "Υ": "У", "Δ": "Д", "Γ": "Г",
    "0": "О", "3": "З", "4": "ЧДА", "6": "Б",
}
# Cyrillic letters that comic fonts make the reader mix up.
CONFUSED = {
    "ы": "уь", "у": "ы", "ь": "ы", "и": "н", "н": "и", "п": "л", "л": "п",
    "ш": "щ", "щ": "ш", "з": "э", "э": "з", "а": "д", "д": "а", "е": "ё",
}
SHORT_WORDS = {
    "я", "и", "а", "в", "с", "к", "о", "у", "не", "на", "да", "ты", "он", "мы", "вы", "же",
    "бы", "по", "за", "до", "из", "от", "ну", "то", "но", "ни", "ли",
}
WEB_ADDRESS = re.compile(r"\w\.[^\W\d_]{2,4}$")
# Lowercase Latin letters that stand in for Cyrillic ones in mixed-case lettering.
LOWER_LOOKALIKES = {"n": "п", "u": "и", "d": "д", "r": "г", "g": "д", "w": "ш", "b": "ьв"}
# Translator and site credit lines, which are not part of the story.
CREDIT = re.compile(r"^(специально\s+[дл][лн]я|перев[оё]д\w*\s*[:—-]|translated by|scanlat\w* by|читайте на|read (it )?(at|on) )", re.I)
# Manga words that are right although no dictionary has them; my_words.txt adds your own.
KEEP_WORDS = set(
    "сэмпай семпай сэнсэй сенсей сэнсей кохай кун тян чан сан сама доно бенто онии аниме манга "
    "ня кавай бака итадакимас угх хмпф кхм эмм ммм хех хаха ахах "
    "senpai sempai sensei kohai kun chan san sama dono bento onii baka kawaii nya hmph ugh hmm".split()
)
# Pairs of letters that look alike in comic lettering; other corrections must lead to a common word.
SIMILAR = set()
for _pair in "ао ое ес со оэ ою эз зв вб бд бь ьы ыи ий йя ип пн ни нк кх жх шщ ил лп дл гт гп гф цч ая мл ъь её".split():
    SIMILAR.update({_pair, _pair[::-1]})
COMMON = 500  # how often a word must occur in the frequency list to count as common
INTERJECTIONS = {"ого", "ага", "угу", "эй", "ой", "ах", "ох", "ух", "эх", "хм", "ну"}


class Failure(Exception):
    """Something outside the program went wrong; the message is shown to the user."""


def natural_key(path: Path):
    """Sort 2.png before 10.png."""
    return [int(p) if p.isdigit() else p.lower() for p in re.split(r"(\d+)", path.name)]


def find_images(folder: Path) -> list[Path]:
    return sorted(
        (p for p in folder.iterdir() if p.is_file() and p.suffix.lower() in IMAGE_TYPES),
        key=natural_key,
    )


def pick_voice(voices: list[dict], lang: str) -> str:
    """Choose a neural voice for a language ("fr") or locale ("pt-BR")."""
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


def backup_voices(voices: list[dict], voice: str) -> list[str]:
    """Multilingual voices that can stand in for any language, same gender first."""
    gender = next((v["Gender"] for v in voices if v["ShortName"] == voice), None)
    spare = [v for v in voices if "Multilingual" in v["ShortName"] and v["ShortName"] != voice]
    spare.sort(key=lambda v: (v["Gender"] != gender, not v["Locale"].startswith("en-US")))
    return [v["ShortName"] for v in spare[:2]]


class Fixer:
    """Repairs typical misreadings with a word list for the page language, when one exists."""

    def __init__(self, page_lang: str):
        self.cyrillic = page_lang in CYRILLIC_LANGS
        self.words = None
        self.alphabet = ""
        self.fixes: dict[tuple[str, bool], str | None] = {}
        self.morph = None
        self.own = set(KEEP_WORDS)
        own_file = Path(__file__).with_name("my_words.txt")
        if own_file.exists():
            self.own.update(own_file.read_text(encoding="utf-8-sig").lower().split())
        if page_lang == "ru":
            try:
                import pymorphy3

                self.morph = pymorphy3.MorphAnalyzer()  # knows every form of a Russian word
            except Exception:
                pass
        try:
            from spellchecker import SpellChecker

            if page_lang in SpellChecker.languages():
                self.words = SpellChecker(language=page_lang)
                letters = {c for c in self.words.word_frequency.letters if c.isalpha() and c.islower()}
                if self.cyrillic:
                    letters = {c for c in letters if "\u0400" <= c <= "\u04ff"}
                self.alphabet = "".join(sorted(letters))
        except Exception:
            pass  # without the word list only the plain look-alike mapping is done

    def count(self, word: str) -> int:
        return self.words[word.lower()] if self.words else 0

    def known(self, word: str) -> bool:
        low = word.lower()
        if low in self.own or self.count(low):
            return True
        return bool(self.morph and self.morph.word_is_known(low))

    def best(self, candidates, minimum: int = 1) -> str | None:
        known = {c for c in candidates if self.count(c) >= minimum}
        return max(known, key=lambda c: (self.count(c), c)) if known else None

    def line(self, text: str, score: float) -> str:
        """Auto-correct one recognised line; score is how sure the reader was of it."""
        parts = re.split(r"([^\W_]+)", text)
        for i in range(1, len(parts), 2):
            parts[i] = self.letters(parts[i])
        if not self.words:
            return "".join(parts)
        # A word torn in two: СЛЬ ШАЛА.
        i = 1
        while i + 2 < len(parts):
            first, second = parts[i], parts[i + 2]
            if parts[i + 1] == " " and first.isalpha() and second.isalpha() \
                    and not (self.known(first) and self.known(second)):
                whole = first + second
                if not self.known(whole):
                    whole = self.swap(whole) if score < 0.9 else None
                if whole:
                    parts[i:i + 3] = [whole]
                    continue
            i += 2
        for i in range(1, len(parts), 2):
            parts[i] = self.repair(parts[i], score)
        return "".join(parts)

    def letters(self, word: str) -> str:
        if self.cyrillic:
            word = self.lookalikes(word)
        # A capital in the middle of a lowercase word: слоВо.
        if any(c.islower() for c in word) and any(c.isupper() for c in word[1:]):
            word = word[0] + word[1:].lower()
        return word

    def repair(self, word: str, score: float) -> str:
        if not word.isalpha() or self.known(word):
            return word
        fixed = self.swap(word) if score < 0.9 and len(word) >= 2 else None
        if fixed:
            return fixed
        if len(word) >= 5:
            pieces = self.split(word)
            if pieces != word:
                return pieces
        return self.spell(word, score)

    def swap(self, word: str) -> str | None:
        """Letters this kind of lettering makes the reader mix up: БЫРГЕР."""
        return self.best(
            word[:i] + (other.upper() if c.isupper() else other) + word[i + 1:]
            for i, c in enumerate(word) for other in CONFUSED.get(c.lower(), "")
        )

    def spell(self, word: str, score: float) -> str:
        """Spell-check a word the reader was unsure of: one wrong, missing or doubled letter, or two wrong in a long word."""
        low = word.lower()
        if len(low) < 5 or score >= 0.95:
            return word
        deep = len(low) >= 8 and score < 0.85
        if (low, deep) not in self.fixes:
            def substitutions(text):
                return (text[:i] + c + text[i + 1:] for i in range(len(text)) for c in self.alphabet if c != text[i])

            insertions = (low[:i] + c + low[i:] for i in range(len(low) + 1) for c in self.alphabet)
            doubled = (low[:i] + low[i + 1:] for i in range(1, len(low)) if low[i] == low[i - 1])
            fixed = self.likeliest(low, itertools.chain(substitutions(low), insertions, doubled))
            if not fixed and deep:
                fixed = self.likeliest(low, (two for one in substitutions(low) for two in substitutions(one)))
            self.fixes[(low, deep)] = fixed
        fixed = self.fixes[(low, deep)]
        if not fixed:
            return word
        return fixed.upper() if word.isupper() else fixed.capitalize() if word[0].isupper() else fixed

    def likeliest(self, word: str, candidates) -> str | None:
        """The most common real word among the candidates that is a believable misreading of the word."""
        if self.morph:
            real = {c for c in candidates if self.morph.word_is_known(c)}
        else:
            real = {c for c in candidates if self.count(c)}

        def believable(candidate: str) -> bool:
            if self.count(candidate) >= COMMON or len(candidate) < len(word):
                return True
            return len(candidate) == len(word) and all(a == b or a + b in SIMILAR for a, b in zip(word, candidate))

        real = {c for c in real if believable(c)}
        counted = {c for c in real if self.count(c)}
        if counted:
            return max(counted, key=lambda c: (self.count(c), c))
        return real.pop() if len(real) == 1 else None

    def lookalikes(self, word: str) -> str:
        """НОМЕР read as Latin HOMEP, ЖИЗНЬЮ as ЖИ3HbЮ, ДА as 44."""
        choices, changed, loose = [], False, False
        for c in word:
            options = LOWER_LOOKALIKES.get(c) or LOOKALIKES.get(c) or LOOKALIKES.get(c.upper(), "").lower()
            if options:
                changed = True
                loose = loose or c in LOWER_LOOKALIKES
            elif c.isdigit() or c.isascii():
                return word  # a real number or a real Latin word
            choices.append(options or c)
        if not changed:
            return word
        if word.isdigit() and word != "44":
            return word
        combos = 1
        for options in choices:
            combos *= len(options)
        if combos <= 81:
            fixed = self.best("".join(combo) for combo in itertools.product(*choices))
            if fixed:
                return fixed
        had_cyrillic = any("\u0400" <= c <= "\u04ff" for c in word)
        # A stray look-alike squeezed into a word: СЮOДА.
        extra = [i for i, c in enumerate(word) if c in LOOKALIKES or c.upper() in LOOKALIKES]
        fixed = self.best("".join(o[0] for j, o in enumerate(choices) if j != i) for i in extra)
        if fixed and len(word) >= 4 and had_cyrillic:
            return fixed
        if had_cyrillic or (word.isalpha() and not loose):
            return "".join(options[0] for options in choices)
        return word

    def split(self, word: str) -> str:
        """ПОЭТОМУЯГОТОВА -> ПОЭТОМУ Я ГОТОВА, when it splits into at most four common words."""
        low = word.lower()

        def common(part: str) -> bool:
            if part in INTERJECTIONS:
                return True
            return part in SHORT_WORDS if len(part) < 3 else self.count(part) >= 1000

        best: list[list[int] | None] = [None] * (len(low) + 1)
        best[0] = []
        for end in range(1, len(low) + 1):
            for start in range(end):
                cuts = best[start]
                if cuts is None or len(cuts) >= 4 or not common(low[start:end]):
                    continue
                if best[end] is None or len(cuts) + 1 < len(best[end]):
                    best[end] = cuts + [end]
        cuts = best[len(low)]
        if not cuts or len(cuts) < 2 or not self.cyrillic:
            return word
        return " ".join(word[a:b] for a, b in zip([0] + cuts, cuts))


def load_reader(page_lang: str):
    from rapidocr import LangRec, ModelType, OCRVersion, RapidOCR

    params = {
        "Global.log_level": "error",
        # The upside-down check misfires on short lines and turns them into noise.
        "Global.use_cls": False,
        # Large scans are otherwise shrunk until whole bubbles go unnoticed.
        "Global.max_side_len": 4096,
    }
    # The default model reads Chinese, Japanese and the Latin-alphabet languages.
    if page_lang in OCR_MODELS:
        params.update({
            "Rec.ocr_version": OCRVersion.PPOCRV5,
            "Rec.model_type": ModelType.MOBILE,
            "Rec.lang_type": LangRec(OCR_MODELS[page_lang]),
        })
    return RapidOCR(params=params), Fixer(page_lang)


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
    if not letters or sum(c.isupper() for c in letters) < 0.5 * len(letters):
        return text
    text = re.sub(r"(^|[.!?…]\s+)(\w)", lambda m: m.group(1) + m.group(2).upper(), text.lower())
    return re.sub(r"\bi\b", "I", text)


def read_page(reader, image: Path, left_to_right: bool) -> str:
    """Read the speech bubbles of one page in reading order."""
    ocr, fixer = reader
    result = ocr(str(image))
    if result.boxes is None:
        return ""
    lines = []
    for box, text, score in zip(result.boxes, result.txts, result.scores):
        text = text.strip()
        if score < 0.5 or not text:
            continue
        if WEB_ADDRESS.search(text) or CREDIT.search(text) or text.rstrip(".…!? ").endswith("*"):
            continue  # site watermarks, and sound effects marked with an asterisk
        text = fixer.line(text, score)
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
        text = re.sub(r",(?=[^\W\d])", ", ", text)
        if fixer.cyrillic and not re.search("[\u0400-\u04ff]", text):
            continue  # clocks, signs and noise in another alphabet
        if sum(c.isalnum() for c in text) < 2 or not any(c.isalpha() for c in text):
            continue  # stray marks, most sound effects, numbers on signs and plates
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


def fetch_json(url: str, form: dict | None = None):
    request = urllib.request.Request(
        url, data=urllib.parse.urlencode(form).encode() if form else None,
        headers={"User-Agent": "Mozilla/5.0"},
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def google(text: str, source: str, target: str) -> str:
    query = urllib.parse.urlencode({"client": "gtx", "sl": source, "tl": target, "dt": "t"})
    reply = fetch_json(f"https://translate.googleapis.com/translate_a/single?{query}", {"q": text})
    return "".join(segment[0] or "" for segment in reply[0])


def google_extension(text: str, source: str, target: str) -> str:
    query = urllib.parse.urlencode({"client": "dict-chrome-ex", "sl": source, "tl": target})
    reply = fetch_json(f"https://clients5.google.com/translate_a/t?{query}", {"q": text})
    if not (isinstance(reply, list) and reply and isinstance(reply[0], str)):
        raise ValueError("unexpected reply")
    return reply[0]


def mymemory(text: str, source: str, target: str) -> str:
    codes = {"iw": "he", "no": "nb"}
    pair = f"{codes.get(source, source)}|{codes.get(target, target)}"
    # At most 500 characters per request.
    groups, group = [], ""
    for line in text.split("\n"):
        if group and len(group) + len(line) > 400:
            groups.append(group)
            group = ""
        group += ("\n" if group else "") + line
    groups.append(group)
    translated = []
    for group in groups:
        query = urllib.parse.urlencode({"q": group, "langpair": pair})
        reply = fetch_json(f"https://api.mymemory.translated.net/get?{query}")
        result = reply["responseData"]["translatedText"]
        if str(reply.get("responseStatus")) != "200" or "MYMEMORY WARNING" in result:
            raise ValueError("daily limit reached")
        translated.append(result)
    return "\n".join(translated)


# Free translators that need no key. Each throttles on its own, so when one
# refuses, the next takes over and stays in use.
TRANSLATORS = [google, google_extension, mymemory]
translator_in_use = 0


def translate(text: str, page_lang: str, lang: str) -> str:
    def code(name: str) -> str:
        return TRANSLATE_CODES.get(name.split("-")[0].lower(), name.split("-")[0].lower())

    source, target = code(page_lang), code(lang)

    def ask(part: str) -> str:
        global translator_in_use
        error = None
        for wait in (10, None):
            for step in range(len(TRANSLATORS)):
                choice = (translator_in_use + step) % len(TRANSLATORS)
                try:
                    result = TRANSLATORS[choice](part, source, target)
                    translator_in_use = choice
                    return result
                except Exception as problem:
                    error = problem
            if wait:
                time.sleep(wait)
        raise Failure(f"translation failed ({error})")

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
            # A translator occasionally hands a line back untranslated; ask again for those.
            after = [ask(b) if a.strip() == b.strip() else a for b, a in zip(before, after)]
        translated += after
    return "\n".join(line.strip() for line in translated).strip()


async def synthesize(text: str, voice: str, rate: str, audio: Path) -> None:
    partial = audio.with_suffix(".part")
    try:
        await edge_tts.Communicate(text, voice, rate=rate).save(str(partial))
        if not partial.stat().st_size:
            raise edge_tts.exceptions.NoAudioReceived("empty audio")
        partial.replace(audio)
    finally:
        partial.unlink(missing_ok=True)


def silent_reply(problem: Exception) -> bool:
    """The service answered but had nothing to say, as opposed to dropping the request."""
    dropped = getattr(edge_tts.exceptions, "ConnectionClosedBeforeAudio", ())
    return isinstance(problem, edge_tts.exceptions.NoAudioReceived) and not isinstance(problem, dropped)


async def speak(text: str, voice: str, rate: str, audio: Path, backups: list[str]) -> str | None:
    """Voice the text and return the voice used, or None if nothing in it can be spoken.

    The free service drops requests in bursts, sometimes for one voice only, so try
    patiently and then let a multilingual voice stand in rather than lose the run.
    """
    error = None
    unspeakable = False
    # A voice can stop answering for a minute or so; outlast that to keep one voice throughout.
    for wait in (2, 4, 8, 15, 30, 30, 0):
        try:
            await synthesize(text, voice, rate, audio)
            return voice
        except Exception as problem:
            if silent_reply(problem):
                unspeakable = True  # e.g. only symbols, or a script this voice cannot read
                break
            error = problem
            await asyncio.sleep(wait)
    for backup in backups:
        for attempt in range(2):
            try:
                await synthesize(text, backup, rate, audio)
                return backup
            except Exception as problem:
                if silent_reply(problem):
                    unspeakable = True
                    break
                error = problem
                await asyncio.sleep(3)
    if unspeakable:
        return None
    raise Failure(f"the voice service kept failing ({type(error).__name__})")


@functools.lru_cache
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
        creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
    )
    if result.returncode:
        raise Failure(f"ffmpeg failed:\n{result.stderr.strip()}")


def audio_seconds(audio: Path) -> float:
    info = subprocess.run(
        [find_ffmpeg(), "-hide_banner", "-i", str(audio)],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
        creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
    ).stderr
    match = re.search(r"Duration: (\d+):(\d+):(\d+(?:\.\d+)?)", info)
    if not match:
        raise Failure(f"Could not read {audio}; delete it and run again.")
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
        parts = [Path(tmp) / f"{index:05}.mp4" for index in range(len(pages))]

        def encode(index: int) -> None:
            image, audio = pages[index]
            if audio:
                sound = ["-i", str(audio)]
                seconds = audio_seconds(audio) + pause
            else:  # page without text: show it in silence
                sound = ["-f", "lavfi", "-i", "anullsrc=r=48000:cl=stereo"]
                seconds = silent
            ffmpeg(
                "-loop", "1", "-framerate", VIDEO_FPS, "-i", str(image), *sound,
                "-vf", fit, "-af", "apad", "-t", f"{seconds:.3f}",
                "-c:v", "libx264", "-preset", "veryfast", "-tune", "stillimage",
                "-c:a", "aac", "-ar", "48000", "-ac", "2",
                str(parts[index]),
            )

        # Each encode already uses a couple of cores, so run half as many as there are.
        workers = max(1, min(4, (os.cpu_count() or 2) // 2))
        with ThreadPoolExecutor(workers) as pool:
            for done, _ in enumerate(pool.map(encode, range(len(pages))), 1):
                print(f"  video: page {done} of {len(pages)}", flush=True)
        # Names relative to the list file, so odd characters in the temp path cannot break it.
        listing = Path(tmp) / "parts.txt"
        listing.write_text("".join(f"file '{part.name}'\n" for part in parts))
        ffmpeg("-f", "concat", "-safe", "0", "-i", str(listing), "-c", "copy", "-movflags", "+faststart", str(video))


async def run(args) -> None:
    if args.list_voices:
        for v in await edge_tts.list_voices():
            print(f"{v['ShortName']:45} {v['Locale']:10} {v['Gender']}")
        return
    target = Path(args.folder).expanduser() if args.folder else None
    if args.url or args.saved_page:
        import download

        collect = download.from_url if args.url else download.from_saved
        try:
            folder = await asyncio.to_thread(
                collect, args.url or args.saved_page, target, lambda message: print(message, flush=True)
            )
        except download.DownloadError as error:
            sys.exit(str(error))
    elif target:
        folder = target
    else:
        sys.exit("Please give the folder that contains your images, or a web address with --url.")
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
    try:
        voices = await edge_tts.list_voices()
    except Exception as error:
        sys.exit(f"Could not reach the voice service ({type(error).__name__}). Check your internet connection.")
    voice = args.voice or pick_voice(voices, args.lang)
    backups = backup_voices(voices, voice)
    page_lang = (args.page_lang or args.lang).split("-")[0].lower()
    needs_translation = page_lang != args.lang.split("-")[0].lower()
    print(f"{len(images)} images, voice {voice}, output in {out}", flush=True)

    reader = None
    reading = asyncio.Lock()  # reading a page already uses every core
    translating = asyncio.Lock()  # the free translator rejects requests made side by side
    voicing = asyncio.Semaphore(VOICES_AT_ONCE)
    notes: list[str] = []

    async def narrate(image: Path) -> Path | None:
        """Write the script and the audio of one page; return the audio, or None for a silent page."""
        nonlocal reader
        script_file = out / f"{image.stem}.txt"
        own_script = image.with_suffix(".txt")
        if own_script.exists():
            text = own_script.read_text(encoding="utf-8").strip()
        elif script_file.exists() and not args.overwrite:
            text = script_file.read_text(encoding="utf-8").strip()
        else:
            async with reading:
                if reader is None:
                    reader = await asyncio.to_thread(load_reader, page_lang)
                text = await asyncio.to_thread(read_page, reader, image, args.left_to_right)
            if text and needs_translation:
                async with translating:
                    text = await asyncio.to_thread(translate, text, page_lang, args.lang)
        script_file.write_text(text + "\n" if text else "", encoding="utf-8")

        audio = out / f"{image.stem}.mp3"
        if not text:
            audio.unlink(missing_ok=True)
            print(f"  {image.name}: no text found, shown without narration", flush=True)
            return None
        if audio.exists() and audio.stat().st_size and not args.overwrite:
            print(f"  {image.name}: {audio.name} already exists, kept", flush=True)
            return audio
        async with voicing:
            used = await speak(text, voice, args.rate, audio, backups)
        if used is None:
            audio.unlink(missing_ok=True)
            print(f"  {image.name}: nothing the voice can say, shown without narration", flush=True)
            return None
        if used != voice:
            notes.append(
                f"{image.name} was voiced by {used} because {voice} was not answering. "
                f"To redo it later, delete {audio.name} and run again."
            )
        print(f"  {image.name} -> {audio.name}", flush=True)
        return audio

    async def attempt(image: Path):
        try:
            return await narrate(image)
        except Failure as failure:
            print(f"  {image.name}: {failure}", flush=True)
            return failure

    # Pages are worked on side by side; a failed page does not stop the others.
    results = await asyncio.gather(*(attempt(image) for image in images))
    for note in notes:
        print(f"Note: {note}", flush=True)
    failed = [image.name for image, result in zip(images, results) if isinstance(result, Failure)]
    if failed:
        sys.exit(
            f"{len(failed)} of {len(images)} pages are not done yet: {', '.join(failed)}.\n"
            "Everything else is saved. Run the same command again to finish them."
        )

    if not args.no_video:
        video = out / "video.mp4"
        await asyncio.to_thread(build_video, list(zip(images, results)), video, args.size, args.pause, args.silent_seconds)
        print(f"Video: {video}", flush=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("folder", nargs="?", help="folder containing the images (with --url or --saved-page: where to put them)")
    parser.add_argument("--url", help="web address of a manga; its pages are downloaded first")
    parser.add_argument("--saved-page", help='a page saved from a browser as "Webpage, complete"; its pictures are collected first')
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
    try:
        asyncio.run(run(parser.parse_args()))
    except Failure as failure:
        sys.exit(str(failure))


if __name__ == "__main__":
    main()
