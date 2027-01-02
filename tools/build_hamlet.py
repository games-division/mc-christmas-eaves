"""The small elf villages of Frostheim (FROSTHEIM.md): three designs, each one file for a chunk and one for who lives there.

    uv run --with numpy --with scipy --with pillow python tools/build_hamlet.py [folder for the finished blocks]

Nine buildings round a green with a tree, a fire and a well, made with the same houses, furniture and villagers' days as Santa's
village (village_houses.py, village_street.py, village_folk.py). x is east and z south of the middle; y 0 is the top of the ground.
Read by dev.xmas.village.VillageTile and Townsfolk; where they go is Hamlets.java's business.
"""
import math, os, random, shutil, sys
import numpy as np
from scipy import ndimage

import village_finish, village_folk, village_houses, village_rooms, village_street, village_trades
from village_houses import HOMES, House, Plot
from village_nbt import Bytes, Flag, filled, pack, state
from village_trim import DOWN, EAST, MULTI, NORTH, SOUTH, WARM, WEST, Trim

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/xmas")
TILES, N = 4, 9 * 16               # as in Hamlets.java
X0 = Z0 = -72
Y0, HIGH, BLEND = -8, 64, 24
GREEN = 13                         # the paved middle, this far out
FENCE = "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
LAMP = "lantern[hanging=false,waterlogged=false]"
x_ = village_houses.x_
# what it's called, the seed, and which way round its buildings go
DESIGNS = [("hamlet_1", "Snowdrop", 11), ("hamlet_2", "Icicle End", 25), ("hamlet_3", "Mittenfold", 27)]
# which way each building faces, how far along its side of the green, and how far back its front stands
PLOTS = [("south", -14, 16), ("south", 0, 18), ("south", 14, 16), ("east", -4, 20), ("east", 9, 19), ("west", -4, 20), ("west", 9, 19), ("north", -15, 20), ("north", 15, 20)]
STORE = (x_("hot_chocolate", "holly_jumper", "pine_garland") + ["bread", "lantern", "lead"], ["barrel[facing=up,open=false]", "white_wool", "red_wool", "hay_block[axis=y]"])
PATHS = (["map", "spyglass", "lead", "xmas:north_pole_compass", "torch", "saddle"], ["cartography_table", "barrel[facing=up,open=false]", "bookshelf", "spruce_planks"])


def build(folder, name, seed):
    rnd = random.Random(seed)
    for m in (village_houses, village_street, village_rooms): m.rnd.seed(seed)
    B = np.zeros((N, HIGH, N), np.uint16)
    PALETTE, ENTITIES = {"minecraft:air": 0}, {}

    def st(n): return PALETTE.setdefault(n if ":" in n else "minecraft:" + n, len(PALETTE))

    def put(x, y, z, n, nbt=None):
        x, y, z = int(x), int(y), int(z)
        p = (x - X0, y - Y0, z - Z0)
        if nbt is None and n in ("xmas:set_down_mug", "xmas:plate"): nbt = filled(n, x * 7 + z * 3 + y)
        B[p] = st(n); ENTITIES.pop(p, None)
        if nbt is not None: ENTITIES[p] = nbt

    gx, gz = np.meshgrid(np.arange(N) + X0, np.arange(N) + Z0, indexing="ij")
    far, turn = np.hypot(gx, gz), np.arctan2(gz, gx)
    kept = far < 40 + 2.2 * np.sin(turn * 3 + seed) + 1.5 * np.sin(turn * 7 - seed)
    edge = np.where(kept, 0, np.minimum(255, np.ceil(ndimage.distance_transform_edt(~kept)))).astype(np.uint8)
    B.transpose(0, 2, 1)[kept, :6] = st("stone"); B.transpose(0, 2, 1)[kept, 6:9] = st("snow_block")
    H, street, yard = np.zeros((N, N), int), np.zeros((N, N), int), np.zeros((N, N), bool)
    street[far < GREEN + .4 * np.sin(turn * 5)] = 3
    wander = np.round(1.6 * np.sin(gz / 7 + seed)).astype(int)
    street[(np.abs(gx - wander) < 2.5) & (gz > 0) & kept] = 1       # the way in, from the south
    for a, b in np.argwhere(street > 0): put(a + X0, 0, b + Z0, rnd.choice(["cobblestone"] * 3 + ["stone_bricks"] * 2 + ["andesite", "gravel"]))
    g = dict(B=B, PALETTE=PALETTE, ENTITIES=ENTITIES, st=st, put=put, X0=X0, Y0=Y0, Z0=Z0, H=H, N=N, HIGH=HIGH, TILES=TILES, street=street, yard=yard, house=kept & (street == 0), Flag=Flag, edge=edge, kept=kept,
             HEART=(0, 1, 9), ROOMS=(-45, 46, -45, 46, 1, 54))
    names = []
    def known():
        if len(names) < len(PALETTE): names[:] = list(PALETTE)
        return names
    g["NAMES"] = known; g["DECO"] = deco = Trim(g)

    # ---- the buildings: the store and the pathfinder's are at the head of the green
    plots, taken = [], np.zeros((N, N), bool)
    for k, (face, along, out) in enumerate(PLOTS):
        w, d = (11, 10) if k in (1, 3) else rnd.choice([(9, 9), (10, 9), (9, 10), (10, 10), (9, 8)])
        out += rnd.choice((0, 0, 1)); a = along - w // 2
        x0, z0, nx, nz = {"south": (a, -out - d + 1, w, d), "north": (a, out, w, d), "east": (-out - d + 1, a, d, w), "west": (out, a, d, w)}[face]
        assert not taken[x0 - X0 - 1:x0 - X0 + nx + 1, z0 - Z0 - 1:z0 - Z0 + nz + 1].any(), (name, k)
        assert kept[x0 - X0 - 1:x0 - X0 + nx + 1, z0 - Z0 - 1:z0 - Z0 + nz + 1].all(), (name, k, "over the edge")
        taken[x0 - X0:x0 - X0 + nx, z0 - Z0:z0 - Z0 + nz] = True
        plots.append(Plot(x0, z0, w, d, face, 0))
    g["PLOTS"] = taken
    looks, houses = rnd.sample(HOMES, len(plots)), []
    for k, (p, look) in enumerate(zip(plots, looks)):
        h = House(g, p, look, ("Snug", "Stores"), "shop", *STORE) if k == 1 else House(g, p, look, ("The", "Pathfinder"), "shop", *PATHS) if k == 3 else House(g, p, look)
        h.build(); houses.append(h)
    for h in houses: h.inside()
    g["SWING"] = B.transpose(0, 2, 1)[yard].copy(); g["HOUSES"] = houses

    def at(kind, x, z, w, d, face):
        h = House(g, Plot(x, z, w, d, face, 0), HOMES[0], (), "outside"); h.jet = 0
        kind(h); return h

    # ---- the green
    at(village_street.tree, -3, -6, 7, 7, "south")
    leaves = {tuple(int(v) for v in q) for q in np.argwhere(np.isin(B, [i for n, i in PALETTE.items() if "_leaves" in n or "needles" in n])) if abs(q[0] + X0) < 5 and abs(q[2] + Z0 + 3) < 5}
    for x, y, z in leaves:
        for f, (dx, dz) in ((NORTH, (0, 1)), (SOUTH, (0, -1)), (WEST, (1, 0)), (EAST, (-1, 0))):
            if y % 2 == 0 and B[x + dx, y, z + dz] == 0: deco.run(x + dx + X0, y + Y0, z + dz + Z0, f, DOWN, MULTI if y % 4 else WARM)
    at(village_street.firepit, -10, 2, 5, 5, "south")
    at(village_street.well, 7, 3, 3, 3, "south")
    for x, z, face in ((8, -6, "west"), (-9, -6, "east"), (4, -11, "south"), (-7, -11, "south"), (4, 10, "north"), (-8, 9, "north")): at(village_street.bench_, x, z, 4, 1, face)
    for a, b in ((11, 1), (-12, -1), (3, 12), (-4, 12), (1, -12)):
        if B[a - X0, 1 - Y0, b - Z0] == 0:
            for y in (1, 2, 3): put(a, y, b, FENCE)
            put(a, 4, b, LAMP)
    # ---- the way in, under its name
    gate = 33; c = int(wander[0, gate - Z0])
    for x in (c - 4, c + 4):
        for y in range(1, 6): put(x, y, gate, "xmas:candy_cane_block[axis=y]")
        put(x, 6, gate, LAMP)
    for x in range(c - 3, c + 4): put(x, 5, gate, "stripped_spruce_log[axis=x]"); deco.run(x, 5, gate + 1, NORTH, DOWN, MULTI, 27); deco.run(x, 5, gate - 1, SOUTH, DOWN, MULTI, 27)
    words = {"messages": ["", name, "", ""], "color": "yellow", "has_glowing_text": True}
    put(c, 4, gate, "dark_oak_hanging_sign[attached=false,rotation=0,waterlogged=false]", {"id": "minecraft:hanging_sign", "front_text": words, "back_text": {**words, "messages": ["Santa's?", "Ask an elf", "the way", ""]}})

    ways = village_houses.pave(g, houses)
    # ---- what stands on the snow between and behind them
    tall = (B[:, 1 - Y0:14 - Y0, :] != 0).any(1)
    free = kept & ~tall & (B[:, -Y0, :] == st("snow_block")) & ndimage.binary_erosion(kept, iterations=2)
    for x, z in ways: free[x - X0, z - Z0] = False
    things, had = [(village_street.garden, 7, 6, 2), (village_street.woodpile, 3, 2, 2), (village_street.snow_family, 5, 2, 1), (village_street.fort, 5, 3, 1), (village_street.swing, 5, 3, 1), (village_street.tree, 5, 5, 6), (village_street.sled, 2, 4, 2), (village_street.raised, 4, 3, 3), (village_street.tree, 7, 7, 3)], {}
    for kind, w, d, most in things:
        for _ in range(most):
            face = rnd.choice(("south", "north", "east", "west")); nx, nz = (w, d) if face in ("south", "north") else (d, w)
            s = np.zeros((N + 1, N + 1)); s[1:, 1:] = np.cumsum(np.cumsum(~free, 0, dtype=float), 1)
            ok = np.argwhere(s[nx:, nz:] - s[:-nx, nz:] - s[nx:, :-nz] + s[:-nx, :-nz] == 0)
            if not len(ok): continue
            a, b = (int(v) for v in rnd.choice(list(ok)))
            at(kind, a + X0, b + Z0, w, d, face); free[a - 1:a + nx + 1, b - 1:b + nz + 1] = False; had.setdefault(kind.__name__, []).append((a + X0 + nx // 2, b + Z0 + nz // 2))
    print(f"---- {name}: lights, garland and icing:", deco.finish(), "| outdoors:", {k: len(v) for k, v in had.items()})
    print("unseen lights:", village_houses.light(g, houses, True))
    village_finish.tidy(g)
    folk = people(g, houses, had, seed)
    village_houses.check(g); village_folk.check(g, folk.w.S)
    print("chinks of daylight indoors:", village_finish.chinks(g)[:5])
    assert not (B.any(1) & ~kept).any(), "something's built over the edge"
    write(folder, g); open(os.path.join(OUT, folder + "_folk.nbt"), "wb").write(pack(village_folk.nbt(folk)))
    return g


def people(g, houses, had, seed):
    t = village_folk.Town(g)
    t.rnd = random.Random(seed); t.names = sorted(t.names); t.rnd.shuffle(t.names); t.benches += t.rides; t.used = set()

    def counter(h):
        out = []
        for u in (5, 7):
            x, z = h.p.at(u, h.d - 3); turn = village_houses.ROUND
            out.append(t.spot(x, 1, z, turn[(turn.index("south") + turn.index(h.p.face)) % 4], "serve", (40, 90)))
        return out
    t.worker("storekeeper", counter(houses[1]), "minecraft:bread"); t.folk[-1]["trades"] = "hamlet_store"
    t.worker("pathfinder", counter(houses[3]), "xmas:north_pole_compass"); t.folk[-1]["trades"] = "hamlet_pathfinder"
    for i in range(2):
        work = [t.spot(x + dx, 1, z + 3, "north", "stack", (10, 25)) for x, z in had.get("woodpile", [(0, 9)]) for dx in (0, 1)]
        t.worker("woodcutter", work, "minecraft:iron_axe", late=i * 400)
    t.worker("knitter", t.take(t.counters((-45, -45, 45, 45), 1), 2, apart=3), "minecraft:white_wool")
    t.worker("baker", t.take([p for p in t.counters((-45, -45, 45, 45), 1) if p["do"] == "bake"], 2, apart=1), "minecraft:bread")
    sights = [t.spot(round(9.5 * math.cos(a)), 1, round(9.5 * math.sin(a)), "south", "talk", (20, 50)) for a in (.3, 1.2, 2.2, 3.3, 4.2, 5.4)]
    for p in sights: p["yaw"] = round(math.degrees(math.atan2(p["at"][0], -p["at"][2]))) % 360          # towards the middle
    left = len([b for b in t.homes if b["head"] not in t.used])
    for i in range(min(left, 5)): t.worker("shopper", t.rnd.sample(sights, 3) + [t.spot(*g["HEART"], "north", "look", (10, 30))], ("", "xmas:small_present", "minecraft:carrot")[i % 3], late=t.rnd.randint(0, 1500))
    lost = t.routes()
    print("elves:", len(t.folk), "| can't get there:", len(lost), lost[:3])
    assert not lost
    return t


def write(folder, g):
    """One file for each chunk. A castle (build_castle.py) is bigger, on a slope, and has somebody posted in it."""
    path = os.path.join(OUT, folder); shutil.rmtree(path, ignore_errors=True); os.makedirs(path)
    B, names, total = g["B"], list(g["PALETTE"]), 0
    tiles, x0, y0, z0 = (g.get(k, v) for k, v in (("TILES", TILES), ("X0", X0), ("Y0", Y0), ("Z0", Z0)))
    for i in range(tiles * 2 + 1):
        for j in range(tiles * 2 + 1):
            e = g["edge"][i * 16:i * 16 + 16, j * 16:j * 16 + 16]
            if e.min() > BLEND: continue
            part = B[i * 16:i * 16 + 16, :, j * 16:j * 16 + 16].transpose(1, 2, 0)
            part = part[:int(max(np.flatnonzero(part.any((1, 2))), default=-1)) + 1]
            used, idx = np.unique(np.append(part.ravel(), 0), return_inverse=True)
            assert len(used) <= 256
            here = lambda x, z: (x - x0) // 16 == i and (z - z0) // 16 == j
            more = {}
            if "GIANTS" in g: more["giants"] = [{"x": int(a - x0) % 16, "y": 1, "z": int(c - z0) % 16, "look": n} for a, c, n in g["GIANTS"] if here(a, c)]
            if "posts" in g:
                more["garrison"] = [{"x": (a - x0) % 16, "y": b, "z": (c - z0) % 16, "yaw": yaw, "kind": kind} for a, b, c, yaw, kind in g["posts"] if here(a, c)]
                more["rim"] = Bytes(g["rim"][i * 16:i * 16 + 16, j * 16:j * 16 + 16].T.tobytes())
            data = pack({"y": y0, "palette": [state(names[k]) for k in used], "blocks": Bytes(idx[:-1].astype(np.uint8).tobytes()), "edge": Bytes(e.T.tobytes()),
                         "entities": [{"x": a % 16, "y": b, "z": c % 16, "nbt": n} for (a, b, c), n in sorted(g["ENTITIES"].items(), key=lambda q: q[0]) if a // 16 == i and c // 16 == j], **more})
            open(os.path.join(path, f"{i - tiles}_{j - tiles}.nbt"), "wb").write(data); total += len(data)
    print(total // 1024, "KB")


if __name__ == "__main__":
    for design in DESIGNS:
        g = build(*design)
        if len(sys.argv) > 1:
            import pickle
            pickle.dump(dict(B=g["B"], P=list(g["PALETTE"]), H=g["H"], edge=g["edge"], X0=X0, Y0=Y0, Z0=Z0), open(os.path.join(sys.argv[1], design[0] + ".pkl"), "wb"))
