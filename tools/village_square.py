"""The middle of Santa's village (FROSTHEIM.md): the North Pole, the big tree, and a Christmas market along both sides of the way up to
the workshop, with a bandstand, a carousel, a snow globe and somewhere for a snowball fight. Runs from village_street.py, once the houses
are up and before the benches and stalls look for places.
"""
import math
import random

import numpy as np
from scipy import ndimage

import village_trim
from village_trim import DOWN, EAST, GARLAND, GOLD, ICICLE, MULTI, NORTH, SOUTH, UP, WARM, WEST

rnd = random.Random(1225)
JOIN = "[east=false,north=false,south=false,waterlogged=false,west=false]"
POST = "xmas:candy_cane_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"
WALL = POST.replace("candy_cane", "ice_brick")
CANE = "xmas:candy_cane_block[axis=y]"
HANG, LAMP = "lantern[hanging=true,waterlogged=false]", "lantern[hanging=false,waterlogged=false]"
NEEDLES = "xmas:radiata_needles[distance=7,persistent=true,waterlogged=false]"
LIGHT = "light[level=13,waterlogged=false]"
POLE, TREE = (0, 0), (19, -2)
MAYPOLE, RING = (0, -15), 6      # where the elves dance (Dance.java)
BAND, GLOBE, CAROUSEL, FIRE, YARD = (-24, -44), (-24, -28), (24, -44), (24, -29), (-26, -13)


def st(k, facing, half="bottom"): return f"{k}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def disc(r): return [(i, k) for i in range(-int(r) - 1, int(r) + 2) for k in range(-int(r) - 1, int(r) + 2) if math.hypot(i, k) <= r]


# What each chalet sells: its name and what's on the counter.
STALLS = [(("Gingerbread",), ["xmas:gingerbread_house[facing=south]", "xmas:plate", "xmas:gingerbread_house[facing=south]"]), (("Candy", "Canes"), ["xmas:gumdrop[colour=red]", "xmas:gumdrop[colour=green]", "xmas:gumdrop[colour=yellow]"]),
          (("Toys",), ["xmas:small_present", "xmas:medium_present", "red_wool"]), (("Hot", "Chocolate"), ["xmas:set_down_mug"] * 3), (("Cakes",), ["xmas:chocolate_cake[bites=0]", "xmas:pavlova[bites=0]", "xmas:fruit_cake[bites=0]"]),
          (("Candles",), ["red_candle[candles=4,lit=true,waterlogged=false]", "white_candle[candles=3,lit=true,waterlogged=false]", "green_candle[candles=4,lit=true,waterlogged=false]"]), (("Flowers",), ["potted_red_tulip", "potted_blue_orchid", "potted_poppy"]),
          (("Mince", "Pies"), ["xmas:plate"] * 3), (("Presents", "Wrapped"), ["xmas:large_present", "xmas:small_present", "xmas:medium_present"]), (("Lanterns",), [LAMP, "soul_lantern[hanging=false,waterlogged=false]", LAMP]),
          (("Little", "Trees"), ["xmas:potted_radiata_sapling"] * 3), (("Roast", "Dinners"), ["xmas:turkey[carved=0,facing=south]", "xmas:plate", "xmas:ham[carved=0,facing=south]"])]
ROOFS = ["xmas:red_roof_tile", "dark_prismarine", "xmas:gingerbread_roof_tile"]


def chalet(stock, roof, both, sold):
    """A little wooden shop, open at the front, and at the back too if there's a lane behind it."""
    name, goods = stock
    def build(h):
        d = h.d
        for u in range(5):
            for v in range(d): h.put(u, 0, v, "spruce_planks")
        for u in (0, 4):
            for v in range(d):
                for y in (1, 2, 3):
                    if v in (0, d - 1): h.put(u, y, v, "stripped_spruce_log[axis=y]")
                    elif u == 0 or v != 2 or y == 3: h.put(u, y, v, "spruce_planks")
        for v, face, out in ((0, "south", -1), (d - 1, "north", d)):
            for u in (1, 2, 3):
                h.put(u, 4, v, "birch_planks")
                if v and not both:
                    for y in (1, 2, 3): h.put(u, y, v, "spruce_planks")
                else: h.put(u, 1, v, f"barrel[facing={face},open=false]"); h.put(u, 2, v, goods[u - 1].replace("facing=south", f"facing={face}"))
            h.put(2, 5, v, "birch_planks")
        k = roof
        for v in range(-1, d + 1):
            for i in range(3): h.put(-1 + i, 3 + i, v, st(k, "east")); h.put(5 - i, 3 + i, v, st(k, "west"))
            h.put(2, 6, v, f"{k}_slab[type=bottom,waterlogged=false]")
        h.put(2, 5, 2, HANG)
        for v, face, host in ((-1, "south", "north"), (d, "north", "south"))[:2 if both else 1]:
            h.sign(2, 4, v, face, list(name))
            for u in (1, 3): h.trim(u, 4, v, host, MULTI, GARLAND)
        x, z = h.p.at(2, 2); fronts = [(*h.p.at(u, v), f) for v, f in ((-2, "north"), (d + 1, "south"), (-4, "north"), (d + 3, "south"))[::1 if both else 2] for u in (0, 1, 2, 3, 4)]
        turn = ("south", "west", "north", "east"); way = lambda f: turn[(turn.index(f) + turn.index(h.p.face)) % 4]
        sold.append({"name": " ".join(name), "keep": [(x, z, way("south"))] + ([(x, z, way("north"))] if both else []), "fronts": [(a, b, way(f)) for a, b, f in fronts]})
    build.__name__ = "chalet"
    return build


def north_pole(put, deco, cx, cz):
    """A barber's pole (owner), nineteen high, on two round steps."""
    for i, k in disc(5.4): put(cx + i, 0, cz + k, "red_concrete" if math.hypot(i, k) > 4.4 else "snow_block")
    for i, k in disc(3.5): put(cx + i, 1, cz + k, "polished_andesite" if math.hypot(i, k) <= 2.5 else "polished_andesite_slab[type=bottom,waterlogged=false]")
    ring = [(-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0)]
    for y in range(2, 18):
        put(cx, y, cz, "smooth_quartz")
        for n, (i, k) in enumerate(ring): put(cx + i, y, cz + k, "red_concrete" if (n + y) % 8 < 4 else "white_concrete")
    for y in (2, 18):
        for i, k in disc(1.5): put(cx + i, y, cz + k, "gold_block")
    for i, k in disc(2.3):
        if math.hypot(i, k) > 1.5: put(cx + i, 18, cz + k, "gold_block")
    for i in range(-2, 3):
        for j in range(5):
            for k in range(-2, 3):
                if math.hypot(i, j - 2, k) <= 2.3: put(cx + i, 19 + j, cz + k, "shroomlight" if math.hypot(i, j - 2, k) < 1.1 else "gold_block")
    for face, i, k in (("north", 0, -2), ("south", 0, 2), ("west", -2, 0), ("east", 2, 0)):
        text = {"messages": ["", "North Pole", "", ""], "color": "red", "has_glowing_text": True}
        put(cx + i, 3, cz + k, f"birch_wall_sign[facing={face},waterlogged=false]", {"id": "minecraft:sign", "front_text": text, "back_text": {"messages": [""] * 4, "color": "black"}})
    for n, (i, k) in enumerate(((3, 3), (-3, 3), (3, -3), (-3, -3))):
        put(cx + i, 1, cz + k, POST); put(cx + i, 2, cz + k, LAMP)


def maypole(g, put, cx, cz):
    """Eight ribbons on a pole nine high (owner: a maypole in the square), with a round floor in red and white rings to dance on."""
    for i, k in disc(RING):
        r = math.hypot(i, k)
        put(cx + i, 0, cz + k, "chiseled_stone_bricks" if r < 1.5 else "bricks" if 2.5 < r <= 3.6 or r > 5 else "quartz_bricks")
    for y in range(1, 9): put(cx, y, cz, "xmas:maypole[up=false]")
    put(cx, 9, cz, "xmas:maypole[up=true]", {"id": "xmas:maypole", "ribbons": ["red", "white", "green", "yellow", "light_blue", "pink", "orange", "purple"]})


def present(put, x, z, size, paper, ribbon):
    mid = size // 2
    for i in range(size):
        for j in range(size):
            for k in range(size): put(x + i, 1 + j, z + k, f"{ribbon}_wool" if mid in (i, k) else f"{paper}_wool")
    put(x + mid, size + 1, z + mid, f"{ribbon}_wool")
    for i, k in ((-1, 0), (1, 0), (0, -1), (0, 1)): put(x + mid + i, size + 1, z + mid + k, f"{ribbon}_carpet")


def big_tree(put, deco, cx, cz):
    """The village's Christmas tree, forty high to its star, with room to walk about under it."""
    for y in range(1, 38):
        for i, k in disc(1.5 if y < 8 else 1): put(cx + i, y, cz + k, "xmas:radiata_log[axis=y]")
    shine = ["red_concrete"] * 3 + ["gold_block"] * 2 + ["blue_concrete", "shroomlight", "shroomlight", "white_concrete"]
    for t in range(7):
        base, wide = 6 + t * 4.5, 9.2 - t * 1.2
        lo = math.floor(base)
        for y in range(lo, math.floor(base + 4.5) + (3 if t == 6 else 0)):
            r = wide * (1 - .42 * (y - lo) / 4.5) if t < 6 else 2.2 - (y - lo) * .3
            cells = disc(max(r, .9))
            for i, k in cells:
                rim = math.hypot(i, k) > r - 1
                if math.hypot(i, k) <= 1 and y < 37: continue
                put(cx + i, y, cz + k, rnd.choice(shine) if rim and y > lo and rnd.random() < .14 else NEEDLES)
            if y == lo:
                deco.around({(cx + i, cz + k) for i, k in cells}, y, UP, MULTI, GOLD if t % 2 else GARLAND)
    for i, k in ((4, 3), (-4, 3), (4, -4), (-4, -4), (0, 6), (0, -6), (6, 0), (-6, 0)): put(cx + i, 5, cz + k, HANG)
    star = ["...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", "#.....#"]
    for j, row in enumerate(star):
        for i, c in enumerate(row):
            if c == "#": put(cx + i - 3, 47 - j, cz, "shroomlight" if (i, j) in ((3, 3), (2, 3), (4, 3), (3, 2)) else "gold_block")
    for y in range(39, 43): put(cx, y, cz, "gold_block")
    for x, z, size, paper, ribbon in ((-6, 3, 3, "red", "white"), (3, 3, 3, "green", "yellow"), (4, -6, 3, "light_blue", "white"), (-6, -5, 3, "purple", "yellow"), (-2, 5, 2, "white", "red"), (-7, -1, 2, "yellow", "red"), (6, -1, 2, "pink", "red")):
        if size == 3: present(put, cx + x, cz + z, 3, paper, ribbon)
        else:
            for i in (0, 1):
                for k in (0, 1):
                    for j in (1, 2): put(cx + x + i, j, cz + z + k, f"{ribbon if i == 0 else paper}_wool")
    for i, k in ((2, -1), (-2, 1), (1, 2), (-1, -2), (2, 1), (3, -2), (-3, -1)): put(cx + i, 1, cz + k, rnd.choice(["xmas:small_present", "xmas:medium_present", "xmas:large_present"]))


def bandstand(put, deco, cx, cz):
    """Eight posts and a pointed roof on a raised floor, with steps to the south."""
    for i, k in disc(5.4): put(cx + i, 0, cz + k, "stone_bricks"); put(cx + i, 1, cz + k, "birch_planks" if math.hypot(i, k) <= 4.4 else "red_concrete")
    for i in (-1, 0, 1): put(cx + i, 1, cz + 6, st("polished_andesite", "north"))
    for i, k in ((5, 2), (5, -2), (-5, 2), (-5, -2), (2, 5), (-2, 5), (2, -5), (-2, -5)):
        for y in range(2, 6): put(cx + i, y, cz + k, POST)
    for i, k in disc(5.4):                                      # a rail all round, but for the steps
        if math.hypot(i, k) > 4.6 and not (k > 3 and abs(i) < 2) and (i, k) not in ((5, 2), (5, -2), (-5, 2), (-5, -2), (2, 5), (-2, 5), (2, -5), (-2, -5)): put(cx + i, 2, cz + k, "dark_oak_slab[type=bottom,waterlogged=false]")
    for y, r in ((6, 6.3), (7, 5), (8, 3.6), (9, 2.3), (10, 1)):
        for i, k in disc(r): put(cx + i, y, cz + k, "xmas:red_roof_tiles" if math.hypot(i, k) > r - 1.6 or y > 8 else "birch_planks")
    put(cx, 11, cz, "gold_block")
    deco.around({(cx + i, cz + k) for i, k in disc(6.3)}, 6, DOWN, MULTI, GARLAND)
    put(cx, 5, cz, HANG); put(cx - 3, 2, cz - 2, "note_block[instrument=harp,note=0,powered=false]"); put(cx + 3, 2, cz - 2, "jukebox[has_record=false]"); put(cx, 2, cz - 3, "note_block[instrument=harp,note=0,powered=false]")


def carousel(put, deco, cx, cz):
    """Red and white like a tent, with eight seats going round."""
    for i, k in disc(5.4): put(cx + i, 0, cz + k, "red_concrete" if math.hypot(i, k) > 4.4 else "birch_planks")
    for y in range(1, 6):
        for i, k in disc(1): put(cx + i, y, cz + k, "gold_block" if y in (1, 5) else CANE)
    for n in range(8):
        a = math.tau * n / 8 + .2; i, k = round(3.4 * math.cos(a)), round(3.4 * math.sin(a))
        tx, tz = -math.sin(a), math.cos(a)                      # the way it goes round
        ahead = ("east" if tx > 0 else "west") if abs(tx) > abs(tz) else ("south" if tz > 0 else "north")
        put(cx + i, 1, cz + k, st(("crimson", "warped", "cherry", "mangrove")[n % 4], {"east": "west", "west": "east", "north": "south", "south": "north"}[ahead]))
        a += math.tau / 16; i, k = round(4.7 * math.cos(a)), round(4.7 * math.sin(a))
        for y in range(1, 5): put(cx + i, y, cz + k, POST)
    for y, r in ((5, 5.8), (6, 4.6), (7, 3.2), (8, 1.8)):
        for i, k in disc(r):
            if y > 5 or math.hypot(i, k) > 1: put(cx + i, y, cz + k, f"{'red' if int((math.atan2(k, i) + math.pi) / math.tau * 16) % 2 else 'white'}_wool")
    put(cx, 9, cz, "gold_block"); put(cx, 10, cz, POST); put(cx, 11, cz, "gold_block")
    deco.around({(cx + i, cz + k) for i, k in disc(5.8)}, 5, DOWN, MULTI)
    for i, k in ((2, 2), (-2, -2), (2, -2), (-2, 2)): put(cx + i, 4, cz + k, HANG)


def snow_globe(put, deco, cx, cz):
    """A glass ball with a little winter in it."""
    for y, r, name in ((1, 5, "dark_oak_planks"), (2, 4.4, "red_concrete"), (3, 3.9, "snow_block")):
        for i, k in disc(r): put(cx + i, y, cz + k, name)
    for i in range(-5, 6):
        for y in range(4, 12):
            for k in range(-5, 6):
                if 4 <= math.hypot(i, y - 6, k) < 5 and y - 6 >= -2: put(cx + i, y, cz + k, "light_blue_stained_glass")
    for y in range(4, 7): put(cx - 1, y, cz - 1, "xmas:radiata_log[axis=y]")
    for y, r in ((5, 1.5), (6, 1), (7, 1), (8, 0)):
        for i, k in disc(r):
            if (i, k) != (0, 0) or y > 6: put(cx - 1 + i, y, cz - 1 + k, NEEDLES)
    put(cx + 1, 4, cz + 1, "xmas:gingerbread_house[facing=south]"); put(cx - 1, 4, cz + 2, "xmas:snowman"); put(cx + 2, 4, cz - 1, "xmas:small_present")
    put(cx + 2, 7, cz + 1, LIGHT); put(cx, 5, cz + 2, LIGHT)
    deco.around({(cx + i, cz + k) for i, k in disc(5)}, 1, UP, WARM, GARLAND)


def nutcracker(put, cx, cz, coat, sleeve):
    """A wooden soldier, twelve high, facing south."""
    for z in (cz, cz + 1):
        for s in (-1, 1):
            put(cx + s, 1, z, "black_concrete")
            for y in (2, 3, 4): put(cx + s, y, z, "white_concrete")
            for y in (5, 6, 7): put(cx + 2 * s, y, z, f"{sleeve}_concrete")
            put(cx + 2 * s, 8, z, "gold_block")
        for x in range(cx - 1, cx + 2):
            put(x, 5, z, "gold_block" if x == cx else "black_concrete")
            for y in (6, 7, 8): put(x, y, z, "yellow_concrete" if x == cx and z == cz + 1 and y != 8 else f"{coat}_concrete")
            put(x, 9, z, "white_wool" if z == cz + 1 else "birch_planks"); put(x, 10, z, "black_concrete" if x != cx and z == cz + 1 else "birch_planks")
            put(x, 11, z, "gold_block")
            for y in (12, 13): put(x, y, z, "black_concrete")
    put(cx, 14, cz, f"{coat}_wool")


def snowball_yard(put, cx, cz):
    """Two snow forts facing each other over trodden snow, with snow heaped ready."""
    for i in range(-9, 10):
        for k in range(-6, 7):
            if (i / 9.4) ** 2 + (k / 6.2) ** 2 <= 1: put(cx + i, 0, cz + k, "snow_block")
    for s in (-1, 1):
        for k in range(-3, 4):
            x = cx + s * (6 if abs(k) < 3 else 7)
            put(x, 1, cz + k, "snow_block")
            if k % 2: put(x, 2, cz + k, "snow_block")
            elif abs(k) < 3: put(x, 2, cz + k, "snow[layers=3]")
        put(cx + s * 8, 1, cz + 1, "snow[layers=6]"); put(cx + s * 8, 1, cz - 1, "snow[layers=4]")


def rink(g):
    """The skating pond, a block below the street with a low wall round it (both the owner's), and candy cane posts. The ways on to the ice
    are three wide, down a step between two taller posts with lanterns. Returns the ways on, to keep clear."""
    X0, Y0, Z0, B, put = (g[k] for k in ("X0", "Y0", "Z0", "B", "put"))
    ice = B[:, -Y0, :] == g["st"]("packed_ice")
    lab, _ = ndimage.label(ice); ice = lab == lab[-14 - X0, 10 - Z0]
    for a, b in np.argwhere(ice): put(a + X0, -1, b + Z0, "packed_ice"); put(a + X0, 0, b + Z0, "air")
    g["H"][ice] = -1; g["POND"] = ice
    edge = ndimage.binary_dilation(ice, np.ones((3, 3))) & ~ice
    edge &= ndimage.binary_dilation(edge & ndimage.binary_dilation(ice), np.ones((3, 3)))
    cells = [(int(a) + X0, int(b) + Z0) for a, b in np.argwhere(edge)]
    has, ways, tall, up = set(cells), [], set(), {}
    for tx, tz in ((-16, -8), (-31, 6), (3, 27), (17, 16), (0, 8)):    # to the market, the west, the gates, the east and the North Pole
        runs = [(q, i, k) for q in cells for i, k in ((1, 0), (0, 1)) if all((q[0] + i * n, q[1] + k * n) in has for n in range(-2, 3))]
        (x, z), i, k = min(runs, key=lambda r: math.dist(r[0], (tx, tz)))
        assert math.dist((x, z), (tx, tz)) < 8, (tx, tz, x, z)
        out = next(f for f, a, b in (("east", k, 0), ("west", -k, 0), ("south", 0, i), ("north", 0, -i)) if (a or b) and ice[x - a - X0, z - b - Z0])
        up |= {(x + i * n, z + k * n): out for n in (-1, 0, 1)}
        ways += [(x + i * n, z + k * n) for n in (-1, 0, 1)]; tall |= {(x + i * n, z + k * n) for n in (-2, 2)}
    shut = has - set(ways)
    # Posts between, about six apart, counted along the wall from each way on.
    far, todo = {q: 0 for q in tall}, list(tall)
    for q in todo:
        for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            o = q[0] + i, q[1] + k
            if o in shut and o not in far: far[o] = far[q] + 1; todo.append(o)
    for x, z in sorted(shut):
        put(x, 0, z, "xmas:ice_bricks")
        if (x, z) in tall: put(x, 1, z, POST); put(x, 2, z, POST); put(x, 3, z, LAMP)
        else: put(x, 1, z, POST if far.get((x, z), 1) % 6 == 0 else WALL)
    for x, z in ways: put(x, 0, z, st("polished_andesite", up[x, z]))
    print("the rink:", len(shut), "of wall,", len(ways) // 3, "ways on")
    keep = np.zeros_like(ice)
    for x, z in ways: keep[x - X0, z - Z0] = True
    return ndimage.binary_dilation(keep, np.ones((3, 3)), iterations=3)


def build(g, at):
    """at(kind, x0, z0, w, d, face): puts up one of village_street's things. Returns where there's no room left for more of them."""
    X0, Y0, Z0, B, put, n = (g[k] for k in ("X0", "Y0", "Z0", "B", "put", "N"))
    import village_street
    was = B[:, 1 - Y0:50 - Y0, :].copy()
    deco, sold = village_trim.Trim(g), []

    def clear(x0, z0, x1, z1): g["fill"](x0, 1, z0, x1, 12, z1, "air")        # lamps that stood there

    for cx, cz, r in ((*POLE, 5), (*TREE, 9), (*BAND, 6), (*GLOBE, 5), (*CAROUSEL, 6), (*FIRE, 5), (*MAYPOLE, RING), (YARD[0], YARD[1], 6)): clear(cx - r, cz - r, cx + r, cz + r)
    k = 0
    for cz in (-52, -43, -34):
        for x0, face, both in ((-15, "east", True), (11, "west", True), (-37, "east", False), (33, "west", False)):
            d = 5 if both else 4
            clear(x0 - 1, cz - 3, x0 + d, cz + 3)
            at(chalet(STALLS[k], ROOFS[(k + k // 4) % 3], both, sold), x0, cz - 2, 5, d, face); k += 1
    maypole(g, put, *MAYPOLE); north_pole(put, deco, *POLE); big_tree(put, deco, *TREE); bandstand(put, deco, *BAND); snow_globe(put, deco, *GLOBE); carousel(put, deco, *CAROUSEL)
    nutcracker(put, -13, -22, "red", "blue"); nutcracker(put, 13, -22, "green", "red"); snowball_yard(put, *YARD)
    at(village_street.firepit, FIRE[0] - 2, FIRE[1] - 2, 5, 5, "south")
    for x, z, f in ((-6, -5, "south"), (3, -5, "south"), (-6, 4, "north"), (3, 4, "north")): at(village_street.cafe, FIRE[0] + x, FIRE[1] + z, 3, 1, f)
    print("the square:", deco.finish(), "lights,", len(sold), "chalets")
    g["MARKET"] = sold
    new = (B[:, 1 - Y0:50 - Y0, :] != was).any(1)
    for i, k in disc(RING): new[MAYPOLE[0] + i - X0, MAYPOLE[1] + k - Z0] = True
    return ndimage.binary_dilation(new, np.ones((3, 3)), iterations=2)
