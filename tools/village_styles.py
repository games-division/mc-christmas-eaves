"""Other looks for the outside of Santa's workshop: the same building in different materials (owner, 2026-12-31).

    red      painted red, a white wooden roof with green ridges, green trim
    timber   logs and boards in a dark frame, red roof, green trim

Each new world gets one of the three (owner, 2026-12-31). The mod holds the cream one whole, and for these two only the tiles that differ.
Comes last, over the finished village, and changes only blocks that face the open air, one for one. So the rooms, the owner's
own changes, the lights and everything the checks look at stay as they are, and only the workshop's own tiles differ.
"""
import numpy as np
from scipy import ndimage

import village_factory as factory
import village_workshop as shop

LOOKS = ("red", "timber")                                     # as in Village.java
GREEN, GREEN_STAIR = "dark_prismarine", "dark_prismarine_stairs"
RED_WALL = (("mangrove_planks", 14), ("red_concrete", 52), ("red_wool", 34))
LOGS = (("spruce_planks", 45), ("stripped_spruce_log", 55))    # the ground floor, darker
PLANKS = (("oak_planks", 62), ("stripped_oak_log", 38))
FRAME = "stripped_dark_oak_log"
WHITE_ROOF = (("pale_oak", "pale_oak_planks", 78), ("smooth_quartz", "smooth_quartz", 22))      # steps, whole blocks, how much: white wood, so the snow that settles on it is real (owner)
SHUTTERS = ("red_mushroom_block", "smooth_red_sandstone", "red_glazed_terracotta", "red_concrete", "red_wool")   # the owner's, round the clock tower's windows


def dress(g, style):
    if not style: return
    assert style in LOOKS, style
    B, X0, Y0, Z0, st, gx, gz, cloud = (g[k] for k in ("B", "X0", "Y0", "Z0", "st", "gx", "gz", "cloud"))
    x, z, y = gx[:, None, :], gz[:, None, :], np.arange(B.shape[1])[None, :, None] + Y0
    names = list(g["PALETTE"]); base = [n.split("[")[0].removeprefix("minecraft:") for n in names]
    kinds = lambda test: np.array([bool(test(b)) for b in base])[B]
    among = lambda *mixes: (lambda have: kinds(lambda b: b in have))({n.split("[")[0] for m in mixes for n, _ in m})

    # Everywhere the open air reaches, through anything thin that hangs on a wall.
    thin = kinds(lambda b: b in ("air", "light", "xmas:lights", "xmas:radiata_needles", "lantern", "snow", "end_rod", "xmas:witch_oven") or b.endswith(("_trapdoor", "_bars", "_fence", "_carpet", "_sign", "_bush", "flowers", "flower")))
    sky, _ = ndimage.label(thin)
    sky = sky == sky[0, -1, 0]
    assert not sky[0 - X0, 30 - Y0, -86 - Z0], "Santa's office counts as outdoors"
    near = {(a, s): np.roll(sky, s, a) for a in (0, 1, 2) for s in (1, -1)}
    faces = np.logical_or.reduce(list(near.values()))
    along = np.where(near[2, 1] | near[2, -1], 0, np.where(near[0, 1] | near[0, -1], 1, 0))     # 0: the wall runs east and west

    here = (abs(x) <= 45) & (z >= factory.END - 1) & (z <= shop.FRONT + 19) & (y > 0) & faces & ~((abs(x) > 44) & (z > -78))
    clock, spire = (z == -75) & (y > 30) & (abs(x) < 10), (abs(x) <= 13) & (y > 56) & (z > -99)
    porch = (abs(x) <= 10) & (z > -76) & (y < 12)
    walls = here & among(shop.CREAM) & ~porch
    white, red = here & among(shop.WHITES) & ~clock & ~spire & ~porch, here & among(shop.REDS) & ~clock
    green, posts = here & among(shop.GREENS), here & kinds(lambda b: b == "stripped_mangrove_log")
    canes = here & kinds(lambda b: b == "xmas:candy_cane_block") & ~porch & (z > -103)
    dormer = (y >= 28) & (abs(abs(x) - 22) <= 6) & (z <= shop.FRONT)
    walls |= green & dormer; green &= ~dormer                    # their fronts were green all over: now just the trim is
    shutters = here & kinds(lambda b: b in SHUTTERS) & (z <= -76) & (abs(x) < 11)
    tiles, steps = here & kinds(lambda b: b == "xmas:red_roof_tiles"), here & kinds(lambda b: b == "xmas:red_roof_tile_stairs")
    ribs = here & kinds(lambda b: b.startswith("red_nether_brick"))
    stripe = here & spire & kinds(lambda b: b == "smooth_quartz")
    out = np.where(abs(x) <= factory.WIDE + 1, 32 + np.rint((factory.WIDE + 1 - abs(x)) * 1.12), -99)
    verge = (z == shop.FRONT + 1) & (abs(x) < 33) & (y < 43) | (z == shop.FRONT + 19) | (z == factory.FRONT + 1) & (y == out) | (y == 45) & (abs(x) > 30) | (y == 56) & (abs(x) < 13)
    verge |= (y == 19) & (z > shop.FRONT + 5)                   # the eaves of the wings

    v = cloud(5, 91) + .8 * (np.random.default_rng(92).random(B.shape, np.float32) - .5)

    def mix(where, tones, state=lambda n: n):
        w = v[where]; cuts = np.quantile(w, np.cumsum([k for _, k in tones])[:-1] / sum(k for _, k in tones))
        B[where] = np.array([st(state(n)) for n, _ in tones], B.dtype)[np.searchsorted(cuts, w)]

    def turned(where, name):
        """Beams and logs, lying along the wall they're in."""
        for n, axis in enumerate("xz"): B[where & (along == n)] = st(f"{name}[axis={axis}]")

    bow = here & (z == -75) & (y < 19) & (abs(x) < 5) & kinds(lambda b: b in ("red_wool", "red_concrete"))
    was = B.copy()
    trim = green | red | shutters
    if style == "red":
        mix(walls, RED_WALL)
        B[posts] = st(GREEN)
        shade = v[tiles | steps]; cut = np.quantile(shade, WHITE_ROOF[0][2] / 100)
        for n, (stair, block, _) in enumerate(WHITE_ROOF):
            some = (v > cut) == bool(n)
            B[tiles & some] = st(block)
            for i in np.unique(was[steps]): B[steps & some & (was == i)] = st(f"{stair}_stairs[" + names[i].split("[")[1])
        for i in np.unique(was[ribs]): B[ribs & (was == i)] = st(GREEN_STAIR + "[" + names[i].split("[")[1] if "[" in names[i] else GREEN)
        B[stripe] = st("xmas:red_roof_tiles")
        B[bow] = st("white_wool")     # the wreath's bow and berries, or they'd be lost on the wall
    else:
        # Laid like boards: each row in lengths of its own, so the tones run along the wall and not in blotches.
        run, seed = np.where(along == 0, x + 200, z + 212), np.random.default_rng(93)
        shift, tone = seed.integers(0, 6, B.shape[1])[None, :, None], seed.random((B.shape[1], 90), np.float32)
        v = tone[np.broadcast_to(np.arange(B.shape[1])[None, :, None], B.shape), (run + shift) // 6]
        low = walls & (y < 9)
        for n, axis in enumerate("xz"):
            for where, tones in ((low, LOGS), (walls & ~low, PLANKS)): mix(where & (along == n), tones, lambda q: f"{q}[axis={axis}]" if q.endswith("log") else q)
        B[posts | canes] = st(FRAME + "[axis=y]")
        turned(white, FRAME)
    B[trim] = st(GREEN)
    B[tiles & verge] = st(GREEN)
    edge = steps & verge
    for i in np.unique(was[edge]): B[edge & (was == i)] = st(GREEN_STAIR + "[" + names[i].split("[")[1])
    print(f"dressed as {style}:", {k: int(w.sum()) for k, w in dict(walls=walls, white=white, trim=trim, posts=posts, canes=canes, tiles=tiles, steps=steps, ribs=ribs, verge=verge & (tiles | steps)).items()})
