"""Writes the particle sprites for the atmosphere. Run from the repository root; needs only the standard library."""
import math
import os
import random
import struct
import zlib


def png(path, w, h, px):
    raw = b"".join(b"\x00" + bytes(v for x in range(w) for v in px(x, y)) for y in range(h))

    def chunk(tag, data):
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)))
        f.write(chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def rain(x, y):
    # a thin streak, brighter towards its lower end
    dx = abs(x - 3.5)
    a = max(0.0, 1.0 - dx / 1.2) * (0.25 + 0.75 * y / 15.0) * min(1.0, y / 3.0, (15 - y) / 1.5 + 0.2)
    return (205, 220, 240, int(255 * min(1.0, a)))


def mist(seed):
    rnd = random.Random(seed)
    blobs = [(rnd.uniform(9, 23), rnd.uniform(9, 23), rnd.uniform(5, 10)) for _ in range(5)]

    def px(x, y):
        a = 0.0
        for bx, by, r in blobs:
            d = math.hypot(x - bx, y - by) / r
            a += max(0.0, 1.0 - d * d) ** 2
        edge = max(0.0, 1.0 - (math.hypot(x - 15.5, y - 15.5) / 15.5) ** 2)
        return (255, 255, 255, int(255 * min(1.0, a * 0.55) * edge))

    return px


def glint(x, y):
    dx, dy = abs(x - 3.5), abs(y - 3.5)
    a = max(0.0, 1.0 - min(dx, dy) * 1.6) * max(0.0, 1.0 - max(dx, dy) / 4.0)
    return (255, 255, 255, int(255 * min(1.0, a * 1.4)))


out = "src/main/resources/assets/megamountain/textures/particle"
os.makedirs(out, exist_ok=True)
png(out + "/rain.png", 8, 16, rain)
for i in range(3):
    png(out + "/mist_%d.png" % i, 32, 32, mist(i + 1))
png(out + "/glint.png", 8, 8, glint)
