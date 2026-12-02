"""Draw the XMAS radiata pine textures procedurally (16x16, palette-limited, original pixel art).

Usage: python3 -I tools/build_textures.py [<out_assets_dir>]
Default output: src/main/resources/assets/xmas/textures. Deterministic: the same script gives the same PNGs.

Look (Pinus radiata / Monterey pine): reddish-brown, deeply furrowed bark; pale yellow-tan wood;
dark green long needles.
"""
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
    px = grid()
    # stem
    for y in range(9, 16):
        px[y][7] = BARK[2]
        if y > 12:
            px[y][8] = BARK[1]
    px[15][8] = BARK[1]
    # layered tufts, widest at the bottom, a leader on top
    tiers = [(2, 1), (5, 3), (8, 5), (11, 6)]
    for ty, half in tiers:
        for dx in range(-half, half + 1):
            x = 7 + dx
            yy = ty + abs(dx) // 2
            if 0 <= x < 16 and yy < 16:
                px[yy][x] = NEEDLE[rng.choice([2, 3, 3])]
                if yy + 1 < 16 and rng.random() < 0.6:
                    px[yy + 1][x] = NEEDLE[rng.choice([1, 2])]
        px[ty][7 - half] = NEEDLE[4]
        px[ty][7 + half if 7 + half < 16 else 15] = NEEDLE[4]
    for y in range(0, 3):
        px[y][7] = NEEDLE[3 if y else 4]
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
    print("textures written to", os.path.normpath(OUT))


if __name__ == "__main__":
    main()
