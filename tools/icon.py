"""Draws the mod icon (src/main/resources/megamountain.png). Standard library only; run from the repository root."""
import math
import struct
import zlib

N = 64      # drawn at this size, then enlarged without smoothing so the pixels stay crisp
SCALE = 4


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def ridge(x, peak_x, peak_y, left, right, jag, seed):
    """Height of a mountain outline at column x (rows grow downward)."""
    slope = left if x < peak_x else right
    y = peak_y + abs(x - peak_x) * slope
    return y + jag * math.sin(x * 0.9 + seed) + jag * 0.6 * math.sin(x * 2.3 + seed * 2.0)


def pixel(x, y):
    # dawn sky: deep blue overhead, warm at the horizon
    c = mix((28, 44, 92), (240, 150, 110), (y / N) ** 1.6)
    # low sun behind the right shoulder, with a faint halo ring
    d = math.hypot(x - 51, y - 21)
    c = mix(c, (255, 226, 170), max(0.0, 1.0 - d / 5.0) ** 0.6)
    c = mix(c, (255, 200, 150), 0.35 * max(0.0, 1.0 - abs(d - 11.0) / 1.2))
    # far range, pale with distance
    far = ridge(x, 14, 34, 0.55, 0.45, 1.2, 1.0)
    if y > far:
        c = mix((120, 130, 175), (190, 150, 160), (y - far) / 30.0)
    # the mountain
    top = ridge(x, 30, 9, 1.25, 1.05, 0.9, 4.0)
    if y > top:
        lit = x > 30 + (y - 9) * 0.18            # the side the sun is on
        rock = (150, 96, 96) if lit else (52, 58, 92)
        snow = (255, 214, 196) if lit else (176, 190, 232)
        line = 9 + 13 + 3.0 * math.sin(x * 0.8) + 2.0 * math.sin(x * 1.9 + 1.0)
        c = snow if y < line else mix(rock, (30, 34, 60), (y - line) / 45.0)
        # a couloir and a rib, so the face is not flat
        if abs(x - (24 + (y - 9) * 0.35)) < 0.7 and y > line - 4:
            c = mix(c, (20, 24, 48), 0.45)
        if lit and abs(x - (38 + (y - 9) * 0.5)) < 0.7:
            c = mix(c, (255, 236, 214), 0.35)
    # a sea of cloud across the foot of it
    deck = 47 + 1.6 * math.sin(x * 0.45) + 1.0 * math.sin(x * 1.1 + 2.0)
    if y > deck:
        c = mix((250, 226, 214), (150, 150, 196), (y - deck) / 14.0)
    elif y > deck - 2.5 and y > top:
        c = mix(c, (250, 226, 214), 0.5)
    # rounded corners
    r = 9
    cx = min(max(x, r), N - 1 - r)
    cy = min(max(y, r), N - 1 - r)
    alpha = 255 if math.hypot(x - cx, y - cy) <= r + 0.3 else 0
    return tuple(int(round(v)) for v in c) + (alpha,)


rows = [[pixel(x, y) for x in range(N)] for y in range(N)]
raw = b""
for y in range(N * SCALE):
    raw += b"\x00" + bytes(v for x in range(N * SCALE) for v in rows[y // SCALE][x // SCALE])


def chunk(tag, data):
    body = tag + data
    return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)


with open("src/main/resources/megamountain.png", "wb") as f:
    f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", N * SCALE, N * SCALE, 8, 6, 0, 0, 0)))
    f.write(chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
