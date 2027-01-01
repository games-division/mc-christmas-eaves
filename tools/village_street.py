"""What stands about outdoors in Santa's village (FROSTHEIM.md): gardens and yards on the snow, benches, stalls, planters and signposts on
the streets, and beams with garland across the alleys. Runs after the houses are up and their doors have paths to the street.
"""
import math
import random

import numpy as np
from scipy import ndimage

from village_trim import DOWN, EAST, GARLAND, GOLD_BERRY, MULTI, NORTH, SOUTH, WARM, WEST

rnd = random.Random(4321)
FLOWERS = ["red_tulip", "white_tulip", "pink_tulip", "poppy", "cornflower", "lily_of_the_valley", "blue_orchid", "azure_bluet", "allium", "torchflower", "fern", "orange_tulip", "wildflowers[facing=south,flower_amount=4]", "firefly_bush"]
SCHEMES = [("red_tulip", "white_tulip"), ("poppy", "lily_of_the_valley", "fern"), ("blue_orchid", "azure_bluet", "white_tulip"), ("torchflower", "poppy", "wildflowers[facing=south,flower_amount=4]"), ("pink_tulip", "allium", "azure_bluet"),
           ("cornflower", "lily_of_the_valley", "white_tulip"), ("orange_tulip", "torchflower", "fern"), ("red_tulip", "fern", "firefly_bush")]
SOIL = "grass_block[snowy=false]"
JOIN = "[east=false,north=false,south=false,waterlogged=false,west=false]"
HANG, LAMP = "lantern[hanging=true,waterlogged=false]", "lantern[hanging=false,waterlogged=false]"
NEEDLES = "xmas:radiata_needles[distance=7,persistent=true,waterlogged=false]"
COLOURS = [NEEDLES] * 5 + [f"{c}_poplar_leaves[distance=7,persistent=true,waterlogged=false]" for c in ("red", "red", "red", "yellow")]     # red and yellow among the green (owner)


def st(k, facing, half="bottom"): return f"{k}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def sl(k, half="bottom"): return f"{k}_slab[type={half},waterlogged=false]"


# flower boxes: only trapdoors without holes in them, or the soil shows through (owner)
SOLID = {"spruce", "dark_oak", "birch", "pale_oak", "xmas:gingerbread"}
def boards(kind): return kind if kind in SOLID else {"cherry": "pale_oak", "crimson": "dark_oak", "warped": "birch"}.get(kind, "spruce")


def flap(k, facing, half="top", open_=True): return f"{k}_trapdoor[facing={facing},half={half},open={str(open_).lower()},powered=false,waterlogged=false]"


# ---------------------------------------------------------------- things on the snow: h is a House used only for its put(), its front to the street
def bed_of(h, cells, y=1, scheme=None, wood="spruce", rim=True):
    """Soil held in by trapdoors, as the owner made the clock tower's window boxes, with flowers."""
    scheme = scheme or rnd.choice(SCHEMES)
    for n, (u, v) in enumerate(cells): h.put(u, y, v, SOIL); h.put(u, y + 1, v, scheme[n % len(scheme)])
    if rim:
        for u, v in cells:
            for a, b, f in ((-1, 0, "west"), (1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
                if (u + a, v + b) not in cells and h.air(u + a, y, v + b): h.put(u + a, y, v + b, flap(boards(wood), f))


def garden(h):
    w, d = h.w, h.d
    fence = rnd.choice(["pale_oak", "birch", "spruce", "cherry", "crimson"]); c = w // 2
    for u in range(w):
        for v in range(d):
            if (u in (0, w - 1) or v in (0, d - 1)) and not (v == 0 and u == c): h.put(u, 1, v, f"{fence}_fence" + JOIN)
    h.put(c, 1, 0, f"{fence}_fence_gate[facing=south,in_wall=false,open=true,powered=false]")
    for u in (c - 1, c + 1): h.put(u, 2, 0, LAMP)
    scheme = rnd.choice(SCHEMES)
    for v in range(1, d - 1):
        for u in (1, w - 2): h.put(u, 0, v, SOIL); h.put(u, 1, v, scheme[(v + u) % len(scheme)])
    for u in range(2, w - 2): h.put(u, 0, d - 2, SOIL); h.put(u, 1, d - 2, scheme[u % len(scheme)] if u != c else "rose_bush[half=lower]"); h.put(u, 2, d - 2, "rose_bush[half=upper]") if u == c else None
    for v in range(0, d - 2): h.put(c, 0, v, "cobblestone")
    if d > 5 and w > 5:
        a = rnd.randrange(4); v = d - 3
        if a == 0: snowman(h, c, v)
        elif a == 1: h.put(c, 1, v, "stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"); h.put(c, 2, v, "water_cauldron[level=3]")
        elif a == 2: h.put(c, 1, v, st("spruce", "north"))
        else: h.tree(c, 1, v)


def snowman(h, u, v):
    h.put(u, 1, v, "xmas:snowman[half=lower]", {"id": "xmas:snowman", "parts": 15, "turn": rnd.randrange(16)}); h.put(u, 2, v, "xmas:snowman[half=upper]")


def snow_family(h):
    for u, v in ((0, 0), (2, 1), (4, 0)): snowman(h, u, v)
    h.put(1, 1, 1, "snow[layers=5]"); h.put(3, 1, 0, "xmas:small_present")


def well(h):
    for u in range(3):
        for v in range(3):
            h.put(u, 1, v, "water_cauldron[level=3]" if u == v == 1 else "stone_bricks" if (u + v) % 2 else "cobblestone")
    for u in (0, 2):
        for y in (2, 3): h.put(u, y, 1, "spruce_fence" + JOIN)
    for v in range(3):
        for u in range(3): h.put(u, 4 if u != 1 else 5, v, "xmas:red_roof_tiles" if u == 1 else st("xmas:red_roof_tile", "east" if u == 0 else "west"))
    h.put(1, 4, 1, "iron_chain[axis=y,waterlogged=false]"); h.put(1, 3, 1, HANG)


def carving(h):
    for u in range(3):
        for v in range(3): h.put(u, 0, v, "polished_andesite")
    h.put(1, 1, 1, "polished_andesite"); h.put(1, 2, 1, rnd.choice(["xmas:santa_ice_carving", "xmas:mrs_claus_ice_carving", "xmas:reindeer_ice_carving", "xmas:elf_ice_carving"]))
    for u, v in ((0, 0), (2, 0), (0, 2), (2, 2)): h.put(u, 1, v, LAMP if (u + v) % 4 == 0 else SOIL); h.put(u, 2, v, "poppy") if (u + v) % 4 else None


def raised(h):
    cells = [(u, v) for u in range(1, h.w - 1) for v in range(1, h.d - 1)]
    bed_of(h, cells, wood=rnd.choice(("spruce", "dark_oak", "mangrove", "birch")))
    if h.w >= 5 or rnd.random() < .5:
        leaf = rnd.choice(COLOURS)
        u, v = cells[len(cells) // 2]
        for y in (2, 3): h.put(u, y, v, "xmas:radiata_log[axis=y]" if y == 2 else leaf)
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): h.put(u + a, 3, v + b, leaf)
        h.put(u, 4, v, leaf)


def firepit(h):
    h.put(2, 1, 2, "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for u, v in ((1, 1), (3, 1), (1, 3), (3, 3), (2, 1), (2, 3), (1, 2), (3, 2)): h.put(u, 0, v, "gravel")
    for u in (1, 2, 3): h.put(u, 1, 4, st("spruce", "north"))
    for v in (1, 2, 3): h.put(0, 1, v, "stripped_spruce_log[axis=z]"); h.put(4, 1, v, st("spruce", "east"))


def swing(h):
    for u in (0, 4):
        for y in (1, 2, 3): h.put(u, y, 1, "stripped_spruce_log[axis=y]")
    for u in range(5): h.put(u, 4, 1, "stripped_spruce_log[axis=x]")
    for u, c in ((1, "red"), (3, "green")):
        for y in (2, 3): h.put(u, y, 1, "iron_chain[axis=y,waterlogged=false]")
        h.put(u, 1, 1, sl("crimson" if c == "red" else "warped", "top"))


def woodpile(h):
    for u in range(3):
        for y in (1, 2): h.put(u, y, 1, "xmas:radiata_log[axis=z]")
        h.put(u, 3, 1, sl("spruce")); h.put(u, 3, 0, sl("spruce"))
    for u in (0, 2):
        for y in (1, 2): h.put(u, y, 0, "spruce_fence" + JOIN)


def fort(h):
    for u, v in ((0, 0), (0, 1), (0, 2), (1, 0), (3, 0), (4, 0), (4, 1), (4, 2)):
        h.put(u, 1, v, "snow_block")
        if (u + v) % 2 == 0: h.put(u, 2, v, "snow_block" if v == 0 else "snow[layers=4]")
    h.put(2, 1, 2, "snow[layers=6]"); h.put(1, 1, 2, "snow[layers=3]")


def sled(h):
    for v in range(3): h.put(0, 1, v, sl("crimson")); h.put(1, 1, v, sl("crimson"))
    h.put(0, 1, 3, st("crimson", "north")); h.put(1, 1, 3, st("crimson", "north"))
    h.put(0, 2, 1, "xmas:medium_present"); h.put(1, 2, 2, "xmas:large_present")


def glasshouse(h):
    for u in range(5):
        for v in range(5):
            edge = u in (0, 4) or v in (0, 4)
            if edge and (u, v) != (2, 0):
                corner = u in (0, 4) and v in (0, 4)
                h.put(u, 1, v, "bricks")
                for y in (2, 3): h.put(u, y, v, "stripped_birch_log[axis=y]" if corner else "glass")
            elif not edge and u != 2: h.put(u, 0, v, SOIL); h.put(u, 1, v, rnd.choice(FLOWERS))
            h.put(u, 4 if u in (0, 4) else 5 if u in (1, 3) else 6, v, "glass" if u not in (0, 4) else "birch_planks")     # a slab here let the sky in
            if edge and v in (0, 4) and 0 < u < 4: h.put(u, 4, v, "glass"); h.put(u, 5, v, "glass") if u == 2 else None
    for v in range(4): h.put(2, 0, v, "cobblestone")
    for y, half in ((1, "lower"), (2, "upper")): h.put(2, y, 0, f"birch_door[facing=north,half={half},hinge=left,open=false,powered=false]")
    h.put(2, 3, 0, "glass"); h.put(2, 5, 2, HANG)


def tree(h):
    high, r = rnd.randrange(6, 11), h.w // 2; c = r
    leaf = rnd.choice(COLOURS)
    for y in range(1, high): h.put(c, y, c, "xmas:radiata_log[axis=y]")
    for y in range(2, high + 2):
        wide = (r + .4) * (1 - (y - 2) / high) + (.4 if y % 2 == 0 else 0)
        for i in range(-r, r + 1):
            for k in range(-r, r + 1):
                if math.hypot(i, k) <= wide and ((i, k) != (0, 0) or y >= high) and h.air(c + i, y, c + k): h.put(c + i, y, c + k, leaf)


GROUND = [(garden, (7, 7), 14, 9), (glasshouse, (5, 5), 4, 40), (garden, (7, 6), 12, 8), (firepit, (5, 5), 5, 30), (tree, (7, 7), 14, 9), (garden, (5, 5), 16, 7), (swing, (5, 3), 5, 30), (fort, (5, 3), 5, 28), (snow_family, (5, 2), 6, 25), (well, (3, 3), 5, 34),
          (tree, (5, 5), 22, 7), (carving, (3, 3), 8, 22), (raised, (5, 4), 14, 9), (raised, (4, 3), 30, 7), (sled, (2, 4), 7, 22), (woodpile, (3, 2), 14, 12), (raised, (3, 3), 50, 5)]


# ---------------------------------------------------------------- things on the street, along its edge: (width, depth)
def bench_(h):
    w = rnd.choice(("spruce", "dark_oak", "crimson", "warped"))
    for u in (1, 2): h.put(u, 1, 0, st(w, "north"))
    h.put(0, 1, 0, flap(w, "west", "bottom")); h.put(3, 1, 0, flap(w, "east", "bottom"))


def bench_planted(h):
    w = rnd.choice(("spruce", "dark_oak", "mangrove"))
    for u in (2, 3): h.put(u, 1, 0, st(w, "north"))
    for u in (1, 4): bed_of(h, [(u, 0)], wood=w)


def tub(h):
    bed_of(h, [(1, 1)], wood=rnd.choice(("spruce", "dark_oak", "cherry")), rim=True)
    if rnd.random() < .5: leaf = rnd.choice(COLOURS); h.put(1, 2, 1, "spruce_fence" + JOIN); h.put(1, 3, 1, leaf); h.put(1, 4, 1, leaf)


def cafe(h):
    w = rnd.choice(("crimson", "warped", "cherry"))
    h.put(1, 1, 0, "spruce_fence" + JOIN); h.put(1, 2, 0, rnd.choice(("red_carpet", "green_carpet", "white_carpet")))
    h.put(0, 1, 0, st(w, "west")); h.put(2, 1, 0, st(w, "east"))


def goods(h):
    h.put(0, 1, 0, "barrel[facing=up,open=false]"); h.put(1, 1, 0, "barrel[facing=south,open=false]"); h.put(0, 2, 0, rnd.choice(["xmas:small_present", LAMP, "xmas:gumdrop[colour=red]"]))
    h.put(1, 2, 0, "xmas:medium_present") if rnd.random() < .5 else None


def stall(h):
    a, b = rnd.choice((("red", "white"), ("green", "white"), ("light_blue", "white"), ("yellow", "red")))
    for u in (0, 4):
        for v in (0, 2):
            for y in (1, 2, 3): h.put(u, y, v, "spruce_fence" + JOIN)
    for u in range(5):
        for v in range(3): h.put(u, 4, v, f"{a if u % 2 == 0 else b}_wool")
    for u in range(5): h.trim(u, 4, -1, "north", MULTI, 0, 0)
    pick = rnd.choice([["xmas:gingerbread_house[facing=south]", "xmas:chocolate_cake[bites=0]", "xmas:plate"], ["xmas:gumdrop[colour=red]", "xmas:gumdrop[colour=green]", "xmas:gumdrop[colour=yellow]"], ["xmas:small_present", "xmas:medium_present", "xmas:small_present"],
                       ["xmas:set_down_mug", "xmas:fruit_cake[bites=0]", "xmas:set_down_mug"], ["potted_red_tulip", "potted_poppy", "potted_blue_orchid"], ["red_candle[candles=4,lit=true,waterlogged=false]", LAMP, "white_candle[candles=3,lit=true,waterlogged=false]"]])
    for u in (1, 2, 3): h.put(u, 1, 0, "barrel[facing=south,open=false]" if u != 2 else "spruce_planks"); h.put(u, 2, 0, pick[u - 1])
    h.put(0 + 1, 1, 2, "barrel[facing=up,open=false]"); h.put(3, 1, 2, "chest[facing=south,type=single,waterlogged=false]"); h.put(2, 3, 1, HANG)


SHORT = {"The Sleeping": "Reindeer Inn", "Tinsel": "Tinsel, Twine", "Tick Tock": "Clocks"}


def signpost(h, places, x, z):
    """A post with a board on each side, naming the nearest places ahead, to the left and to the right as you read it."""
    h.put(0, 0, 0, "polished_andesite")
    for y in (1, 2): h.put(0, y, 0, "spruce_fence" + JOIN)       # a thin post (owner)
    h.put(0, 3, 0, "stripped_spruce_log[axis=y]")
    h.put(0, 4, 0, LAMP)
    ways = {"n": (0, -1), "s": (0, 1), "e": (1, 0), "w": (-1, 0)}
    near = {k: sorted((math.dist((x, z), (a, b)), n) for n, a, b in places if (a - x) * i + (b - z) * j >= abs((a - x) * j) + abs((b - z) * i) - 1 and math.dist((x, z), (a, b)) > 7) for k, (i, j) in ways.items()}
    for face, ahead, left, right, i, j in (("south", "n", "w", "e", 0, 1), ("north", "s", "e", "w", 0, -1), ("east", "w", "s", "n", 1, 0), ("west", "e", "n", "s", -1, 0)):
        lines = [("↑ ", ahead, 0), ("↑ ", ahead, 1), ("← ", left, 0), ("→ ", right, 0)]
        text = [a + near[k][n][1] for a, k, n in lines if len(near[k]) > n]
        text = (text + [""] * 4)[:4]
        h.g["put"](x + i, 3, z + j, f"spruce_wall_sign[facing={face},waterlogged=false]", {"id": "minecraft:sign", "front_text": {"messages": text, "color": "white", "has_glowing_text": True}, "back_text": {"messages": [""] * 4, "color": "black"}})


# ---------------------------------------------------------------- all of it
def dress(g, houses, House, Plot, look, ways):
    X0, Y0, Z0, B, H, street, put = (g[k] for k in ("X0", "Y0", "Z0", "B", "H", "street", "put"))
    n, snow = g["N"], g["st"]("snow_block")
    tall = (B[:, 1 - Y0:14 - Y0, :] != 0).any(1)
    way = np.zeros((n, n), bool)
    for x, z in ways: way[x - X0, z - Z0] = True
    count = {}

    def at(kind, x0, z0, w, d, face):
        h = House(g, Plot(int(x0), int(z0), w, d, face, 0), look, (), "outside"); h.jet = 0
        kind(h); count[kind.__name__.strip("_")] = count.get(kind.__name__.strip("_"), 0) + 1
        return h

    # On the snow. Each kind goes where there's room, away from others of its sort.
    free = g["house"] & ~tall & (B[:, -Y0, :] == snow) & (H == 0) & ~way & ~g["yard"]
    for x, z in g["posts"]: free[x - X0 - 1:x - X0 + 2, z - Z0 - 1:z - Z0 + 2] = False
    toward = ndimage.distance_transform_edt(~((street > 0) & (street != 6)))
    had = {}
    for kind, (w, d), most, apart in GROUND:
        done = 0
        for face in rnd.sample(("south", "north", "east", "west"), 4) * 2:
            nx, nz = (w, d) if face in ("south", "north") else (d, w)
            s = np.zeros((n + 1, n + 1)); s[1:, 1:] = np.cumsum(np.cumsum(~free, 0, dtype=float), 1)
            ok = np.argwhere(s[nx:, nz:] - s[:-nx, nz:] - s[nx:, :-nz] + s[:-nx, :-nz] == 0)
            rnd.shuffle(ok := [tuple(q) for q in ok])
            for a, b in ok:
                if done >= most: break
                if not free[a:a + nx, b:b + nz].all(): continue
                mid = a + nx / 2, b + nz / 2
                if any(math.dist(mid, q) < apart for q in had.get(kind, [])): continue
                front = {"south": (int(mid[0]), b + nz), "north": (int(mid[0]), b - 1), "east": (a + nx, int(mid[1])), "west": (a - 1, int(mid[1]))}[face]
                if kind in (garden, glasshouse) and (g["PLOTS"][front] or toward[front] > 6): continue
                at(kind, a + X0, b + Z0, w, d, face); free[max(0, a - 1):a + nx + 1, max(0, b - 1):b + nz + 1] = False
                had.setdefault(kind, []).append(mid); done += 1

    import village_square
    middle = village_square.build(g, at)
    ways_on = village_square.rink(g)

    # On the streets, backs to the edge, wherever they leave at least four blocks to walk by.
    tall = (B[:, 1 - Y0:6 - Y0, :] != 0).any(1)
    pond = g["POND"]
    on = (street > 0) & (street != 6) & (street != 5) & ((H == 0) | pond)
    off = ndimage.binary_dilation(pond & (street == 3), iterations=1)
    keep = np.zeros((n, n), bool)                                # the North Pole and the big tree need their places, the gates room to swing
    gx, gz = np.arange(n)[:, None] + X0, np.arange(n)[None, :] + Z0
    keep |= (gx ** 2 + gz ** 2 < 64) | ((gx - 19) ** 2 + (gz + 1) ** 2 < 100) | g["yard"]
    door = np.zeros((n, n), bool)
    for h in houses:
        for u in h.doors:
            for v in range(-4, 0):
                for i in (-1, 0, 1): x, z = h.p.at(u + i, v); door[x - X0, z - Z0] = True
    taken = tall | keep | door | way | off | middle | ways_on | g["built"]    # nor indoors: a bench stood in the sleigh barn's doorway (owner)
    taken[70 - X0:85 - X0, -72 - Z0:-58 - Z0] = True               # the barn's way out to the street
    def street_things(kind, w, d, most, apart, where, clear=4, back=True):
        done, spots = 0, [tuple(q) for q in np.argwhere(where & on & ~taken)]; rnd.shuffle(spots)
        for a, b in spots:
            if done >= most: return
            if any(math.dist((a, b), q) < apart for q in had.get(kind, [])): continue
            for face in rnd.sample(("south", "north", "east", "west"), 4):
                nx, nz = (w, d) if face in ("south", "north") else (d, w)
                if (taken | ~on)[a:a + nx, b:b + nz].any(): continue
                i, j = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[face]
                ahead = [(a + p + i * q, b + r + j * q) for p in range(nx) for r in range(nz) for q in range(1, clear + 1)]
                if any(not on[q] or tall[q] for q in ahead): continue
                if back:
                    behind = [(a + p - i * d, b + r - j * d) for p in range(nx) for r in range(nz)]
                    behind = [q for q in behind if not (a <= q[0] < a + nx and b <= q[1] < b + nz)]
                    if sum(bool(~on[q] or g["PLOTS"][q]) for q in behind) < len(behind) * .6: continue
                at(kind, a + X0, b + Z0, w, d, face); taken[max(0, a - 1):a + nx + 1, max(0, b - 1):b + nz + 1] = True; tall[a:a + nx, b:b + nz] = True
                had.setdefault(kind, []).append((a, b)); done += 1; break

    taken[-12 - X0:13 - X0, -80 - Z0:-14 - Z0] = True             # nothing in the way of the workshop's doors
    rim = ndimage.binary_dilation(pond & (street == 3), iterations=3)
    edge = ndimage.distance_transform_edt(on)
    # Signposts first, where streets meet.
    places = [(SHORT.get(h.name[0], " ".join(q for q in h.name if q).replace("The ", "").replace(" and ", " & ")), *h.p.at(h.doors[0], -2)) for h in houses if h.name and h.p.level == 0]
    places += [("Workshop", 0, -72), ("Gates", 4, 118), ("Sleigh Barn", 77, -68), ("Skating", -14, 10)]
    ends = [l[k] for l in g["ALLEYS"] for k in (0, -1)] + [l[k] for l, w in g["MAIN"] for k in (0, -1)]
    posts = []
    for x, z in ends:
        near = [(math.dist((x, z), (a + X0, b + Z0)), a, b) for a, b in np.argwhere(on & ~taken & (edge >= 1) & (edge <= 2.3) & (np.hypot(gx - x, gz - z) < 9)) if not taken[a - 1:a + 2, b - 1:b + 2].any()]
        if not near or any(math.dist((x, z), q) < 15 for q in posts): continue
        _, a, b = min(near); posts.append((a + X0, b + Z0))
        h = House(g, Plot(int(a + X0), int(b + Z0), 1, 1, "south", 0), look, (), "outside"); h.jet = 0
        signpost(h, places, int(a + X0), int(b + Z0)); taken[a - 2:a + 3, b - 2:b + 3] = True; tall[a, b] = True
    count["signposts"] = len(posts)
    street_things(stall, 5, 3, 9, 9, (street == 3) & (edge < 7), 5)
    street_things(stall, 5, 3, 7, 16, street == 1, 5)
    # Benches round the ice look on to it.
    done = []
    for a, b in rnd.sample(spots := [tuple(q) for q in np.argwhere(rim & on & ~taken & ~pond)], len(spots)):
        for face, (i, j) in {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}.items():
            nx, nz = (4, 1) if j else (1, 4)
            if taken[a:a + nx, b:b + nz].any() or not all(pond[a + p + i * 3, b + q + j * 3] for p in range(nx) for q in range(nz)) or tall[a + i:a + i + nx, b + j:b + j + nz].any() or any(math.dist((a, b), q) < 9 for q in done): continue
            at(bench_, a + X0, b + Z0, 4, 1, face); taken[a - 1:a + nx + 1, b - 1:b + nz + 1] = True; tall[a:a + nx, b:b + nz] = True; done.append((a, b)); break
    anywhere = street > 0
    by_shop = np.zeros((n, n), bool)
    for h in houses:
        if h.kind == "home": continue
        for u in range(h.w):
            for v in (-1, -2): x, z = h.p.at(u, v); by_shop[x - X0, z - Z0] = True
    street_things(cafe, 3, 1, 16, 9, by_shop, 4)
    street_things(goods, 2, 1, 30, 6, by_shop, 4)
    street_things(bench_planted, 6, 1, 16, 15, anywhere, 4)
    street_things(bench_, 4, 1, 34, 9, anywhere, 4)
    street_things(tub, 3, 3, 46, 7, anywhere, 4)

    # Beams across the alleys, from house to house.
    beams, solid = [], lambda a, y, b: B[a, y - Y0, b] != 0 and any(q in g["NAMES"]()[B[a, y - Y0, b]] for q in ("terracotta", "concrete", "planks", "quartz", "brick", "sandstone", "log", "calcite", "bone", "gingerbread_block", "candy_cane_block"))
    for a, b in rnd.sample(lanes := [(int(q[0]), int(q[1])) for q in np.argwhere(on & (street != 3) & (street != 4) & ~g["PLOTS"])], len(lanes)):
        if any(math.dist((a, b), q) < 13 for q in beams): continue
        for i, j in rnd.sample(((1, 0), (0, 1)), 2):
            lo = next((k for k in range(1, 9) if B[a - i * k, 8 - Y0, b - j * k] != 0), 99); hi = next((k for k in range(1, 9) if B[a + i * k, 8 - Y0, b + j * k] != 0), 99)
            if not 4 <= lo + hi - 1 <= 9 or not solid(a - i * lo, 8, b - j * lo) or not solid(a + i * hi, 8, b + j * hi): continue
            line = [(a + i * k, b + j * k) for k in range(-lo + 1, hi)]
            if any(g["yard"][p - 1:p + 2, q - 1:q + 2].any() for p, q in line) or B[a, 8 - Y0, b] != 0 or any((B[q[0], 5 - Y0:11 - Y0, q[1]] != 0).any() for q in line): continue
            for k, (p, q) in enumerate(line):
                put(p + X0, 8, q + Z0, f"stripped_spruce_log[axis={'x' if i else 'z'}]")
                for f, dx, dz in ((NORTH, 0, 1), (SOUTH, 0, -1), (WEST, 1, 0), (EAST, -1, 0)):
                    if bool(dx) != bool(i): g["DECO"].run(p + X0 + dx, 8, q + Z0 + dz, f, DOWN, MULTI, GARLAND if len(beams) % 2 else GOLD_BERRY)
                if k in (len(line) // 3, len(line) - 1 - len(line) // 3): put(p + X0, 7, q + Z0, HANG)
            beams.append((a, b)); break
        if len(beams) >= 34: break
    g["SCENERY"] = {**{k.__name__: v for k, v in had.items()}, "beams": beams, "signposts": [(x - X0, z - Z0) for x, z in posts]}
    count["beams"] = len(beams)
    print("outdoors:", ", ".join(f"{v} {k}" for k, v in sorted(count.items(), key=lambda q: -q[1])))
