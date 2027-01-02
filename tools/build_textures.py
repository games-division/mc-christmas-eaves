"""Draw the XMAS textures (radiata pine, tree pot, Christmas tree icon, lights, presents, stockings) procedurally (16x16, palette-limited, original pixel art).

Usage: python3 -I tools/build_textures.py [<out_assets_dir>]
Default output: src/main/resources/assets/xmas/textures. Deterministic: the same script gives the same PNGs.

Look (Pinus radiata / Monterey pine): reddish-brown, deeply furrowed bark; pale yellow-tan wood;
dark green long needles.
"""
import math
import os
import random
import struct
import sys
import zlib

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "xmas", "textures")

CLEAR = (0, 0, 0, 0)

# Palettes, darkest first.
BARK = [(0x2B, 0x17, 0x12), (0x47, 0x26, 0x1B), (0x66, 0x36, 0x24), (0x84, 0x4A, 0x30), (0x9E, 0x5F, 0x3D)]
WOOD = [(0x9A, 0x77, 0x46), (0xB6, 0x93, 0x5E), (0xCA, 0xAA, 0x72), (0xD9, 0xBE, 0x86), (0xE6, 0xD0, 0x9C)]
NEEDLE = [(0x15, 0x2C, 0x18), (0x1F, 0x3E, 0x20), (0x29, 0x52, 0x29), (0x35, 0x66, 0x31), (0x47, 0x7C, 0x3C)]


def write_png(path, px):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    h, w = len(px), len(px[0])
    raw = b""
    for row in px:
        raw += b"\x00" + b"".join(bytes(p if len(p) == 4 else (*p, 255)) for p in row)

    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def grid(fill=CLEAR):
    return [[fill for _ in range(16)] for _ in range(16)]


# ---------------------------------------------------------------- bark

def bark_side(rng):
    """Vertical plates split by deep, slightly wandering furrows."""
    px = grid()
    # Furrow centre lines: x positions that drift by at most 1 px every few rows.
    furrows = [1, 6, 11]
    paths = []
    for fx in furrows:
        x = fx + rng.choice([0, 1])
        col = []
        for y in range(16):
            if y % 4 == 0 and y:
                x += rng.choice([-1, 0, 0, 1])
            col.append(x % 16)
        # Make it tile vertically: ease back to the start over the last rows.
        col[15] = col[0] if abs(col[14] - col[0]) <= 1 else col[14]
        paths.append(col)
    for y in range(16):
        for x in range(16):
            # distance to nearest furrow on this row (wrapping horizontally)
            d = min(min(abs(x - p[y]), 16 - abs(x - p[y])) for p in paths)
            if d == 0:
                c = 0
            elif d == 1:
                c = 1
            else:
                # plate surface: mostly mid, lighter towards plate centre, with flakes
                c = 2 if d == 2 else 3
                if rng.random() < 0.18:
                    c = min(4, c + 1)
                if rng.random() < 0.10:
                    c = max(1, c - 1)
            px[y][x] = BARK[c]
    # Horizontal cracks across plates (the "blocky" look of old radiata bark).
    for _ in range(4):
        y = rng.randrange(16)
        x0 = rng.randrange(16)
        for dx in range(rng.choice([2, 3])):
            x = (x0 + dx) % 16
            if px[y][x] not in (BARK[0],):
                px[y][x] = BARK[1]
    return px


def end_grain(rng, rim):
    """Log top: growth rings in pale wood, pith in the middle, a 1-px rim of bark (or stripped wood)."""
    px = grid()
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            r = (dx * dx + dy * dy) ** 0.5
            ring = int(r * 1.15 + (rng.random() * 0.5))
            c = 3 if ring % 2 == 0 else 2
            if ring % 4 == 3:
                c = 1
            px[y][x] = WOOD[c]
    px[7][7] = WOOD[0]
    px[8][8] = WOOD[1]
    px[7][8] = WOOD[1]
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            px[y][x] = rim[rng.choice([1, 2, 2, 3])] if rim is BARK else rim[rng.choice([0, 1, 1])]
    # Inner bark line on the bark-rimmed log
    if rim is BARK:
        for i in range(1, 15):
            for (x, y) in ((i, 1), (i, 14), (1, i), (14, i)):
                if rng.random() < 0.35:
                    px[y][x] = BARK[3]
    return px


def stripped_side(rng):
    """Pale sapwood with fine vertical grain and a few resin streaks."""
    px = grid()
    base = [rng.choice([2, 3, 3, 3, 4]) for _ in range(16)]
    for x in range(16):
        for y in range(16):
            c = base[x]
            if rng.random() < 0.12:
                c = max(1, c - 1)
            px[y][x] = WOOD[c]
    for _ in range(3):
        x = rng.randrange(16)
        y0 = rng.randrange(16)
        for dy in range(rng.choice([3, 4, 5])):
            px[(y0 + dy) % 16][x] = WOOD[1]
    return px


# ---------------------------------------------------------------- planks

def planks(rng):
    """Four boards, each 4 px tall, dark seam on the bottom row, staggered butt joints, light grain."""
    px = grid()
    joints = [5, 12, 2, 9]
    for b in range(4):
        tone = rng.choice([2, 3, 3])
        for y in range(b * 4, b * 4 + 4):
            for x in range(16):
                c = tone
                if (y - b * 4) == 0 and rng.random() < 0.5:
                    c = min(4, tone + 1)
                if rng.random() < 0.10:
                    c = max(1, c - 1)
                if (y - b * 4) == 3:
                    c = 0 if rng.random() < 0.85 else 1
                px[y][x] = WOOD[c]
        jx = joints[b]
        for y in range(b * 4, b * 4 + 3):
            px[y][jx] = WOOD[1]
        # a long grain streak along the board
        gy = b * 4 + 1 + rng.randrange(2)
        gx = rng.randrange(16)
        for dx in range(rng.choice([5, 6, 7])):
            if (gx + dx) % 16 != jx:
                px[gy][(gx + dx) % 16] = WOOD[max(1, tone - 1)]
        # a knot on two of the boards
        if b in (1, 3):
            kx = (jx + 4 + rng.randrange(4)) % 16
            px[b * 4 + 1][kx] = WOOD[0]
            px[b * 4 + 1][(kx + 1) % 16] = WOOD[1]
    return px


# ---------------------------------------------------------------- needles

def needles(rng):
    """Long dark needles in bundles, drawn as short diagonal strokes over a sparse dark base."""
    px = grid()
    # sparse dark base so the block reads as dense from afar
    for y in range(16):
        for x in range(16):
            if rng.random() < 0.55:
                px[y][x] = NEEDLE[rng.choice([0, 1, 1])]
    # needle fascicles: strokes of length 4-6, pointing outwards in one of four diagonal directions
    dirs = [(1, -1), (-1, -1), (1, 1), (-1, 1), (1, -2), (-1, -2)]
    for _ in range(26):
        x, y = rng.randrange(16), rng.randrange(16)
        dx, dy = rng.choice(dirs)
        length = rng.choice([4, 5, 5, 6])
        shade = rng.choice([2, 3, 3, 4])
        for i in range(length):
            if dy in (-2, 2):
                yy = (y + (i * dy) // 2) % 16
                xx = (x + (i * dx) // 2) % 16
            else:
                xx, yy = (x + i * dx) % 16, (y + i * dy) % 16
            c = shade if i < length - 1 else min(4, shade + 1)
            px[yy][xx] = NEEDLE[c]
    return px


def sapling(rng):
    """A bushy little pine: three solid, overlapping tiers of needles on a short trunk (owner, 2026-12-23: not wiry)."""
    px = grid()
    for y in (13, 14, 15):
        px[y][7], px[y][8] = BARK[3], BARK[1]
    # How far each row reaches either side of the middle; a tier's last row is its ragged, shaded fringe.
    rows = [1, 1, 2, 3, 4, 2, 4, 5, 6, 3, 5, 6, 7, 7]
    fringe = {4, 8, 13}
    for y, half in enumerate(rows):
        for d in range(-half, half):
            x = 8 + d
            out = max(-d - 1, d)  # 0 beside the middle, half - 1 at the tip
            if y in fringe:
                below = rows[y + 1] if y + 1 < len(rows) else 1
                if out == half - 1 or (out >= below and (x + y) % 3 == 0) or (y == 13 and out < 1):
                    continue
                c = rng.choice([0, 1])
            elif y - 1 in fringe:
                c = 1  # in the shade of the tier above
            elif out == half - 1:
                c = 4 if d < 0 else 3
            else:
                c = rng.choice([2, 2, 3, 3, 4] if d < 0 else [1, 2, 2, 3])
            px[y][x] = NEEDLE[c]
    px[0][7], px[0][8] = NEEDLE[4], NEEDLE[3]
    return px


# ---------------------------------------------------------------- door / trapdoor

def door_half(rng, top):
    """Vertical radiata boards in a darker frame; the top half has a four-pane window."""
    px = grid()
    for y in range(16):
        for x in range(16):
            board = (x - 1) // 5 if 1 <= x <= 14 else -1
            c = [2, 3, 2][board] if board >= 0 else 1
            if board >= 0 and (x - 1) % 5 == 4:
                c = 1
            if rng.random() < 0.08:
                c = max(1, c - 1)
            px[y][x] = WOOD[c]
    for y in range(16):
        px[y][0] = WOOD[0]
        px[y][15] = WOOD[0]
    if top:
        for x in range(16):
            px[0][x] = WOOD[0]
        for y in range(3, 9):
            for x in range(3, 13):
                if x in (7, 8) or y == 5 or y == 6:
                    px[y][x] = WOOD[1]
                else:
                    px[y][x] = CLEAR
        for x in range(2, 14):
            px[2][x] = WOOD[0]
            px[9][x] = WOOD[0]
        for y in range(2, 10):
            px[y][2] = WOOD[0]
            px[y][13] = WOOD[0]
    else:
        for x in range(16):
            px[15][x] = WOOD[0]
        # Z brace
        for x in range(2, 14):
            px[3][x] = WOOD[1]
            px[12][x] = WOOD[1]
        for i in range(8):
            px[11 - i][3 + i + (i // 2)] = WOOD[1]
        # handle
        px[1][12] = BARK[0]
        px[2][12] = BARK[1]
    return px


def trapdoor(rng):
    px = grid()
    for y in range(16):
        for x in range(16):
            c = 3 if (x // 4) % 2 == 0 else 2
            if x % 4 == 3:
                c = 1
            if rng.random() < 0.08:
                c = max(1, c - 1)
            px[y][x] = WOOD[c]
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            px[y][x] = WOOD[0]
    # two small vents
    for (x0, y0) in ((4, 4), (9, 9)):
        for y in range(y0, y0 + 3):
            for x in range(x0, x0 + 3):
                px[y][x] = CLEAR
    for x in range(1, 15):
        px[7][x] = WOOD[1]
    return px


def door_item(rng):
    px = grid()
    for y in range(1, 16):
        for x in range(4, 12):
            c = 3 if (x - 4) % 3 != 2 else 1
            px[y][x] = WOOD[c]
    for y in range(1, 16):
        px[y][4] = WOOD[0]
        px[y][11] = WOOD[0]
    for x in range(4, 12):
        px[1][x] = WOOD[0]
        px[15][x] = WOOD[0]
        px[8][x] = WOOD[1]
    for y in range(3, 7):
        for x in range(6, 10):
            px[y][x] = CLEAR if (x in (6, 9) or y in (3, 6)) is False else WOOD[1]
    px[9][10] = BARK[0]
    return px


# ---------------------------------------------------------------- Christmas tree item + tree pot

POT = [(0x4A, 0x1F, 0x14), (0x6E, 0x2E, 0x1C), (0x93, 0x40, 0x25), (0xB0, 0x55, 0x30), (0xC8, 0x6E, 0x42)]
SOIL = [(0x2E, 0x1E, 0x14), (0x3E, 0x2A, 0x1B), (0x52, 0x38, 0x24)]
STAR = [(0xFF, 0xF2, 0x6E), (0xFF, 0xD4, 0x2A), (0xD9, 0xA0, 0x10)]
RED, BLUE, GOLD = (0xE0, 0x24, 0x2C), (0x2E, 0x6C, 0xF0), (0xF2, 0xB8, 0x24)
LIGHT = (0xFF, 0xFF, 0xD8)


def christmas_tree_icon(rng):
    """A decorated tree for the item and the creative tab: a cone in green tiers, a yellow star,
    red, blue and gold baubles, a few light dots, and a red pot."""
    px = grid()
    # Cone: rows 3..11, half-width grows down with a small step at each tier for a layered look.
    for y in range(3, 12):
        half = (y - 2) * 6 // 9 + (1 if y in (6, 9) else 0)
        half = min(half, 6)
        for x in range(7 - half, 9 + half):
            edge = x in (7 - half, 8 + half)
            shade = 1 if edge else (3 if (x + y) % 3 else 2)
            if x < 8 and not edge and rng.random() < 0.3:
                shade = 4
            px[y][x] = NEEDLE[shade]
    # Star on top (rows 0..2).
    px[0][7] = STAR[0]
    px[0][8] = STAR[1]
    for x in range(6, 10):
        px[1][x] = STAR[1] if x in (6, 9) else STAR[0]
    px[2][7] = STAR[2]
    px[2][8] = STAR[2]
    # Baubles and lights.
    for (x, y, c) in ((6, 5, RED), (9, 7, BLUE), (5, 8, GOLD), (10, 10, RED), (7, 10, BLUE), (3, 10, GOLD), (8, 4, GOLD)):
        px[y][x] = c
    for (x, y) in ((9, 4), (7, 7), (11, 9), (5, 10), (4, 9)):
        px[y][x] = LIGHT
    # Trunk and pot.
    px[12][7] = BARK[2]
    px[12][8] = BARK[1]
    for x in range(4, 12):
        px[13][x] = POT[4] if x == 4 else POT[3]
    for y in (14, 15):
        for x in range(5, 11):
            px[y][x] = POT[1] if x == 10 else POT[2]
    px[13][11] = POT[1]
    return px


def pot_side(rng):
    """Terracotta-red pot: a lighter rim band (rows 0..3) and a body with one darker stripe."""
    px = grid()
    for y in range(16):
        for x in range(16):
            if y < 4:
                c = 4 if y == 0 else 3
                if y == 3:
                    c = 1
            else:
                c = 2
                if y in (8, 9):
                    c = 1
                if y == 15:
                    c = 0
            if rng.random() < 0.1:
                c = max(0, c - 1)
            px[y][x] = POT[c]
    # small light dashes on the stripe, as painted decoration
    for x in range(1, 16, 4):
        px[8][x] = POT[4]
    return px


def pot_top(rng):
    """Rim ring (2 px) around dark soil."""
    px = grid()
    for y in range(16):
        for x in range(16):
            if x < 2 or y < 2 or x > 13 or y > 13:
                px[y][x] = POT[4 if (x in (0, 15) or y in (0, 15)) else 3]
            else:
                px[y][x] = SOIL[rng.choice([0, 1, 1, 2])]
    return px


def pot_bottom(rng):
    px = grid()
    for y in range(16):
        for x in range(16):
            px[y][x] = POT[rng.choice([1, 2, 2])]
    return px


# ---------------------------------------------------------------- lights (phase 3)

WIRE_GREEN = [(0x12, 0x26, 0x16), (0x1E, 0x3A, 0x22), (0x2C, 0x50, 0x30)]
WIRE_WHITE = [(0xA8, 0xB4, 0xBE), (0xD8, 0xE2, 0xEA), (0xF4, 0xF8, 0xFC)]
WIRE_GOLD = [(0x4E, 0x3E, 0x1E), (0x6E, 0x5A, 0x2E), (0x92, 0x7A, 0x42)]
MULTI = [(0xFF, 0x2B, 0x2B), (0x2E, 0xE0, 0x4E), (0x3F, 0x6B, 0xFF), (0xFF, 0xC2, 0x1F), (0xE2, 0x4B, 0xFF)]
WARM = (0xFF, 0xD6, 0x9A)
ICE = [(0xEE, 0xF8, 0xFF), (0xA6, 0xDC, 0xFF)]
METAL = [(0x3A, 0x3C, 0x42), (0x52, 0x55, 0x5C), (0x6C, 0x70, 0x78), (0x8A, 0x8E, 0x96)]


def light_wire(rng):
    """Near-white with a faint grain: the chunk mesh tints it per box (wire colour, or a clear glass bulb)."""
    px = grid()
    for y in range(16):
        for x in range(16):
            v = 0xE4 + rng.randrange(-10, 11)
            px[y][x] = (v, v, v)
    return px


def light_bulb(rng):
    """The lit bulb's texture (tinted per bulb at render time): white, with a slightly softer rim."""
    px = grid()
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if d > 6.5:
                px[y][x] = (0xD8, 0xD8, 0xD8, 0xD0)
            elif d > 5:
                px[y][x] = (0xF0, 0xF0, 0xF0, 0xF0)
            else:
                px[y][x] = (0xFF, 0xFF, 0xFF, 0xFF)
    return px


def bulb_at(px, x, y, c, big=False):
    """A 1x2 bulb (pointing down) with a highlight, or a 2x2 one."""
    hi = tuple(min(255, v + 70) for v in c)
    lo = tuple(v * 3 // 4 for v in c)
    px[y][x] = hi
    px[y + 1][x] = c
    if big:
        px[y][x + 1] = c
        px[y + 1][x + 1] = lo


def string_lights_icon(rng, colours):
    """A loose coil of green wire with bulbs hanging off it."""
    px = grid()
    # Two loops of wire: a wavy line across, and a second lower one, joined at the right.
    path = []
    for x in range(1, 15):
        path.append((x, 4 + (1 if x % 6 in (2, 3, 4) else 0)))
    for y in range(5, 10):
        path.append((14, y))
    for x in range(14, 0, -1):
        path.append((x, 10 + (1 if x % 6 in (0, 1, 5) else 0)))
    for (x, y) in path:
        px[y][x] = WIRE_GREEN[1 if (x + y) % 3 else 2]
    i = 0
    for x in range(2, 14, 3):
        y = 4 + (1 if x % 6 in (2, 3, 4) else 0)
        bulb_at(px, x, y + 1, colours[i % len(colours)])
        i += 1
    for x in range(12, 1, -3):
        y = 10 + (1 if x % 6 in (0, 1, 5) else 0)
        bulb_at(px, x, y + 1, colours[i % len(colours)])
        i += 1
    return px


def icicle_lights_icon(rng):
    """A white wire along the top with drops of mixed lengths, cool white and pale blue bulbs."""
    px = grid()
    for x in range(0, 16):
        px[2][x] = WIRE_WHITE[1 if x % 2 else 2]
    lengths = [9, 5, 12, 7, 10, 4, 8]
    for i, x in enumerate(range(1, 15, 2)):
        n = lengths[i]
        for y in range(3, 3 + n):
            px[y][x] = WIRE_WHITE[0]
        c = ICE[1] if i % 3 == 2 else ICE[0]
        for y in range(3 + n - 2, 3, -4):
            px[y][x] = c
            px[y + 1][x] = tuple(v * 7 // 8 for v in c)
    return px


def star_lights_icon(rng):
    """A wire along the top with three drops, each ending in a gold star."""
    px = grid()
    for x in range(0, 16):
        px[1][x] = WIRE_GOLD[1 if x % 2 else 2]
    for (x, n) in ((3, 6), (8, 10), (13, 4)):
        for y in range(2, 2 + n):
            px[y][x] = WIRE_GOLD[0]
        cy = 2 + n + 1
        for (dx, dy) in ((0, -2), (0, -1), (0, 0), (0, 1), (0, 2), (-1, 0), (-2, 0), (1, 0), (2, 0), (-1, -1), (1, 1), (-1, 1), (1, -1)):
            xx, yy = x + dx, cy + dy
            if 0 <= xx < 16 and 0 <= yy < 16:
                far = abs(dx) == 2 or abs(dy) == 2 or (dx and dy)
                px[yy][xx] = STAR[2] if far else STAR[0] if (dx, dy) == (0, 0) else STAR[1]
    return px


CABLE = [(0x14, 0x24, 0x18), (0x24, 0x40, 0x2C), (0x36, 0x5A, 0x40)]
COPPER = [(0x8A, 0x4B, 0x2C), (0xC0, 0x6C, 0x3E), (0xE8, 0x9A, 0x6A)]


def power_cable_icon(rng):
    """A coil of thick dark green cable with copper plugs at both ends."""
    px = grid()
    # A rounded loop (two pixels thick), open at the bottom left where the ends come out.
    cx, cy, r = 8.0, 7.0, 5.0
    for y in range(16):
        for x in range(16):
            d = ((x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2) ** 0.5
            if r - 1.0 <= d <= r + 1.0 and not (x < 7 and y > 9):
                inner = d < r
                px[y][x] = CABLE[1] if inner else CABLE[2] if (x + y) % 4 == 0 else CABLE[0] if y > 9 else CABLE[1]
    # Two tails running down-left, each ending in a copper plug.
    for (x0, y0) in ((6, 11), (4, 9)):
        x, y = x0, y0
        while x > 1 and y < 14:
            px[y][x] = CABLE[1]
            x -= 1
            y += 1
        px[y][x] = COPPER[1]
        px[y - 1][x] = COPPER[2]
        if x - 1 >= 0:
            px[y][x - 1] = COPPER[0]
    return px


# Garland and tinsel (owner, 2026-12-24). Two different strips of 8 rows each, thick in the middle and ragged at the edges.
HOLLY_RED = [(0x8E, 0x12, 0x16), (0xD2, 0x22, 0x26), (0xF2, 0x6A, 0x62)]
TINSELS = {
    "gold_tinsel": [(0x8A, 0x5A, 0x10), (0xC4, 0x8A, 0x1C), (0xE8, 0xB8, 0x34), (0xFF, 0xE0, 0x72)],
    "silver_tinsel": [(0x70, 0x78, 0x84), (0xA0, 0xA8, 0xB4), (0xC8, 0xD0, 0xDA), (0xEC, 0xF2, 0xF8)],
    "red_tinsel": [(0x74, 0x0A, 0x12), (0xAE, 0x14, 0x1E), (0xDC, 0x2A, 0x30), (0xFF, 0x6E, 0x66)],
}


def foil(rgb):
    """Four shades of coloured tinsel, dark to bright. Dark colours get a stronger shine, or the strands can't be told apart."""
    dull = 0.45 if max(rgb) < 0x60 else 0.3
    def towards(level, share):
        return tuple(round(c + (level - c) * share) for c in rgb)
    return [towards(0, 0.45), towards(0, 0.2), rgb, towards(255, dull)]


# The other dye colours (owner, 2026-12-29), brighter than the dyes themselves, as foil is.
TINSELS.update({f"{name}_tinsel": foil(rgb) for name, rgb in {
    "orange": (0xF0, 0x7C, 0x18), "magenta": (0xD0, 0x40, 0xC4), "light_blue": (0x4C, 0xB8, 0xEC), "yellow": (0xFA, 0xDC, 0x30),
    "lime": (0x7C, 0xD4, 0x20), "pink": (0xF6, 0x8C, 0xB4), "gray": (0x5A, 0x62, 0x68), "cyan": (0x14, 0xA4, 0xA8),
    "purple": (0x8C, 0x34, 0xC4), "blue": (0x30, 0x48, 0xD0), "brown": (0x8A, 0x54, 0x2C), "green": (0x20, 0x8C, 0x34),
    "black": (0x24, 0x24, 0x2C)}.items()})
TINSELS["white_tinsel"] = [(0xC0, 0xC4, 0xCC), (0xDE, 0xE2, 0xE8), (0xF2, 0xF4, 0xF8), (0xFF, 0xFF, 0xFF)]  # snowy: far paler than silver
TINSELS["light_gray_tinsel"] = [(0x5C, 0x5C, 0x58), (0x7C, 0x7C, 0x76), (0x98, 0x98, 0x92), (0xB4, 0xB4, 0xAE)]  # duller than silver
# Garland berries: dark, middle and bright.
BERRIES = {
    "glow_berry_garland": [(0xB4, 0x5C, 0x10), (0xF6, 0x9C, 0x20), (0xFF, 0xD8, 0x70)],
    "white_berry_garland": [(0xB0, 0xB8, 0xC4), (0xEC, 0xF0, 0xF4), (0xFF, 0xFF, 0xFF)],
    "gold_berry_garland": [(0x9A, 0x6C, 0x10), (0xE8, 0xBC, 0x2C), (0xFF, 0xF0, 0x90)],
    "blue_berry_garland": [(0x1C, 0x2C, 0x90), (0x3C, 0x5C, 0xE0), (0x90, 0xB0, 0xFF)],
    "purple_berry_garland": [(0x56, 0x18, 0x80), (0x96, 0x38, 0xCC), (0xD4, 0x90, 0xF8)],
    "pink_berry_garland": [(0xB4, 0x3C, 0x74), (0xF4, 0x78, 0xAC), (0xFF, 0xC0, 0xDC)],
}
TINSEL_FRAMES = 8


def garland(rng, berry=HOLLY_RED):
    px = grid()
    for band in (0, 8):
        for x in range(16):
            up, down = rng.choice([2, 3, 3, 4]), rng.choice([2, 3, 3, 4])  # needles each side of the middle
            for y in range(4 - up, 4 + down):
                edge = y in (4 - up, 3 + down)
                px[band + y][x] = NEEDLE[rng.choice([3, 4]) if edge else rng.choice([1, 2, 2, 3])]
        for bx in (3, 11) if band == 0 else (7,):  # berries, in twos
            px[band + 3][bx], px[band + 3][bx + 1] = berry[2], berry[1]
            px[band + 4][bx], px[band + 4][bx + 1] = berry[1], berry[0]
    return px


def tinsel(rng, shades):
    """Frames one above the other: the same strands, with a few bright glints that move about (see its .mcmeta)."""
    base = grid()
    for band in (0, 8):
        for x in range(16):
            up, down = rng.choice([1, 2, 3, 4]), rng.choice([1, 2, 3, 4])
            for y in range(4 - max(2, up), 4 + max(2, down)):
                if (x + y) % 5 == 0 and y not in (3, 4):
                    continue  # gaps between strands
                base[band + y][x] = shades[rng.choice([0, 1, 1, 2, 2, 3])]
    solid = [(x, y) for y in range(16) for x in range(16) if base[y][x] != CLEAR]
    glints = [(rng.choice(solid), rng.randrange(TINSEL_FRAMES)) for _ in range(26)]
    px = []
    for f in range(TINSEL_FRAMES):
        frame = [row[:] for row in base]
        for (x, y), at in glints:
            if at == f:
                frame[y][x] = (0xFF, 0xFF, 0xFF)
            elif (at + 1) % TINSEL_FRAMES == f:
                frame[y][x] = mix(shades[3], (255, 255, 255), 0.4)
        px += frame
    return px


def swag_icon(rng, shades, berry=None):
    """A fluffy swag hanging from its two ends."""
    px = grid()
    line = [(x, 3 + round(7 * (1 - ((x - 7.5) / 7.5) ** 2))) for x in range(16)]
    for x, y in line:
        top, bottom = y - rng.choice([1, 2, 2]), y + rng.choice([1, 2, 2])
        steep = 1 if x in (0, 1, 2, 13, 14, 15) else 0
        for yy in range(max(0, top - steep), min(16, bottom + steep + 1)):
            edge = yy in (top - steep, bottom + steep)
            px[yy][x] = shades[0] if yy == bottom + steep else shades[-1] if edge else rng.choice(shades[1:])
    if berry:
        for x in (2, 7, 12):
            y = line[x][1]
            px[y][x], px[y][x + 1], px[y + 1][x], px[y + 1][x + 1] = berry[2], berry[1], berry[1], berry[0]
    else:
        for x in (1, 5, 9, 13):
            px[line[x][1] - (x % 4 == 1)][x] = (0xFF, 0xFF, 0xFF)
    return px


def controller_side(rng):
    """Radiata planks with a dark metal band and a redstone strip."""
    px = planks(rng)
    for y in range(0, 4):
        for x in range(16):
            px[y][x] = METAL[1 if y in (1, 2) else 0]
    for x in range(2, 14, 4):
        px[1][x] = METAL[3]
    for x in range(16):
        px[5][x] = (0x8C, 0x10, 0x0C) if x % 2 else (0x6A, 0x0A, 0x08)
    return px


def yule_log(rng):
    """Bark with a gold ribbon round the middle. The top half has snow along it, with holly leaves and berries."""
    px = bark_side(rng)
    px = [[px[x][y] for x in range(16)] for y in range(16)]  # the grain runs along the log
    for y in range(16):
        for x in (7, 8):
            px[y][x] = [(0xE0, 0xAC, 0x28), (0xFF, 0xD8, 0x5A)][(x + y) % 2]
    for x in range(16):
        for y in range(2 + (x * 7 % 3), 5 + (x * 5 % 3)):
            if x not in (7, 8):
                px[y][x] = [(0xE6, 0xEE, 0xF8), (0xFB, 0xFD, 0xFF)][(x * 3 + y) % 3 > 0]
    for cx in (3, 12):
        for dx, dy in ((-2, 0), (-1, 0), (-1, -1), (1, 0), (2, 0), (1, 1), (0, 1)):
            px[4 + dy][cx + dx] = NEEDLE[3 if dx < 0 else 4]
        px[4][cx], px[3][cx] = CANE_RED[1], CANE_RED[2]
    return px


def ice_bricks(rng):
    """Blocks of clear ice, one above two halves: a frosted top edge, a dark joint, and a few cracks and glints."""
    joint, low, body, high, frost = (0x5C, 0x8F, 0xBC), (0x7C, 0xAC, 0xD6), (0x93, 0xC0, 0xE6), (0xA8, 0xD0, 0xF0), (0xD8, 0xEE, 0xFB)
    px = grid()
    for y in range(16):
        for x in range(16):
            along = (x + (8 if y > 7 else 0)) % 16
            row = y % 8
            if row == 7 or along == 15:
                c = joint
            elif row == 0:
                c = frost if rng.random() < 0.8 else high
            elif along == 0:
                c = high
            elif row == 6 or along == 14:
                c = low
            else:
                c = rng.choice([body, body, body, high, low])
            px[y][x] = c
    for x, y in ((4, 4), (5, 3), (6, 2), (10, 5), (11, 4), (3, 12), (4, 11), (12, 13), (13, 12), (14, 11)):  # glints
        px[y][x] = frost
    return px


def cracked_ice_bricks(rng):
    """Ice bricks with cracks run through them, white where the ice has split."""
    px = ice_bricks(rng)
    dark, split = (0x4A, 0x7C, 0xAA), (0xE6, 0xF6, 0xFF)
    for path in ([(2, 0), (3, 1), (3, 2), (4, 3), (5, 3), (6, 4), (6, 5), (7, 6)], [(5, 3), (5, 2), (6, 1)], [(12, 1), (11, 2), (11, 3), (10, 4), (9, 5), (9, 6)],
                 [(1, 9), (2, 10), (3, 10), (4, 11), (4, 12), (5, 13), (5, 14)], [(14, 8), (13, 9), (13, 10), (12, 11), (11, 12), (11, 13), (10, 14)], [(12, 11), (13, 12), (14, 13)]):
        for x, y in path:
            px[y][x] = dark
            if px[y][x - 1] != dark and (x + y) % 3:
                px[y][x - 1] = split
    return px


def snowy_ice_bricks(rng):
    """Ice bricks with snow packed on the ledge of each course and into the joints."""
    px = ice_bricks(rng)
    snow = [(0xDC, 0xE8, 0xF4), (0xEE, 0xF5, 0xFC), (0xFC, 0xFE, 0xFF)]
    for top, depth in ((0, (3, 4, 3, 2, 2, 1, 2, 3, 4, 5, 4, 3, 2, 1, 1, 2)), (8, (1, 2, 3, 3, 4, 3, 2, 1, 1, 2, 2, 3, 4, 3, 2, 1))):
        for x in range(16):
            for y in range(depth[x]):
                px[top + y][x] = snow[0] if y == depth[x] - 1 and y else rng.choice(snow[1:])
            if rng.random() < .55:
                px[(top - 1) % 16][x] = snow[0]
    for _ in range(9):
        px[rng.randrange(16)][rng.randrange(16)] = snow[1]
    return px


def polished_ice(rng):
    """One big smooth block: a pale edge above and to the left, a dark one below and to the right, a few long glints."""
    joint, low, body, high, frost = (0x5C, 0x8F, 0xBC), (0x76, 0xA6, 0xD0), (0x86, 0xB4, 0xDC), (0x94, 0xC0, 0xE6), (0xC2, 0xE0, 0xF6)
    px = grid()
    for y in range(16):
        for x in range(16):
            px[y][x] = joint if x == 15 or y == 15 else frost if y == 0 else high if x == 0 or y == 1 else low if x == 14 or y == 14 else rng.choice([body] * 7 + [low, high])
    for x, y, n in ((3, 8, 5), (4, 9, 3), (9, 12, 4), (10, 6, 3)):
        for i in range(n):
            px[y - i][x + i] = frost if n > 3 else high
    return px


def chiseled_ice_bricks(rng):
    """A square block with a snowflake cut into it."""
    joint, low, body, high, frost = (0x5C, 0x8F, 0xBC), (0x76, 0xA6, 0xD0), (0x8A, 0xB8, 0xE0), (0xA8, 0xD0, 0xF0), (0xF2, 0xFA, 0xFF)
    px = grid()
    for y in range(16):
        for x in range(16):
            ring = min(x, y, 15 - x, 15 - y)
            px[y][x] = joint if ring == 0 else (high if x == 1 or y == 1 else low) if ring == 1 else joint if ring == 2 else rng.choice([low, low, body])
    flake = ["....##....", ".#..##..#.", "..#.##.#..", "...####...", "##########", "##########", "...####...", "..#.##.#..", ".#..##..#.", "....##...."]
    for y, row in enumerate(flake):
        for x, c in enumerate(row):
            if c == "#":
                px[y + 3][x + 3] = frost
    return px


# Heads for the ice carvings (owner, 2026-12-30), 14 x 14: # white (beard, trim, antlers), f face, c cheek, h hat, r fur, n nose, g glasses and band, x cut deep, . cut back.
CARVINGS = {
    "santa": ["....hhhh......", "...hhhhhh.##..", "..hhhhhhhh##..", "..hhhhhhhhh...", ".############.", ".############.", "..ffffffffff..",
              "..fxxffffxxf..", "..ccffnnffcc..", ".#####nn#####.", ".####xxxx####.", ".############.", "..##########..", "....######...."],
    "mrs_claus": [".....####.....", "....######....", ".....gggg.....", "...########...", "..####ff####..", ".###ffffff###.", ".##ggffffgg##.",
                  ".#gfxggggxfg#.", ".##ggfnnfgg##.", ".#ccffffffcc#.", "..fffxffxfff..", "...fffxxfff...", ".#.#ffffff#.#.", "#.##########.#"],
    "elf": ["......##......", "......hh......", ".....hhhh.....", "....hhhhhh....", "...hhhhhhhh...", "..##########..", "#..ffffffff..#",
            "##ffxxffxxff##", ".#ffxxffxxff#.", "..ccffnnffcc..", "..ffxffffxff..", "...ffxxxxff...", "....ffffff....", "..h.h.hh.h.h.."],
    "reindeer": ["#..#......#..#", "#..#......#..#", "##.##....##.##", ".####....####.", "...##....##...", "...rrrrrrrr...", ".rrrrrrrrrrrr.",
                 "rr.rxxrrxxr.rr", "...rxxrrxxr...", "...rrrrrrrr...", "....ffffff....", "....ff##ff....", "....ff##ff....", ".....ffff....."],
}


def ice_carving(rows, rng):
    """A head cut into a square of ice: every part its own tint, rounded off and lit from the top left, with a shadow in the cut."""
    tint = {"#": (0xE6, 0xF3, 0xFD), "f": (0xB6, 0xD6, 0xF0), "c": (0xBC, 0xC6, 0xEC), "h": (0x86, 0xB6, 0xE4), "r": (0xA6, 0xCC, 0xE8), "n": (0xD4, 0xE4, 0xFA),
            "g": (0x62, 0x90, 0xC2), "x": (0x3A, 0x68, 0x98), ".": (0x66, 0x97, 0xC4)}
    raised = {"#": 3, "n": 3.2, "c": 2.3, "f": 2, "r": 2, "h": 2.2, "g": 2.4, "x": .4, ".": 0}
    at = lambda x, y: rows[y][x] if 0 <= x < 14 and 0 <= y < 14 else "."
    px = [[(0x5C, 0x8F, 0xBC)] * 16 for _ in range(16)]
    for i in range(16):                                      # the edge is cut at a slant: dark above, light below
        px[0][i], px[i][0], px[15][i], px[i][15] = (0x4E, 0x80, 0xAE), (0x55, 0x88, 0xB6), (0x7E, 0xAE, 0xD8), (0x72, 0xA3, 0xCE)
    for y, row in enumerate(rows):
        assert len(row) == 14 and len(rows) == 14, row
        for x, c in enumerate(row):
            here = raised[c]
            towards = (raised[at(x - 1, y)] + raised[at(x, y - 1)] + .5 * raised[at(x - 1, y - 1)]) / 2.5
            away = (raised[at(x + 1, y)] + raised[at(x, y + 1)] + .5 * raised[at(x + 1, y + 1)]) / 2.5
            if c == ".":
                light = -9 * min(towards, 2.5) + 3 * (y / 13)    # in the shadow of what stands above and to the left
            elif c == "x":
                light = -8 * (at(x, y - 1) != "x") + 10 * (at(x, y + 1) != "x")
            else:
                light = 7 * (here - towards) - 13 * (here - away) + 9 * (.5 - (x + y) / 26)
            light += rng.uniform(-5, 5)
            r, g, b = tint[c]
            px[y + 1][x + 1] = tuple(max(0, min(255, round(v + light * k))) for v, k in ((r, 1.25), (g, 1.0), (b, .7)))  # shadows in ice go bluer, not greyer
    return px


def grand_door(rng):
    """The whole leaf, 112 x 176, on a 128 x 256 sheet: dark boards, gold straps, a ring and a snowflake let into it. Beside it, a strip for the edges."""
    wide, high = 112, 176
    sheet = [[CLEAR] * 128 for _ in range(256)]
    boards = [(0x35, 0x20, 0x14), (0x48, 0x2C, 0x1B), (0x57, 0x37, 0x22), (0x64, 0x41, 0x29)]
    gold = [(0x7A, 0x55, 0x1C), (0xB8, 0x86, 0x2C), (0xE2, 0xB4, 0x4C), (0xF7, 0xDA, 0x88)]
    ice = [(0x8F, 0xBE, 0xD6), (0xC6, 0xE4, 0xF2)]
    tone = [rng.choice([-1, 0, 0, 1]) for _ in range(wide // 8)]

    def on(x, y):  # the top steps in: GrandDoorBlock.inset
        step = max(0, 2 - y // 16) * 16
        return 0 <= y < high and step <= x < wide - step

    for y in range(high):
        for x in range(wide):
            board, at = divmod(x, 8)
            k = 0 if at == 0 else 2 + (at == 1) + tone[board]
            if at and rng.random() < 0.16 or (y + board * 37) % 71 == 0:
                k -= 1
            if on(x, y):
                sheet[y][x] = boards[max(0, min(3, k))]
                near = [r for r in (1, 2) if not all(on(x + dx, y + dy) for dx, dy in ((r, 0), (-r, 0), (0, -r)))]
                if near:  # its frame
                    sheet[y][x] = boards[1 if near[0] == 1 else 0]
    for top in (36, 106, 160):  # straps with studs
        for y in range(8):
            for x in range(wide):
                sheet[top + y][x] = gold[0 if y == 7 else 3 if y == 0 else 1 + ((x * 5 + y * 3) % 7 == 0)]
        for x in range(6, wide, 11):
            for dx, dy, k in ((0, 0, 3), (1, 0, 2), (0, 1, 2), (1, 1, 0)):
                sheet[top + 3 + dy][x + dx] = gold[k]
    for deg in range(0, 360, 3):  # the ring, near the free edge
        for r, k in ((8, 2), (7, 1), (6.4, 1)):
            sheet[round(132 + r * math.sin(math.radians(deg)))][round(98 + r * math.cos(math.radians(deg)))] = gold[k]
    for dx in range(-2, 3):
        for dy in range(3):
            sheet[122 + dy][98 + dx] = gold[3 - dy]

    def dot(x, y, k):
        for dx in (0, 1):
            for dy in (0, 1):
                sheet[round(y) + dy][round(x) + dx] = ice[k]

    for arm in range(6):
        a = math.radians(90 + arm * 60)
        for r in range(0, 28):
            dot(55 + r * math.cos(a), 74 - r * math.sin(a), r % 5 > 0)
        for r in (12, 20):
            for turn in (-60, 60):
                for t in range(1, 9 if r == 12 else 7):
                    c = a + math.radians(turn)
                    dot(55 + r * math.cos(a) + t * math.cos(c), 74 - r * math.sin(a) - t * math.sin(c), 1)
    for y in range(high):
        for x in range(wide, wide + 4):
            sheet[y][x] = boards[1 if x in (wide, wide + 3) else 2 - (rng.random() < 0.2)]
    return sheet


def grand_door_item():
    """The same door, small."""
    px = grid()
    dark, mid, light, gold, ice = (0x35, 0x20, 0x14), (0x57, 0x37, 0x22), (0x64, 0x41, 0x29), (0xE2, 0xB4, 0x4C), (0xC6, 0xE4, 0xF2)
    on = lambda x, y: 1 <= y <= 14 and 3 + max(0, 3 - y) <= x <= 12 - max(0, 3 - y)
    for y in range(16):
        for x in range(16):
            if on(x, y):
                edge = not all(on(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, -1), (0, 1)))
                px[y][x] = dark if edge else gold if y in (4, 9, 12) else (mid, light)[x % 2]
    for x, y in ((7, 5), (8, 5), (7, 8), (8, 8), (6, 6), (6, 7), (9, 6), (9, 7), (7, 6), (8, 7)):
        px[y][x] = ice
    px[10][10] = px[11][10] = gold
    return px


ARCH = 62, 34                       # where the curve starts, and how high it rises: as in GrandDoorRenderer


def arch_top(x, wide): return ARCH[0] + round(ARCH[1] * math.sqrt(max(0, 1 - ((wide - (x // 2 * 2 + 1)) / wide) ** 2)))


def arched_door(rng):
    """Two leaves side by side on a 128 x 128 sheet, 48 and 56 wide and 96 high: the second is for a pair that meets half way across a block.
    Green boards in a candy-striped rim, gold hinges that curl, and half of a round window, which is whole when the pair is shut.
    Under them, from 96 down, the frame that fills the corner over the curve."""
    sheet = [[CLEAR] * 128 for _ in range(128)]
    boards = [(0x14, 0x3A, 0x28), (0x1C, 0x50, 0x36), (0x25, 0x63, 0x43), (0x31, 0x76, 0x52)]
    gold = [(0x7A, 0x55, 0x1C), (0xB8, 0x86, 0x2C), (0xE2, 0xB4, 0x4C), (0xF7, 0xDA, 0x88)]
    red, white = [(0x9C, 0x1C, 0x22), (0xC4, 0x2B, 0x30)], [(0xD8, 0xD2, 0xCC), (0xF6, 0xF2, 0xEC)]
    glass = [(0xE8, 0xA8, 0x3C), (0xF6, 0xC6, 0x5C), (0xFF, 0xDF, 0x8C), (0xFF, 0xF0, 0xBE)]
    wood = [(0x38, 0x1C, 0x14), (0x52, 0x2A, 0x1C), (0x6A, 0x38, 0x25), (0x80, 0x47, 0x30)]
    for left, wide in ((0, 48), (64, 56)):
        tone = [rng.choice([0, 0, 1]) for _ in range(8)]
        inside = lambda x, y: x < wide and y < arch_top(x, wide)          # y up from the ground; the free edge has no rim, the other leaf goes on
        for y in range(96):
            for x in range(wide):
                if not inside(x, y): continue
                k = 0 if x % 8 == 0 else 1 + tone[x // 8] + (x % 8 == 1) - (rng.random() < .15)
                c = boards[max(0, min(3, k))]
                rim = min([x, y if y > 1 else 9] + [math.hypot(x - i, y - arch_top(i, wide)) for i in range(max(0, x - 5), min(wide, x + 6))])
                if rim < 4: c = (red if (x + y) // 5 % 2 else white)[rim >= 1]
                elif rim < 5: c = gold[1]
                sheet[95 - y][left + x] = c
        def dot(x, y, c):
            if 0 <= x < wide and inside(x, y): sheet[95 - y][left + x] = c
        # Half of a round window: an amber star in it, with gold bars.
        cy, r = 62, 17
        for y in range(cy - r - 2, cy + r + 3):
            for x in range(wide - r - 2, wide):
                dx, dy = wide - .5 - x, y - cy + .5
                d = math.hypot(dx, dy)
                if d > r + 1.5: continue
                a = math.degrees(math.atan2(dx, dy)) % 60
                star = d < 6.5 + 8 * (1 - abs(a - 30) / 30) ** 1.4 if d else True
                bar = d > 3 and d * math.sin(math.radians(min(a, 60 - a))) < .8
                dot(x, y, gold[2 if d > r + .5 else 1] if d > r - .8 else gold[3] if d < 3 else gold[2] if bar else glass[3 if star else (1 if (x + y) % 5 else 0)])
        # Hinges that branch and curl.
        for foot in (14, 40):
            for x in range(0, wide - 18):
                for w in range(3): dot(x, foot + w, gold[(0, 1, 3)[w]])
            for s in (-1, 1):
                for t in range(0, 300, 6):
                    q = math.radians(t); m = 5.5 - t / 90
                    dot(round(wide - 23 + m * math.sin(q) + 1), round(foot + 1 + s * (5.5 - m * math.cos(q))), gold[2])
                    dot(round(14 + (m - 1) * math.sin(q)), round(foot + 1 + s * (4.5 - (m - 1) * math.cos(q))), gold[1])
            for x in (6, 20): dot(x, foot + 1, gold[3])
        for t in range(0, 360, 8):                               # and a ring to pull
            dot(round(wide - 8 + 4 * math.cos(math.radians(t))), round(30 + 4 * math.sin(math.radians(t))), gold[2 if t < 180 else 1])
        for x in range(-1, 2):
            for y in range(3): dot(wide - 8 + x, 33 + y, gold[y + 1])
        for y in range(128):
            for x in range(4): sheet[y][left + wide + x] = boards[1 if x in (0, 3) else 2] if y < 96 else wood[1 if x in (0, 3) else 2]
        for y in range(32):                                      # the frame, row 0 at the top
            for x in range(wide):
                up = 95 - y
                if up < arch_top(x, wide): sheet[96 + y][left + x] = wood[1]; continue
                near = min(math.hypot(x - i, up + 1 - arch_top(i, wide)) for i in range(max(0, x - 5), min(wide, x + 6)))
                k = 1 + ((x + y * 3) % 7 != 0) + (rng.random() < .2)
                sheet[96 + y][left + x] = gold[2] if 1.2 < near < 2.4 else wood[0] if near <= 1.2 or y == 0 else wood[min(3, k)]
    return sheet


def arched_door_item():
    """One leaf of it, small."""
    px = grid()
    green, dark, gold, amber = (0x25, 0x63, 0x43), (0x14, 0x3A, 0x28), (0xE2, 0xB4, 0x4C), (0xFF, 0xDF, 0x8C)
    red, white = (0xC4, 0x2B, 0x30), (0xF6, 0xF2, 0xEC)
    tops = {4: 5, 5: 3, 6: 2, 7: 2, 8: 1, 9: 1, 10: 1, 11: 1}
    for x, t in tops.items():
        for y in range(t, 15):
            rim = x == 4 or y == t or x in (5,) and y <= 4
            px[y][x] = (red if (x + y) // 2 % 2 else white) if rim else dark if x % 3 == 2 else green
    for x, y in ((11, 4), (10, 5), (11, 5), (9, 6), (10, 6), (11, 6), (10, 7), (11, 7), (11, 8)): px[y][x] = amber
    for x, y in ((10, 4), (9, 5), (8, 6), (9, 7), (10, 8), (5, 12), (6, 12), (7, 12), (8, 12), (10, 11)): px[y][x] = gold
    return px


def sugar_grain(rng):
    """Pressed sugar: near white with a fine sparkle, tinted by the block."""
    return [[(v, v, v) for v in (rng.choice([0xEC, 0xF4, 0xF8, 0xFB, 0xFF, 0xFF]) for _ in range(16))] for _ in range(16)]


def sugar_heap(rng):
    """A heap of coloured sugar, in greys for the item to tint."""
    px = grid()
    tops = [None, None, 12, 11, 10, 8, 7, 5, 5, 6, 8, 9, 11, 12, None, None]
    for x, top in enumerate(tops):
        if top is None:
            continue
        for y in range(top, 14):
            v = 0xFF if y <= top + 1 and x < 10 else 0xE4 if x < 9 else 0xC4
            v -= rng.choice([0, 0, 0, 0x18])
            px[y][x] = (0x9C, 0x9C, 0x9C) if y == 13 else (v, v, v)
    for x, y in ((1, 13), (14, 13), (13, 10), (3, 9)):
        px[y][x] = (0xD8, 0xD8, 0xD8)
    return px


def fireplace_portal():
    """Magic fire: wavering ribbons of ice-blue flame rising, white at the heart with a few gold sparks. 32 frames that loop; see-through."""
    blues = [(0x14, 0x3A, 0x8E), (0x1E, 0x56, 0xB4), (0x2F, 0x7C, 0xD6), (0x55, 0xAA, 0xF0), (0x96, 0xD6, 0xFF), (0xDE, 0xF5, 0xFF)]
    wave = lambda v: math.sin(2 * math.pi * v)
    sparks = [(random.Random(f"spark{i}").randrange(16), random.Random(f"sparky{i}").randrange(32)) for i in range(5)]
    frames = []
    for f in range(32):
        t = f / 32
        for y in range(16):
            row = []
            for x in range(16):
                u, v = x / 16, y / 16 + t
                bend = 0.16 * wave(v) + 0.09 * wave(2 * v + u) + 0.05 * wave(3 * v - 2 * u)
                ribbon = 0.5 + 0.5 * wave(2 * (u + bend))
                fine = 0.5 + 0.5 * wave(5 * (u + bend) - 2 * v)
                k = 0.72 * ribbon ** 1.5 + 0.28 * fine
                row.append((*blues[min(5, int(k * 6))], 160 + round(70 * k)))
            for sx, sy in sparks:  # up two pixels a frame
                if (sy - 2 * f) % 32 == y:
                    row[(sx + (1 if f % 8 < 4 else 0)) % 16] = (0xFF, 0xD0, 0x5A, 240)
            frames.append(row)
    return frames


def pole_compass(turn):
    """The North Pole compass: a candy-striped rim round a snowy dial, and a red needle with an icy tail. turn: 0 to 1, clockwise from straight up."""
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    red, white, rim, snow, shade = (0xC8, 0x1E, 0x28, 255), (0xF4, 0xF4, 0xF8, 255), (0x5C, 0x0C, 0x14, 255), (0xDC, 0xEA, 0xF6, 255), (0xB4, 0xCC, 0xE4, 255)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, (y - 7.5) * 1.08
            far = math.hypot(dx, dy)
            if far > 7.6: continue
            if far > 6.7: px[y][x] = rim
            elif far > 5.1: px[y][x] = red if int((math.atan2(dy, dx) / (2 * math.pi) + 1) * 12) % 2 else white
            else: px[y][x] = shade if far > 4.3 or dy > 3 else snow
    a = 2 * math.pi * turn
    for k in range(-16, 21):
        r = k / 4.6
        x, y = round(7.5 + math.sin(a) * r), round(7.5 - math.cos(a) * r)
        px[y][x] = (0x3A, 0x74, 0xC8, 255) if k < -1 else (0xD0, 0x14, 0x20, 255) if k > 1 else (0x40, 0x10, 0x18, 255)
    return px


def switch_post(rng):
    """Candy stripes, red and white, for the town light switch's post."""
    red, white = [(0xB4, 0x14, 0x1C), (0xD0, 0x20, 0x28)], [(0xE4, 0xE4, 0xEA), (0xF8, 0xF8, 0xFC)]
    return [[(red if (x + y) // 4 % 2 else white)[1 if (x + y) % 4 in (1, 2) else 0] for x in range(16)] for y in range(16)]


def switch_panel(rng):
    """Dark metal with a gold line round the edge of the panel (it's 2..13 across)."""
    px = [[METAL[1 if (x * 3 + y * 5) % 7 else 2] for x in range(16)] for y in range(16)]
    for i in range(2, 14):
        for x, y in ((i, 2), (i, 13), (2, i), (13, i)):
            px[y][x] = (0xE0, 0xAC, 0x28)
    return px


def switch_button(rng):
    """The big red button: domed, with a highlight (top 5..10 across; sides are rows 0..2)."""
    px = [[(0xC8, 0x18, 0x1C)] * 16 for _ in range(16)]
    for x in range(16):
        px[0][x], px[2][x] = (0xE4, 0x34, 0x34), (0x8C, 0x0C, 0x14)
    for i in range(5, 11):
        for x, y in ((i, 5), (i, 10), (5, i), (10, i)):
            px[y][x] = (0xA4, 0x10, 0x18)
    px[6][6] = px[6][7] = px[7][6] = (0xFF, 0x9C, 0x94)
    return px


def snow_person(rng, woman):
    """The snow people's 128x64 sheet (layout in SnowPersonModel): snow, coal, carrot, sticks, scarf and hat."""
    px = [[CLEAR] * 128 for _ in range(64)]

    def fill(x0, y0, w, h, colour):
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                px[y][x] = colour(x - x0, y - y0) if callable(colour) else colour

    def box(u, v, w, h, d, colour):
        """Paint a box's unwrapped faces; the bottom darker, as nothing lights it."""
        fill(u + d, v, w, d, colour)
        fill(u + d + w, v, w, d, colour)
        fill(u, v + d, 2 * (w + d), h, colour)

    def snow(_x, _y):
        n = rng.random()
        return (0xFF, 0xFF, 0xFF) if n > 0.6 else (0xF4, 0xF8, 0xFC) if n > 0.2 else (0xE6, 0xEE, 0xF6)

    fill(0, 0, 60, 64, snow)  # every box of every ball takes its faces from here
    fill(90, 0, 4, 2, (0xFA, 0xB8, 0xBE))  # rosy cheeks
    if woman:  # lashes, clear on him
        fill(96, 0, 6, 3, (0x3A, 0x32, 0x38))
    fill(60, 0, 4, 2, lambda x, y: ((0x18, 0x18, 0x1C), (0x2C, 0x2C, 0x34))[(x + y) % 2])
    fill(60, 4, 18, 5, lambda x, y: ((0xF0, 0x7C, 0x18), (0xD8, 0x62, 0x10))[(x + y) % 3 == 0])
    fill(60, 12, 20, 2, lambda x, y: ((0x6E, 0x4C, 0x28), (0x54, 0x38, 0x1C))[x % 3 == 0])
    fill(84, 12, 4, 3, (0x6E, 0x4C, 0x28))
    a, bb = ((0xD8, 0x4C, 0x8C), (0xF8, 0xE0, 0xEC)) if woman else ((0xC8, 0x1C, 0x24), (0x1E, 0x7A, 0x34))
    fill(60, 16, 48, 15, lambda x, y: a if x // 2 % 2 else bb)
    fill(110, 16, 6, 8, lambda x, y: a if y // 2 % 2 else bb)
    felt = ((0xE8, 0x6C, 0xA4), (0xF4, 0x84, 0xB6)) if woman else ((0x1C, 0x1C, 0x22), (0x28, 0x28, 0x30))
    cloth = lambda x, y: felt[(x * 3 + y * 5) % 7 == 0]
    box(60, 32, 12, 1, 12, cloth)
    height = 3 if woman else 7
    box(60, 46, 8, height, 8, cloth)
    band = (0xFF, 0xFF, 0xFF) if woman else (0xC8, 0x1C, 0x24)
    fill(60, 54 + height - (1 if woman else 2), 32, 1 if woman else 2, band)
    if woman:
        fill(108, 0, 8, 4, (0xD8, 0x20, 0x28))
        px[2][110] = (0x20, 0x18, 0x1C)
    return px


def inflatable_icon(rng):
    """A blank inflatable, folded flat, with its air valve."""
    px = grid()
    for y in range(5, 14):
        for x in range(2, 14):
            shade = 0xF4 - (0x22 if y in (8, 11) else 0) - (0x30 if y == 13 or x == 13 else 0) - rng.randrange(0x0A)
            px[y][x] = (shade, shade, min(255, shade + 6))
    for x, y in ((2, 5), (13, 5), (2, 13), (13, 13), (2, 8), (13, 11)):
        px[y][x] = CLEAR
    for y in range(5, 14):  # the red cord it's tied with
        if px[y][6] != CLEAR:
            px[y][6], px[y][7] = (0xD0, 0x24, 0x2C), (0x98, 0x14, 0x1C)
    for x, y, c in ((11, 4, (0xF0, 0xC0, 0x40)), (12, 4, (0xB8, 0x84, 0x20)), (11, 3, (0xF0, 0xC0, 0x40)), (12, 3, (0xB8, 0x84, 0x20))):
        px[y][x] = c
    return px


def hat_icon(woman):
    """The two hats as 16x16 icons."""
    px = grid()
    dark, mid, light = ((0xB8, 0x44, 0x7C), (0xE8, 0x6C, 0xA4), (0xFA, 0x9C, 0xC6)) if woman else ((0x0E, 0x0E, 0x12), (0x22, 0x22, 0x2A), (0x40, 0x40, 0x4C))
    top = 6 if woman else 2
    for y in range(top, 12):
        for x in range(4, 12):
            px[y][x] = light if x == 5 or y == top else dark if x == 11 else mid
    if woman:
        px[top][4] = px[top][11] = CLEAR
    for y in (12, 13):
        for x in range(1, 15):
            px[y][x] = light if y == 12 and x < 9 else mid if y == 12 else dark
    px[13][1] = px[13][14] = CLEAR
    band = ((0xFF, 0xFF, 0xFF), (0xD8, 0xD0, 0xDC)) if woman else ((0xC8, 0x1C, 0x24), (0x90, 0x10, 0x18))
    for y in ((11,) if woman else (10, 11)):
        for x in range(4, 12):
            px[y][x] = band[1 if x == 11 else 0]
    if woman:
        for x, y in ((10, 8), (12, 8), (11, 7), (11, 9)):
            px[y][x] = (0xE0, 0x24, 0x2C)
        px[8][11] = (0x20, 0x18, 0x1C)
    return px


def controller_top(rng, on):
    """A metal panel: a dial in the middle and five coloured lamps around it (bright when powered)."""
    px = grid()
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            px[y][x] = METAL[0] if edge else METAL[1 if (x + y) % 5 else 2]
    # dial
    for y in range(5, 11):
        for x in range(5, 11):
            d = (x - 7.5) ** 2 + (y - 7.5) ** 2
            if d < 9.5:
                px[y][x] = METAL[3] if d < 4 else METAL[2]
    px[5][7] = px[6][7] = (0x20, 0x20, 0x24)
    px[5][8] = px[6][8] = (0x20, 0x20, 0x24)
    # lamps
    for (x, y), c in zip(((2, 2), (13, 2), (2, 13), (13, 13), (7, 13)), MULTI):
        col = c if on else tuple(v * 2 // 5 + 16 for v in c)
        px[y][x] = col
        px[y][x + 1 if x < 15 else x] = col
    # power lamp
    px[2][7] = px[2][8] = (0xFF, 0x30, 0x20) if on else (0x50, 0x14, 0x10)
    return px


# ---------------------------------------------------------------- presents and stockings

# Light greys: tinted by the wrapping colour (minecraft:dyed_color), so these only carry the pattern's light and shade.
PAPER = [(0xB8, 0xB8, 0xB8), (0xD2, 0xD2, 0xD2), (0xE6, 0xE6, 0xE6), (0xF4, 0xF4, 0xF4), (0xFF, 0xFF, 0xFF)]
RIBBON = [(0x8A, 0x5E, 0x12), (0xB8, 0x82, 0x1C), (0xDC, 0xA8, 0x2E), (0xF2, 0xCC, 0x52), (0xFF, 0xEA, 0x96)]
FLEECE = [(0xC8, 0xC8, 0xC4), (0xDC, 0xDC, 0xD8), (0xEC, 0xEC, 0xE8), (0xFA, 0xFA, 0xF6)]


def present_paper(rng):
    """Wrapping paper: a soft sheen with small white snowflake-crosses on a diagonal grid."""
    px = grid()
    for y in range(16):
        for x in range(16):
            c = 2 if (x + y) % 7 else 1
            if rng.random() < 0.08:
                c = 1
            px[y][x] = PAPER[c]
    for (cx, cy) in ((3, 3), (11, 3), (7, 7), (15, 7), (3, 11), (11, 11), (7, 15), (15, 15)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            px[(cy + dy) % 16][(cx + dx) % 16] = PAPER[4 if (dx, dy) == (0, 0) else 3]
    return px


def present_ribbon(rng):
    """Gold satin ribbon: lengthwise shading with a bright middle line."""
    px = grid()
    for y in range(16):
        for x in range(16):
            band = (0, 1, 2, 3, 4, 3, 2, 1)[x % 8]
            c = min(4, max(0, band - (1 if rng.random() < 0.1 else 0)))
            px[y][x] = RIBBON[c]
    return px


def stocking_knit(rng):
    """Knitted wool (grey, tinted): rows of little V stitches, and a light band of stars."""
    px = grid()
    for y in range(16):
        for x in range(16):
            v = (x + (y // 2) * 0) % 4
            c = 2 if v in (1, 2) else 1
            if (y % 2 == 0) == (x % 4 in (0, 3)):
                c = 0 if c == 1 else c
            px[y][x] = PAPER[c]
    for x in range(16):
        for y in (6, 7, 8):
            px[y][x] = PAPER[4 if (y == 7 and x % 4 == 1) or (y != 7 and x % 4 == 1 and False) else 3]
    for x in range(1, 16, 4):
        px[6][x] = px[8][x] = PAPER[4]
        px[7][(x - 1) % 16] = px[7][(x + 1) % 16] = PAPER[4]
    return px


def stocking_cuff(rng):
    """The white fleece cuff: soft lumpy white."""
    px = grid()
    for y in range(16):
        for x in range(16):
            px[y][x] = FLEECE[rng.choice([1, 2, 2, 3, 3])]
    return px


def stocking_icon(rng, layer):
    """Item icon in two layers: 0 = the sock (grey, tinted), 1 = the white cuff and a gold hanging loop."""
    px = grid()
    sock = set()
    for y in range(4, 12):
        for x in range(6, 11):
            sock.add((x, y))
    for y in range(11, 15):
        for x in range(2, 11):
            if not (y == 14 and x in (2, 10)) and not (y == 11 and x < 5):
                sock.add((x, y))
    cuff = {(x, y) for y in range(1, 4) for x in range(5, 12)}
    loop = {(11, 0), (12, 0), (12, 1)}
    if layer == 0:
        for (x, y) in sock:
            edge = (x - 1, y) not in sock or (x, y + 1) not in sock
            px[y][x] = PAPER[0 if edge else (2 if (x + y) % 3 else 3)]
    else:
        for (x, y) in cuff:
            px[y][x] = FLEECE[0 if y == 3 or x in (5, 11) else rng.choice([2, 3])]
        for (x, y) in loop:
            px[y][x] = RIBBON[2]
    return px


CANE_RED = [(0x7A, 0x0E, 0x14), (0xB0, 0x1A, 0x22), (0xD8, 0x2A, 0x30)]
CANE_WHITE = [(0xC8, 0xC4, 0xC0), (0xEE, 0xEC, 0xE8), (0xFF, 0xFF, 0xFF)]
# The other candy canes' stripe colours (owner, 2026-12-07), darkest first, by the fruit they're made with.
CANE_STRIPES = {
    "candy_cane": CANE_RED,                                                         # sweet berries
    "glow_candy_cane": [(0xA8, 0x4A, 0x06), (0xE8, 0x80, 0x10), (0xFF, 0xB0, 0x30)],  # glow berries: orange
    "chorus_candy_cane": [(0x4E, 0x1E, 0x6A), (0x7E, 0x3C, 0xA0), (0xA8, 0x68, 0xC8)],  # chorus fruit: purple
    "watermelon_candy_cane": [(0xB0, 0x40, 0x68), (0xE8, 0x6A, 0x92), (0xFF, 0x9C, 0xB8)],  # melon: pink
    "sour_apple_candy_cane": [(0x2E, 0x70, 0x12), (0x52, 0xA8, 0x22), (0x86, 0xD8, 0x44)],  # apple: sour green
}


def candy_cane_icon(rng, stripe=CANE_RED):
    """Candy cane: a round 2-pixel crook at the top left, the shaft down the right, diagonal stripes 3 pixels tall."""
    px = grid()
    cane = {(x, 1) for x in range(6, 10)} | {(x, 2) for x in range(5, 11)}   # top of the crook
    cane |= {(x, y) for y in range(3, 7) for x in (4, 5)}                     # its end, curling down on the left
    cane |= {(x, y) for y in range(3, 16) for x in (9, 10)}                   # shaft
    for (x, y) in cane:
        coloured = ((x + y) // 3) % 2 == 0
        edge = (x + 1, y) not in cane or (x, y + 1) not in cane
        pal = stripe if coloured else CANE_WHITE
        px[y][x] = pal[0 if edge else (2 if (x, y - 1) not in cane or (x - 1, y) not in cane else 1)]
    return px


def giant_cane_side(rng, stripe):
    """Slanted stripes for the giant candy cane, repeating every 8 pixels both ways so they run on round it and up it."""
    px = grid()
    for y in range(16):
        for x in range(16):
            k = (x + y) % 8
            pal = stripe if k < 4 else CANE_WHITE
            px[y][x] = pal[2 if k in (0, 4) else 0 if k in (3, 7) and pal is stripe else 1]
    return px


def giant_cane_end(rng):
    return [[CANE_WHITE[1 if (x + y) % 5 else 0] for x in range(16)] for y in range(16)]


TREAT = {
    "d": (0x3E, 0x20, 0x12), "c": (0x66, 0x38, 0x1E), "C": (0x86, 0x50, 0x2E),  # chocolate, dark to light
    "w": (0xFF, 0xFF, 0xFF), "m": (0xF6, 0xEC, 0xEA), "p": (0xE2, 0xCC, 0xCC), "q": (0xB4, 0x98, 0x9C),  # marshmallow, light to edge
    "s": (0xF4, 0xF4, 0xF4, 150),  # steam
}


def treat(rows):
    return [[TREAT.get(ch, CLEAR) for ch in row.ljust(16, ".")] for row in rows]


def marshmallow_icon():
    """Two plump marshmallows, one leaning on the other."""
    return treat(["", "", ".......qqqqq", "......qwwwwmq", "......qwwwmmq", "......qpmmppq", "......qmmmmpq", "...qqqqqmmmpq",
                  "..qwwwwmqmppq", "..qwwwmmqppq", "..qpmmppqqq", "..qmmmmpq", "..qmmmppq", "...qqqqq"])


# Christmas mugs (owner, 2026-12-24): (edge, body, light, inside) of the mug, then the 8x8 picture on its front ("." is the mug itself).
MUG_INK = {
    "w": (0xFA, 0xFA, 0xF6), "u": (0xD8, 0xDC, 0xE2), "r": (0xCC, 0x26, 0x26), "R": (0xE8, 0x44, 0x3C), "k": (0xF0, 0xBE, 0x98),
    "e": (0x24, 0x1C, 0x1C), "n": (0xF0, 0x86, 0x24), "a": (0xE2, 0xC0, 0x8C), "t": (0xC8, 0x98, 0x64), "g": (0x2E, 0x8E, 0x3A),
    "G": (0x4C, 0xB4, 0x50), "y": (0xFF, 0xD8, 0x40), "b": (0x6E, 0x44, 0x24),
}
MUGS = {
    "mug": (((0x6E, 0x34, 0x24), (0xB4, 0x62, 0x46), (0xCE, 0x80, 0x60), (0x54, 0x28, 0x1C)), ["........"] * 8),
    "santa_mug": (((0x74, 0x12, 0x16), (0xCC, 0x26, 0x26), (0xE8, 0x4C, 0x44), (0x54, 0x0E, 0x12)),
                  ["........", "wwwwwwww", "kkekkekk", "kkkRRkkk", "wwwwwwww", "wwwrrwww", "wwwwwwww", ".wwwwww."]),
    "reindeer_mug": (((0x42, 0x26, 0x14), (0x8A, 0x58, 0x32), (0xA8, 0x72, 0x46), (0x32, 0x1C, 0x10)),
                     ["a.a..a.a", "aaa..aaa", ".a....a.", "..e..e..", "........", "..tRRt..", "..tRRt..", "..tttt.."]),
    "snowman_mug": (((0x7C, 0x8C, 0xA0), (0xEE, 0xF2, 0xF6), (0xFF, 0xFF, 0xFF), (0x5C, 0x6C, 0x80)),
                    ["........", ".e....e.", "...nn...", "....nnn.", "e......e", ".eeeeee.", "rRrrRrrR", ".....Rr."]),
    "tree_mug": (((0x14, 0x20, 0x4C), (0x2C, 0x46, 0x90), (0x46, 0x66, 0xB4), (0x10, 0x18, 0x38)),
                 ["...yy..w", "...Gg...", "w.GRgg..", "..Gggy..", ".GGgggg.", ".yGgRgg.", "GGggggyg", "...bb..."]),
    "candy_cane_mug": (((0x86, 0x1A, 0x20), (0xF6, 0xF2, 0xF0), (0xFF, 0xFF, 0xFF), (0x64, 0x14, 0x18)),
                       ["".join("Rr.."[(x + y) % 4] for x in range(8)) for y in range(8)]),
}


def ceramic(colour):
    """A plain glazed mug in a dye colour: white inside, coloured outside, with a shine on the glaze."""
    return (mix(colour, (0, 0, 0), 0.45), colour, mix(colour, (0xFF, 0xFF, 0xFF), 0.3), (0xDC, 0xDE, 0xE2)), ["........", ".W......", ".W......"] + ["........"] * 5


def plate():
    """White china, a little shaded: the rim catches the light and a fine blue line runs inside it."""
    px = grid()
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5), (abs(x - 7.5) + abs(y - 7.5)) * 0.62)
            px[y][x] = (0xFA, 0xFB, 0xFC) if d > 4.6 else (0x9C, 0xB8, 0xDC) if d > 3.9 else (0xEE, 0xF0, 0xF3)
    return px


def all_mugs():
    return {**MUGS, **{colour + "_mug": ceramic(rgb) for colour, rgb in BAUBLES.items()}}


def mug_icon(name, full):
    """A china mug, its picture on the front. Full: chocolate with marshmallows bobbing on top, and steam curling up."""
    (edge, body, light, inside), picture = all_mugs()[name]
    glazed = name not in MUGS
    px = treat(["....s...s", ".....s...s", "...qqq.qqq", "..qwwmqwwmq", "..qmmpqmmpqd"] if full else [])
    px += [[CLEAR] * 16 for _y in range(16 - len(px))]
    for x in range(2, 11):  # the mouth
        if full:
            px[5][x] = TREAT["C" if x < 7 else "c"]
        else:
            px[3][x], px[4][x], px[5][x] = edge, inside, inside
    for y in range(4, 15):
        px[y][1] = px[y][10 + 1] = edge
        if y > 5:
            for x in range(2, 11):
                px[y][x] = light if x == 2 or y == 6 else body
    for y, row in enumerate(picture):
        for x, ch in enumerate(row):
            if ch != ".":
                px[6 + y][3 + x] = mix(body, (0xFF, 0xFF, 0xFF), 0.75) if ch == "W" else MUG_INK[ch]
    if glazed:  # the white glaze inside shows at the lip
        for (x, y) in [(1, 4), (1, 5), (11, 4), (11, 5)] + ([] if full else [(x, 3) for x in range(2, 11)]):
            px[y][x] = (0xB4, 0xB8, 0xC0) if x in (1, 11) else (0xF8, 0xF8, 0xF8)
    for x in range(2, 11):
        px[14][x] = edge
    px[14][1] = px[14][11] = CLEAR
    for y, row in enumerate(["ooo", "bbbo", "..bo", "..bo", "..bo", "bbbo", "ooo"]):  # the handle
        for x, ch in enumerate(row):
            if ch != ".":
                px[6 + y][12 + x] = edge if ch == "o" else body
    return px


# Glass baubles (owner, 2026-12-23), one per stained glass colour: the middle of each ramp; the torch inside lightens the centre.
BAUBLES = {
    "white": (0xE8, 0xEC, 0xEE), "orange": (0xF2, 0x7C, 0x18), "magenta": (0xCC, 0x48, 0xBE), "light_blue": (0x42, 0xB2, 0xE0),
    "yellow": (0xF8, 0xCE, 0x2C), "lime": (0x7A, 0xCC, 0x1E), "pink": (0xF4, 0x88, 0xAC), "gray": (0x5A, 0x62, 0x66),
    "light_gray": (0xA4, 0xA6, 0xA0), "cyan": (0x16, 0x9C, 0x9E), "purple": (0x8E, 0x34, 0xBC), "blue": (0x34, 0x48, 0xC8),
    "brown": (0x8A, 0x54, 0x2E), "green": (0x4E, 0x86, 0x1A), "red": (0xD0, 0x24, 0x24), "black": (0x30, 0x30, 0x3A),
}


def mix(a, b, t):
    return tuple(round(p + (q - p) * t) for p, q in zip(a, b))


def bauble_pixel(colour, d):
    """Lit from inside: bright in the middle, the glass's own colour, then darker at the rim (d: 0 centre, 1 rim)."""
    for limit, target, t in ((0.22, (0xFF, 0xF4, 0xD0), 0.72), (0.45, (0xFF, 0xF4, 0xD0), 0.38), (0.78, colour, 0)):
        if d <= limit:
            return mix(colour, target, t)
    return mix(colour, (0, 0, 0), 0.28)


def bauble_ball(rng, colour):
    """The ball's faces: the texture spans the whole ball. A soft glow fading to a darker rim (no shine: every face shows it)."""
    px = grid()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 / 8
            px[y][x] = mix(colour, (0xFF, 0xF4, 0xD0), 0.9 * (1 - d) ** 1.1) if d < 0.8 else mix(colour, (0, 0, 0), min(0.2, (d - 0.8) * 0.8))
    return px


def bauble_icon(rng, colour):
    """The inventory icon: a 10-pixel ball under a gold cap and loop."""
    px = grid()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 9.5) ** 2) ** 0.5 / 5.2
            if d <= 1:
                px[y][x] = bauble_pixel(colour, d)
    for x, y in ((5, 7), (6, 7), (5, 8)):
        px[y][x] = mix(colour, (0xFF, 0xFF, 0xFF), 0.85)
    for x in range(6, 10):
        px[4][x] = RIBBON[2 if x < 9 else 1]
    for x, y in ((7, 2), (8, 2), (6, 3), (9, 3)):
        px[y][x] = RIBBON[2]
    return px


def bauble_cap(rng):
    return [[RIBBON[2] if y < 3 else RIBBON[1] for _x in range(16)] for y in range(16)]


# ---------------------------------------------------------------- stars for the top of the tree

# Material -> three shades (shadow, body, light) and a pattern.
STAR_METAL = {
    "iron": ((0x8C, 0x90, 0x98), (0xC8, 0xCC, 0xD2), (0xF6, 0xF8, 0xFA), None),
    "copper": ((0x98, 0x48, 0x2C), (0xD8, 0x76, 0x50), (0xFC, 0xB0, 0x88), None),
    "gold": ((0xC0, 0x7C, 0x14), (0xF8, 0xC8, 0x2E), (0xFF, 0xF2, 0x98), None),
    "lapis": ((0x14, 0x2C, 0x84), (0x26, 0x50, 0xC4), (0x54, 0x86, 0xEC), "lapis"),
    "redstone": ((0x78, 0x06, 0x06), (0xCC, 0x14, 0x0E), (0xFF, 0x5A, 0x46), "grain"),
    "quartz": ((0xBC, 0xAE, 0xA6), (0xEC, 0xE4, 0xDC), (0xFF, 0xFD, 0xF9), None),
    "amethyst": ((0x5C, 0x3C, 0x9C), (0x9A, 0x6C, 0xDC), (0xE0, 0xBC, 0xFC), "gem"),
    "ice": ((0x7C, 0xA8, 0xE8), (0xB0, 0xD2, 0xFC), (0xF2, 0xFA, 0xFF), "ice"),
    "emerald": ((0x06, 0x7C, 0x3A), (0x1C, 0xCC, 0x64), (0x9C, 0xFC, 0xC0), "gem"),
    "diamond": ((0x1C, 0x96, 0x9C), (0x4E, 0xE2, 0xDC), (0xD8, 0xFF, 0xFA), "gem"),
    "netherite": ((0x26, 0x20, 0x24), (0x46, 0x3E, 0x44), (0x6C, 0x62, 0x68), "ember"),
    "radiant": ((0xF0, 0xB0, 0x38), (0xFF, 0xE8, 0x9C), (0xFF, 0xFF, 0xF4), "radiant"),
}
STAR_WOOD = {
    "radiata": WOOD[2], "oak": (0xB4, 0x90, 0x5A), "spruce": (0x7A, 0x58, 0x34), "birch": (0xCC, 0xBA, 0x82),
    "jungle": (0xAC, 0x7C, 0x58), "acacia": (0xB4, 0x60, 0x36), "dark_oak": (0x4C, 0x32, 0x1A), "pale_oak": (0xE4, 0xDA, 0xD6),
    "mangrove": (0x7C, 0x38, 0x34), "cherry": (0xE6, 0xB6, 0xAE), "bamboo": (0xC8, 0xB0, 0x54), "poplar": (0xC6, 0xB6, 0x8C),
    "crimson": (0x7A, 0x3A, 0x58), "warped": (0x34, 0x84, 0x80),
}
STAR_SPECKLES = {
    "iron": ((0xFF, 0xFF, 0xFF), (0xA8, 0xAE, 0xB6)), "copper": ((0xFF, 0x9C, 0x6C), (0xB4, 0x54, 0x34)),
    "gold": ((0xFF, 0xEC, 0x6C), (0xE0, 0x98, 0x14)), "redstone": ((0xFF, 0x38, 0x28), (0xA0, 0x08, 0x08)),
    "lapis": ((0x4C, 0x78, 0xF4), (0x18, 0x34, 0xA0)), "emerald": ((0x4C, 0xF4, 0x8C), (0x08, 0x8C, 0x40)),
    "diamond": ((0xB8, 0xFF, 0xF8), (0x34, 0xC8, 0xC8)), "amethyst": ((0xDC, 0xAC, 0xFF), (0x84, 0x54, 0xC8)),
}


def star_facets():
    """The star's pixels: (x, y) -> which side of an arm's ridge it's on (True: the lit one) and its distance from the middle."""
    from math import atan2, cos, hypot, pi, sin
    cx, cy = 8.0, 8.7
    pts = [(cx + r * sin(i * pi / 5), cy - r * cos(i * pi / 5)) for i in range(10) for r in ((8.6, 3.9)[i % 2],)]

    def inside(x, y):
        hit = False
        for (x0, y0), (x1, y1) in zip(pts, pts[1:] + pts[:1]):
            if (y0 > y) != (y1 > y) and x < (x1 - x0) * (y - y0) / (y1 - y0) + x0:
                hit = not hit
        return hit

    out = {}
    for y in range(16):
        for x in range(8):  # one half, mirrored, so it's even
            cover = sum(inside(x + (i + .5) / 4, y + (j + .5) / 4) for i in range(4) for j in range(4))
            if cover >= 7:
                for px_ in (x, 15 - x):
                    a = atan2(px_ + .5 - cx, cy - y - .5) % (2 * pi / 5)
                    out[px_, y] = (a > pi / 5, hypot(px_ + .5 - cx, y + .5 - cy))
    return out


def star_edge(cells, x, y):
    return any((x + dx, y + dy) not in cells for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def star(rng, dark, body, light, pattern=None):
    px, cells = grid(), star_facets()
    for (x, y), (lit, d) in cells.items():
        c = mix(body, light, 0.55) if lit else mix(body, dark, 0.45)
        if star_edge(cells, x, y):
            c = mix(c, dark, 0.55)
        if pattern == "gem" and rng.random() < 0.3:
            c = mix(c, light if rng.random() < 0.6 else dark, 0.5)
        elif pattern == "grain" and rng.random() < 0.45:
            c = mix(c, rng.choice((light, dark)), 0.45)
        elif pattern == "lapis" and not star_edge(cells, x, y) and rng.random() < 0.10:
            c = (0xE8, 0xC0, 0x50)
        elif pattern == "ice" and (x in (7, 8) or abs(abs(x - 7.5) * 0.6 - abs(y - 8.2)) < 0.5):
            c = light
        elif pattern == "ember" and not star_edge(cells, x, y) and rng.random() < 0.22:
            c = rng.choice(((0xFF, 0x8A, 0x24), (0xE0, 0x4C, 0x10), (0xFF, 0xC0, 0x50)))
        elif pattern == "radiant":
            c = mix((0xFF, 0xFF, 0xFF), c, min(1, d / 5))
        elif pattern == "wood" and (y * 2 + x // 5) % 5 == 0:
            c = mix(c, dark, 0.4)
        px[y][x] = c
    if pattern in (None, "gem", "ice"):
        for x, y in ((7, 3), (6, 6), (5, 7)):  # a shine near the top
            px[y][x] = mix(light, (0xFF, 0xFF, 0xFF), 0.7)
    return px


def wood_star(rng, body):
    return star(rng, mix(body, (0x20, 0x10, 0x08), 0.5), body, mix(body, (0xFF, 0xF4, 0xDC), 0.45), "wood")


def glass_star(rng, colour):
    """See-through, with a solid rim and ridges, like a leaded window."""
    px, cells = grid(), star_facets()
    for (x, y), (lit, d) in cells.items():
        if star_edge(cells, x, y):
            px[y][x] = (*mix(colour, (0xFF, 0xFF, 0xFF), 0.35), 255)
        else:
            px[y][x] = (*mix(colour, (0xFF, 0xFF, 0xFF), 0.45 if lit else 0.1), 150)
    for x, y in ((7, 3), (6, 6), (5, 7)):
        px[y][x] = (0xFF, 0xFF, 0xFF, 235)
    return px


PRISMARINE_FRAMES = [((0x2C, 0x68, 0x60), (0x5C, 0xA8, 0x94), (0xA8, 0xE4, 0xCC)), ((0x28, 0x5C, 0x74), (0x54, 0x98, 0xB4), (0xA0, 0xD8, 0xEC)),
                     ((0x3C, 0x50, 0x84), (0x70, 0x84, 0xC0), (0xB4, 0xC4, 0xF0))]


def prismarine_star():
    """Three frames one above the other, blended by the game (see its .mcmeta)."""
    px = []
    for shades in PRISMARINE_FRAMES:
        px += star(random.Random("xmas:prismarine_star"), *shades, "gem")  # the same pattern in each
    return px


def star_speckle(rng, bright, deep):
    """Flecks for any star: single pixels and a few pairs, spread over its face."""
    px, cells = grid(), star_facets()
    spots = sorted(c for c in cells if not star_edge(cells, *c))
    rng.shuffle(spots)
    used = []
    for x, y in spots:
        if len(used) < 13 and all(abs(x - u) + abs(y - v) > 2 for u, v in used):
            used.append((x, y))
            px[y][x] = bright
            nx = x + rng.choice((-1, 1))
            if rng.random() < 0.45 and (nx, y) in cells:
                px[y][nx] = deep
    return px


LIST_PAPER = [(0xC8, 0xB0, 0x86), (0xE4, 0xD2, 0xAC), (0xF2, 0xE6, 0xCA), (0xF8, 0xF0, 0xDC)]


def list_icon(rng):
    """The Christmas list: a curling sheet with red and black writing, tied with a red bow at the top."""
    px = grid()
    for y in range(1, 15):
        for x in range(3, 13):
            px[y][x] = LIST_PAPER[0] if x in (3, 12) or y in (1, 14) else LIST_PAPER[2 if (x + y) % 5 else 3]
    for x in range(2, 14):
        px[14][x] = LIST_PAPER[0]
        px[13][x] = LIST_PAPER[1] if 2 < x < 13 else LIST_PAPER[0]
    for i, y in enumerate((6, 8, 10)):
        for x in range(5, 11 - i % 2 * 2):
            px[y][x] = CANE_RED[1] if i == 1 else (0x2C, 0x26, 0x22)
    for x, y in ((5, 2), (6, 3), (9, 3), (10, 2), (5, 3), (10, 3), (6, 2), (9, 2)):
        px[y][x] = CANE_RED[2]
    for x, y in ((7, 3), (8, 3), (6, 4), (9, 4)):
        px[y][x] = CANE_RED[0]
    return px


def list_paper(rng):
    """The writing screen's sheet: 196 x 208 of a 256 square, a candy-striped border, ten ruled lines and holly corners."""
    w, h = 196, 208
    px = [[CLEAR for _x in range(256)] for _y in range(256)]
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y)
            if edge == 0:
                px[y][x] = CANE_RED[0]
            elif edge < 6:
                px[y][x] = CANE_RED[2] if ((x + y) // 6) % 2 else CANE_WHITE[1]
            elif edge == 6:
                px[y][x] = LIST_PAPER[0]
            else:
                px[y][x] = LIST_PAPER[2] if rng.random() < 0.93 else LIST_PAPER[rng.choice((1, 3))]
    for i in range(10):
        for x in range(22 + 10, w - 22):
            px[30 + i * 15 + 10][x] = (0xD6, 0xC4, 0x9E)
    leaf, dark = (0x2E, 0x7A, 0x34), (0x1C, 0x52, 0x24)
    for cx, cy, side in ((14, 14, 1), (w - 15, 14, -1)):
        for dx, dy in ((-1, 0), (0, 0), (-2, 1), (-1, 1), (0, 1), (1, 1), (-1, 2), (0, 2)):
            px[cy + dy][cx + side * (dx + 4)] = leaf if (dx + dy) % 2 else dark
            px[cy + 4 + dx][cx + side * dy] = leaf if (dx + dy) % 2 else dark
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            px[cy + dy][cx + side * dx] = CANE_RED[2 if dx + dy == 0 else 1]
    return px


def wreath(rng):
    """A ring of holly: spiky dark leaves, red berries in threes, and a red bow at the bottom."""
    px = grid()
    ring = [(0x12, 0x34, 0x1A), (0x1C, 0x4E, 0x26), (0x2A, 0x6C, 0x32), (0x46, 0x8E, 0x44)]
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = (dx * dx + dy * dy) ** 0.5
            spiky = 0.4 if (x * 3 + y * 5) % 4 == 0 else 0
            if 3.0 + spiky <= r <= 7.1 + spiky:
                light = 2 if dy + dx * 0.4 < -1 else 1
                if r < 4.4 or r > 7.2:
                    light -= 1
                px[y][x] = ring[max(0, min(3, light + rng.choice([0, 0, 0, 1])))]
    for x, y in ((3, 3), (4, 3), (3, 4), (12, 5), (13, 6), (12, 6), (8, 1), (9, 2), (2, 9), (2, 10), (3, 10), (13, 10), (12, 11)):
        px[y][x] = CANE_RED[2 if (x + y) % 3 else 1]
    for x, y in ((3, 3), (12, 5), (8, 1), (2, 9)):
        px[y][x] = (0xF4, 0x6A, 0x60)
    # The bow: two loops, a knot and two tails.
    for y, row in enumerate((".rr..rr.", "rRRddRRr", ".rrddrr.", "..rRRr..", ".rR..Rr.")):
        for x, c in enumerate(row):
            if c != ".":
                px[11 + y][4 + x] = CANE_RED["drR".index(c)]
    return px


def letterbox(rng, front):
    """The North Pole letterbox: glossy red, white bands; the front has the slot and "NP" (body is 3..12 across, 4..13 down)."""
    px = grid()
    for y in range(16):
        for x in range(16):
            px[y][x] = CANE_RED[2 if x < 9 and rng.random() < 0.95 else 1]
        px[y][12] = CANE_RED[0]
        px[y][4] = (0xE8, 0x54, 0x58)
    if front:
        for x in range(4, 12):
            px[5][x] = CANE_WHITE[0]
            px[6][x] = (0x18, 0x0C, 0x0E)
            px[7][x] = CANE_RED[0]
        for y, row in enumerate(("#..#.##.", "##.#.#.#", "#.##.##.", "#..#.#..")):
            for x, c in enumerate(row):
                if c == "#":
                    px[9 + y][4 + x] = CANE_WHITE[2]
    else:
        for x in range(16):
            px[9][x], px[11][x] = CANE_WHITE[1], CANE_WHITE[1]
    return px


def maypole_stripes(rng):
    """Painted stripes that wind up the pole: they meet at every corner and from block to block (maypole() in build_data.py)."""
    red, white, green = ((0xC8, 0x1E, 0x2A), (0xB4, 0x18, 0x24)), ((0xF6, 0xF2, 0xEA), (0xE8, 0xE2, 0xD8)), ((0x2E, 0x8B, 0x46), (0x26, 0x78, 0x3C))
    order = [red, red, red, white, white, green, white, white]
    return [[order[(x + y) % 8][rng.random() < 0.3] for x in range(16)] for y in range(16)]


def maypole_crown(rng):
    """Greenery thick with flowers."""
    px = [[rng.choice([(0x1F, 0x5A, 0x2C), (0x2A, 0x70, 0x38), (0x35, 0x84, 0x44), (0x24, 0x64, 0x31)]) for _x in range(16)] for _y in range(16)]
    for n, (x, y) in enumerate(((1, 4), (5, 5), (9, 3), (13, 5), (3, 1), (7, 9), (12, 11), (2, 11), (14, 14), (10, 14), (5, 13))):
        for i, k in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):
            px[(y + k) % 16][(x + i) % 16] = (0xFF, 0xD9, 0x4A) if (i, k) == (0, 0) else ((0xE2, 0x2B, 0x3A), (0xFB, 0xFB, 0xFB), (0xF2, 0x7F, 0xB2), (0x5B, 0x8F, 0xF0))[n % 4]
    return px


def rope_coil(rng, tones):
    """A coil of rope tied round its middle."""
    px = grid()
    for y in range(16):
        for x in range(16):
            r = math.hypot((x - 7.5) / 1.0, (y - 7.5) / 1.12)
            if 3.0 <= r <= 6.6:
                turn = math.atan2(y - 7.5, x - 7.5) * 4 + r * 1.6
                px[y][x] = tones[0] if r > 6.0 or r < 3.5 else tones[2 if math.sin(turn) > 0.1 else 1]
    for y in range(5, 12):                                    # the tie
        for x in (11, 12, 13):
            if px[y][x] != CLEAR and 6 <= y <= 9: px[y][x] = tones[3 if y % 2 else 1]
    for x, y in ((13, 11), (14, 12), (14, 13)): px[y][x] = tones[1]
    return px


def list_pages(rng):
    """Two parchments side by side, a red heading and a green one, with names under them."""
    px = [[(0x3A, 0x22, 0x12)] * 16 for _ in range(16)]
    for y in range(1, 12):
        for x in range(1, 15):
            px[y][x] = rng.choice([(0xF6, 0xE8, 0xC6), (0xF2, 0xE1, 0xBA), (0xFA, 0xEE, 0xD2)])
        px[y][7], px[y][8] = (0xC9, 0xB0, 0x82), (0xD8, 0xC2, 0x96)
    for x0, c in ((2, (0xB8, 0x1C, 0x24)), (9, (0x1F, 0x80, 0x3A))):
        for x in range(x0, x0 + 5): px[2][x] = c
        for n, y in enumerate((4, 6, 8, 10)):
            for x in range(x0, x0 + (4, 3, 5, 2)[n]): px[y][x] = (0x6B, 0x4E, 0x34)
    return px


def letterbox_trim(rng):
    """The base and cap: candy-cane stripes above (rows 0-7), dark iron below."""
    return [[(CANE_RED[2] if ((x + y) // 2) % 2 else CANE_WHITE[1]) if y < 8 else
             rng.choice([(0x2A, 0x24, 0x28), (0x34, 0x2E, 0x32)]) for x in range(16)] for y in range(16)]


def snow(rng):
    return [[rng.choice([(0xF4, 0xF8, 0xFC), (0xFF, 0xFF, 0xFF), (0xE6, 0xEE, 0xF6)]) for _x in range(16)] for _y in range(16)]


def felt(rng):
    """Nearly white with a little grain, tinted when drawn: Santa's sleigh and reindeer."""
    return [[(v, v, v) for v in (rng.choice((0xE4, 0xEE, 0xF6, 0xFF)) for _x in range(16))] for _y in range(16)]


def ornament_thread(rng):
    """A gold thread for hung items (drawn stretched over a thin box): mid gold with a lighter twist."""
    px = grid()
    for y in range(16):
        for x in range(16):
            px[y][x] = RIBBON[2] if (x + y) % 4 else RIBBON[3 if len(RIBBON) > 3 else 2]
    return px


# Christmas jumpers: an 8x8 motif for the chest, and the colour of the bands round the hem and sleeves.
JUMPER_INK = {"W": (0xF6, 0xF8, 0xFA), "R": (0xD4, 0x24, 0x2A), "G": (0x2C, 0x7A, 0x34), "g": (0x1E, 0x58, 0x28), "Y": (0xFF, 0xD8, 0x4A),
              "B": (0x8A, 0x58, 0x34), "b": (0x5C, 0x38, 0x20), "K": (0x18, 0x12, 0x12), "L": (0xC8, 0x9C, 0x70), "S": (0x9C, 0xE0, 0xF6),
              "N": (0xC0, 0x7A, 0x38), "O": (0xF2, 0x7C, 0x18)}
JUMPERS = {
    "tree": ("W", ["...YY...", "...Gg...", "..GRGg..", "..GGGg..", ".GGYGRg.", ".GRGGGg.", "GGGGYGGg", "...bb..."]),
    "reindeer": ("R", ["b.b..b.b", "bbb..bbb", ".bBBBBb.", "LBKBBKBL", ".BBBBBB.", "..BRRB..", "..LRRL..", "...LL..."]),
    "snowflake": ("W", ["...WW...", ".W.WW.W.", "..WWWW..", "WWWSSWWW", "WWWSSWWW", "..WWWW..", ".W.WW.W.", "...WW..."]),
    "candy_cane": ("W", ["..WRRW..", ".WWRRWW.", ".RR..RR.", ".RR..WW.", ".....WW.", ".....RR.", ".....RR.", ".....WW."]),
    "snowman": ("W", ["..KKKK..", ".KKKKKK.", "..WWWW..", "..KWWK..", "..WOOW..", ".RRRRRR.", ".WWKWRW.", ".WWKWWW."]),
    "santa": ("R", ["..RRRR..", ".RRRRRW.", ".WWWWWW.", ".LKLLKL.", ".LLRRLL.", ".WWWWWW.", ".WWRRWW.", "..WWWW.."]),
    "gingerbread": ("W", ["..NNNN..", "..KNNK..", "..NNNN..", "WNNRRNNW", "..NNNN..", "..NGGN..", ".NNNNNN.", ".WN..NW."]),
    "holly": ("R", [".G....G.", "GGG..GGG", ".GgGGgG.", "GGGggGGG", ".GGRRGG.", "..RRRR..", "..RRRR..", "...RR..."]),
    "star": ("Y", ["...YY...", "...YY...", "YYYYYYYY", ".YYYYYY.", "..YYYY..", ".YYYYYY.", ".YY..YY.", ".Y....Y."]),
    "penguin": ("W", ["..RRRR..", "..KKKK..", ".KWKKWK.", ".KKOOKK.", "KKWWWWKK", "KKWWWWKK", ".KWWWWK.", ".OO..OO."]),
    "pudding": ("W", [".G.RR.G.", "..GRRG..", ".WWWWWW.", "WWWWWWWW", "bWbbWbWb", "bbbBbbbb", "bBbbbbBb", ".bbbbbb."]),
    "present": ("Y", [".YY..YY.", "..YYYY..", "RRRYYRRR", "RRRYYRRR", "YYYYYYYY", "RRRYYRRR", "RRRYYRRR", "RRRYYRRR"]),
}


# ---------------------------------------------------------------- gingerbread and icing

GINGER = [(0x74, 0x3C, 0x18), (0x92, 0x52, 0x22), (0xAA, 0x66, 0x2E), (0xB8, 0x74, 0x38), (0xCA, 0x8A, 0x4C)]
CHOC = [(0x46, 0x22, 0x12), (0x5C, 0x30, 0x1A), (0x72, 0x3E, 0x22), (0x86, 0x4E, 0x2E)]
PIPED, PIPED_DARK = (0xFA, 0xF6, 0xF0), (0xDC, 0xD2, 0xC8)
SUGAR_GLASS = (0xFF, 0xEE, 0xB4, 0x70)


def gingerbread(rng, lo=0, hi=16):
    """Baked dough: soft mottling and a few specks of spice. No border, so blocks join up."""
    px = grid()
    tone = [[rng.random() for _x in range(16)] for _y in range(16)]
    for y in range(16):
        for x in range(16):
            soft = sum(tone[(y + j) % 16][(x + i) % 16] for i in (-1, 0, 1) for j in (-1, 0, 1)) / 9
            px[y][x] = GINGER[2] if soft < 0.44 else GINGER[4] if soft > 0.62 else GINGER[3]
    for _ in range(6):
        px[rng.randrange(16)][rng.randrange(16)] = mix(GINGER[1], GINGER[2], 0.35)
    return px


RED_TILE = [(0x7E, 0x14, 0x16), (0xA3, 0x1C, 0x1E), (0xC4, 0x28, 0x28), (0xD9, 0x3C, 0x36)]


def roof_tiles(rng, tones=CHOC):
    """Four rows of round-ended chocolate tiles, every other row half a tile along."""
    px = grid()
    for y in range(16):
        for x in range(16):
            row, down = y // 4, y % 4
            across = (x + (row % 2) * 2) % 4
            shade = 3 if down == 0 else 2
            if across == 0 and down < 3 or down == 3 and across in (0, 3) or down == 2 and across == 3:
                shade = 0 if down != 0 else 1
            elif down == 3:
                shade = 1
            elif rng.random() < 0.12:
                shade = 3
            px[y][x] = tones[shade]
    return px


def icing(rng):
    """Nearly white; tinted to its colour when it's drawn."""
    return [[rng.choice([(0xFF,) * 3, (0xFA,) * 3, (0xF2,) * 3]) for _x in range(16)] for _y in range(16)]


def ginger_window(rng):
    """A gingerbread frame round the edge, a thin line of icing inside it, and sugar glass with a cross in it."""
    px = gingerbread(rng)
    for y in range(2, 14):
        for x in range(2, 14):
            line = x in (2, 13) or y in (2, 13)
            px[y][x] = PIPED if line else SUGAR_GLASS
            if not line and (x in (7, 8) or y in (7, 8)):
                px[y][x] = GINGER[3] if x == 7 or y == 7 else GINGER[2]
            elif not line and (x - 3 + y - 3) % 5 == 0:
                px[y][x] = (0xFF, 0xFA, 0xE0, 0xA0)
    for i in range(16):
        px[15][i] = px[i][15] = GINGER[1]
    return px


def ginger_door(rng, top):
    px = gingerbread(rng)
    def pipe(x0, y0, x1, y1):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                if x in (x0, x1) or y in (y0, y1):
                    px[y][x] = PIPED if (x + y) % 4 else PIPED_DARK
    for i in range(16):
        px[i][0] = px[i][15] = GINGER[1]
        px[0 if top else 15][i] = GINGER[1]
    if top:
        pipe(2, 2, 13, 15)
        for x in range(2, 14):
            px[15][x] = gingerbread(rng)[0][x]
        px[15][2] = px[15][13] = PIPED
        # A heart-shaped window
        for y, spans in {4: ((4, 6), (9, 11)), 5: ((3, 12),), 6: ((3, 12),), 7: ((4, 11),), 8: ((5, 10),), 9: ((6, 9),), 10: ((7, 8),)}.items():
            for a, z in spans:
                for x in range(a, z + 1):
                    px[y][x] = CLEAR
        for x, y in ((4, 13), (11, 13)):
            px[y][x] = (0xD4, 0x24, 0x2A)
        for x, y in ((7, 13), (8, 13)):
            px[y][x] = (0x4E, 0xA6, 0x3A)
    else:
        pipe(2, 0, 13, 13)
        for x in range(3, 13):
            px[0][x] = GINGER[3]
        for i, (x, y) in enumerate(((5, 5), (10, 5), (7, 8), (5, 11), (10, 11))):  # sweets
            for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
                c = [(0xD4, 0x24, 0x2A), (0x4E, 0xA6, 0x3A), (0xFF, 0xD8, 0x4A)][i % 3]
                px[y + dy][x + dx] = mix(c, (255, 255, 255), 0.35) if dx + dy == 0 else c
        px[1][12], px[2][12] = PIPED, (0xD4, 0x24, 0x2A)  # the knob
    return px


def ginger_trapdoor(rng):
    px = gingerbread(rng)
    for i in range(16):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            px[y][x] = GINGER[1]
    for i in range(2, 14):
        for x, y in ((i, 2), (i, 13), (2, i), (13, i), (i, i), (i, 15 - i)):
            px[y][x] = PIPED if i % 4 != 1 else PIPED_DARK
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        px[y][x] = (0xD4, 0x24, 0x2A)
    px[7][7] = (0xF2, 0x6A, 0x62)
    return px


def ginger_door_item(rng):
    top, bottom = ginger_door(rng, True), ginger_door(rng, False)
    px = grid()
    for y in range(16):
        for x in range(8):
            src = top if y < 8 else bottom
            px[y][4 + x] = src[(y % 8) * 2][x * 2]
    for y in range(16):
        px[y][4] = px[y][11] = GINGER[1]
        for x in (5, 10):
            px[y][x] = PIPED
    for x in range(4, 12):
        px[0][x] = px[15][x] = GINGER[1]
    for x, y in ((6, 3), (9, 3), (6, 4), (7, 4), (8, 4), (9, 4), (7, 5), (8, 5)):
        px[y][x] = CLEAR
    for x, y, c in ((7, 10, (0xD4, 0x24, 0x2A)), (8, 12, (0x4E, 0xA6, 0x3A)), (9, 9, (0xFF, 0xD8, 0x4A))):
        px[y][x] = c
    return px


GINGER_INK = {"a": GINGER[0], "b": GINGER[1], "c": GINGER[2], "d": GINGER[3], "e": GINGER[4], "W": PIPED, "w": PIPED_DARK, "K": (0x3A, 0x1C, 0x0E),
              "R": (0xD4, 0x24, 0x2A), "G": (0x4E, 0xA6, 0x3A), "P": (0xF4, 0x8A, 0xB4), "p": (0xD0, 0x5E, 0x90),
              "1": (0xA8, 0x86, 0x5A), "2": (0xC4, 0xA2, 0x72), "3": (0xD8, 0xBA, 0x8C)}


def ginger_art(rows):
    return [[GINGER_INK.get(ch, CLEAR) for ch in row.ljust(16, ".")] for row in (rows + [""] * 16)[:16]]


def ginger_man_icon():
    return ginger_art([
        "", ".....bbbbbb.....", "....bdeeeddb....", "....bdKddKdb....", "....bddddddb....", "....bdWddWdb....", ".bbbbbdWWdbbbbb.",
        "bdWeddddddddeWdb", "bdWdddRRdddddWdb", ".bbbbbddddbbbbb.", "....bddGGddb....", "....bddddddb....", "...bdddbbdddb...", "...bWWdbbdWWb...",
        "...bdddbbdddb...", "....bbb..bbb...."])


def ginger_woman_icon():
    return ginger_art([
        "....PP....PP....", "....pPPRRPPp....", "....bdeeeddb....", "....bdKddKdb....", "....bPddddPb....", "....bddWWddb....", ".bbbbbddddbbbbb.",
        "bdPedddRRdddePdb", "bdPddddddddddPdb", ".bbbbdPPPPdbbbb.", "...bddddddddb...", "..bdPddPPddPdb..",
        "..bPPPPPPPPPPb..", "..bddddddddddb..", "...bbddbbddbb...", "....bbb..bbb...."])


def ginger_slab_icon(rng, dough):
    """A thick biscuit, or a ball of raw dough."""
    if dough:
        return ginger_art(["", "", "", "......1111......", "....11333311....", "...1333332221...", "..133332222221..", "..133222222221..", ".13322221222221.", ".13222222222211.",
                           ".12222212222211.", "..122222222111..", "...1112221111...", ".....111111....."])
    px = grid()
    face = gingerbread(rng)
    for y in range(3, 12):
        for x in range(2, 14):
            px[y][x] = face[y][x] if 3 < y < 11 and 2 < x < 13 else GINGER[4 if y == 3 else 1]
    for x in range(2, 14):
        px[12][x], px[13][x] = GINGER[1], GINGER[0]
    for x, y in ((5, 6), (8, 6), (11, 6), (5, 9), (8, 9), (11, 9)):
        px[y][x] = GINGER[0]
    return px


def icing_icon(colour):
    """A piping bag, point down to the left, with a swirl of icing coming out of it."""
    px = grid()
    for y in range(16):
        for x in range(16):
            along, across = (x - y + 15) / 2, x + y - 15  # up the bag from its point, and across it
            if 5.5 <= along <= 13 and abs(across) <= (along - 4) * 0.85:
                edge = abs(across) > (along - 4) * 0.85 - 1.4
                px[y][x] = PIPED_DARK if edge else PIPED if along > 11 else mix(colour, (255, 255, 255), 0.45 if across < 0 else 0.15)
            elif 4 <= along < 5.5 and abs(across) <= 1:
                px[y][x] = METAL[3]
    for x, y, t in ((1, 13, 0.25), (2, 13, 0), (3, 13, 0), (0, 14, 0), (1, 14, 0.3), (2, 14, 0), (3, 14, 0), (4, 14, 0), (0, 15, -0.25), (1, 15, -0.25), (2, 15, -0.25),
                    (3, 15, -0.25), (4, 15, -0.25), (5, 15, -0.25), (2, 12, 0.3), (3, 12, 0)):
        px[y][x] = mix(colour, (255, 255, 255), t) if t >= 0 else mix(colour, (0, 0, 0), -t)
    return px


def knit(x, y):
    """Grey, tinted when drawn: columns of little V stitches."""
    return PAPER[3 if x % 2 == 0 and y % 2 == 0 else 1 if x % 2 and y % 2 else 2]


def jumper_sheet(design, layer):
    """As worn (64x32, the armour layout). Layer 0 = the knit, tinted; 1 = its bands and motif."""
    px = [[CLEAR] * 64 for _ in range(32)]
    ink, motif = JUMPERS[design]
    ink = JUMPER_INK[ink]
    for x0, wide, last in ((16, 24, 31), (40, 16, 29)):  # body, then arms, which stop short of the hands
        band = last - 2 if x0 == 40 else last - 1
        for x in range(x0, x0 + wide):
            for y in range(20, last + 1):
                rib = y in (last, last - 1) if x0 == 40 else y == last or y == 20
                if layer == 0:
                    px[y][x] = PAPER[0 if x % 2 else 2] if rib else knit(x, y)
                elif y == band or y == band - 1 and x % 2 == 0 and not 20 <= x < 28:  # clear of the motif
                    px[y][x] = ink
                elif x0 == 40 and (y == 23 or y == 22 and x % 2 == 0):
                    px[y][x] = ink
    if layer == 0:
        for x in list(range(20, 28)) + list(range(44, 48)):  # shoulders
            for y in range(16, 20):
                px[y][x] = knit(x, y)
        for x in range(28, 36):
            for y in range(16, 20):
                px[y][x] = PAPER[0]
    else:
        for y, row in enumerate(motif):
            for x, c in enumerate(row):
                px[21 + y][20 + x] = CLEAR if c == "." else JUMPER_INK[c]
        for x, y in ((33, 23), (37, 22), (35, 26), (38, 27)):  # a few flecks on the back
            px[y][x] = ink
    return px


def jumper_baby():
    """Babies' own armour layout: plain knit all over (only the body and arms are drawn)."""
    return [[knit(x, y) for x in range(64)] for y in range(64)]


def jumper_icon(design, layer):
    px = grid()
    ink, motif = JUMPERS[design]
    body = {(x, y) for x in range(4, 12) for y in range(2, 15)} - {(6, 2), (7, 2), (8, 2), (9, 2)}
    arms = {(x, y) for x in (1, 2, 3, 12, 13, 14) for y in range(3, 12)} - {(1, 3), (14, 3)}
    if layer == 0:
        for x, y in body | arms:
            edge = (x, y + 1) not in body | arms or x in (3, 12) and y > 4 or (x, y) in {(6, 3), (7, 3), (8, 3), (9, 3)}
            px[y][x] = PAPER[0] if edge else knit(x, y)
    else:
        for x, y in arms:
            if y == 9:
                px[y][x] = JUMPER_INK[ink]
        for x in range(4, 12):
            if x % 2:
                px[13][x] = JUMPER_INK[ink]
        for y, row in enumerate(motif):
            for x, c in enumerate(row):
                if c != ".":
                    px[4 + y][4 + x] = JUMPER_INK[c]
    return px


def hat_felt(rng):
    """The Santa hat's felt: grey, tinted."""
    return [[PAPER[rng.choice([2, 3, 3, 3, 4])] for _x in range(16)] for _y in range(16)]


def santa_hat_icon(rng, layer):
    px = grid()
    if layer == 0:
        for y, (a, z) in {2: (6, 9), 3: (5, 11), 4: (5, 12), 5: (4, 13), 6: (4, 13), 7: (3, 11), 8: (3, 11), 9: (3, 12), 10: (3, 12)}.items():
            for x in range(a, z + 1):
                px[y][x] = PAPER[0 if x == z or (y in (6, 7) and x > 9) else 4 if x == a else 2]
    else:
        for y in (11, 12, 13):
            for x in range(1, 15):
                if (x, y) not in ((1, 11), (14, 11), (1, 13), (14, 13)):
                    px[y][x] = FLEECE[0 if y == 13 or x == 14 else rng.choice([2, 3])]
        for x, y in ((12, 7), (13, 7), (12, 8), (13, 8), (14, 7), (14, 8), (13, 6), (13, 9), (12, 9)):
            px[y][x] = FLEECE[0 if x == 14 or y == 9 else 3]
    return px


# ---------------------------------------------------------------- the witch's house

def cane_bars(rng):
    """Three striped canes between two rails, with gaps to see through."""
    px = grid()
    for y in range(16):
        for x in range(16):
            rail, bar = y in (1, 14), x % 5 in (2, 3)
            if rail or bar:
                k = ((x if rail and not bar else x % 5 + y) + (0 if bar else 2)) % 6
                pal = CANE_RED if k < 3 else CANE_WHITE
                px[y][x] = pal[0 if (x % 5 == 3 and bar) or (rail and not bar and y == 14) else 2 if k % 3 == 0 else 1]
    return px


def oven_bricks(rng):
    """Gingerbread bricks with icing for mortar."""
    px = grid()
    for y in range(16):
        for x in range(16):
            row = y // 4
            if y % 4 == 3 or (x + row % 2 * 4) % 8 == 7:
                px[y][x] = PIPED_DARK if rng.random() < 0.5 else mix(PIPED_DARK, GINGER[3], 0.35)
            else:
                px[y][x] = CHOC[3] if y % 4 == 0 else rng.choice([GINGER[0], GINGER[1], GINGER[1], CHOC[3]])
    return px


def crumb_scatter(rng):
    px = grid()
    for _ in range(34):
        x, y = min(15, max(0, round(rng.gauss(7.5, 3.6)))), min(15, max(0, round(rng.gauss(7.5, 3.6))))
        px[y][x] = rng.choice(GINGER)
        if rng.random() < 0.35 and x < 15:
            px[y][x + 1] = rng.choice(GINGER[:3])
    return px


GUMDROPS = {"red": (0xE0, 0x2C, 0x34), "green": (0x3C, 0xB8, 0x3C), "yellow": (0xF8, 0xC8, 0x28), "purple": (0x96, 0x44, 0xC8)}


def gumdrop(rng, colour):
    """Rolled in sugar."""
    return [[mix(colour, (0xFF, 0xFF, 0xFF), 0.65) if rng.random() < 0.16 else mix(colour, (0, 0, 0), rng.choice([0, 0, 0.08, 0.14])) for _x in range(16)] for _y in range(16)]


WITCH_SKIN = [(0xB8, 0x86, 0x6A), (0xD6, 0xA8, 0x88), (0xE6, 0xBE, 0x9E), (0xF0, 0xCC, 0xAE)]
PLUM = [(0x2E, 0x14, 0x34), (0x44, 0x1E, 0x4C), (0x58, 0x2A, 0x62), (0x6C, 0x38, 0x76)]
HAIR = [(0x6E, 0x6A, 0x70), (0x94, 0x90, 0x96), (0xB6, 0xB2, 0xB8)]


def witch_skin(rng):
    """The Gingerbread Witch, on the layout vanilla's witch model uses (64 x 128): drawn from scratch, face by face."""
    sheet = [[CLEAR] * 64 for _ in range(128)]

    def cube(u, v, w, h, d, paint):
        """paint(face, x, y, face width, face height) for each pixel of each face."""
        for face, x0, y0, fw, fh in (("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("right", u, v + d, d, h), ("front", u + d, v + d, w, h),
                                     ("left", u + d + w, v + d, d, h), ("back", u + d + w + d, v + d, w, h)):
            for y in range(fh):
                for x in range(fw):
                    c = paint(face, x, y, fw, fh)
                    if c is not None:
                        sheet[y0 + y][x0 + x] = c
    skin = lambda: WITCH_SKIN[rng.choice([1, 2, 2, 2, 3])]
    plum = lambda: PLUM[rng.choice([1, 2, 2, 2, 3])]
    hair = lambda x: HAIR[(x + rng.choice([0, 0, 1])) % 3]
    cookie = lambda: GINGER[rng.choice([2, 3, 3, 3, 4])]

    def head(face, x, y, w, h):
        if face in ("top", "back"):
            return hair(x)
        if face == "bottom":
            return WITCH_SKIN[1]
        if face in ("left", "right"):
            near = x if face == "left" else w - 1 - x  # from the face
            return hair(x) if y < 3 or near > 2 else skin()
        if y < 2 or x in (0, 7) and y < 6:
            return hair(x)
        if y == 4 and x in (1, 2, 5, 6):
            return HAIR[0]  # brows
        if y == 5 and x in (1, 2, 5, 6):
            return (0xF4, 0xF4, 0xF0) if x in (1, 6) else (0x3C, 0x8C, 0x3C)
        if y == 7 and x in (1, 6):
            return (0xE4, 0x8C, 0x86)  # rosy cheeks
        if y == 8 and 2 <= x <= 5:
            return (0x8C, 0x2C, 0x34)
        return WITCH_SKIN[1] if y == 9 else skin()

    def jacket(face, x, y, w, h):
        if face in ("top", "bottom"):
            return PLUM[1]
        if y == h - 1 or y == h - 2 and x % 3 == 1:
            return PIPED  # an iced hem
        if y in (h - 5, h - 4):  # candy cane stripe
            return CANE_RED[1] if (x + y) % 4 < 2 else CANE_WHITE[1]
        if face == "front" and 2 <= x <= 5 and y >= 7:  # apron
            return PIPED_DARK if x in (2, 5) or y == 7 else (0xF2, 0xEA, 0xDC)
        if face == "front" and x in (3, 4) and y in (1, 3, 5):
            return (0xD4, 0x24, 0x2A) if x == 3 else (0xF0, 0x5C, 0x5C)  # gumdrop buttons
        return PIPED if y == 0 else plum()

    def sleeve(face, x, y, w, h):
        return PLUM[1] if face == "top" else PIPED if y == h - 1 and face != "bottom" else plum()

    def hat(face, x, y, w, h):
        return cookie()

    def brim(face, x, y, w, h):
        if face == "top":
            return PIPED if x in (0, w - 1) or y in (0, h - 1) else cookie()
        return PIPED if y == 0 or x % 3 == 0 and face != "bottom" else cookie()

    def crown(face, x, y, w, h):
        if face not in ("top", "bottom") and y >= h - 2:
            return (0xFF, 0xD8, 0x4A) if face == "front" and x in (2, 3, 4) else CANE_RED[1] if (x + y) % 4 < 2 else CANE_WHITE[1]
        return cookie()
    cube(0, 0, 8, 10, 8, head)
    cube(24, 0, 2, 4, 2, lambda f, x, y, w, h: WITCH_SKIN[0 if f == "bottom" or y == h - 1 else 2])
    sheet[1][1] = sheet[1][0] = sheet[0][1] = sheet[0][2] = sheet[1][2] = sheet[1][3] = WITCH_SKIN[0]  # the mole
    cube(16, 20, 8, 12, 6, lambda f, x, y, w, h: plum())
    cube(0, 38, 8, 20, 6, jacket)
    cube(44, 22, 4, 8, 4, sleeve)
    cube(40, 38, 8, 4, 4, lambda f, x, y, w, h: skin() if 2 <= x <= 5 and f in ("front", "bottom", "top") else plum())
    cube(0, 22, 4, 12, 4, lambda f, x, y, w, h: CHOC[0] if y >= h - 3 or f == "bottom" else CANE_RED[1] if y % 4 < 2 else CANE_WHITE[1])  # striped stockings
    cube(0, 64, 10, 2, 10, brim)
    cube(0, 76, 7, 4, 7, crown)
    cube(0, 87, 4, 4, 4, hat)
    cube(0, 95, 1, 2, 1, lambda f, x, y, w, h: PIPED)
    return sheet


# ---------------------------------------------------------------- the people of Santa's village (boxes as in TownspersonModel)
FOLK_SKIN = [((0xD8, 0xA0, 0x80), (0xF0, 0xC4, 0xA4), (0xE8, 0x9C, 0x90)), ((0xC0, 0x88, 0x60), (0xDC, 0xA8, 0x7C), (0xD4, 0x84, 0x6C)), ((0x8A, 0x58, 0x3A), (0xA8, 0x70, 0x4C), (0xB0, 0x60, 0x4C)), ((0x5C, 0x3A, 0x28), (0x78, 0x4E, 0x36), (0x8E, 0x4A, 0x3C))]
FOLK_HAIR = [((0x6A, 0x3C, 0x1C), (0x88, 0x52, 0x28)), ((0xC8, 0x9A, 0x3C), (0xE6, 0xBE, 0x5C)), ((0xA8, 0x44, 0x1C), (0xCC, 0x60, 0x2A)), ((0x2A, 0x20, 0x1E), (0x40, 0x32, 0x2E)), ((0xC4, 0xC4, 0xCA), (0xE8, 0xE8, 0xEC))]
WOOL_WHITE = ((0xDC, 0xE0, 0xE6), (0xF6, 0xF8, 0xFA))
# (dark, main, light) of the tunic, then the trim and the two colours of the tights
FOLK_CLOTHES = [((0x8E, 0x14, 0x1C), (0xC4, 0x24, 0x2C), (0xDC, 0x3E, 0x42), "white", "green"), ((0x14, 0x5C, 0x2C), (0x22, 0x84, 0x40), (0x38, 0xA0, 0x54), "gold", "red"), ((0x1C, 0x48, 0x8C), (0x2C, 0x68, 0xBC), (0x48, 0x88, 0xD8), "white", "blue"),
                ((0x58, 0x24, 0x7C), (0x7C, 0x38, 0xA8), (0x9A, 0x54, 0xC4), "gold", "purple"), ((0x0E, 0x64, 0x68), (0x18, 0x8C, 0x90), (0x30, 0xAC, 0xAE), "white", "red"), ((0xB8, 0x58, 0x10), (0xE0, 0x7C, 0x20), (0xF2, 0x9A, 0x40), "white", "green"),
                ((0xB4, 0x3C, 0x70), (0xDC, 0x5C, 0x90), (0xF0, 0x80, 0xAC), "white", "purple"), ((0xB0, 0x84, 0x14), (0xDC, 0xAC, 0x28), (0xF0, 0xC8, 0x50), "green", "red"), ((0x8E, 0x14, 0x1C), (0xC4, 0x24, 0x2C), (0xDC, 0x3E, 0x42), "white", "red"), ((0x14, 0x5C, 0x2C), (0x22, 0x84, 0x40), (0x38, 0xA0, 0x54), "white", "green")]
FOLK_TRIM = {"white": WOOL_WHITE, "gold": ((0xD0, 0x9C, 0x1C), (0xF8, 0xD0, 0x48)), "green": ((0x18, 0x64, 0x30), (0x2C, 0x90, 0x48))}
TIGHTS = {"green": (0x2C, 0x90, 0x48), "red": (0xC8, 0x28, 0x2E), "blue": (0x3C, 0x78, 0xCC), "purple": (0x84, 0x40, 0xB0)}
BLACK, BUCKLE = ((0x1C, 0x1A, 0x20), (0x30, 0x2C, 0x34)), (0xF8, 0xD0, 0x48)


def folk_sheet():
    """A 128 x 64 sheet and a way to paint a box on it, face by face: paint(face, x, y, face width, face height)."""
    sheet = [[CLEAR] * 128 for _ in range(64)]

    def cube(u, v, w, h, d, paint):
        for face, x0, y0, fw, fh in (("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("right", u, v + d, d, h), ("front", u + d, v + d, w, h), ("left", u + d + w, v + d, d, h), ("back", u + d + w + d, v + d, w, h)):
            for y in range(fh):
                for x in range(fw):
                    c = paint(face, x, y, fw, fh)
                    if c is not None: sheet[y0 + y][x0 + x] = c
    return sheet, cube


def folk_face(rng, skin, hair, eyes, white=False):
    """An eight wide head: a fringe, big eyes and rosy cheeks. Rows from the bottom, so it fits a head seven or eight high."""
    dark, light, blush = skin
    lock = lambda x: hair[(x + rng.choice([0, 0, 1])) % 2]

    def paint(face, x, y, w, h):
        up = h - 1 - y
        if face == "bottom": return dark
        if face in ("top", "back"): return lock(x)
        if face in ("left", "right"):
            near = x if face == "left" else w - 1 - x             # from the face
            return lock(x) if up >= 5 or near > 2 and up > 0 else light
        if up >= 6 or up == 5 and x in (0, 1, 6, 7) or x in (0, 7) and up > 3: return lock(x)
        if up in (3, 4) and x in (1, 2, 5, 6):
            if x in (1, 6) and not (up == 4 and white): return (0xFA, 0xFA, 0xF6)
            return eyes if up == 3 else mix(eyes, (0, 0, 0), .45)
        if up == 2 and x in (1, 6): return blush
        if up == 2 and x in (3, 4): return mix(light, dark, .45)
        if up == 1 and x in (3, 4): return (0xA8, 0x3C, 0x3C)
        return light if up else mix(light, dark, .5)
    return paint


def elf_face(rng, skin, hair):
    sheet, cube = folk_sheet()
    lock = lambda f, x, y, w, h: hair[(x + rng.choice([0, 0, 1])) % 2]
    cube(0, 0, 8, 7, 7, folk_face(rng, skin, hair, rng.choice([(0x2C, 0x7C, 0x3C), (0x2C, 0x5C, 0xA4), (0x6A, 0x42, 0x20)])))
    cube(0, 14, 3, 2, 1, lambda f, x, y, w, h: skin[2] if f == "front" and x == 1 and y == 1 else skin[1])
    sheet[15][1] = CLEAR                                          # a point at the end of the ear
    cube(0, 32, 8, 7, 2, lock); cube(20, 32, 2, 5, 2, lambda f, x, y, w, h: (0xD4, 0x24, 0x2A) if y == 0 and f not in ("top", "bottom") else lock(f, x, y, w, h))
    cube(28, 32, 6, 5, 1, lambda f, x, y, w, h: None if y == h - 1 and x in (0, w - 1) and f in ("front", "back") else (0xA8, 0x3C, 0x3C) if f == "front" and y == 0 and x in (2, 3) else lock(f, x, y, w, h))
    cube(48, 20, 3, 7, 3, lambda f, x, y, w, h: skin[1] if f == "bottom" or f != "top" and y == h - 1 else None)
    return sheet


def elf_clothes(rng, n):
    (dark, main, light, trim, tights) = FOLK_CLOTHES[n]
    trim, tights = FOLK_TRIM[trim], TIGHTS[tights]
    sheet, cube = folk_sheet()
    cloth = lambda: rng.choice([main, main, main, main, light, mix(main, dark, .5)])
    edge = lambda x: trim[1 if (x + rng.choice([0, 0, 1])) % 3 else 0]
    apron = {8: ((0xE4, 0xE0, 0xD8), (0xFA, 0xF8, 0xF2)), 9: ((0x6E, 0x46, 0x26), (0x8E, 0x60, 0x38))}.get(n)

    def tunic(f, x, y, w, h):
        if f in ("top", "bottom"): return dark
        if y == h - 2: return BUCKLE if f == "front" and x in (2, 4) or f == "front" and False else BLACK[1] if not (f == "front" and x == 3) else BLACK[0]
        if apron and f == "front" and 1 <= x <= 5 and y >= 1: return apron[0] if x in (1, 5) or y == 1 else apron[1]
        if f == "front" and y == 0 or f == "front" and y == 1 and x in (2, 3, 4): return edge(x)
        if f == "front" and x == 3 and y in (2, 4): return BUCKLE
        return cloth()

    def skirt(f, x, y, w, h):
        if apron and f == "front" and 1 <= x <= 6: return apron[0] if y == h - 1 or x in (1, 6) else apron[1]
        if f in ("top", "bottom"): return dark
        return edge(x) if y == h - 1 or y == h - 2 and x % 2 else cloth()
    cube(0, 20, 7, 7, 4, tunic); cube(22, 20, 8, 3, 5, skirt)
    cube(48, 20, 3, 7, 3, lambda f, x, y, w, h: None if f == "bottom" or f != "top" and y == h - 1 else edge(x) if f != "top" and y == h - 2 else cloth())
    cube(60, 20, 3, 5, 3, lambda f, x, y, w, h: tights if y % 2 == 0 else WOOL_WHITE[1])
    cube(72, 20, 3, 2, 5, lambda f, x, y, w, h: (0x4A, 0x2C, 0x18) if y == h - 1 and f not in ("top", "bottom") else cloth()); cube(88, 20, 1, 2, 1, lambda f, x, y, w, h: BUCKLE if y == 0 else main)
    cube(30, 0, 9, 2, 8, lambda f, x, y, w, h: edge(x) if f != "bottom" else dark)
    cube(64, 0, 7, 3, 6, lambda f, x, y, w, h: cloth()); cube(90, 0, 4, 4, 4, lambda f, x, y, w, h: cloth()); cube(106, 0, 2, 2, 2, lambda f, x, y, w, h: BUCKLE if y else (0xFF, 0xE8, 0x90))
    return sheet


def santa_skin(rng):
    sheet, cube = folk_sheet()
    dark, main, light = (0x96, 0x12, 0x1A), (0xC6, 0x20, 0x28), (0xDC, 0x38, 0x3C)
    fur = lambda *a: WOOL_WHITE[rng.choice([0, 1, 1, 1])]
    red = lambda: rng.choice([main, main, main, main, light, mix(main, dark, .5)])
    skin = FOLK_SKIN[0]
    cube(0, 0, 8, 8, 8, folk_face(rng, skin, WOOL_WHITE, (0x30, 0x68, 0xB0), True))
    for x in (1, 2, 5, 6): sheet[8 + 2][8 + x] = WOOL_WHITE[0]    # bushy eyebrows
    cube(32, 0, 10, 2, 10, fur); cube(72, 0, 8, 4, 8, lambda *a: red()); cube(104, 0, 5, 4, 5, lambda *a: red()); cube(104, 9, 3, 3, 3, fur)

    def coat(f, x, y, w, h):
        if f in ("top", "bottom"): return dark
        if f == "front" and x in (4, 5): return fur()
        return fur() if y == 0 else red()

    def belly(f, x, y, w, h):
        if f in ("top", "bottom"): return main
        if y in (5, 6): return BUCKLE if f == "front" and 3 <= x <= 6 and not (y == 6 and x in (4, 5) and False) else BLACK[(x + y) % 2]
        return fur() if f == "front" and x in (4, 5) else red()
    cube(0, 16, 10, 12, 6, lambda f, x, y, w, h: BLACK[(x + y) % 2] if y in (8, 9) and f not in ("top", "bottom") else coat(f, x, y, w, h)); cube(32, 16, 10, 8, 3, belly)
    cube(58, 16, 12, 4, 9, lambda f, x, y, w, h: dark if f in ("top", "bottom") else fur() if y >= 2 or f == "front" and x in (5, 6) else red())
    cube(100, 16, 4, 12, 4, lambda f, x, y, w, h: BLACK[1] if f == "bottom" or f != "top" and y >= 10 else fur() if f != "top" and y >= 8 else red())
    cube(0, 36, 4, 10, 4, lambda f, x, y, w, h: BLACK[0] if f == "bottom" or y >= 9 else BLACK[1] if y >= 5 else fur() if y == 4 else red())
    beard = lambda f, x, y, w, h: WOOL_WHITE[(x + y // 2 + rng.choice([0, 0, 1])) % 2]
    cube(16, 36, 8, 6, 2, beard); cube(50, 36, 6, 3, 2, beard); cube(36, 36, 6, 2, 1, lambda f, x, y, w, h: None if f in ("front", "back") and y == 0 and x in (0, 5) else WOOL_WHITE[1])
    cube(66, 36, 2, 2, 2, lambda f, x, y, w, h: skin[2])
    return sheet


def mrs_claus_skin(rng):
    sheet, cube = folk_sheet()
    dark, main, light = (0x96, 0x12, 0x1A), (0xC6, 0x20, 0x28), (0xDC, 0x38, 0x3C)
    red = lambda: rng.choice([main, main, main, main, light, mix(main, dark, .5)])
    white = lambda: WOOL_WHITE[rng.choice([0, 1, 1, 1])]
    apron = lambda x, w: (0xE4, 0xE0, 0xD8) if x in (0, w) else (0xFA, 0xF8, 0xF2)
    skin = FOLK_SKIN[0]
    cube(0, 0, 8, 8, 8, folk_face(rng, skin, WOOL_WHITE, (0x3C, 0x7C, 0x50)))
    gold = (0xD0, 0x9C, 0x1C)                                     # little round glasses
    for x, y in ((0, 3), (3, 3), (4, 3), (7, 3), (1, 5), (6, 5), (3, 4), (4, 4)): sheet[8 + y][8 + x] = gold
    cube(32, 0, 4, 4, 3, lambda f, x, y, w, h: WOOL_WHITE[(x + y) % 2])
    cube(46, 0, 9, 3, 9, lambda f, x, y, w, h: skin[0] if f == "bottom" else (0xC6, 0x20, 0x28) if f != "top" and y == 1 else white())

    def dress(f, x, y, w, h):
        if f in ("top", "bottom"): return dark
        if f == "front" and y == 0 or f == "front" and y == 1 and 2 <= x <= 5: return white()
        if f == "front" and y == 2 and x in (3, 4): return (0x2C, 0x90, 0x48)          # a holly brooch
        if f == "front" and 1 <= x <= 6 and y >= 4: return apron(x - 1, 5)
        return white() if y == h - 1 else red()
    cube(0, 16, 8, 10, 5, dress)
    cube(26, 16, 10, 5, 8, lambda f, x, y, w, h: dark if f in ("top", "bottom") else apron(x - 1, 7) if f == "front" and 1 <= x <= 8 else red())

    def hem(f, x, y, w, h):
        if f in ("top", "bottom"): return dark
        if f == "front" and 2 <= x <= 9 and y <= 3: return (0xC6, 0x20, 0x28) if y == 2 and x % 2 else apron(x - 2, 7) if y < 3 else (0xE4, 0xE0, 0xD8)
        return white() if y >= h - 2 else red()
    cube(62, 16, 12, 6, 10, hem)
    cube(106, 16, 3, 11, 3, lambda f, x, y, w, h: skin[1] if f == "bottom" or f != "top" and y >= 9 else white() if f != "top" and y == 8 else red())
    cube(0, 36, 3, 4, 4, lambda f, x, y, w, h: BLACK[1] if y >= 1 else WOOL_WHITE[1])
    return sheet


COATS = [((0x4A, 0x30, 0x1E), (0x7C, 0x54, 0x34), (0x8E, 0x64, 0x40), (0xD8, 0xC4, 0xA4)), ((0x2C, 0x20, 0x1A), (0x50, 0x3A, 0x2C), (0x60, 0x48, 0x38), (0xB4, 0x9C, 0x80)),
         ((0x54, 0x50, 0x4C), (0x8E, 0x88, 0x80), (0xA0, 0x9A, 0x92), (0xE2, 0xDE, 0xD6)), ((0xB8, 0xB0, 0xA4), (0xE4, 0xDE, 0xD4), (0xF0, 0xEC, 0xE4), (0xFC, 0xFA, 0xF6))]
ANTLER = ((0x8E, 0x70, 0x4C), (0xB4, 0x94, 0x6A), (0xCE, 0xB0, 0x86))


def reindeer_coat(rng, coat):
    """One of COATS: legs and hooves darker, the ruff, muzzle, belly and rump pale, and Santa's harness (as in ReindeerModel)."""
    dark, main, light, pale = coat
    sheet, cube = folk_sheet()
    fur = lambda: rng.choice([main, main, main, light, mix(main, dark, .35)])
    white = lambda: rng.choice([pale, pale, mix(pale, main, .2), mix(pale, main, .35)])
    horn = lambda *a: rng.choice(ANTLER)

    def body(f, x, y, w, h):
        if f == "bottom": return white()
        if f == "back": return white() if 2 <= x <= 6 and y >= 1 else fur()           # the rump
        if f == "top": return mix(fur(), dark, .3) if x in (4,) else fur()
        if y >= h - 1 or y == h - 2 and rng.random() < .6: return white()
        near = x if f == "right" else w - 1 - x                       # from the back
        return mix(fur(), pale, .35) if y in (5, 6) and 4 < near < 15 and rng.random() < .5 else fur()
    cube(0, 0, 9, 9, 20, body)
    cube(58, 0, 4, 12, 7, lambda f, x, y, w, h: mix(fur(), pale, min(1, max(0, (y - 2) / 8))) if f not in ("top", "bottom") else fur())
    cube(80, 0, 5, 9, 3, lambda f, x, y, w, h: None if f in ("front", "left", "right") and y == h - 1 and x % 2 else white())

    def head(f, x, y, w, h):
        if f in ("left", "right"):
            near = x if f == "left" else w - 1 - x                     # from the face
            if y == 1 and near in (1, 2): return (0x14, 0x0E, 0x0C) if near == 1 else (0x30, 0x20, 0x16)
            if y == 0 and near == 1: return mix(main, pale, .6)
            if y == 2 and near in (1, 2): return mix(main, pale, .5)
        return fur()
    cube(96, 0, 6, 5, 7, head)

    def muzzle(f, x, y, w, h):
        if f == "front": return (0x1E, 0x16, 0x14) if y in (0, 1) and x in (0, 1, 2, 3) and not (y == 1 and x in (0, 3)) else mix(dark, (0, 0, 0), .3) if y == 3 else white()
        if f == "bottom": return white()
        near = x if f == "left" else w - 1 - x
        if f in ("left", "right"): return mix(dark, (0, 0, 0), .2) if y == 3 and near < 3 else white() if near < 3 or y >= 3 else mix(fur(), pale, .4)
        return fur() if y > 2 else mix(fur(), dark, .4)
    cube(58, 19, 4, 5, 5, muzzle)
    cube(80, 15, 3, 2, 1, lambda f, x, y, w, h: mix(pale, (0xD8, 0x98, 0x90), .5) if f == "front" and x == 1 else fur())
    cube(80, 19, 3, 4, 2, lambda f, x, y, w, h: fur() if f == "front" or f == "top" else white())
    cube(58, 29, 3, 13, 3, lambda f, x, y, w, h: (0x1C, 0x14, 0x12) if f == "bottom" or f != "top" and y >= h - 2 else white() if f != "top" and y == h - 3 else mix(fur(), dark, min(.8, y / 12)))
    for y in range(14, 34):
        for x in range(100, 116): sheet[y][x] = horn()
    red = lambda: rng.choice([(0xC6, 0x20, 0x28), (0xC6, 0x20, 0x28), (0xDC, 0x38, 0x3C), (0xB0, 0x1A, 0x22)])
    gold = lambda f, x, y, w, h: (0xFF, 0xE8, 0x90) if y == 0 and x == 0 else (0x8A, 0x62, 0x10) if y == 1 and x == 1 and f in ("front", "left", "right") else (0xF0, 0xC0, 0x40)
    cube(0, 29, 6, 2, 10, lambda *a: red())
    cube(0, 40, 10, 10, 2, lambda f, x, y, w, h: red())
    cube(30, 29, 2, 2, 2, gold); cube(38, 29, 2, 2, 2, gold)
    return sheet


def reindeer_nose():
    """White: the game colours it. A shine at the top and a little shade below."""
    out = [[CLEAR] * 16 for _ in range(16)]
    for y in range(6):
        for x in range(12): out[y][x] = (0xFF,) * 3 if y < 4 else (0xE8,) * 3 if y == 4 else (0xCC,) * 3
    return out


def nose_glow(n=32):
    """White, fading to nothing at the edge: the game colours it."""
    far = lambda x, y: min(1, math.hypot(x + .5 - n / 2, y + .5 - n / 2) / (n / 2))
    return [[(0xFF, 0xFF, 0xFF, round(190 * (1 - far(x, y)) ** 1.8)) for x in range(n)] for y in range(n)]


# ---------------------------------------------------------------- Frost Giants (FROSTHEIM.md): boxes laid out as in FrostGiantModel.java

GIANT_SKIN = [(0x56, 0x70, 0x86), (0x66, 0x82, 0x98), (0x76, 0x94, 0xA9), (0x8A, 0xA8, 0xBA)]
GIANT_HAIR = [[(0xB8, 0xCC, 0xD8), (0xD4, 0xE4, 0xEC), (0xEE, 0xF7, 0xFB)], [(0x3A, 0x4A, 0x58), (0x4E, 0x60, 0x70), (0x66, 0x7A, 0x8A)], [(0x8A, 0x6E, 0x58), (0xA4, 0x88, 0x70), (0xC2, 0xA8, 0x90)]]
GIANT_FUR = [[(0x4A, 0x36, 0x28), (0x60, 0x48, 0x36), (0x78, 0x5C, 0x46)], [(0x8E, 0x92, 0x96), (0xB0, 0xB4, 0xB8), (0xD2, 0xD6, 0xDA)], [(0x2E, 0x30, 0x38), (0x40, 0x44, 0x4E), (0x56, 0x5C, 0x68)]]
GIANT_HIDE = [[(0x5C, 0x40, 0x2C), (0x70, 0x50, 0x38)], [(0x3C, 0x4C, 0x5E), (0x4A, 0x5C, 0x70)], [(0x6A, 0x3A, 0x30), (0x80, 0x48, 0x3A)]]
ICE = [(0x7C, 0xB4, 0xE0), (0x9C, 0xCC, 0xEE), (0xC4, 0xE4, 0xF8), (0xEC, 0xF8, 0xFF)]
IVORY = [(0xB8, 0xA8, 0x88), (0xDC, 0xD0, 0xB4), (0xF2, 0xEA, 0xD8)]


def giant_skin(rng, look):
    sheet = [[CLEAR] * 256 for _ in range(256)]
    hair, fur, hide = GIANT_HAIR[look], GIANT_FUR[look], GIANT_HIDE[look]

    def cube(u, v, w, h, d, paint):
        for face, x0, y0, fw, fh in (("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("right", u, v + d, d, h), ("front", u + d, v + d, w, h), ("left", u + d + w, v + d, d, h), ("back", u + d + w + d, v + d, w, h)):
            for y in range(fh):
                for x in range(fw):
                    c = paint(face, x, y, fw, fh)
                    if c is not None: sheet[y0 + y][x0 + x] = c

    def skin(f, x, y, w, h):
        n = rng.choice([1, 1, 2, 2, 2])
        if f == "bottom": n = 0
        elif f == "top": n = 3 if rng.random() < .3 else 2
        elif y > h - 3: n = max(0, n - 1)
        if rng.random() < .02: return ICE[2]                       # frost
        return GIANT_SKIN[n]
    strand = lambda set_: lambda f, x, y, w, h: set_[(x * 5 + y // 3 + rng.choice([0, 0, 1])) % 3]
    shaggy = lambda f, x, y, w, h: None if f not in ("top", "bottom") and y == h - 1 and (x * 7 + 3) % 5 < 2 else fur[(x * 3 + y // 2 + rng.choice([0, 0, 1])) % 3]
    ice = lambda f, x, y, w, h: ICE[3] if f == "top" or x == 0 and f == "front" else ICE[(x + y // 3 + rng.choice([0, 0, 1])) % 3]
    leather = lambda: hide[rng.choice([0, 1, 1])]

    def face(f, x, y, w, h):
        if f in ("top", "back"): return hair[(x * 5 + y // 3) % 3]
        if f in ("left", "right"):
            near = x if f == "left" else w - 1 - x
            return hair[(x * 5 + y // 3) % 3] if near > 7 or y < 3 else skin(f, x, y, w, h)
        if f == "front":
            if y < 2: return hair[x % 3]
            if y in (5, 6) and x in (2, 3, 4, 9, 10, 11): return (0x1C, 0x28, 0x34) if y == 5 or x in (2, 11) else (0xD8, 0xF4, 0xFF)
            if y == 11 and 4 <= x <= 9: return (0x32, 0x3E, 0x4C)
            if y in (8, 9) and x in (1, 2, 11, 12): return GIANT_SKIN[1]
        return skin(f, x, y, w, h)

    def chest(f, x, y, w, h):
        if f == "front":
            strap = x - y                                           # a strap from the shoulder, over a bare chest
            if 4 <= strap <= 7: return hide[0] if strap in (4, 7) else hide[1]
            if x < 4 or x > w - 5: return shaggy("top", x, y, w, h)
            if y in (9, 10) and 6 <= x <= 25 and x not in (15, 16): return GIANT_SKIN[1 if y == 9 else 0]
            if x in (15, 16) and y > 3: return GIANT_SKIN[1]
            if 11 <= x <= 20 and y < 9 and (x * 3 + y * 5) % 7 == 0: return hair[1]
            return skin(f, x, y, w, h)
        return shaggy("top", x, y, w, h)

    def belly(f, x, y, w, h):
        if f in ("top", "bottom"): return fur[0]
        if y >= h - 4:
            if f == "front" and 11 <= x <= 16: return IVORY[2 if y in (h - 3, h - 2) and 12 <= x <= 15 else 1]
            return hide[0] if y in (h - 4, h - 1) else IVORY[1] if x % 6 == 2 and y == h - 3 else hide[1]
        if f == "front" and 5 < x < w - 6: return GIANT_SKIN[0] if y == 6 and x in (13, 14) else skin(f, x, 0, w, h)
        return shaggy("top", x, y, w, h)

    def arm(f, x, y, w, h):
        if f == "bottom": return GIANT_SKIN[0]
        if f != "top" and h - 15 <= y < h - 6: return hide[0] if y in (h - 15, h - 7) or (x + y) % 5 == 0 else leather()    # bracers
        if f == "front" and y >= h - 4 and x % 3 == 2: return GIANT_SKIN[0]                                              # fingers
        if f != "top" and 12 <= y <= 13 and look != 1: return (0x3E, 0x58, 0x78) if (x + y) % 3 else GIANT_SKIN[1]     # a band painted on
        return skin(f, x, y, w, h)
    cube(0, 0, 14, 14, 14, face); cube(60, 0, 15, 16, 4, strand(hair)); cube(140, 0, 15, 3, 3, strand([hair[0], hair[0], hair[1]])); cube(140, 8, 4, 5, 3, skin)
    cube(100, 0, 14, 11, 4, lambda f, x, y, w, h: None if f not in ("top", "bottom") and y >= h - 2 and (x * 5) % 4 < 2 else (0x32, 0x3E, 0x4C) if f == "front" and y == 1 and 5 <= x <= 8 else strand(hair)(f, x, y, w, h))
    cube(160, 8, 2, 8, 2, lambda f, x, y, w, h: ICE[3 - min(2, y // 3)] if f not in ("top", "bottom") else ICE[1]); cube(190, 8, 3, 8, 3, ice)
    cube(170, 8, 4, 16, 4, lambda f, x, y, w, h: IVORY[1] if f not in ("top", "bottom") and y in (11, 12) else hair[(x + y) % 4 // 2 + rng.choice([0, 1]) * (y % 3 == 0)])
    cube(0, 30, 32, 20, 18, chest); cube(104, 30, 28, 14, 16, belly); cube(0, 70, 30, 11, 18, shaggy)
    cube(196, 30, 11, 34, 11, arm); cube(104, 62, 16, 9, 15, shaggy)
    cube(0, 100, 10, 24, 11, lambda f, x, y, w, h: leather()); cube(44, 100, 12, 11, 14, lambda f, x, y, w, h: hide[0] if f == "bottom" or f != "top" and y >= h - 2 else hide[1] if f != "top" and y > 3 and (x + y) % 6 == 0 else fur[(x * 3 + y // 2 + rng.choice([0, 1])) % 3])
    bark = [(0x3A, 0x2A, 0x1E), (0x4C, 0x38, 0x28), (0x60, 0x48, 0x34)]
    cube(100, 100, 4, 30, 4, lambda f, x, y, w, h: hide[1] if 2 <= y <= 9 and y % 2 else bark[(x + y // 5) % 3]); cube(120, 100, 12, 16, 12, lambda f, x, y, w, h: (0x50, 0x56, 0x5E) if f not in ("top", "bottom") and y in (3, 4, 11, 12) else bark[(x * 5 + y // 4) % 3])
    cube(170, 100, 14, 14, 14, ice)
    return sheet


def giant_eyes():
    """Lit up red while they're angry."""
    sheet = [[CLEAR] * 256 for _ in range(256)]
    for x in (2, 3, 4, 9, 10, 11): sheet[14 + 6][14 + x] = (0xFF, 0x50, 0x30) if x in (3, 4, 9, 10) else (0xB0, 0x18, 0x10)
    return sheet


# ---------------------------------------------------------------- the cold ones: Freeze, winter piglins, ice skeletons (FROSTHEIM.md)

def cubes(sheet):
    """Paints a box as the game unfolds it: paint(face, x, y, width, height) gives a colour, or None to leave it."""
    def cube(u, v, w, h, d, paint):
        for face, x0, y0, fw, fh in (("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("right", u, v + d, d, h), ("front", u + d, v + d, w, h), ("left", u + d + w, v + d, d, h), ("back", u + d + w + d, v + d, w, h)):
            for y in range(fh):
                for x in range(fw):
                    c = paint(face, x, y, fw, fh)
                    if c is not None: sheet[y0 + y][x0 + x] = c
    return cube


FROST = [(0x4E, 0x8C, 0xC8), (0x74, 0xB0, 0xE2), (0xA0, 0xD2, 0xF4), (0xD2, 0xEF, 0xFF), (0xF8, 0xFD, 0xFF)]
DEEP_ICE = (0x1E, 0x3E, 0x74)


def freeze_skin(rng):
    sheet = [[CLEAR] * 64 for _ in range(64)]
    cube = cubes(sheet)

    def head(f, x, y, w, h):
        if f == "top": return FROST[4 if (x + y * 3) % 5 else 3]
        if f == "bottom": return FROST[0]
        drip = 2 + (x * 5 + len(f)) % 3                             # frost running down from the top
        if y < drip: return FROST[4 if y < drip - 1 else 3]
        if f == "front":
            if y == 3 and x in (1, 6): return DEEP_ICE               # brows that slant in
            if y == 4 and x in (1, 2, 5, 6): return DEEP_ICE
            if y == 6 and 2 <= x <= 5: return DEEP_ICE if x in (2, 5) else FROST[0]
            if y == 7 and x in (3, 4): return DEEP_ICE
        return FROST[1 + ((x * 3 + y * 2 + rng.choice([0, 0, 1])) % 5 == 0) + (rng.random() < .25)]

    def shard(clear):
        def paint(f, x, y, w, h):
            n = 4 if x == 0 and f in ("front", "left") else 3 if f == "top" else 1 + (x + y // 2 + rng.choice([0, 0, 1])) % 3
            return (*FROST[n], clear if n < 4 else 250)
        return paint
    cube(0, 0, 8, 8, 8, head); cube(0, 16, 3, 8, 3, shard(225)); cube(12, 16, 2, 4, 2, shard(210)); cube(20, 16, 2, 4, 2, shard(235)); cube(28, 16, 1, 3, 1, shard(235))
    cube(32, 0, 4, 6, 4, shard(235)); cube(48, 0, 3, 6, 3, shard(225)); cube(0, 28, 2, 6, 2, shard(210))
    return sheet


def freeze_eyes():
    sheet = [[CLEAR] * 64 for _ in range(64)]
    for x in (1, 2, 5, 6): sheet[8 + 4][8 + x] = (0x9C, 0xF4, 0xFF) if x in (2, 5) else (0x3C, 0xA8, 0xF0)
    return sheet


PIG_FUR = [(0x8E, 0x96, 0xA0), (0xB4, 0xBC, 0xC4), (0xD6, 0xDC, 0xE2), (0xEE, 0xF2, 0xF5)]
PIG_SNOUT = [(0x8C, 0x76, 0x80), (0xB0, 0x98, 0xA0), (0xCC, 0xB6, 0xBC)]
PIG_COATS = {"guard": [(0x2A, 0x38, 0x50), (0x38, 0x4A, 0x68), (0x48, 0x5E, 0x82)], "captain": [(0x4A, 0x1C, 0x2A), (0x66, 0x26, 0x38), (0x82, 0x34, 0x48)], "dead": [(0x36, 0x3E, 0x46), (0x48, 0x52, 0x5C), (0x5A, 0x66, 0x72)]}
PIG_STEEL = [(0x6E, 0x7A, 0x86), (0x9A, 0xA8, 0xB4), (0xC8, 0xD4, 0xDC)]


def piglin_skin(rng, kind):
    """White and grey fur, frost on the tusks, and a dark coat with a fur collar. The dead one's worn to the bone, and iced over where it's hurt."""
    sheet = [[CLEAR] * 64 for _ in range(64)]
    cube = cubes(sheet)
    coat, dead, captain = PIG_COATS[kind], kind == "dead", kind == "captain"
    trim = [(0xC8, 0x9A, 0x2C), (0xF0, 0xCC, 0x58)] if captain else PIG_STEEL[1:]
    hurt = {(rng.randrange(64), rng.randrange(64)) for _ in range(40)} if dead else set()
    flesh = [(0x5E, 0x8C, 0x9C), (0x7C, 0xB0, 0xBE)]

    def fur(f, x, y, w, h):
        patch = (x * 3 + y * 5 + len(f) * 7) % 23 < 6                  # grey patches
        n = (1 if patch else 2) + rng.choice([0, 0, 0, 1]) - (f == "bottom")
        if dead:
            r = rng.random()
            if r < .10: return ICE[rng.choice([1, 2, 3])]
            if r < .26 or patch and r < .5: return flesh[rng.choice([0, 1])]
            n = max(0, n - 1)
        return PIG_FUR[n]

    def head(f, x, y, w, h):
        if f == "front":
            if y == 3 and x in (1, 2, 7, 8): return (0x1A, 0x24, 0x38) if x in (1, 8) else (0x6C, 0xD2, 0xF6)
            if y == 2 and x in (1, 2, 7, 8): return PIG_FUR[0]
            if dead and x >= 7 and y in (4, 5): return ICE[3] if x == 8 else ICE[1]
            if y >= 6 and x in (1, 8): return PIG_FUR[1]
        if f == "top" and 4 <= x <= 5: return PIG_FUR[3] if rng.random() < .7 else PIG_FUR[1]                # a crest
        return fur(f, x, y, w, h)

    def snout(f, x, y, w, h):
        if f == "front" and y == 1 and x in (0, 3): return (0x4A, 0x38, 0x42)
        if f == "front" and y == 3: return PIG_SNOUT[0]
        return PIG_SNOUT[2 if y == 0 or f == "top" else 1]
    tusk = lambda f, x, y, w, h: FROST[4] if y == 0 or f == "top" else FROST[2]
    ear = lambda f, x, y, w, h: PIG_SNOUT[1] if f in ("left", "right") and 1 <= x <= 2 and 1 <= y <= 3 and w == 4 else fur(f, x, y, w, h)

    def body(f, x, y, w, h):
        if f in ("top",) or y < 2: return PIG_FUR[2 + (x * 5 + y * 3 + rng.choice([0, 1])) % 2]                # the collar
        if y == 8: return trim[1] if f == "front" and x in (3, 4) else (0x3A, 0x2A, 0x20)
        if f == "front" and x in (3, 4) and y < 8: return trim[0 if y % 2 else 1] if x == 3 and y in (3, 5) else coat[0]
        if captain and f == "front" and y == 3 and x not in (3, 4): return trim[1]
        if y == h - 1: return PIG_FUR[1 + (x + y) % 2]
        if dead and rng.random() < .14: return fur(f, x, y, w, h)
        return coat[1 + ((x * 3 + y) % 7 == 0) - (rng.random() < .15)]

    def arm(f, x, y, w, h):
        if f == "top" or f != "bottom" and y < 5:
            if f != "top" and y == 4: return PIG_FUR[2 + x % 2]
            if captain and (f == "top" or y < 2): return trim[(x + y) % 2]
            return coat[1 + (rng.random() < .2)]
        if f != "bottom" and y in (8, 9): return PIG_STEEL[1 if y == 8 else 0] if not dead or rng.random() < .6 else fur(f, x, y, w, h)
        if f == "bottom" or y == h - 1: return PIG_SNOUT[0]
        return fur(f, x, y, w, h)

    def leg(f, x, y, w, h):
        if f == "bottom" or y >= h - 2 and f != "top": return (0x3A, 0x36, 0x3C) if y >= h - 1 or f == "bottom" else (0x52, 0x4E, 0x56)   # hooves
        if f == "top" or y < 4: return coat[0 if y == 3 else 1]
        return fur(f, x, y, w, h)
    cube(0, 0, 10, 8, 8, head); cube(31, 1, 4, 4, 1, snout); cube(2, 4, 1, 2, 1, tusk); cube(2, 0, 1, 2, 1, tusk); cube(51, 6, 1, 5, 4, ear); cube(39, 6, 1, 5, 4, ear)
    cube(16, 16, 8, 12, 4, body); cube(40, 16, 4, 12, 4, arm); cube(32, 48, 4, 12, 4, arm); cube(0, 16, 4, 12, 4, leg); cube(16, 48, 4, 12, 4, leg)
    return sheet


def ice_skeleton_skin(rng):
    sheet = [[CLEAR] * 64 for _ in range(32)]
    cube = cubes(sheet)
    clear = lambda n: (*FROST[n], (150, 165, 185, 210, 235)[n])

    def bone(f, x, y, w, h):
        return clear(4 if x == 0 and f == "front" else 1 + (x + y // 3 + rng.choice([0, 0, 1])) % 3)

    def head(f, x, y, w, h):
        if f == "front":
            if y in (3, 4) and x in (1, 2, 5, 6): return (*DEEP_ICE, 255)
            if y == 5 and x in (3, 4): return (*DEEP_ICE, 220)
            if y == 6 and 1 <= x <= 6: return (*DEEP_ICE, 230) if x % 2 else clear(4)
        if f == "top" or y == 0: return clear(4 if rng.random() < .6 else 3)
        return clear(2 if rng.random() < .6 else 3 if rng.random() < .6 else 1)

    def ribs(f, x, y, w, h):
        if f in ("top", "bottom"): return clear(2)
        if f in ("front", "back"):
            if x in (3, 4): return clear(4 if x == 3 else 2)
            if y < 8 and y % 2 == 0: return clear(3 if x % 3 else 2)
            if y >= 10: return clear(2)
            return None
        return clear(2) if y < 8 and y % 2 == 0 or y >= 10 else None
    cube(0, 0, 8, 8, 8, head); cube(16, 16, 8, 12, 4, ribs); cube(40, 16, 2, 12, 2, bone); cube(0, 16, 2, 12, 2, bone)
    return sheet


def ice_skeleton_eyes():
    sheet = [[CLEAR] * 64 for _ in range(32)]
    for x in (2, 5): sheet[8 + 4][8 + x] = (0x70, 0xE8, 0xFF)
    return sheet


# ---- the animals of the frozen sea, as PenguinModel.java and PinnipedModel.java unfold them

def sea_coat(rng, back, belly, spots=None, often=0.0):
    """Darker above and lighter below, each colour a little uneven. back and belly run dark to light."""
    def paint(f, x, y, w, h):
        if f == "top": low = 0
        elif f == "bottom": low = 1
        else: low = (y + .5) / h
        edge = low + rng.uniform(-.1, .1)
        pick = belly if edge > .68 else back
        if spots and edge <= .8 and rng.random() < often: return spots
        return pick[min(len(pick) - 1, int(rng.random() ** 1.3 * len(pick)))]
    return paint


def penguin_skin(rng, young):
    black = [(0x1C, 0x20, 0x2C), (0x26, 0x2C, 0x3A), (0x32, 0x3A, 0x4A)] if not young else [(0x8A, 0x8E, 0x98), (0x9A, 0x9E, 0xA8), (0x7A, 0x7E, 0x88)]
    white = [(0xF2, 0xF4, 0xF6), (0xE4, 0xE8, 0xEC), (0xFC, 0xFC, 0xFC)] if not young else [(0xC8, 0xCC, 0xD4), (0xBA, 0xBE, 0xC8), (0xD4, 0xD8, 0xDE)]
    gold, orange = (0xF6, 0xC0, 0x3A), (0xF0, 0x8A, 0x24)
    sheet = [[CLEAR] * 64 for _ in range(32)]; cube = cubes(sheet); any_ = lambda c: c[rng.randrange(3)]

    def body(f, x, y, w, h):
        if f == "front" and 1 <= x <= w - 2 and y < h - (x in (1, w - 2)): return gold if y == 0 and not young else any_(white)
        return any_(white) if f == "bottom" else any_(black)

    def head(f, x, y, w, h):
        if f == "front":
            if y == 2 and x in (1, w - 2): return (0x0A, 0x0A, 0x10) if young else (0xF4, 0xF4, 0xF4)
            if young and 1 <= y <= 3: return any_(white)
            if y == h - 1 and 1 <= x <= w - 2: return gold if not young else any_(white)
        if f in ("left", "right") and not young and y in (2, 3) and 2 <= x <= 3: return gold if y == 2 else orange
        return any_(black)
    cube(0, 0, 8, 9, 6, body); cube(28, 0, 6, 5, 6, head); cube(52, 0, 2, 1, 3, lambda f, *a: (0x30, 0x30, 0x38) if f == "top" else orange if not young else (0x44, 0x44, 0x4C))
    cube(0, 15, 1, 7, 4, lambda f, x, y, w, h: any_(white) if f == "right" and 0 < x < w - 1 and y < h - 1 else any_(black)); cube(10, 15, 3, 1, 5, lambda f, x, y, w, h: (0x3A, 0x34, 0x36) if (x + y) % 3 else (0x50, 0x48, 0x48)); cube(26, 15, 4, 1, 3, lambda *a: any_(black))
    return sheet


PINNIPEDS = {  # back, belly, spots and how often
    "seal": ([(0x8E, 0x98, 0xA6), (0x9E, 0xA8, 0xB4), (0x7E, 0x88, 0x98)], [(0xD2, 0xD8, 0xDE), (0xC4, 0xCC, 0xD4)], (0x4C, 0x54, 0x62), .13),
    "seal_young": ([(0xF6, 0xF6, 0xF2), (0xEA, 0xEC, 0xEA), (0xFE, 0xFE, 0xFC)], [(0xFE, 0xFE, 0xFC), (0xF0, 0xF2, 0xF0)], None, 0),
    "sea_lion": ([(0x6A, 0x44, 0x2A), (0x78, 0x50, 0x32), (0x5C, 0x3A, 0x24)], [(0xA6, 0x7C, 0x52), (0x96, 0x6E, 0x48)], None, 0),
    "sea_lion_young": ([(0x42, 0x2E, 0x22), (0x4E, 0x38, 0x2A), (0x38, 0x26, 0x1C)], [(0x6A, 0x4E, 0x3A), (0x5E, 0x44, 0x32)], None, 0),
    "walrus": ([(0xA0, 0x6C, 0x52), (0xAE, 0x7A, 0x5E), (0x90, 0x5E, 0x46)], [(0xC4, 0x94, 0x78), (0xB6, 0x86, 0x6A)], (0x82, 0x54, 0x40), .07),
    "walrus_young": ([(0x6E, 0x4E, 0x40), (0x7C, 0x5A, 0x4A), (0x62, 0x44, 0x38)], [(0x94, 0x70, 0x5C), (0x86, 0x64, 0x52)], None, 0)}


def pinniped_skin(rng, name):
    back, belly, spots, often = PINNIPEDS[name]
    walrus, young = name.startswith("walrus"), name.endswith("young")
    coat = sea_coat(rng, back, belly, spots, often); dark = tuple(int(c * .55) for c in back[-1]); eye, shine, nose = (0x12, 0x10, 0x14), (0xF4, 0xF4, 0xF4), (0x24, 0x20, 0x26)
    sheet = [[CLEAR] * (128 if walrus else 64) for _ in range(64)]; cube = cubes(sheet)

    def head(f, x, y, w, h):
        ey, near, far = (3, 1, w - 2) if walrus else (2, 0, w - 1)
        if f == "front" and y in (ey, ey + 1) and x in (near, far) and (not walrus or y == ey): return shine if y == ey and not walrus else eye
        if f in ("left", "right") and y in (ey, ey + 1) and (x == (0 if f == "left" else w - 1)) and not walrus: return eye
        return coat(f, x, y, w, max(h, 9))

    def snout(f, x, y, w, h):
        if f == "front" and y == 0 and w // 2 - 1 <= x <= w // 2 - (w % 2 == 0): return nose
        if f == "front" and y == 1 and (x in (w // 2 - 1, w // 2) if w % 2 == 0 else x == w // 2): return dark
        if walrus and f in ("front", "left", "right") and (x + y) % 2 and y > 0: return (0xE8, 0xDA, 0xC2)       # whiskers
        if f == "front" and y == h - 1: return belly[0]
        return belly[rng.randrange(2)]

    def flipper(f, x, y, w, h):
        if f in ("top", "bottom") and (x == w - 1 or (w < 5 and y == 0)): return dark if (x + y) % 2 else back[-1]
        return back[rng.randrange(3)] if rng.random() < .5 else tuple(int(c * .8) for c in back[0])
    if walrus:
        cube(0, 0, 16, 14, 18, lambda f, x, y, w, h: tuple(int(c * .86) for c in back[0]) if f in ("left", "right") and (x * 5 + y * 2) % 17 == 0 or f == "front" and y == 4 else coat(f, x, y, w, h))   # folds
        cube(0, 32, 12, 10, 10, coat); cube(44, 32, 4, 1, 7, flipper); cube(68, 0, 10, 9, 8, head); cube(68, 17, 9, 5, 3, snout); cube(44, 40, 9, 2, 6, flipper)
        cube(92, 17, 1, 6, 1, lambda f, x, y, w, h: None if young and y > 1 and f not in ("top", "bottom") or young and f == "bottom" else (0xF6, 0xEE, 0xDA) if y < 4 else (0xE4, 0xD6, 0xB6))
    else:
        cube(0, 0, 9, 7, 12, coat); cube(0, 19, 7, 6, 8, coat); cube(0, 33, 3, 1, 6, flipper); cube(30, 19, 6, 6, 7, head); cube(18, 33, 4, 3, 2, snout)
        cube(30, 33, 1, 1, 2, lambda *a: dark); cube(0, 42, 5, 8, 5, coat); cube(36, 36, 6, 1, 4, flipper)
    return sheet


def snow_cat_skin(rng, tiger):
    """SnowCatModel's: smoky rosettes for the leopard, stripes for the tiger."""
    base = [(0xE8, 0xE6, 0xE0), (0xDC, 0xDA, 0xD4), (0xF2, 0xF1, 0xEC)] if not tiger else [(0xF4, 0xF2, 0xEC), (0xE8, 0xE4, 0xDC), (0xFC, 0xFB, 0xF8)]
    white, mark, pale = (0xFC, 0xFC, 0xFA), (0x7C, 0x78, 0x78) if not tiger else (0x2E, 0x2C, 0x30), (0xB4, 0xB0, 0xA8)
    eye, nose = (0x8E, 0xC0, 0xB0) if not tiger else (0x5A, 0xA8, 0xE0), (0xD0, 0x8C, 0x88)
    sheet = [[CLEAR] * 64 for _ in range(48)]; cube = cubes(sheet); any_ = lambda: base[rng.randrange(3)]

    def coat(f, x, y, w, h):
        if f == "bottom": return white
        if f in ("left", "right") and y >= h - 2 and w > 4: return white
        if tiger:
            if f == "top": return mark if y % 3 == 0 and (x < w // 2 - 1 or x > w // 2) and (x + y) % 7 else any_()
            if f in ("left", "right"): return mark if (x + (y // 3)) % 3 == 0 and y < h - 2 - (x * 5) % 3 else any_()
            return any_()
        # Rings with paler fur inside them.
        cx, cy = (x + (y // 3) % 2 * 2) % 4, y % 3
        ring = (cx, cy) in ((0, 0), (1, 0), (2, 1), (0, 2)) and (x * 7 + y * 3) % 5
        return (mark if (x + y) % 2 else (0x94, 0x90, 0x8E)) if ring else (0xCC, 0xC8, 0xC0) if (cx, cy) == (1, 1) else any_()

    def head(f, x, y, w, h):
        if f == "front":
            if y == 2 and x in (1, 5): return eye
            if y == 2 and x in (0, 6) or y == 1 and x in (1, 5): return mark
            if y == 0: return mark if x in ((1, 3, 5) if tiger else (2, 4)) else any_()
            return white if y >= 3 else any_()
        if f == "top": return mark if ((y % 2 == 0 and x != 3 and (x + y) % 3) if tiger else (x * 3 + y * 5) % 7 == 0) else any_()
        if f in ("left", "right") and tiger: return mark if y % 2 and (x + y) % 4 else white if y > 3 else any_()
        return white if f == "bottom" or y > 3 else mark if (x * 3 + y * 5) % 7 == 0 else any_()

    def muzzle(f, x, y, w, h):
        if y == 0 and x in (1, 2) and f == "front" or f == "top" and y == h - 1 and x in (1, 2): return nose
        if f == "front" and y == 1 and x in (1, 2): return pale
        return mark if f in ("left", "right") and y == 1 and x == 1 else white

    def tail(f, x, y, w, h):
        n = x if f in ("left", "right") else y if f in ("top", "bottom") else 0
        return mark if n % 3 == 0 and f != "bottom" else any_()
    leg = lambda f, x, y, w, h: white if f == "bottom" else mark if (y % 3 == 1 and x != 1 if tiger else (x * 2 + y * 3) % 7 == 0) and y < h - 2 else any_()
    cube(0, 0, 8, 9, 8, coat); cube(0, 17, 7, 7, 9, coat); cube(32, 0, 7, 6, 6, head); cube(32, 12, 4, 3, 3, muzzle); cube(46, 12, 2, 2, 1, lambda f, x, y, w, h: pale if f == "front" else mark)
    cube(32, 18, 2, 2, 8, tail); cube(32, 28, 3, 3, 7, lambda f, x, y, w, h: mark if f == ("back" if not tiger else "front") else tail(f, x, y, w, h))
    cube(0, 33, 3, 10, 3, leg); cube(12, 33, 4, 2, 4, lambda f, x, y, w, h: pale if f == "front" and y == 1 and x in (1, 2) else white)
    return sheet


def yeti_skin(rng, asleep):
    """YetiModel's: shaggy white over blue-grey skin."""
    fur = [(0xC4, 0xD2, 0xDE), (0xDA, 0xE4, 0xEC), (0xEC, 0xF2, 0xF6), (0xFA, 0xFC, 0xFD)]; skin = [(0x6C, 0x86, 0xA4), (0x7C, 0x98, 0xB4), (0x5C, 0x74, 0x92)]; dark, eye, claw = (0x26, 0x30, 0x44), (0xFF, 0xC8, 0x3C), (0x3A, 0x42, 0x52)
    sheet = [[CLEAR] * 128 for _ in range(128)]; cube = cubes(sheet); hide = lambda: skin[rng.randrange(3)]; seed = {}

    def shag(f, x, y, w, h):
        """Long locks: each column its own lengths, light at the root and blue-grey at the tip."""
        if f == "bottom": return fur[0]
        if f == "top": return fur[2 + (rng.random() < .5)]
        long_, start = seed.setdefault((f, x, w, h), (rng.randrange(4, 7), rng.randrange(6)))
        t = ((y + start) % long_) / long_
        return fur[3 if t < .3 else 2 if t < .6 else 1 if t < .85 else 0]

    def belly(f, x, y, w, h):
        return shag(f, x, y, w, h) if f != "front" or not (4 <= x < w - 4 and 1 <= y < h - 2) or (x + y * 2) % 5 == 0 and x in (4, w - 5) else hide()

    def head(f, x, y, w, h):
        if f == "front" and y >= 3 - (x in (0, w - 1)) and 1 <= x <= w - 2:
            if y == 4 and x in (2, 3, 8, 9): return dark if asleep else eye if x in (3, 8) else (0xFF, 0xF0, 0xC0)
            if y == 3 and x in (2, 3, 8, 9): return dark
            if y == 6 and x in (5, 6): return dark
            if y == 9: return (0xF6, 0xF2, 0xE4) if x % 2 else dark
            return hide()
        return shag(f, x, y, w, h)

    def jaw(f, x, y, w, h):
        if f == "top": return (0x8A, 0x3C, 0x48) if y > 1 else (0xF6, 0xF2, 0xE4) if x % 2 else dark
        if f == "front": return hide() if y < 2 else shag(f, x, y, w, h)
        return shag(f, x, y, w, h)

    def fore(f, x, y, w, h): return shag(f, x, y, w, h)
    hand = lambda f, x, y, w, h: claw if f != "top" and y >= h - 2 and f != "bottom" and x % 2 == 0 else hide()
    cube(0, 0, 24, 16, 15, shag); cube(0, 31, 20, 11, 13, belly); cube(0, 55, 18, 8, 9, shag); cube(78, 0, 12, 10, 11, head); cube(66, 31, 13, 3, 3, shag); cube(66, 37, 10, 4, 8, jaw); cube(98, 31, 1, 2, 1, lambda *a: (0xFA, 0xF6, 0xE8))
    cube(0, 72, 8, 16, 9, shag); cube(34, 72, 9, 15, 10, fore); cube(72, 72, 8, 5, 8, hand); cube(0, 100, 9, 13, 9, shag); cube(36, 100, 9, 3, 5, lambda f, x, y, w, h: claw if f == "front" and x % 2 == 0 and y else hide())
    cube(72, 100, 12, 12, 12, lambda *a: fur[1 + rng.randrange(3)])
    return sheet


def wild_egg_icons():
    """Their faces."""
    out = {}
    cat = ["", "..mm........mm..", ".mpbm......mbpm.", ".mpbbbmbbmbbbpm.", "..bbmbbmmbbmbb..", "..bmbbbbbbbbmb..", "..bbbbbbbbbbbb..", "..bmeebbbbeemb..", "..bbembbbbmebb..", "..mbbbwnnwbbbm..", "...bbwwnnwwbb...", "...mwwwddwwwm...", "....wwdwwdww....", ".....wwwwww.....", "", ""]
    for name, ink in (("snow_leopard", {"b": (0xE2, 0xE0, 0xDA), "m": (0x5A, 0x5A, 0x62), "e": (0x7E, 0xC0, 0xAC), "p": (0xB4, 0xB0, 0xA8)}), ("snow_tiger", {"b": (0xF4, 0xF2, 0xEC), "m": (0x2E, 0x2C, 0x30), "e": (0x4A, 0xA0, 0xE0), "p": (0xD0, 0xA0, 0x9C)})):
        rows = cat if name == "snow_leopard" else [r.replace("bbmbbmmbbmbb", "mmbbmmmmbbmm").replace("bmbbbbbbbbmb", "bmmbbmmbbmmb").replace("bbembbbbmebb", "mmembbbbmemm") for r in cat]
        ink = {**ink, "w": (0xFC, 0xFC, 0xFA), "n": (0xD0, 0x8C, 0x88), "d": (0x8A, 0x84, 0x80)}
        out[name] = [[ink.get(c, CLEAR) for c in row.ljust(16, ".")[:16]] for row in rows]
    rows = ["....ffFffFff....", "...fFfffffFfff..", "..ffffFffffFff..", ".fFfffffffffffF.", ".ffsdddssdddsff.", ".fFsseesseessff.", ".ffssessssesSff.", ".fFsssSddSsssff.", ".ffSssssssssSFf.", ".fFfdtdtdtdtfff.", "..ffdrrrrrrdff..", "..fFdtdrrdtdfF..", "..fffsssssssff..", "...fFffffFfff...", "....ffFfffFf....", "......f.ff......"]
    ink = {"f": (0xEC, 0xF2, 0xF6), "F": (0xC4, 0xD2, 0xDE), "s": (0x7C, 0x98, 0xB4), "S": (0x5C, 0x74, 0x92), "d": (0x26, 0x30, 0x44), "e": (0xFF, 0xC8, 0x3C), "t": (0xFA, 0xF6, 0xE8), "r": (0x8A, 0x3C, 0x48)}
    out["yeti"] = [[ink.get(c, CLEAR) for c in row] for row in rows]
    return out


def sea_egg_icons():
    """Each one's face."""
    out = {}
    for name, rows, ink in (
        ("penguin", ["", ".....kkkkkk.....", "....kkkkkkkk....", "...kkkkkkkkkk...", "...kWekkkkWek...", "...kkkkookkkk...", "...gkkooookkg...", "...ggkkookkgg...", "...kggWWWWggk...", "..kkWWWWWWWWkk..", "..kkWWWWWWWWkk..", "..kkWWWWWWWWkk..", "..k.kWWWWWWk.k..", "....kkWWWWkk....", "....ooo..ooo....", ""],
         {"k": (0x26, 0x2C, 0x3A), "W": (0xF2, 0xF4, 0xF6), "e": (0x0A, 0x0A, 0x10), "o": (0xF0, 0x8A, 0x24), "g": (0xF6, 0xC0, 0x3A)}),
        ("seal", ["", "", "....bbBbbb......", "...bBbbbbBbb....", "..bbbbbBbbbbb...", "..bbeebbbeebb...", "..bBeWbbbeWbB...", "..bbeebbbeebb...", "..blllnnnlllb...", "..bllllnllllb...", "...lwlldllwl....", "....lllllll.....", "...bbllllbbb....", "..bbBbbbbbBbb...", "", ""],
         {"b": (0x9E, 0xA8, 0xB4), "B": (0x5C, 0x64, 0x72), "e": (0x12, 0x10, 0x14), "W": (0xF4, 0xF4, 0xF4), "l": (0xD2, 0xD8, 0xDE), "n": (0x24, 0x20, 0x26), "d": (0x6A, 0x70, 0x7A), "w": (0x8A, 0x90, 0x9A)}),
        ("sea_lion", ["", "....bbbbbb......", "...bbbbbbbb.....", "..Bbbbbbbbbb....", ".BBbbbeebbbbb...", "..bbbbeWbbbllnn.", "..bbbbbbbblllln.", "..bbbbbbbbllddl.", "..Bbbbbbblllll..", "..BBbbbbbbll....", "...Bbbbbbb......", "...Bbbbbbb......", "..BBbbbbbbb.....", "..BBbbbbbbbb....", ".BBBbbbbbbbb....", ""],
         {"b": (0x78, 0x50, 0x32), "B": (0x5C, 0x3A, 0x24), "e": (0x12, 0x10, 0x14), "W": (0xF4, 0xF4, 0xF4), "l": (0xA6, 0x7C, 0x52), "n": (0x24, 0x20, 0x26), "d": (0x42, 0x2E, 0x22)}),
        ("walrus", ["", "....bbbbbbbb....", "...bbbbbbbbbb...", "..bbbbbbbbbbbb..", "..bbebbbbbbebb..", "..bbbbbbbbbbbb..", "..bblllnnlllbb..", "..blwlwllwlwlb..", "..bwlwlwwlwlwb..", "..bllwlddlwllb..", "...bTTllllTTb...", "..bbTTbbbbTTbb..", "..bbTtbbbbTtbb..", "...bTtbbbbTtb...", "....t......t....", ""],
         {"b": (0xA0, 0x6C, 0x52), "e": (0x12, 0x10, 0x14), "l": (0xC4, 0x94, 0x78), "n": (0x24, 0x20, 0x26), "w": (0xE8, 0xDA, 0xC2), "d": (0x6A, 0x40, 0x30), "T": (0xF6, 0xEE, 0xDA), "t": (0xE0, 0xD0, 0xAE)})):
        out[name] = [[ink.get(c, CLEAR) for c in row.ljust(16, ".")[:16]] for row in rows]
    return out


# Gingerbread men, 64 x 64, as GingerbreadManModel.java unfolds it. Each was iced by somebody: (icing, buttons, a cheek or bow, in a skirt).
GINGER_MEN = [(PIPED, [(0xD4, 0x24, 0x2A), (0x4E, 0xA6, 0x3A)], (0xD4, 0x24, 0x2A), False), ((0xF4, 0x8A, 0xB4), [(0xF4, 0xD2, 0x3C), (0xF4, 0x8A, 0xB4)], (0xF4, 0x8A, 0xB4), True),
              ((0x8E, 0xE0, 0x6A), [(0xFA, 0xF6, 0xF0), (0xD4, 0x24, 0x2A)], (0x4E, 0xA6, 0x3A), False), ((0x8C, 0xCC, 0xF4), [(0x8A, 0x4A, 0xC8), (0xF4, 0xD2, 0x3C)], (0x4A, 0x8A, 0xD8), True)]


def ginger_man_skin(rng, n, awake):
    icing, buttons, trim, skirt = GINGER_MEN[n]
    shade = tuple(int(c * .84) for c in icing)
    sheet = [[CLEAR] * 64 for _ in range(64)]
    cube = cubes(sheet)
    dark = (0x3A, 0x1C, 0x0E)

    def bread(f, x, y, w, h):
        if f in ("left", "right", "top", "bottom"): return GINGER[1 if rng.random() < .75 else 0]           # baked darker round the edge
        edge = x in (0, w - 1) or y in (0, h - 1)
        return GINGER[1 if edge and rng.random() < .5 else 2 if rng.random() < .45 else 3 if rng.random() < .85 else 4 if rng.random() < .6 else 1]

    def head(f, x, y, w, h):
        if f == "front":
            if awake:                                                # a scowl, and a mouth like a jack-o'-lantern's
                if (x, y) in ((1, 2), (2, 3), (5, 3), (6, 2)): return icing
                if (x, y) in ((1, 4), (2, 4), (5, 4), (6, 4)): return (0xE8, 0x1C, 0x14) if x in (2, 5) else dark
                if y == 7 and 1 <= x <= 6: return dark if x % 2 else icing
                if y == 6 and x in (2, 3, 4, 5) or y == 8 and x in (1, 6): return dark
            else:
                if (x, y) in ((1, 3), (2, 3), (1, 4), (2, 4), (5, 3), (6, 3), (5, 4), (6, 4)): return dark if (x, y) not in ((2, 3), (6, 3)) else PIPED
                if (x, y) in ((1, 6), (6, 6), (2, 7), (3, 8), (4, 8), (5, 7)): return icing if y > 6 else trim
            if y == 0 or y == 1 and x in (0, 2, 4, 5, 7): return icing if (x + y) % 3 else shade        # a curl of icing for hair
        if f == "back" and y == 1: return icing if x % 2 else shade
        return bread(f, x, y, w, h)

    def sides(f, x, y, w, h):
        return bread(f, x, y, w, h)

    def body(f, x, y, w, h):
        if f == "front":
            if y == 0 and 2 <= x <= 7: return trim if x not in (4, 5) else icing
            if y == 1 and x in (2, 3, 6, 7): return trim
        if skirt and f != "top" and f != "bottom":
            if y == h - 1: return icing if x % 2 else shade
            if y == h - 2 and x % 2 == 0 or y == h - 5 and x % 3 == 0 and f in ("front", "back"): return icing
        elif f in ("front", "back") and y == h - 2: return icing if x % 3 else shade
        return bread(f, x, y, w, h)

    def limb(f, x, y, w, h):
        if f in ("front", "back") and y == h - 3 + x % 2 or f in ("left", "right") and y == h - 3: return icing          # a wavy cuff
        return bread(f, x, y, w, h)
    cube(0, 0, 8, 10, 4, head); cube(24, 0, 12, 6, 4, sides); cube(0, 14, 10, 12, 4, body); cube(28, 14, 4, 11, 4, limb); cube(44, 14, 5, 10, 4, limb)
    for i, c in enumerate(buttons):
        cube(i * 8, 32, 2, 2, 1, lambda f, x, y, w, h, c=c: tuple(min(255, v + 40) for v in c) if (x, y) == (0, 0) and f == "front" else c if f == "front" else tuple(int(v * .8) for v in c))
    return sheet


def ginger_man_egg():
    return ginger_art(["", ".....bbbbbb.....", "....bWeWeWdb....", "...bdddddddcb...", "...bWWddddWWb...", "...bdKWddWKdb...", "...bdKRddRKdb...", "...bcddddddcb...", "...bddKKKKddb...", "...bdKWKWKWdb...",
                       "...bdWKWKWKdb...", "....bddddddb....", ".....bbbbbb.....", "", "", ""])


def frost_icons():
    ink = {"a": DEEP_ICE, **{str(i): c for i, c in enumerate(FROST)}, "f": PIG_FUR[0], "F": PIG_FUR[2], "W": PIG_FUR[3], "s": PIG_SNOUT[0], "S": PIG_SNOUT[1], "c": PIG_COATS["guard"][1], "C": PIG_COATS["guard"][0],
           "d": PIG_COATS["dead"][0], "D": PIG_COATS["dead"][1], "g": (0x5E, 0x8C, 0x9C), "G": (0x7C, 0xB0, 0xBE), "k": (0x1A, 0x24, 0x38), "e": (0x6C, 0xD2, 0xF6)}
    pictures = {
        "freeze_rod": ["", ".............44.", "............4230", "...........42310", "..........42310.", ".........42310..", "........42310...", ".......42310....", "......42310.....", ".....42310......", "....42310.......", "...42310........", "..42310.........", ".42310..........", ".3210...........", "..00............"],
        "frost_powder": ["", "", "", "........4.......", ".....4..........", "..........4.....", ".......34.......", "......4323......", ".4...343234..4..", ".....323432.....", "...2343234231...", "..234323432321..", "..123432343210..", "...0123210110...", "", ""],
        "ice_shard": ["", "", "...........44...", ".........4432...", "........44321...", ".......44321....", "......443321....", ".....4433210....", ".....433210.....", "....4332210.....", "....432210......", "...4322 10......".replace(" ", ""), "...32210........", "...2110.........", "...10..........."],
        "frost_charge": ["", "......0110......", "....01234310....", "...0234443210...", "..013443223210..", "..124432112320..", ".0244321a123210.", ".13432a11a12310.", ".12321a11a12310.", ".0123211a123210.", "..012321123210..", "..001232232100..", "...0012222100...", "....00111100....", "......0000......", ""],
        "freeze_spawn_egg": ["....4...4...4...", "....4.4.4.4.4...", "....343343343...", "...34444444443..", "...34343443433..", "...2aa22222aa2..", "...1ea12221ae1..", "...122222222 1..".replace(" ", "2"), "...1122aaa2211..", ".4..11222 211..4".replace(" ", "2"), ".3....1221....3.", ".2..4..32..4..2.", "....3..21..3....", "....2..2...2....", ".......1........", ""],
        "winter_piglin_spawn_egg": ["", "...fFWWWWWFf....", "..fFWWFWWFWFf...", "..FWWWWWWWWWF...", "fFFffFWWWFffFFf.", "FsFkeWWWWWekFsF.", "FsFWWWSSSWWWFsF.", "fsFWWSSSSSWWFsf.", ".fFWWSkSkSWWFf..", "..F4WSSSSSW4F...", "..F3WsssssW3F...", "..fFWWWWWWWFf...", "..WFWFWFWFWFW...", "..CccccccccccC..".replace("ccccccccccC", "cccccccccC."), "...CcccccccC....", ""],
        "winter_zombie_piglin_spawn_egg": ["", "...fFFgFFFFf....", "..fFFFFFgGFFf...", "..FFgFFFFFFFF...", "fFFffFFFFffFFf..", "FsFkeFFF43ekFsF.", "FsFFgFSSS43FFsF.", "fsgGFSSSSS3FFsf.", ".fFGFSkSkSFFFf..", "..F4FSSSSSF4F...", "..g3FsssssF3F...", "..fgFFgGFFFFf...", "..FfFf4FfFfFf...", "..dDDDD3DDDDd...", "...dDDDDDDDd....", ""],
        "ice_skeleton_spawn_egg": ["", "...344444443....", "..34444444443...", "..32343443232...", "..2aaa232aaa2...", "..2aea222aea2...", "..23332a23332...", "...222aaa222....", "...2a4a4a4a2....", "....3232323.....", ".......3........", "...33234323 3...".replace(" ", "3"), ".......2........", "....3323323.....", ".......2........", ""]}
    return {name: [[ink.get(c, CLEAR) for c in row.ljust(16, ".")[:16]] for row in rows] for name, rows in pictures.items()}


def crystal_bow_icons():
    """At rest and in three stages of being drawn: slim limbs of cut ice with a shard or two, a dark grip with a gem, and an ordinary arrow.

    Each picture is the top limb; the other is the same one turned over the diagonal.
    """
    limbs = {
        "": [".......4........", "........3..1111.", "........13143325", "......111432aaaa", "....1b1432aa....", ".....4ba........", "......a........."],
        "_pulling_0": ["", "........4.......", ".........3.1111.", "........13143325", "......1143 2aaaa".replace(" ", ""), "......b432a.....", "......ca........"],
        "_pulling_1": ["", "........4.......", ".........3..111.", "........13114325", "......1143322aa.", "......b432aaa...", "......ca........"],
        "_pulling_2": ["", "........4.......", ".........3......", "......1113111115", "......b43433322a", "......cbaaaaaaa.", "......a........."],
    }
    ends = {"": (13, 4, None), "_pulling_0": (14, 5, 10), "_pulling_1": (14, 5, 11), "_pulling_2": (14, 5, 12)}
    ink = {"a": (0x1B, 0x3A, 0x6E), "b": (0x2C, 0x5C, 0x9C), "c": (0x14, 0x26, 0x4C), "1": (0x5C, 0x9C, 0xD4), "2": (0x8C, 0xC4, 0xEC), "3": (0xBC, 0xE4, 0xFA), "4": (0xF8, 0xFD, 0xFF), "5": (0xE4, 0xF6, 0xFF)}
    out = {}

    def line(px, a, b, c):
        n = max(abs(b[0] - a[0]), abs(b[1] - a[1]))
        for i in range(n + 1): px[int(a[1] + (b[1] - a[1]) * i / n + 0.5)][int(a[0] + (b[0] - a[0]) * i / n + 0.5)] = c
    for n, rows in limbs.items():
        px = [[CLEAR] * 16 for _ in range(16)]; ex, ey, nock = ends[n]; string = (0xA8, 0xD8, 0xF0)
        if nock is None: line(px, (ex, ey), (ey, ex), string)
        else:
            line(px, (ex, ey), (nock, nock), string)
            for y in range(16):
                for x in range(y + 1, 16):
                    if px[y][x] != CLEAR: px[x][y] = px[y][x]
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if c in ink and x >= y: px[y][x] = px[x][y] = ink[c]
        if nock is not None:
            tip = nock - 9
            for i in range(2, 9):
                px[tip + i][tip + i] = (0x89, 0x67, 0x27)
                px[tip + i][tip + i - 1] = (0x49, 0x36, 0x15)
            px[tip][tip] = (0xFF, 0xFF, 0xFF); px[tip + 1][tip + 1] = (0xD8, 0xD8, 0xD8)
            px[tip + 1][tip] = px[tip][tip + 1] = (0xB1, 0xB1, 0xB1); px[tip + 2][tip + 1] = (0x49, 0x36, 0x15)
            for x, y in ((nock - 1, nock - 2), (nock - 2, nock - 1)): px[y][x] = (0xE8, 0xE8, 0xE8)
            px[nock][nock] = string
        out["crystal_bow" + n] = px
    return out


def reindeer_egg_icon():
    ink = {"b": ANTLER[1], "B": COATS[0][1], "L": COATS[0][3], "D": COATS[0][0], "K": (0x14, 0x0E, 0x0C), "R": (0xF0, 0x28, 0x20), "r": (0xFF, 0x8A, 0x80)}
    rows = ["", "..b.b.....b.b...", "..bb.b...b.bb...", "...bbb...bbb....", ".....bbBbb......", "....BBBBBBB.....", "..DBBBBBBBBBD...", "...BKBBBBBKB....", "...BBBBBBBBB....", "....BLLLLLB.....", "....LLrRRLL.....", "....LLRRRLL.....", ".....LLLLL......", "......LLL.......", "", ""]
    return [[ink.get(c, CLEAR) for c in row.ljust(16, ".")] for row in rows]


def giant_egg_icon():
    ink = {"s": GIANT_SKIN[1], "S": GIANT_SKIN[3], "h": GIANT_HAIR[0][1], "H": GIANT_HAIR[0][2], "K": (0x1C, 0x28, 0x34), "i": ICE[1], "I": ICE[3], "f": GIANT_FUR[0][1], "F": GIANT_FUR[0][0]}
    rows = ["", "....hHHHHHh.....", "...hHHHHHHHh....", "...hSSSSSSSh....", "...HhhhShhhH....", "...SKKSSSKKS....", "...SSSSsSSSS....", "...SShHHHhSS....", "..fHHHHHHHHHf...", ".ffHHhKKKhHHff..", "fFfhHHHHHHHhfFf.", "fff.HhHHHhH.fff.", ".....IhHhI......", ".....i.I.i......", ".......i........", ""]
    return [[ink.get(c, CLEAR) for c in row.ljust(16, ".")] for row in rows]


def elf_egg_icon():
    return witch_art(["", ".......YY.......", "......RRR.......", ".....RRRRR......", "....RRRRRRR.....", "...WWWWWWWWW....", "..SWWWWWWWWWS...", ".SSSSSSSSSSSSS..", "..SSGSSSSGSSS...", "...SSSSSSSSS....", "...SSSRRSSSS....", "....SSSSSSS.....", ".....SSSSS......", "", "", ""])


WITCH_INK = {**GINGER_INK, "P": PLUM[2], "p": PLUM[1], "Y": (0xFF, 0xD8, 0x4A), "R": (0xD4, 0x24, 0x2A), "S": WITCH_SKIN[2], "s": WITCH_SKIN[0], "M": (0xE4, 0xD2, 0xAC),
             "m": (0xC8, 0xB0, 0x86), "n": (0x8E, 0x74, 0x4E), "G": (0x3C, 0x8C, 0x3C)}


def witch_art(rows, size=16):
    return [[WITCH_INK.get(ch, CLEAR) for ch in row.ljust(size, ".")] for row in (rows + [""] * size)[:size]]


def witch_hat_icon():
    return witch_art(["", ".........bbb....", "........bdeeb...", ".......bddbbb...", ".......bdcb.....", "......bddcb.....", "......bddccb....", ".....bdddccb....",
                      ".....WRRWWRR....", "....bRWYYRWRb...", "....bddddddcb...", ".WWWWWWWWWWWWWW.", "WddddddddddddddW", ".WWdWWdWWdWWdWW.", "..W..W..W..W..W.", ""])


def ginger_map_icon():
    return witch_art(["", "nnnnnnnnnnnnnnn.", "nMMMMMMMMMMMMmn.", "nMmMMMMWMMMMMMn.", "nMMMMMWdWMMmMMn.", "nMMMMWdddWMMMMn.", "nMMMWdddddWMMMn.", "nMMMMbdRdbMMMMn.",
                      "nmMMMbdRdbMMMmn.", "nMMMMMcMMMMMMMn.", "nMMMMMMcMMMMMMn.", "nMmMMcMMMMMmMMn.", "nMMMMMMcMMMMMMn.", "nmMMMMMMMMMMmMn.", "nnnnnnnnnnnnnnn.", ""])


def witch_egg_icon():
    return witch_art(["", "......nnnn......", ".....nPPPPn.....", "....nPPPPPPn....", "...nPWWPPPPPn...", "...nWWWWPPRPn...", "..nPPWWPPPPPPn..", "..nPPPPPPWWPPn..",
                      "..nPRPPPWWWWPn..", "..nPPPPPPWWPPn..", "..npPPWPPPPPpn..", "...nPPPPRPPpn...", "...nppPPPPppn...", "....nnppppnn....", "......nnnn......", ""])


def house_marker():
    """On the map: a little gingerbread house."""
    return witch_art(["...KK...", "..KWWK..", ".KWddWK.", "KWddddWK", "KKdddKKK", ".KdRddK.", ".KdRddK.", ".KKKKKK."], 8)


# ---------------------------------------------------------------- Christmas dinner (owner, 2026-12-29)

COCOA = [(0x2C, 0x15, 0x0C), (0x42, 0x22, 0x14), (0x58, 0x30, 0x1C), (0x70, 0x42, 0x28), (0x8C, 0x58, 0x38)]
FRUITY = [(0x4A, 0x26, 0x12), (0x62, 0x36, 0x1A), (0x7A, 0x48, 0x24), (0x94, 0x5C, 0x30)]
MERINGUE = [(0xD8, 0xC2, 0xA0), (0xEA, 0xDA, 0xBE), (0xF6, 0xEC, 0xDA), (0xFF, 0xFA, 0xF0)]
WHITE_ICING = [(0xDC, 0xE2, 0xEA), (0xF0, 0xF3, 0xF7), (0xFF, 0xFF, 0xFF)]
HAM_PINK = [(0xC8, 0x66, 0x68), (0xDE, 0x82, 0x82), (0xEC, 0x9C, 0x98), (0xF6, 0xB8, 0xB0)]
GLAZE = [(0x7A, 0x34, 0x14), (0xA2, 0x4C, 0x1A), (0xC4, 0x68, 0x24), (0xDC, 0x88, 0x38), (0xF0, 0xAC, 0x58)]
ROAST = [(0x74, 0x3C, 0x14), (0x98, 0x54, 0x1C), (0xB8, 0x6E, 0x28), (0xD0, 0x88, 0x38), (0xE4, 0xA4, 0x54)]
WHITE_MEAT = [(0xD0, 0xA8, 0x80), (0xE4, 0xC4, 0x9E), (0xF0, 0xD8, 0xB8), (0xF8, 0xE8, 0xD0)]
PASTRY = [(0x8A, 0x54, 0x22), (0xB4, 0x78, 0x36), (0xD4, 0x9C, 0x50), (0xE8, 0xBC, 0x74), (0xF6, 0xD8, 0x9C)]
CHERRY, LEAF, KIWI, PASSION, BLUEBERRY = (0xC8, 0x1C, 0x28), (0x2E, 0x7A, 0x34), (0x8C, 0xC0, 0x3C), (0xF2, 0xB4, 0x2A), (0x44, 0x4C, 0x98)
FRUIT_BITS = [CHERRY, (0xE8, 0xA0, 0x30), (0x3C, 0x8A, 0x38), (0x2C, 0x12, 0x0A), (0xD8, 0x60, 0x20)]


def mottled(rng, shades, weights):
    """Shades scattered in small patches: a colour carries on from its neighbour half the time."""
    px = grid()
    for y in range(16):
        for x in range(16):
            near = [px[y][x - 1]] * bool(x) + [px[y - 1][x]] * bool(y)
            px[y][x] = rng.choice(near) if near and rng.random() < 0.5 else rng.choices(shades, weights)[0]
    return px


def fruited(rng, px, count, rows=range(16)):
    """Raisins, cherries and peel, one or two pixels each."""
    for _ in range(count):
        x, y, c = rng.randrange(15), rng.choice(rows), rng.choice(FRUIT_BITS)
        px[y][x] = c
        if rng.random() < 0.5:
            px[y][x + 1] = mix(c, (0, 0, 0), 0.2)
    return px


def poured(rng, px, top, shades, least, most):
    """Icing over the edge from row {top}, running down further in some places than others."""
    run = 0
    for x in range(16):
        run = min(most, max(least, run + rng.choice([-1, 0, 1]))) if x else rng.randint(least, most)
        for y in range(top, top + run):
            px[y][x] = shades[-1] if y == top else shades[0] if y == top + run - 1 else shades[1]
    return px


def feast_textures(rng):
    """Every block texture for the feast; {rng} makes a fresh generator from a name. The cakes' sides stand on the bottom row."""
    out = {}
    sponge = mottled(rng("choc_sponge"), COCOA[1:4], (2, 4, 2))
    side = [row[:] for row in sponge]
    for x in range(16):
        side[12][x] = MERINGUE[2 if x % 5 else 1]  # the cream in the middle
    inner = [row[:] for row in side]
    for x in range(16):
        inner[8][x] = COCOA[0]
    out["chocolate_cake_side"] = poured(rng("choc_drip"), side, 8, [COCOA[0], COCOA[1], COCOA[3]], 2, 4)
    out["chocolate_cake_inner"] = inner
    top = grid()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) + math.atan2(y - 7.5, x - 7.5) * 3 / (2 * math.pi)
            top[y][x] = COCOA[3 if d % 3 < 0.9 else 1 if d % 3 < 1.9 else 2]
    out["chocolate_cake_top"] = top

    cake = fruited(rng("fruit_side"), mottled(rng("fruit_crumb"), FRUITY, (2, 4, 4, 1)), 34)
    inner = [row[:] for row in cake]
    for x in range(16):
        inner[9][x], inner[10][x] = WHITE_ICING[1], (0xF0, 0xD0, 0x7C)  # icing, and the marzipan under it
    side = poured(rng("fruit_drip"), [row[:] for row in cake], 9, WHITE_ICING, 1, 3)
    for x in range(16):
        side[13][x], side[14][x] = (0xD8, 0x2A, 0x34), (0xA8, 0x18, 0x24)  # a red ribbon round it
    out["fruit_cake_side"], out["fruit_cake_inner"] = side, inner
    out["fruit_cake_top"] = mottled(rng("fruit_top"), WHITE_ICING, (1, 4, 5))

    out["pavlova_meringue"] = mottled(rng("meringue"), MERINGUE, (1, 3, 5, 3))
    out["pavlova_cream"] = mottled(rng("pav_cream"), WHITE_ICING, (1, 3, 7))
    inner = mottled(rng("pav_inner"), MERINGUE[2:], (1, 3))
    for x in range(16):
        inner[15][x] = MERINGUE[0]
        inner[11][x] = MERINGUE[1]
    out["pavlova_inner"] = inner

    skin = mottled(rng("ham_skin"), GLAZE[1:4], (2, 5, 3))
    for y in range(16):
        for x in range(16):
            if (x + y) % 5 == 0 or (x - y) % 5 == 0:
                skin[y][x] = GLAZE[1]  # scored in diamonds
            if (x + y) % 5 == 0 and (x - y) % 5 == 0:
                skin[y][x] = GLAZE[0]  # a clove where the cuts cross
            elif (x + y) % 5 in (2, 3) and (x - y) % 5 in (2, 3):
                skin[y][x] = GLAZE[4 if (x + y) % 5 == 2 else 3]
    out["ham_skin"] = skin
    # The cut end, as it lies on the ham: z 4..12 across, y 1..9 up (rows 7..14). A rim of fat, and the bone.
    cut = mottled(rng("ham_cut"), HAM_PINK, (1, 4, 4, 1))
    for y in range(16):
        for x in range(16):
            if max(abs(x - 7.5), abs(y - 10.5)) > 3:
                cut[y][x] = (0xFA, 0xE6, 0xD8)
    for x, y, c in ((7, 11, 0xF4E8D0), (8, 11, 0xE4D2B0), (7, 12, 0xE4D2B0), (8, 12, 0xC8A888)):
        cut[y][x] = (c >> 16, c >> 8 & 255, c & 255)
    out["ham_inner"] = cut

    skin = mottled(rng("turkey_skin"), ROAST[1:], (2, 5, 4, 2))
    out["turkey_skin"] = skin
    meat = mottled(rng("turkey_meat"), WHITE_MEAT, (1, 4, 4, 2))
    for y in range(16):
        for x in range(16):
            if 6 <= x <= 9 and 11 <= y <= 13:
                meat[y][x] = FRUITY[(x + y) % 3 + 1] if (x * 3 + y) % 4 else LEAF  # the stuffing
    out["turkey_inner"] = meat

    bits = grid()
    for i, c in enumerate([WHITE_ICING[2], CHERRY, LEAF, KIWI, PASSION, BLUEBERRY, (0xF2, 0xE8, 0xD2), COCOA[2]]):
        for y in range(4):
            for x in range(4):
                bits[i // 4 * 4 + y][i % 4 * 4 + x] = mix(c, (255, 255, 255), 0.35) if (x, y) == (1, 1) else mix(c, (0, 0, 0), 0.12) if x == 3 or y == 3 else c
    for x, y in ((13, 1), (14, 1), (13, 2)):
        bits[y][x] = (0x34, 0x40, 0x18)  # kiwi seeds
    for x, y in ((1, 5), (2, 6), (0, 6)):
        bits[y][x] = (0x3A, 0x28, 0x10)  # passionfruit seeds
    out["feast_bits"] = bits
    return out


FEAST_INK = {
    "0": COCOA[0], "1": COCOA[1], "2": COCOA[2], "3": COCOA[3], "4": COCOA[4], "w": (255, 255, 255), "u": WHITE_ICING[0], "v": (0xB4, 0xBE, 0xCC),
    "r": CHERRY, "R": (0xF0, 0x58, 0x58), "d": (0x86, 0x10, 0x1C), "g": LEAF, "G": (0x54, 0xA8, 0x48), "k": KIWI, "y": PASSION, "b": BLUEBERRY,
    "m": MERINGUE[2], "n": MERINGUE[1], "o": MERINGUE[0], "O": (0xA8, 0x8C, 0x64),
    "e": FRUITY[0], "f": FRUITY[1], "h": FRUITY[2], "p": HAM_PINK[1], "P": HAM_PINK[3], "q": HAM_PINK[0],
    "A": GLAZE[0], "B": GLAZE[1], "C": GLAZE[2], "D": GLAZE[3], "E": GLAZE[4], "V": ROAST[0], "W": ROAST[1], "X": ROAST[2], "Y": ROAST[3], "Z": ROAST[4],
    "a": PASTRY[0], "c": PASTRY[1], "i": PASTRY[2], "j": PASTRY[3], "l": PASTRY[4], "z": (0xF2, 0xE8, 0xD2),
}
FEAST_ICONS = {
    "chocolate_cake": ["", "", "......r..r......", "...r..ww.ww..r..", "..www333333.www.", ".33333r33r33333.", ".3333wwwwww3333.", ".11333333333311.", ".11113311331111.", ".21121111112112.",
                       ".22222212222222.", ".mmmnmmmmnmmmmm.", ".22322222322223.", ".12222322222221.", "..000000000000.."],
    "fruit_cake": ["", "", "", "......gg.rr.....", "...wwgGgrRrgww..", ".wwwwwggrrgGgwu.", ".wwwwwwwwwwggwu.", ".uwwwwwwwwwwwuv.", ".wuwwuuwwwuuwuv.", ".wfuwfhuwfrhufe.",
                   ".fhrfyfhefhfgfe.", ".rrrrrrRrrrrrrd.", ".dddddddddddddd.", ".ehfyhfrhgfhefe.", "..eeeeeeeeeeee.."],
    "pavlova": ["", "", "......r.........", "....kkRrb.r.....", "...rkkrryyRr....", "..rRrwbwyykkr...", "..wrwwwwwwkkww..", ".wwwuwwwwuwwwww.", ".uwwwwuwwwwwuwu.", "omuuwwwwuwwuumno",
                "nmmmuuuuuuuummmn", "mmnmmmmnmmmmnmmn", "onmmmnmmmmnmmmno", ".Oonnnmnnnnnnno.", "...OOOOOOOOOO..."],
    "ham": ["", "", "....AAAAAA......", "...ACDCDECBA....", "..ADEDADEDCBA...", ".AwwwCEDADEDCA..", ".wPPPwDCEDADBA..", "wPpppPwDEDCDCBz.", "wPpzzpwEDADEDBzz", "wppzqpwDCDEDCAzz",
            "wPppppwADEDCBA..", ".wPppwDCDADBA...", "g.wwwCDDCBBAgr..", "GgvAAAAAAAAGgrg.", ".uwwwwwwwwwwwwu.", "..vvvvvvvvvvvv.."],
    "turkey": ["", "", "", "....VVVVV.......", "...VYZZYXV......", "..VYZZYYXXVV....", ".VYZYYYXXVYYV...", ".VYYYXXXVYZYXV.w", ".VXYYXXVYZYXXVzz", ".VXXYXXVYYXXWVzw",
               "..VXXYXXVXXWVw..", "g.VWXXXXXVVV....", "GrgVVWWWWWV..gr.", "gGuwwwwwwwwwwGgr", ".vuuwwwwwwwwuuv.", "...vvvvvvvvvv..."],
    "ham_slice": ["", "", "", ".....AAAAA......", "...AACCDCCAA....", "..ACwwwwwwwCA...", ".ACwPPPpPPPwCA..", ".AwPPpPPPpPPwDA.", ".AwPpPzzzPPPwDA.", ".AwpPPzOzpPPwDA.",
                  ".AwPPPzzzPPpwCA.", ".ACwPpPPPPPwCBA.", "..ACwwPPpwwCBA..", "...AACwwwCBAA...", ".....AAAAAA....."],
    "turkey_leg": ["", ".....VVVV.......", "...VVZZYXV......", "..VZZZYYXWV.....", ".VZZYYYXXWV.....", ".VZYYXYXXWV.....", ".VYYXYXXXWV.....", ".VYXXXXXWWV.....", "..VXXXXWWV......",
                   "...VXXWWVzz.....", "....VVVVzzz.....", ".........zzz....", "..........zzzz..", "..........Ozzzz.", "...........zzO..", "...........O...."],
    "turkey_slice": ["", "", "", "....VVVVVV......", "..VVXYYYXXVV....", ".VXzzzzzzzzXV...", ".VzlzzlzzzlzYV..", ".VzzhfgzzzzzYXV.", ".VzhgfhfzzlzYXV.", ".VzzfhghzzzzYWV.",
                     "..VzzhfzlzzYWV..", "..VXzzzzzzYWV...", "...VVXYYYXVV....", ".....VVVVV......"],
    "chocolate_cake_slice": ["", "", "...........rr...", ".........33ww33.", ".......33wwwww3.", ".....3333333333.", "...333233332333.", ".33333333333332.",
                      ".11311113111132.", ".12111211112132.", ".mmmnmmmmnmmmm2.", ".22322222322232.", ".22222322222222.", ".00000000000000."],
    "fruit_cake_slice": ["", "", "..........rrg...", ".........grrgww.", ".......wwwgwwww.", ".....wwwwwwwwww.", "...wwwwwwwwwwww.", ".wwwwwwwwwwwwwu.",
                      ".yyyyyyyyyyyyyu.", ".hfrhhehyhfhgfu.", ".fhheghhfhrhhhu.", ".hyhfhhrhhfehyu.", ".fhrhhfhghhfhru.", ".eeeeeeeeeeeeee."],
    "pavlova_slice": ["", "", "..........rr....", ".........rRrkk..", ".......wwrrwkkb.", ".....yywwwwwwbb.", "...wwyywwwwwwww.", ".wwwwwwwwwwwwwu.",
                      ".uwwuwwwwuwwwuu.", ".mmmmmmmmmmmmmn.", ".wwmwwwwmwwwwmn.", ".wwwwmwwwwwmwwn.", ".nmmnmmmmnmmmmo.", "..OoooooooooOO.."],
    "fruit_mince_pie": ["", "", "", ".....aaaaaa.....", "...aajjljjjaa...", "..ajljjeejjwja..", ".ajjwjjeejjjlja.", ".ajjeeefeeeejja.", ".ajljeeeefejwja.", ".ajjjeejjeejjja.",
                        ".aajwjjljjjljaa.", ".vaaijjjjjjiaav.", "..vucacacacauv..", "..vuucacacauuv..", "...vvuuuuuuvv..."],
}


def feast_icon(name):
    return [[FEAST_INK.get(ch, CLEAR) for ch in row.ljust(16, ".")] for row in (FEAST_ICONS[name] + [""] * 16)[:16]]


def main():
    def rng(name):
        return random.Random("xmas:" + name)

    block = os.path.join(OUT, "block")
    item = os.path.join(OUT, "item")
    write_png(os.path.join(block, "radiata_log.png"), bark_side(rng("radiata_log")))
    write_png(os.path.join(block, "radiata_log_top.png"), end_grain(rng("radiata_log_top"), BARK))
    write_png(os.path.join(block, "stripped_radiata_log.png"), stripped_side(rng("stripped_radiata_log")))
    write_png(os.path.join(block, "stripped_radiata_log_top.png"), end_grain(rng("stripped_radiata_log_top"), WOOD))
    write_png(os.path.join(block, "radiata_planks.png"), planks(rng("radiata_planks")))
    write_png(os.path.join(block, "radiata_needles.png"), needles(rng("radiata_needles")))
    write_png(os.path.join(block, "radiata_sapling.png"), sapling(rng("radiata_sapling")))
    write_png(os.path.join(block, "radiata_door_top.png"), door_half(rng("radiata_door_top"), True))
    write_png(os.path.join(block, "radiata_door_bottom.png"), door_half(rng("radiata_door_bottom"), False))
    write_png(os.path.join(block, "radiata_trapdoor.png"), trapdoor(rng("radiata_trapdoor")))
    write_png(os.path.join(item, "radiata_door.png"), door_item(rng("radiata_door_item")))
    write_png(os.path.join(item, "christmas_tree.png"), christmas_tree_icon(rng("christmas_tree")))
    write_png(os.path.join(block, "tree_pot_side.png"), pot_side(rng("tree_pot_side")))
    write_png(os.path.join(block, "tree_pot_top.png"), pot_top(rng("tree_pot_top")))
    write_png(os.path.join(block, "tree_pot_bottom.png"), pot_bottom(rng("tree_pot_bottom")))
    write_png(os.path.join(block, "light_wire.png"), light_wire(rng("light_wire")))
    write_png(os.path.join(OUT, "entity", "light_bulb.png"), light_bulb(rng("light_bulb")))
    write_png(os.path.join(OUT, "block", "light_bulb.png"), light_bulb(rng("light_bulb")))   # the same, for bulbs that never change
    write_png(os.path.join(item, "string_lights.png"), string_lights_icon(rng("string_lights"), MULTI))
    write_png(os.path.join(item, "warm_white_string_lights.png"), string_lights_icon(rng("warm_white"), [WARM]))
    write_png(os.path.join(item, "icicle_lights.png"), icicle_lights_icon(rng("icicle_lights")))
    write_png(os.path.join(item, "star_lights.png"), star_lights_icon(rng("star_lights")))
    write_png(os.path.join(item, "power_cable.png"), power_cable_icon(rng("power_cable")))
    write_png(os.path.join(block, "pine_garland.png"), garland(rng("pine_garland")))
    write_png(os.path.join(item, "pine_garland.png"), swag_icon(rng("pine_garland_item"), NEEDLE, HOLLY_RED))
    for name, berry in BERRIES.items():
        write_png(os.path.join(block, f"{name}.png"), garland(rng("pine_garland"), berry))
        write_png(os.path.join(item, f"{name}.png"), swag_icon(rng("pine_garland_item"), NEEDLE, berry))
    for name, shades in TINSELS.items():
        write_png(os.path.join(block, f"{name}.png"), tinsel(rng("tinsel"), shades))
        with open(os.path.join(block, f"{name}.png.mcmeta"), "w") as f:
            f.write('{\n  "animation": {\n    "frametime": 3\n  }\n}\n')
        write_png(os.path.join(item, f"{name}.png"), swag_icon(rng("tinsel_item"), shades))
    write_png(os.path.join(block, "light_controller_side.png"), controller_side(rng("light_controller_side")))
    write_png(os.path.join(block, "light_controller_top.png"), controller_top(rng("light_controller_top"), False))
    write_png(os.path.join(block, "light_controller_top_on.png"), controller_top(rng("light_controller_top"), True))
    write_png(os.path.join(block, "present_paper.png"), present_paper(rng("present_paper")))
    write_png(os.path.join(block, "present_ribbon.png"), present_ribbon(rng("present_ribbon")))
    write_png(os.path.join(block, "stocking_knit.png"), stocking_knit(rng("stocking_knit")))
    write_png(os.path.join(block, "stocking_cuff.png"), stocking_cuff(rng("stocking_cuff")))
    write_png(os.path.join(item, "stocking.png"), stocking_icon(rng("stocking_icon"), 0))
    write_png(os.path.join(item, "stocking_cuff.png"), stocking_icon(rng("stocking_icon"), 1))
    for name, colour in BAUBLES.items():
        write_png(os.path.join(item, f"{name}_bauble.png"), bauble_icon(rng(name + "_bauble"), colour))
        write_png(os.path.join(item, f"{name}_bauble_ball.png"), bauble_ball(rng(name + "_bauble_ball"), colour))
    write_png(os.path.join(block, "town_light_switch_post.png"), switch_post(None))
    write_png(os.path.join(block, "town_light_switch_panel.png"), switch_panel(None))
    write_png(os.path.join(block, "town_light_switch_button.png"), switch_button(None))
    write_png(os.path.join(block, "north_pole_letterbox_front.png"), letterbox(rng("letterbox"), True))
    write_png(os.path.join(block, "north_pole_letterbox_side.png"), letterbox(rng("letterbox"), False))
    write_png(os.path.join(block, "north_pole_letterbox_trim.png"), letterbox_trim(rng("letterbox_trim")))
    write_png(os.path.join(block, "north_pole_letterbox_snow.png"), snow(rng("letterbox_snow")))
    write_png(os.path.join(item, "holly_wreath.png"), wreath(rng("holly_wreath")))
    write_png(os.path.join(item, "christmas_list.png"), list_icon(rng("christmas_list")))
    write_png(os.path.join(OUT, "gui", "christmas_list.png"), list_paper(rng("christmas_list_paper")))
    write_png(os.path.join(item, "inflatable.png"), inflatable_icon(rng("inflatable")))
    for woman, sheet, hat in ((False, "snowman", "top_hat"), (True, "snow_woman", "bonnet")):
        write_png(os.path.join(OUT, "entity", sheet + ".png"), snow_person(rng("snow_person"), woman))
        write_png(os.path.join(item, hat + ".png"), hat_icon(woman))
    for name, draw in {"gingerbread": gingerbread, "gingerbread_roof_tiles": roof_tiles, "red_roof_tiles": lambda r: roof_tiles(r, RED_TILE), "icing": icing, "gingerbread_window": ginger_window,
                       "gingerbread_door_top": lambda r: ginger_door(r, True), "gingerbread_door_bottom": lambda r: ginger_door(r, False),
                       "gingerbread_trapdoor": ginger_trapdoor}.items():
        write_png(os.path.join(block, name + ".png"), draw(rng(name)))
    write_png(os.path.join(item, "gingerbread_door.png"), ginger_door_item(rng("gingerbread_door_item")))
    write_png(os.path.join(item, "gingerbread_man.png"), ginger_man_icon())
    write_png(os.path.join(item, "gingerbread_woman.png"), ginger_woman_icon())
    write_png(os.path.join(item, "gingerbread.png"), ginger_slab_icon(rng("gingerbread_item"), False))
    write_png(os.path.join(item, "gingerbread_dough.png"), ginger_slab_icon(None, True))
    for name, colour in BAUBLES.items():
        write_png(os.path.join(item, f"{name}_icing.png"), icing_icon(colour))
    for name, draw in {"candy_cane_bars": cane_bars, "witch_oven": oven_bricks, "gingerbread_crumbs": crumb_scatter,
                       **{f"gumdrop_{c}": (lambda r, rgb=rgb: gumdrop(r, rgb)) for c, rgb in GUMDROPS.items()}}.items():
        write_png(os.path.join(block, name + ".png"), draw(rng(name)))
    write_png(os.path.join(OUT, "entity", "gingerbread_witch.png"), witch_skin(rng("gingerbread_witch")))
    for h, hair in enumerate(FOLK_HAIR):
        for k, skin in enumerate(FOLK_SKIN): write_png(os.path.join(OUT, "entity", "elf", f"face_{k}_{h}.png"), elf_face(rng(f"elf_face_{k}_{h}"), skin, hair))
    eyes, _ = folk_sheet()                                       # an elf's when the village has turned on you
    for y, dim in ((9, 0), (10, 40)):
        for x, c in ((8, (0x90, 0, 0)), (9, (0xFF, 0x30, 0x20)), (12, (0xFF, 0x30, 0x20)), (13, (0x90, 0, 0))): eyes[y][x] = tuple(max(v - dim, 0) for v in c)
    write_png(os.path.join(OUT, "entity", "elf", "angry_eyes.png"), eyes)
    for n in range(len(FOLK_CLOTHES)): write_png(os.path.join(OUT, "entity", "elf", f"clothes_{n}.png"), elf_clothes(rng(f"elf_clothes_{n}"), n))
    write_png(os.path.join(OUT, "entity", "santa.png"), santa_skin(rng("santa_skin")))
    write_png(os.path.join(OUT, "entity", "mrs_claus.png"), mrs_claus_skin(rng("mrs_claus_skin")))
    write_png(os.path.join(item, "elf_spawn_egg.png"), elf_egg_icon())
    for n, coat in enumerate(COATS): write_png(os.path.join(OUT, "entity", "reindeer", f"coat_{n}.png"), reindeer_coat(rng(f"reindeer_{n}"), coat))
    write_png(os.path.join(OUT, "entity", "reindeer", "nose.png"), reindeer_nose())
    write_png(os.path.join(OUT, "entity", "reindeer", "glow.png"), nose_glow())
    write_png(os.path.join(item, "reindeer_spawn_egg.png"), reindeer_egg_icon())
    giant = os.path.join(OUT, "entity", "frost_giant"); os.makedirs(giant, exist_ok=True)
    for n in range(3): write_png(os.path.join(giant, f"giant_{n}.png"), giant_skin(rng(f"frost_giant_{n}"), n))
    write_png(os.path.join(giant, "angry_eyes.png"), giant_eyes()); write_png(os.path.join(item, "frost_giant_spawn_egg.png"), giant_egg_icon())
    frost = os.path.join(OUT, "entity", "frost")
    write_png(os.path.join(frost, "freeze.png"), freeze_skin(rng("freeze"))); write_png(os.path.join(frost, "freeze_eyes.png"), freeze_eyes())
    for kind, name in (("guard", "winter_piglin"), ("captain", "winter_piglin_captain"), ("dead", "winter_zombie_piglin")): write_png(os.path.join(frost, name + ".png"), piglin_skin(rng(name), kind))
    write_png(os.path.join(frost, "ice_skeleton.png"), ice_skeleton_skin(rng("ice_skeleton"))); write_png(os.path.join(frost, "ice_skeleton_eyes.png"), ice_skeleton_eyes())
    flake = ["..................", "........2.........", "......2.3.2.......", ".......232........", "...2....3....2....", "..23..2.3.2..32...", "...23..232..32....", "....232.3.232.....", "..2..233332.2.....".replace("2.....", "2..2.."), ".233333343333332..",
             "..2..233332..2....", "....232.3.232.....", "...23..232..32....", "..23..2.3.2..32...", "...2....3....2....", ".......232........", "......2.3.2.......", "........2........."]
    write_png(os.path.join(OUT, "mob_effect", "frozen.png"), [[{"2": FROST[2], "3": FROST[3], "4": FROST[4]}.get(c, CLEAR) for c in row[:18].ljust(18, ".")] for row in flake])
    sea = os.path.join(OUT, "entity", "sea")
    for young in (False, True): write_png(os.path.join(sea, "penguin_young.png" if young else "penguin.png"), penguin_skin(rng("penguin"), young))
    for name in PINNIPEDS: write_png(os.path.join(sea, name + ".png"), pinniped_skin(rng(name), name))
    for n, tiger in (("snow_leopard", False), ("snow_tiger", True)): write_png(os.path.join(OUT, "entity", n + ".png"), snow_cat_skin(rng(n), tiger))
    for n, asleep in (("yeti", False), ("yeti_asleep", True)): write_png(os.path.join(OUT, "entity", n + ".png"), yeti_skin(rng("yeti"), asleep))
    for name, px in crystal_bow_icons().items(): write_png(os.path.join(item, name + ".png"), px)
    for name, px in {**sea_egg_icons(), **wild_egg_icons()}.items(): write_png(os.path.join(item, name + "_spawn_egg.png"), px)
    for n in range(len(GINGER_MEN)):
        for awake in (False, True): write_png(os.path.join(OUT, "entity", "gingerbread_man", f"{'awake' if awake else 'asleep'}_{n}.png"), ginger_man_skin(rng(f"gingerbread_man_{n}"), n, awake))
    write_png(os.path.join(item, "gingerbread_man_spawn_egg.png"), ginger_man_egg())
    for name, px in frost_icons().items(): write_png(os.path.join(item, name + ".png"), px)
    write_png(os.path.join(item, "witch_hat.png"), witch_hat_icon())
    write_png(os.path.join(item, "gingerbread_map.png"), ginger_map_icon())
    write_png(os.path.join(item, "gingerbread_witch_spawn_egg.png"), witch_egg_icon())
    write_png(os.path.join(OUT, "map", "decorations", "witch_house.png"), house_marker())
    write_png(os.path.join(block, "santa_hat.png"), hat_felt(rng("santa_hat")))
    write_png(os.path.join(item, "santa_hat.png"), santa_hat_icon(rng("santa_hat_icon"), 0))
    write_png(os.path.join(item, "santa_hat_trim.png"), santa_hat_icon(rng("santa_hat_icon"), 1))
    worn = os.path.join(OUT, "entity", "equipment")
    write_png(os.path.join(worn, "humanoid", "jumper.png"), jumper_sheet("tree", 0))
    write_png(os.path.join(worn, "humanoid_baby", "jumper.png"), jumper_baby())
    write_png(os.path.join(item, "jumper.png"), jumper_icon("tree", 0))
    for design in JUMPERS:
        write_png(os.path.join(worn, "humanoid", f"{design}_jumper.png"), jumper_sheet(design, 1))
        write_png(os.path.join(item, f"{design}_jumper.png"), jumper_icon(design, 1))
    write_png(os.path.join(item, "marshmallow.png"), marshmallow_icon() + [[CLEAR] * 16] * 2)
    write_png(os.path.join(block, "plate.png"), plate())
    for name, px in feast_textures(rng).items():
        write_png(os.path.join(block, name + ".png"), px)
    for name in FEAST_ICONS:
        write_png(os.path.join(item, name + ".png"), feast_icon(name))
    for name in all_mugs():
        write_png(os.path.join(item, name + ".png"), mug_icon(name, False))
        write_png(os.path.join(item, name.replace("mug", "hot_chocolate") + ".png"), mug_icon(name, True))
    for name, shades in STAR_METAL.items():
        write_png(os.path.join(item, f"{name}_star.png"), star(rng(name + "_star"), *shades))
    for name, body in STAR_WOOD.items():
        write_png(os.path.join(item, f"{name}_star.png"), wood_star(rng(name + "_star"), body))
    for name, colour in {"": (0xD8, 0xEC, 0xF0), **BAUBLES}.items():
        n = f"{name}_glass_star" if name else "glass_star"
        write_png(os.path.join(item, f"{n}.png"), glass_star(rng(n), colour))
    write_png(os.path.join(item, "prismarine_star.png"), prismarine_star())
    with open(os.path.join(item, "prismarine_star.png.mcmeta"), "w") as f:
        f.write('{\n  "animation": {\n    "frametime": 60,\n    "interpolate": true,\n    "frames": [0, 1, 2, 1]\n  }\n}\n')
    for name, shades in STAR_SPECKLES.items():
        write_png(os.path.join(item, f"star_speckle_{name}.png"), star_speckle(rng("star_speckle_" + name), *shades))
    write_png(os.path.join(item, "bauble_cap.png"), bauble_cap(rng("bauble_cap")))
    for name, stripe in CANE_STRIPES.items():
        write_png(os.path.join(item, f"{name}.png"), candy_cane_icon(rng(name), stripe))
        write_png(os.path.join(block, f"giant_{name}.png"), giant_cane_side(rng("giant_" + name), stripe))
    write_png(os.path.join(block, "giant_cane_end.png"), giant_cane_end(rng("giant_cane_end")))
    write_png(os.path.join(block, "yule_log.png"), yule_log(rng("yule_log")))
    write_png(os.path.join(block, "ice_bricks.png"), ice_bricks(rng("ice_bricks")))
    for name, rows in CARVINGS.items():
        write_png(os.path.join(block, f"{name}_ice_carving.png"), ice_carving(rows, rng(f"{name}_ice_carving")))
    for draw in (cracked_ice_bricks, snowy_ice_bricks, chiseled_ice_bricks, polished_ice):
        write_png(os.path.join(block, f"{draw.__name__}.png"), draw(rng("ice_bricks" if "ed_ice_b" in draw.__name__ or "snowy" in draw.__name__ else draw.__name__)))
    write_png(os.path.join(OUT, "entity", "grand_door.png"), grand_door(rng("grand_door")))
    write_png(os.path.join(item, "grand_door.png"), grand_door_item())
    write_png(os.path.join(OUT, "entity", "arched_door.png"), arched_door(rng("arched_door")))
    write_png(os.path.join(item, "arched_door.png"), arched_door_item())
    write_png(os.path.join(block, "sugar.png"), sugar_grain(rng("sugar")))
    write_png(os.path.join(item, "coloured_sugar.png"), sugar_heap(rng("coloured_sugar")))
    write_png(os.path.join(item, "rope.png"), rope_coil(rng("rope"), [(0x5E, 0x42, 0x24), (0x9A, 0x74, 0x42), (0xC2, 0x9A, 0x60), (0xD8, 0xB4, 0x7C)]))
    write_png(os.path.join(item, "coloured_rope.png"), rope_coil(rng("rope"), [(0x86, 0x86, 0x86), (0xC4, 0xC4, 0xC4), (0xEE, 0xEE, 0xEE), (0xFF, 0xFF, 0xFF)]))
    write_png(os.path.join(block, "maypole.png"), maypole_stripes(rng("maypole")))
    write_png(os.path.join(block, "maypole_crown.png"), maypole_crown(rng("maypole_crown")))
    write_png(os.path.join(block, "naughty_nice_list.png"), list_pages(rng("naughty_nice_list")))
    write_png(os.path.join(block, "fireplace_portal.png"), fireplace_portal())
    with open(os.path.join(block, "fireplace_portal.png.mcmeta"), "w") as f:
        f.write('{\n  "animation": {\n    "frametime": 2\n  }\n}\n')
    for n in range(32): write_png(os.path.join(item, f"north_pole_compass_{n:02}.png"), pole_compass(n / 32))
    write_png(os.path.join(OUT, "entity", "felt.png"), felt(rng("felt")))
    write_png(os.path.join(OUT, "entity", "glow.png"), [[(0xFF, 0xFF, 0xFF)] * 16 for _y in range(16)])
    write_png(os.path.join(OUT, "entity", "ornament_thread.png"), ornament_thread(rng("ornament_thread")))
    print("textures written to", os.path.normpath(OUT))


if __name__ == "__main__":
    main()
