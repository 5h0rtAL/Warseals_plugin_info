"""Generates the Warseals resource pack (textures, models, item definitions).

Run from the project root:  python3 tools/gen_textures.py
Writes into resourcepack/. Requires Pillow.
"""
import json
import os
from PIL import Image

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


def write_item(name, img):
    tex = os.path.join(NS, "textures", "item", name + ".png")
    os.makedirs(os.path.dirname(tex), exist_ok=True)
    img.save(tex)
    model = os.path.join(NS, "models", "item", name + ".json")
    os.makedirs(os.path.dirname(model), exist_ok=True)
    with open(model, "w") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "warseals:item/" + name}}, f, indent=2)
    item = os.path.join(NS, "items", name + ".json")
    os.makedirs(os.path.dirname(item), exist_ok=True)
    with open(item, "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": "warseals:item/" + name}}, f, indent=2)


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
    pack_png = Image.new("RGBA", (64, 64))
    pack_png.paste(seal_image(*SEALS["pyrebrand"], TIERS["champion"], champion=True).resize((64, 64), Image.NEAREST))
    pack_png.save(os.path.join(ROOT, "pack.png"))
    print("Resource pack written to", os.path.normpath(ROOT))


if __name__ == "__main__":
    main()
