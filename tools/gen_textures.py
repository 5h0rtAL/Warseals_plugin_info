"""Generates the Warseals resource pack (textures, models, item definitions).

Run from the project root:  python3 tools/gen_textures.py
Writes into resourcepack/. Requires Pillow.
"""
import json
import math
import os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "resourcepack")
NS = os.path.join(ROOT, "assets", "warseals")
PACK_FORMAT = 75  # Minecraft 1.21.11

SEALS = {
    "pyrebrand":   ((0xFF, 0x5A, 0x1F), "flame"),
    "tempest":     ((0x4F, 0xB8, 0xFF), "bolt"),
    "bloodtithe":  ((0xB0, 0x10, 0x2A), "drop"),
    "giantsblood": ((0xA8, 0x7A, 0x40), "hammer"),
    "nightshroud": ((0x7A, 0x30, 0xE8), "moon"),
    "winterbound": ((0x9F, 0xE4, 0xFF), "flake"),
}
TIERS = {
    "squire":   (0x8A, 0x6D, 0x4A),   # bronze rim
    "knight":   (0xD8, 0xDE, 0xE4),   # silver rim
    "champion": (0xFF, 0xD4, 0x47),   # gold rim
}

# 9x9 emblems, '#' = emblem pixel
EMBLEMS = {
    "flame": [
        "....#....",
        "...##....",
        "...###...",
        "..####...",
        "..#####..",
        ".###.###.",
        ".##...##.",
        ".###.###.",
        "..#####..",
    ],
    "bolt": [
        ".....##..",
        "....##...",
        "...##....",
        "..#####..",
        ".....##..",
        "....##...",
        "...##....",
        "..##.....",
        ".#.......",
    ],
    "drop": [
        "....#....",
        "....#....",
        "...###...",
        "...###...",
        "..#####..",
        ".#######.",
        ".#######.",
        "..#####..",
        "...###...",
    ],
    "hammer": [
        ".#######.",
        ".#######.",
        ".#######.",
        "....#....",
        "....#....",
        "....#....",
        "....#....",
        "...###...",
        "...###...",
    ],
    "moon": [
        "...###...",
        "..##.....",
        ".##......",
        ".##......",
        ".##......",
        ".##......",
        ".##......",
        "..##.....",
        "...###...",
    ],
    "flake": [
        "....#....",
        ".#..#..#.",
        "..#.#.#..",
        "...###...",
        "#########",
        "...###...",
        "..#.#.#..",
        ".#..#..#.",
        "....#....",
    ],
}


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def gray(c):
    g = int(0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2])
    g = int(g * 0.6 + 40)
    return (g, g, g)


def seal_image(color, emblem, rim, tarnished=False, champion=False):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    if tarnished:
        color, rim = gray(color), (0x55, 0x55, 0x55)
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            # wax blob with a slightly irregular edge
            wobble = 0.35 if (x * 7 + y * 3) % 5 == 0 else 0
            if d <= 7.2 + wobble:
                if d > 5.9:
                    px[x, y] = (*shade(rim, 0.75 if (x + y) % 3 == 0 else 1.0), 255)
                else:
                    light = 1.15 - (x + y) / 40.0  # light from top-left
                    px[x, y] = (*shade(color, light), 255)
    # emblem, pressed in (darker) with a highlight below-right
    mask = EMBLEMS[emblem]
    ox, oy = 3, 3
    for j, row in enumerate(mask):
        for i, ch in enumerate(row):
            if ch == "#":
                x, y = ox + i, oy + j
                if 0 <= x + 1 < 16 and 0 <= y + 1 < 16 and mask[j + 1][i + 1] != "#" if j + 1 < 9 and i + 1 < 9 else True:
                    if x + 1 < 16 and y + 1 < 16 and px[x + 1, y + 1][3]:
                        px[x + 1, y + 1] = (*shade(color, 1.35), 255)
                px[x, y] = (*shade(color, 0.5), 255)
    if tarnished:  # crack
        for (x, y) in [(10, 2), (9, 3), (9, 4), (8, 5), (9, 6), (10, 7), (10, 8), (9, 9), (8, 10)]:
            px[x, y] = (0x22, 0x22, 0x22, 255)
    if champion:  # sparkles
        for (x, y) in [(1, 1), (14, 2), (2, 13)]:
            px[x, y] = (0xFF, 0xF6, 0xC0, 255)
    return img


def scroll_image(ribbon, wax=None):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    paper, edge = (0xF0, 0xE0, 0xB8), (0xB8, 0x9A, 0x6A)
    for y in range(3, 13):
        for x in range(3, 13):
            px[x, y] = (*paper, 255)
    for x in range(2, 14):  # rolled ends
        px[x, 2] = (*edge, 255)
        px[x, 3] = (*shade(paper, 0.9), 255)
        px[x, 12] = (*shade(paper, 0.9), 255)
        px[x, 13] = (*edge, 255)
    for y in range(5, 11, 2):  # writing
        for x in range(5, 11):
            if (x + y) % 4:
                px[x, y] = (0x6B, 0x55, 0x3A, 255)
    for y in range(2, 14):  # ribbon
        px[7, y] = (*ribbon, 255)
        px[8, y] = (*shade(ribbon, 0.8), 255)
    if wax:
        for (x, y) in [(7, 10), (8, 10), (6, 11), (7, 11), (8, 11), (9, 11), (7, 12), (8, 12)]:
            px[x, y] = (*wax, 255)
    return img


def token_image():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 6.5:
                px[x, y] = (*shade((0x3F, 0xD8, 0xD0), 1.15 - (x + y) / 40), 255)
            elif d <= 7.3:
                px[x, y] = (0x1E, 0x7A, 0x78, 255)
    heart = [".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."]
    for j, row in enumerate(heart):
        for i, ch in enumerate(row):
            if ch == "#":
                px[4 + i, 5 + j] = (0xE8, 0x20, 0x40, 255)
    return img


def ember_image():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) / 5.5) ** 2 + ((y - 8.5) / 6.5) ** 2
            if d <= 1:
                t = d
                c = (255, int(230 - 170 * t), int(120 - 110 * t))
                px[x, y] = (*c, 255)
    for (x, y) in [(7, 1), (8, 2), (6, 3), (10, 3)]:
        px[x, y] = (0xFF, 0x9A, 0x20, 255)
    return img


def write_item(name, img, parent="minecraft:item/generated"):
    tex = os.path.join(NS, "textures", "item", name + ".png")
    os.makedirs(os.path.dirname(tex), exist_ok=True)
    img.save(tex)
    model = os.path.join(NS, "models", "item", name + ".json")
    os.makedirs(os.path.dirname(model), exist_ok=True)
    with open(model, "w") as f:
        json.dump({"parent": parent, "textures": {"layer0": "warseals:item/" + name}}, f, indent=2)
    item = os.path.join(NS, "items", name + ".json")
    os.makedirs(os.path.dirname(item), exist_ok=True)
    with open(item, "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": "warseals:item/" + name}}, f, indent=2)


# ---------------------------------------------------------------- Mythical Weapons (32x32)


S2 = math.sqrt(2)


def axis(x, y, p0=(4.0, 27.0)):
    """Pixel centre -> (s, v): s along the pommel-to-tip diagonal, v across it (+ = down-right)."""
    dx, dy = x + 0.5 - p0[0], y + 0.5 - p0[1]
    return (dx - dy) / S2, (dx + dy) / S2


def outline(img, dark):
    """Adds a 1px dark outline around every opaque pixel, like vanilla items."""
    px = img.load()
    w, h = img.size
    solid = {(x, y) for y in range(h) for x in range(w) if px[x, y][3]}
    for (x, y) in solid:
        for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in solid:
                px[nx, ny] = (*dark, 255)
    return img


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def edge_shade(c, v, w):
    """Light on the upper-left edge, dark on the lower-right one."""
    if w <= 0:
        return c
    if v < -w + 0.9:
        return shade(c, 1.3)
    if v > w - 0.9:
        return shade(c, 0.7)
    return c


def weapon_canvas(paint):
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    for y in range(32):
        for x in range(32):
            s, v = axis(x, y)
            c = paint(s, v, x, y)
            if c:
                px[x, y] = (*c, 255)
    return img


GRIP = (0x3A, 0x26, 0x1A)
GOLD = (0xE8, 0xB8, 0x3A)


def hilt(s, v, guard_at, guard_w, guard_col, pommel_col):
    if 0 <= s < 2.2 and abs(v) <= 1.6:
        return edge_shade(pommel_col, v, 1.6)
    if 2.2 <= s < guard_at and abs(v) <= 0.9:
        return shade(GRIP, 1.25) if int(s) % 2 else GRIP
    if guard_at <= s < guard_at + 2 and abs(v) <= guard_w:
        return edge_shade(guard_col, v, guard_w)
    return None


def emberfall():
    def paint(s, v, x, y):
        h = hilt(s, v, 8, 4.6, GOLD, (0xFF, 0x5A, 0x1F))
        if h:
            return h
        if 10 <= s <= 33:
            w = 2.1 if s < 27 else 2.1 * (33 - s) / 6
            if abs(v) <= w:
                t = (s - 10) / 22
                c = lerp((0xB0, 0x1A, 0x08), (0xFF, 0xD0, 0x40), t)
                if abs(v) < 0.6 and int(s) % 3 == 0:
                    c = (0xFF, 0xF0, 0xA0)  # glowing crack down the fuller
                return edge_shade(c, v, w)
        return None
    img = weapon_canvas(paint)
    px = img.load()
    for (x, y) in [(27, 1), (29, 3), (25, 2), (30, 6)]:  # embers off the tip
        px[x, y] = (0xFF, 0x9A, 0x20, 255)
    return outline(img, (0x40, 0x10, 0x05))


def duskfang():
    def paint(s, v, x, y):
        h = hilt(s, v, 7, 3.8, (0xB8, 0xA8, 0xD8), (0x8A, 0x3C, 0xFF))
        if h:
            return h
        if 9 <= s <= 34:
            vc = -0.008 * (s - 9) ** 2 + 0.8  # a slight curve, like a fang
            w = 2.0 * min(1.0, (34 - s) / 8)
            if abs(v - vc) <= w:
                c = (0x2A, 0x14, 0x40)
                if v - vc < -w + 0.9:
                    c = (0xB0, 0x70, 0xFF)  # violet cutting edge
                return c
        return None
    return outline(weapon_canvas(paint), (0x0C, 0x04, 0x18))


def hoarfang():
    ice, deep = (0xBF, 0xEF, 0xFF), (0x4A, 0x9C, 0xD8)
    def paint(s, v, x, y):
        if 0 <= s <= 30 and abs(v) <= 0.9:
            return (0x6A, 0x7C, 0x8C) if s < 4 else (shade(GRIP, 1.2) if int(s) % 3 else GRIP)
        if 18 <= s <= 30 and -9 <= v < -0.9:
            edge = -9 + 0.06 * (s - 24) ** 2  # curved bit
            if v >= edge:
                t = (v - edge) / 8
                c = lerp(ice, deep, t)
                if v < edge + 1.2:
                    c = (0xF4, 0xFC, 0xFF)
                return c
        if 26 <= s <= 30 and 0.9 < v <= 2.6:  # back spike
            return deep
        return None
    img = weapon_canvas(paint)
    px = img.load()
    for (x, y) in [(5, 6), (8, 3), (3, 10)]:
        px[x, y] = (0xF4, 0xFC, 0xFF, 255)
    return outline(img, (0x10, 0x30, 0x50))


def tithereaper():
    blood, dark = (0xC0, 0x14, 0x30), (0x5A, 0x06, 0x14)
    def paint(s, v, x, y):
        if 0 <= s <= 30 and abs(v) <= 0.85:
            return (0x2A, 0x1A, 0x1A) if int(s) % 4 else (0x80, 0x10, 0x20)
        if -14 <= v <= 0.5:
            sc = 29.5 - 0.075 * v * v
            th = 2.6 * (1 - abs(v) / 16) + 0.4
            if abs(s - sc) <= th:
                c = blood if s - sc > -th + 1 else (0xFF, 0x80, 0x90)
                if s - sc > th - 0.9:
                    c = dark
                return c
        return None
    return outline(weapon_canvas(paint), (0x20, 0x02, 0x08))


def worldbreaker():
    stone, bronze = (0x6C, 0x5A, 0x48), (0xC8, 0xA0, 0x60)
    def paint(s, v, x, y):
        if 0 <= s <= 20 and abs(v) <= 1.0:
            return bronze if s < 2 or 17 < s else (shade(GRIP, 1.2) if int(s) % 2 else GRIP)
        d = math.hypot(s - 25.5, v)
        if d <= 5.6:
            c = edge_shade(stone, v, 5.6)
            if abs(d - 3.2) < 0.6:
                c = (0xFF, 0xC8, 0x60)  # glowing rune ring
            return c
        ang = math.atan2(v, s - 25.5)
        for k in range(6):
            a = k * math.pi / 3
            if abs(math.atan2(math.sin(ang - a), math.cos(ang - a))) < 0.22 and d <= 7.6:
                return bronze
        return None
    return outline(weapon_canvas(paint), (0x24, 0x1A, 0x10))


def skyrend():
    steel, sky = (0xC8, 0xE8, 0xF4), (0x4F, 0xB8, 0xFF)
    def paint(s, v, x, y):
        if 0 <= s <= 23 and abs(v) <= 0.8:
            return sky if int(s) % 5 == 0 else (0x3A, 0x6A, 0x8A)
        if 22 <= s < 23.6 and abs(v) <= 4.0:
            return GOLD
        if 23.6 <= s <= 32 and abs(v) <= 0.9 * min(1, (32 - s) / 3):
            return steel
        for side in (-3.2, 3.2):
            if 23.6 <= s <= 29.5 and abs(v - side) <= 0.8 * min(1, (29.5 - s) / 2.5):
                return shade(steel, 0.85)
        return None
    img = weapon_canvas(paint)
    px = img.load()
    for (x, y) in [(28, 1), (27, 2), (28, 3), (30, 5), (22, 1)]:  # a spark of lightning
        px[x, y] = (0xFF, 0xF2, 0x60, 255)
    return outline(img, (0x10, 0x28, 0x40))


def warheart_image():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    for y in range(32):
        for x in range(32):
            X, Y = (x + 0.5 - 16) / 12, -(y + 0.5 - 15) / 12
            f = (X * X + Y * Y - 1) ** 3 - X * X * Y ** 3
            if f <= 0:
                depth = min(1.0, -f * 6)
                c = lerp((0x70, 0x08, 0x18), (0xFF, 0x33, 0x55), depth)
                c = shade(c, 1.2 - (x + y) / 80)
                vein = abs(X * 0.9 + 0.35 * math.sin(Y * 5) - 0.1) < 0.045 or abs(Y + 0.25 * math.sin(X * 6) - 0.05) < 0.04
                if vein and depth > 0.15:
                    c = GOLD  # veins of gold
                px[x, y] = (*c, 255)
    for (x, y) in [(10, 9), (11, 9), (10, 10)]:
        px[x, y] = (0xFF, 0xD0, 0xD8, 255)
    return outline(img, (0x30, 0x02, 0x0A))


ALTAR_STONE = {
    "light": (0xD6, 0xDA, 0xE0),   # polished top
    "mid":   (0xA6, 0xAB, 0xB3),   # column and bands
    "dark":  (0x4A, 0x4E, 0x57),   # base, inset frames and the T-bracket
}


def altar_stone(kind, seed):
    """A 16x16 stone face: flat colour, a lit top-left bevel, and speckle so it reads as carved stone."""
    import random
    rnd = random.Random(seed)
    base = ALTAR_STONE[kind]
    img = Image.new("RGBA", (16, 16), (*base, 255))
    px = img.load()
    for y in range(16):
        for x in range(16):
            v = rnd.choice((-6, -3, 0, 0, 3, 6))
            c = tuple(max(0, min(255, b + v)) for b in base)
            if x == 15 or y == 15:
                c = shade(c, 0.82)          # shadowed right and bottom edge
            if x == 0 or y == 0:
                c = shade(c, 1.12)          # lit top-left edge
            px[x, y] = (*c, 255)
    return img


def altar_pedestal():
    """The Altar's 3D pedestal: a stepped dark base, a mid column with an inset panel, and a light cap with a T-bracket.
    Written as block-style elements on an item model, so it shows as a solid block in the world and in the inventory."""
    for i, kind in enumerate(ALTAR_STONE):
        tex = os.path.join(NS, "textures", "item", f"altar_{kind}.png")
        os.makedirs(os.path.dirname(tex), exist_ok=True)
        altar_stone(kind, 11 + i).save(tex)

    def faces(all_tex, **over):
        f = {d: {"uv": [0, 0, 16, 16], "texture": "#" + all_tex} for d in ("down", "up", "north", "south", "west", "east")}
        for d, t in over.items():
            f[d] = {"uv": [0, 0, 16, 16], "texture": "#" + t}
        return f

    def box(a, b, tex, **over):
        return {"from": list(a), "to": list(b), "faces": faces(tex, **over)}

    elements = [
        box((0, 0, 0), (16, 2, 16), "dark"),                              # stepped foot
        box((1, 2, 1), (15, 3, 15), "mid", up="mid"),                     # foot lip
        box((2, 3, 2), (14, 13, 14), "mid"),                              # column
        box((5, 4, 13.9), (11, 12, 14.6), "dark"),                        # front inset frame
        box((6, 5, 14.6), (10, 11, 14.9), "light"),                       # front inset panel
        box((13.9, 5, 6), (14.6, 11, 10), "dark"),                        # side inset frame
        box((14.6, 6, 7), (14.9, 10, 9), "light"),                        # side inset panel
        box((0, 13, 0), (16, 16, 16), "mid", up="light"),                 # cap, lit top
        box((2, 11.5, 14.6), (14, 13, 15.2), "dark"),                     # T-bracket bar under the cap
        box((7, 7, 14.6), (9, 11.5, 15.2), "dark"),                       # T-bracket stem
    ]
    model = {
        "textures": {"light": "warseals:item/altar_light", "mid": "warseals:item/altar_mid",
                     "dark": "warseals:item/altar_dark", "particle": "warseals:item/altar_mid"},
        "elements": elements,
        "display": {"ground": {"scale": [0.5, 0.5, 0.5]}, "fixed": {"scale": [1, 1, 1]}},
    }
    os.makedirs(os.path.join(NS, "models", "item"), exist_ok=True)
    with open(os.path.join(NS, "models", "item", "altar_pedestal.json"), "w") as f:
        json.dump(model, f, indent=2)
    # the held/inventory item and the world display both show the pedestal
    for name in ("altar", "altar_sigil"):
        with open(os.path.join(NS, "models", "item", name + ".json"), "w") as f:
            json.dump({"parent": "warseals:item/altar_pedestal"}, f, indent=2)
        item = os.path.join(NS, "items", name + ".json")
        os.makedirs(os.path.dirname(item), exist_ok=True)
        with open(item, "w") as f:
            json.dump({"model": {"type": "minecraft:model", "model": "warseals:item/" + name}}, f, indent=2)
    # the old flat sprites are no longer referenced
    for old in ("altar", "altar_sigil"):
        path = os.path.join(NS, "textures", "item", old + ".png")
        if os.path.exists(path):
            os.remove(path)


# ---------------------------------------------------------------- the Altar menu background (176x222)

PANEL, HI, LO, BLACK = (0xC6, 0xC6, 0xC6), (0xFF, 0xFF, 0xFF), (0x55, 0x55, 0x55), (0x00, 0x00, 0x00)


def slot_frame(px, x, y, size=18):
    for i in range(size):
        for j in range(size):
            c = (0x8B, 0x8B, 0x8B)
            if i == 0 or j == 0:
                c = (0x37, 0x37, 0x37)
            elif i == size - 1 or j == size - 1:
                c = HI
            px[x + i, y + j] = (*c, 255)


def altar_gui():
    img = Image.new("RGBA", (176, 222), (0, 0, 0, 0))
    px = img.load()
    for y in range(222):
        for x in range(176):
            corner = (x < 2 or x > 173) and (y < 2 or y > 219)
            if corner and (x in (0, 175) or y in (0, 221)):
                continue
            c = PANEL
            if x == 0 or y == 0 or x == 175 or y == 221:
                c = BLACK
            elif x <= 2 or y <= 2:
                c = HI
            elif x >= 173 or y >= 219:
                c = LO
            px[x, y] = (*c, 255)
    # a carved rune border around the 4x4 grid
    for x in range(22, 101):
        for y in (32, 33, 109, 110):
            px[x, y] = (*(shade(GOLD, 0.8) if y in (32, 110) else GOLD), 255)
    for y in range(32, 111):
        for x in (22, 23, 99, 100):
            px[x, y] = (*(shade(GOLD, 0.8) if x in (22, 100) else GOLD), 255)
    for r in range(4):
        for c in range(4):
            slot_frame(px, 25 + c * 18, 35 + r * 18)
    # the arrow toward the result
    for x in range(104, 127):
        for y in range(60, 65):
            if x < 120 or abs(y - 62) <= (126 - x):
                px[x, y] = (0x8B, 0x8B, 0x8B, 255)
    for x in range(120, 127):
        for y in range(55, 70):
            if abs(y - 62) <= (126 - x):
                px[x, y] = (0x8B, 0x8B, 0x8B, 255)
    # the result slot, ringed in gold
    for x in range(129, 157):
        for y in range(49, 77):
            if x in (129, 130, 155, 156) or y in (49, 50, 75, 76):
                px[x, y] = (*GOLD, 255)
    slot_frame(px, 131, 51, 24)
    # player inventory and hotbar
    for r in range(3):
        for c in range(9):
            slot_frame(px, 7 + c * 18, 139 + r * 18)
    for c in range(9):
        slot_frame(px, 7 + c * 18, 197)
    return img


def gravebreaker_image():
    """The Gravebreaker: an obsidian crescent scythe. Faceted blade with serrated spine, runic notches and an
    ember cutting edge; bone haft with grain, brass ferrules and cord wraps; skull pommel with ember eyes."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    OBS_HI, OBS, OBS_MID, OBS_LO = (0x58, 0x5C, 0x6A), (0x3A, 0x3E, 0x4A), (0x2A, 0x2D, 0x36), (0x17, 0x18, 0x1E)
    EMBER, EMBER_HI, EMBER_DIM = (0xFF, 0x7A, 0x2A), (0xFF, 0xD2, 0x7A), (0xC2, 0x4E, 0x16)
    BONE, BONE_LO, BONE_HI, BONE_DARK = (0xE8, 0xDE, 0xC6), (0xA8, 0x9C, 0x84), (0xF8, 0xF2, 0xE2), (0x7A, 0x70, 0x5C)
    BRASS, BRASS_HI, BRASS_LO = (0xC8, 0xA2, 0x4A), (0xF0, 0xD8, 0x8A), (0x7E, 0x62, 0x28)
    CORD, EYE, OUTLINE = (0x2A, 0x26, 0x24), (0x0A, 0x0A, 0x0E), (0x08, 0x08, 0x0B)

    def put(x, y, c):
        if 0 <= x < 32 and 0 <= y < 32:
            px[x, y] = tuple(c) + (255,)

    # Crescent blade centred on (20, 16), curling from the top of the haft down to the left.
    cx, cy = 20.0, 16.0
    for y in range(0, 17):
        for x in range(0, 21):
            r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if not (10.0 <= r <= 14.5):
                continue
            # Angle from the centre, 0 at the top end of the blade, 1 at the left tip.
            ang = math.atan2(cy - y, cx - x) / (math.pi / 2)
            if r >= 13.9:
                c = EMBER_HI
            elif r >= 13.1:
                c = EMBER if (x + y) % 3 else EMBER_DIM
            elif r <= 10.9:
                # Serrated spine: alternating teeth.
                c = OBS_HI if (x + y) % 2 == 0 else OBS_LO
            else:
                # Three facets across the blade body, lit from the upper left.
                c = OBS_HI if ang < 0.35 else (OBS if ang < 0.7 else OBS_MID)
            put(x, y, c)
    # Runic notches cut into the blade body.
    for x, y in [(12, 11), (13, 10), (13, 12), (11, 13)]:
        put(x, y, BONE_LO)
    put(12, 12, EMBER)
    # Glints on the upper edge.
    for x, y in [(8, 9), (9, 8), (10, 7), (11, 6)]:
        put(x, y, EMBER_HI)

    # Haft: bone, shaded left to right, with a few grain specks.
    for y in range(2, 30):
        put(19, y, BONE_LO)
        put(20, y, BONE)
        put(21, y, BONE_HI if y % 4 else BONE)
    for y, x in [(9, 20), (13, 19), (21, 20), (24, 21), (28, 20)]:
        put(x, y, BONE_DARK)
    # Brass ferrules at the top of the haft and below the grip.
    for y in (2, 3):
        for x in (18, 19, 20, 21, 22):
            put(x, y, BRASS)
    put(19, 2, BRASS_HI); put(21, 3, BRASS_LO)
    for x in (18, 19, 20, 21, 22):
        put(x, 26, BRASS_LO if x % 2 else BRASS)
    # Cord wraps with a diagonal weave and an ember bead.
    for y in (5, 15, 18, 19, 22):
        for x in (19, 20, 21):
            put(x, y, CORD if (x + y) % 2 else OUTLINE)
    put(20, 16, EMBER); put(20, 17, EMBER_DIM)

    # Skull pommel: a rounded cap with ember eyes and a toothed jaw.
    for x, y in [(18, 28), (19, 28), (20, 28), (21, 28), (22, 28),
                 (17, 29), (18, 29), (19, 29), (20, 29), (21, 29), (22, 29), (23, 29),
                 (18, 30), (19, 30), (20, 30), (21, 30), (22, 30),
                 (19, 31), (20, 31), (21, 31)]:
        put(x, y, BONE)
    put(18, 29, BONE_HI); put(19, 28, BONE_HI)
    put(18, 29, EYE); put(22, 29, EYE)
    put(18, 29, EMBER_DIM)
    put(22, 29, EMBER_DIM)
    for x in (19, 21):
        put(x, 31, BONE_DARK)
    put(20, 31, EYE)

    # Dark outline wherever the art meets transparency.
    outline = Image.new("RGBA", img.size, (0, 0, 0, 0))
    op = outline.load()
    for y in range(32):
        for x in range(32):
            if px[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < 32 and 0 <= ny < 32 and px[nx, ny][3] > 0:
                        op[x, y] = OUTLINE + (255,)
                        break
    img = Image.alpha_composite(img, outline)
    # Chunky pixel-art finish: sample at 16x16 and scale back to 32x32, so each pixel is a 2x2 block.
    return img.resize((16, 16), Image.NEAREST).resize((32, 32), Image.NEAREST)


def write_mythics():
    for name, fn in [("emberfall", emberfall), ("skyrend", skyrend), ("tithereaper", tithereaper),
                     ("worldbreaker", worldbreaker), ("duskfang", duskfang), ("hoarfang", hoarfang)]:
        write_item(name, fn(), parent="minecraft:item/handheld")
    write_item("warheart", warheart_image())
    altar_pedestal()
    write_item("gravebreaker", gravebreaker_image(), parent="minecraft:item/handheld")
    write_item("blank", Image.new("RGBA", (16, 16), (0, 0, 0, 0)))
    gui = os.path.join(NS, "textures", "gui", "altar.png")
    os.makedirs(os.path.dirname(gui), exist_ok=True)
    altar_gui().save(gui)
    font = os.path.join(NS, "font", "gui.json")
    os.makedirs(os.path.dirname(font), exist_ok=True)
    with open(font, "w") as f:
        json.dump({"providers": [
            {"type": "bitmap", "file": "warseals:gui/altar.png", "ascent": 13, "height": 222, "chars": ["\uE000"]},
            {"type": "space", "advances": {"\uF801": -8, "\uF802": -169}},
        ]}, f, indent=2)


def main():
    os.makedirs(ROOT, exist_ok=True)
    with open(os.path.join(ROOT, "pack.mcmeta"), "w") as f:
        json.dump({"pack": {"description": "Warseals - medieval PvP seals",
                            "pack_format": PACK_FORMAT, "min_format": PACK_FORMAT, "max_format": PACK_FORMAT}}, f, indent=2)
    for seal, (color, emblem) in SEALS.items():
        for tier, rim in TIERS.items():
            write_item(f"{seal}_{tier}", seal_image(color, emblem, rim, champion=(tier == "champion")))
        write_item(f"{seal}_tarnished", seal_image(color, emblem, TIERS["squire"], tarnished=True))
    write_item("accolade_scroll", scroll_image((0xD4, 0xA0, 0x17)))
    write_item("champions_writ", scroll_image((0xFF, 0xD4, 0x47), wax=(0xC0, 0x10, 0x20)))
    write_item("pilgrims_writ", scroll_image((0x3C, 0xA0, 0x3C)))
    write_item("writ_of_absolution", scroll_image((0xB0, 0x50, 0xE0), wax=(0xF0, 0xF0, 0xF0)))
    write_item("valor_token", token_image())
    write_item("conquerors_ember", ember_image())
    write_mythics()
    pack_png = Image.new("RGBA", (64, 64))
    pack_png.paste(seal_image(*SEALS["pyrebrand"], TIERS["champion"], champion=True).resize((64, 64), Image.NEAREST))
    pack_png.save(os.path.join(ROOT, "pack.png"))
    print("Resource pack written to", os.path.normpath(ROOT))


if __name__ == "__main__":
    main()
