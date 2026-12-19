"""Writes the item sprites for the walkie-talkie and the first aid kit. Run from the repository root; needs only the
standard library."""
import struct
import zlib

OUT = "src/main/resources/assets/megamountain/textures/item/"

WALKIE = {
    "art": [
        "..........a.....",
        "..........a.....",
        "..........a.....",
        "..........a.....",
        "....oooooooo....",
        "...oDDDDDDDDo...",
        "...oDggggggDo...",
        "...oDgGGGGgDo...",
        "...oDggggggDo...",
        "...oDDDDDDDDo...",
        "...oDsDsDsDro...",
        "...oDDDDDDDDo...",
        "...oDsDsDsDDo...",
        "...oDDDDDDDDo...",
        "...oMMMMMMMMo...",
        "....oooooooo....",
    ],
    "colors": {
        "a": (58, 60, 64), "o": (24, 26, 30), "D": (70, 78, 74), "M": (52, 58, 55),
        "g": (96, 132, 104), "G": (150, 196, 150), "s": (36, 40, 40), "r": (214, 72, 48),
    },
}

FIRST_AID = {
    "art": [
        "................",
        "................",
        "......oooo......",
        ".....oH..Ho.....",
        "..oooooooooooo..",
        ".oRRRRRRRRRRRRo.",
        ".oRRRRRwwRRRRRo.",
        ".oRRRRRwwRRRRRo.",
        ".oRRRwwwwwwRRRo.",
        ".oRRRwwwwwwRRRo.",
        ".oRRRRRwwRRRRRo.",
        ".oRRRRRwwRRRRRo.",
        ".oSSSSSSSSSSSSo.",
        "..oooooooooooo..",
        "................",
        "................",
    ],
    "colors": {
        "o": (60, 18, 18), "R": (196, 52, 44), "S": (150, 36, 32), "w": (244, 242, 236), "H": (96, 30, 28),
    },
}


def png(path, art):
    rows = art["art"]
    raw = b""
    for row in rows:
        raw += b"\x00" + b"".join(bytes(art["colors"][c] + (255,)) if c != "." else bytes(4) for c in row)

    def chunk(tag, data):
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, len(rows), 8, 6, 0, 0, 0)))
        f.write(chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


png(OUT + "walkie_talkie.png", WALKIE)
png(OUT + "first_aid_kit.png", FIRST_AID)
