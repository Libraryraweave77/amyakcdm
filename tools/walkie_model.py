"""Builds the walkie-talkie's 3D item model and its texture atlas, the same way the other 3D items are laid out: a
handful of boxes, every face with its own patch of a 128x128 sheet at 4 pixels to the model unit. Run from the
repository root; needs only the standard library."""
import json
import random
import struct
import zlib

ASSETS = "src/main/resources/assets/megamountain/"
SIZE = 128
PX = 4  # texture pixels per model unit

SHELL = (62, 72, 66)
SHELL_DARK = (40, 47, 43)
RUBBER = (30, 33, 36)
METAL = (156, 162, 168)
ANTENNA = (24, 26, 28)
ORANGE = (226, 116, 42)
CLIP = (52, 56, 60)
LED = (226, 58, 44)
LCD = (132, 174, 124)
LCD_INK = (38, 60, 44)

# name, from, to, material
BOXES = [
    ("body", (5.4, 0.8, 6.6), (10.6, 10.6, 9.4), "shell"),
    ("body_sides", (5.2, 1.3, 6.9), (10.8, 10.1, 9.1), "shell_side"),
    ("bumper_bottom", (5.3, 0.0, 6.5), (10.7, 0.9, 9.5), "rubber"),
    ("bumper_top", (5.3, 10.5, 6.5), (10.7, 11.2, 9.5), "rubber"),
    ("grille", (6.0, 5.9, 6.4), (10.0, 9.9, 6.62), "grille"),
    ("screen_bezel", (6.0, 3.5, 6.42), (10.0, 5.6, 6.62), "rubber"),
    ("screen", (6.3, 3.8, 6.36), (9.7, 5.3, 6.5), "lcd"),
    ("keys", (6.1, 1.3, 6.42), (9.9, 3.1, 6.62), "keys"),
    ("talk_button", (4.95, 5.6, 7.3), (5.25, 8.6, 8.7), "orange"),
    ("side_key", (5.02, 3.6, 7.5), (5.25, 4.9, 8.5), "rubber"),
    ("antenna_base", (5.8, 11.2, 7.2), (7.4, 12.3, 8.8), "rubber"),
    ("antenna", (6.15, 12.3, 7.55), (7.05, 17.4, 8.45), "antenna"),
    ("antenna_tip", (6.0, 17.4, 7.4), (7.2, 18.1, 8.6), "rubber"),
    ("knob", (8.6, 11.2, 7.3), (10.0, 12.2, 8.7), "knob"),
    ("knob_mark", (9.2, 12.2, 7.4), (9.4, 12.26, 8.0), "metal"),
    ("lamp", (7.75, 11.2, 7.7), (8.25, 11.42, 8.2), "led"),
    ("clip_mount", (7.0, 8.4, 9.4), (9.0, 9.8, 10.0), "rubber"),
    ("clip", (7.2, 3.4, 9.75), (8.8, 8.6, 10.0), "clip"),
    ("clip_lip", (7.2, 3.4, 9.5), (8.8, 3.9, 9.75), "clip"),
    ("lanyard_lug", (10.6, 9.2, 7.6), (10.9, 10.0, 8.4), "metal"),
]

DISPLAY = {
    "thirdperson_righthand": {"rotation": [75, 180, 0], "translation": [0, 2.5, 1.5], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_lefthand": {"rotation": [75, 180, 0], "translation": [0, 2.5, 1.5], "scale": [0.5, 0.5, 0.5]},
    "firstperson_righthand": {"rotation": [0, 170, 2], "translation": [0.6, 4.6, 0.2], "scale": [0.46, 0.46, 0.46]},
    "firstperson_lefthand": {"rotation": [0, 190, -2], "translation": [0.6, 4.6, 0.2], "scale": [0.46, 0.46, 0.46]},
    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
}

rnd = random.Random(11)


def tone(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


def plain(w, h, color, grain=0.05, bevel=True):
    """A face of one material: a little grain, a light upper-left edge and a dark lower-right one."""
    rows = []
    for y in range(h):
        row = []
        for x in range(w):
            k = 1.0 + rnd.uniform(-grain, grain) + 0.05 * (1.0 - 2.0 * y / max(1, h - 1))
            if bevel and w >= 3 and h >= 3:
                if y == 0 or x == 0:
                    k *= 1.2
                elif y == h - 1 or x == w - 1:
                    k *= 0.76
            row.append(tone(color, k))
        rows.append(row)
    return rows


def paint(material, face, w, h):
    front = face == "north"
    if material == "shell":
        px = plain(w, h, SHELL)
        if face == "south":
            # battery door: a seam, two screws and a finger notch
            seam = int(h * 0.42)
            for x in range(1, w - 1):
                px[seam][x] = tone(SHELL, 0.6)
                px[seam + 1][x] = tone(SHELL, 1.15)
            for x in (2, w - 3):
                px[seam + 4][x] = tone(METAL, 0.8)
                px[h - 4][x] = tone(METAL, 0.8)
            for x in range(w // 2 - 2, w // 2 + 2):
                px[h - 3][x] = tone(SHELL, 0.62)
        elif front:
            # the maker's stripe under the speaker
            for x in range(2, w - 2):
                px[int(h * 0.02) + 1][x] = tone(ORANGE, 0.9)
        return px
    if material == "shell_side":
        px = plain(w, h, SHELL_DARK)
        if face in ("east", "west"):
            # ribbed grip down the lower half
            for y in range(h // 2, h - 2, 3):
                for x in range(1, w - 1):
                    px[y][x] = tone(SHELL_DARK, 0.62)
                    px[y + 1][x] = tone(SHELL_DARK, 1.25)
        return px
    if material == "grille":
        if not front:
            return plain(w, h, SHELL_DARK)
        px = plain(w, h, (22, 24, 26), 0.03, False)
        for y in range(h):
            for x in range(w):
                if x in (0, w - 1) or y in (0, h - 1):
                    px[y][x] = tone(SHELL_DARK, 1.0 if (x == 0 or y == 0) else 0.75)
                elif y % 2 == 1 and 1 < x < w - 2:
                    px[y][x] = tone((78, 86, 82), 1.0 - 0.25 * abs(x - w / 2.0) / (w / 2.0))
        return px
    if material == "lcd":
        if not front:
            return plain(w, h, tone(LCD, 0.6), 0.02, False)
        px = plain(w, h, LCD, 0.02, False)
        for y in range(h):
            for x in range(w):
                if y == 0 or x == 0:
                    px[y][x] = tone(LCD, 0.72)
        # signal bars at one end, the channel digit in the middle, a battery at the other
        for i in range(3):
            for y in range(h - 2 - i, h - 1):
                px[y][1 + i * 2] = LCD_INK
        for y in range(1, h - 1):
            px[y][8] = LCD_INK
        px[2][7] = LCD_INK
        for y in range(2, h - 1):
            for x in range(10, 13):
                px[y][x] = LCD_INK
        return px
    if material == "keys":
        if not front:
            return plain(w, h, SHELL_DARK)
        px = plain(w, h, SHELL_DARK, 0.03, False)
        for row in range(2):
            for col in range(3):
                x0 = 1 + col * (w - 2) // 3
                y0 = 1 + row * (h - 1) // 2
                for y in range(y0, y0 + max(2, (h - 3) // 2)):
                    for x in range(x0, x0 + (w - 2) // 3 - 1):
                        px[y][x] = tone((128, 134, 130), 1.15 if y == y0 else 0.9)
        return px
    if material == "knob":
        px = plain(w, h, (44, 47, 50))
        if face not in ("up", "down"):
            for x in range(0, w, 2):
                for y in range(h):
                    px[y][x] = tone((44, 47, 50), 0.6)
        return px
    if material == "antenna":
        px = plain(w, h, ANTENNA, 0.04, False)
        if face not in ("up", "down"):
            for y in range(h):
                px[y][0] = tone(ANTENNA, 1.7)
                px[y][w - 1] = tone(ANTENNA, 0.7)
        return px
    if material == "led":
        px = plain(w, h, LED, 0.02, False)
        px[0][0] = tone(LED, 1.25)
        return px
    color = {"rubber": RUBBER, "metal": METAL, "orange": ORANGE, "clip": CLIP}[material]
    px = plain(w, h, color)
    if material == "orange" and face == "west":
        for y in range(2, h - 2, 2):
            for x in range(1, w - 1):
                px[y][x] = tone(ORANGE, 0.78)
    return px


def png(path, sheet):
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in sheet)

    def chunk(tag, data):
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0)))
        f.write(chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def build():
    sheet = [[(0, 0, 0, 0)] * SIZE for _ in range(SIZE)]
    patches = []
    shared = {}
    keys = {}
    for name, lo, hi, material in BOXES:
        dx, dy, dz = (hi[i] - lo[i] for i in range(3))
        for face, (fw, fh) in {
            "north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)
        }.items():
            w = max(1, round(fw * PX))
            h = max(1, round(fh * PX))
            # faces that look alike share one patch of the sheet
            distinct = face in ("north", "south") if material == "shell" else face == "north" and material in ("grille", "lcd", "keys")
            kind = face if distinct or (material == "orange" and face == "west") else ("cap" if face in ("up", "down") else ("side" if face in ("east", "west") else "face"))
            key = (material, kind, w, h)
            if key not in shared:
                shared[key] = paint(material, face, w, h)
                patches.append((key, w, h, shared[key]))
            keys[(name, face)] = key

    # shelves, tallest patches first
    place = {}
    x = y = 1
    shelf = 0
    for key, w, h, px in sorted(patches, key=lambda p: -p[2]):
        if x + w + 1 > SIZE:
            x = 1
            y += shelf + 1
            shelf = 0
        if y + h + 1 > SIZE:
            raise SystemExit("texture sheet is full")
        for j in range(h):
            for i in range(w):
                sheet[y + j][x + i] = px[j][i] + (255,)
        place[key] = (x, y, w, h)
        x += w + 1
        shelf = max(shelf, h)

    elements = []
    for name, lo, hi, _ in BOXES:
        faces = {}
        for face in ("north", "east", "south", "west", "up", "down"):
            px, py, w, h = place[keys[(name, face)]]
            k = 16.0 / SIZE
            faces[face] = {"uv": [px * k, py * k, (px + w) * k, (py + h) * k], "texture": "#t"}
        elements.append({"name": name, "from": list(lo), "to": list(hi), "faces": faces})

    model = {
        "textures": {"t": "megamountain:item/walkie_talkie_3d", "particle": "megamountain:item/walkie_talkie"},
        "elements": elements,
        "display": DISPLAY,
    }
    with open(ASSETS + "models/item/walkie_talkie_3d.json", "w") as f:
        json.dump(model, f, indent=1)
        f.write("\n")
    png(ASSETS + "textures/item/walkie_talkie_3d.png", sheet)


build()
