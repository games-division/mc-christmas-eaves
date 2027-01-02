"""The Frost Giants' villages of Frostheim (FROSTHEIM.md): two designs, one file for each chunk.

    uv run --with numpy --with scipy --with pillow python tools/build_giants.py [folder for the finished blocks]

Three longhalls and a great fire, for people seven blocks tall: doors nine high, tables to walk under, and what's worth having up on
the shelves. Written as the elves' small villages are (build_hamlet.py), with who sits where round the fire.
x is east and z south of the middle; y 0 is the top of the ground. They go in the snowy pine forest: see Hamlets.java.
"""
import math, os, random, sys
import numpy as np
from scipy import ndimage

from build_hamlet import HIGH, N, X0, Y0, Z0, write
from village_houses import log, slab, stairs, trapdoor
from village_nbt import state

ROUND = ["south", "west", "north", "east"]
LAMP = "lantern[hanging=true,waterlogged=false]"
CHAIN = "iron_chain[axis=y,waterlogged=false]"
FENCE = "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
# folder, seed, and which side the chief's hall is on: the way in is always from the south
DESIGNS = [("giants_1", 5, "north"), ("giants_2", 16, "east")]


def fire(signal=False): return f"campfire[facing=north,lit=true,signal_fire={str(signal).lower()},waterlogged=false]"
def barrel(facing="up"): return f"barrel[facing={facing},open=false]"
def bone(axis="y"): return f"bone_block[axis={axis}]"


class Hall:
    """u runs across, 0 in the middle; v from the front wall to the back. Its door faces the fire."""

    def __init__(self, g, side, out, half, deep, chief, rnd):
        self.g, self.k, self.out, self.half, self.deep, self.chief, self.rnd = g, ROUND.index(side), out, half, deep, chief, rnd
        self.roof = rnd.choice(["dark_oak", "spruce"]) if not chief else "dark_oak"

    def at(self, u, v):
        x, z = u, self.out + v                                     # as if it stood to the south, its door to the north
        for _ in range(self.k): x, z = -z, x
        return x, z

    def put(self, u, y, v, name, nbt=None): self.g["put"](*self.at(u, v)[:1], y, self.at(u, v)[1], name, nbt)
    def get(self, u, y, v):
        x, z = self.at(u, v); return self.g["B"][x - X0, y - Y0, z - Z0]

    def face(self, name): return ROUND[(ROUND.index(name) + self.k) % 4]
    def axis(self, a): return a if a == "y" or self.k % 2 == 0 else {"x": "z", "z": "x"}[a]

    def box(self, u0, y0, v0, u1, y1, v1, name):
        for u in range(u0, u1 + 1):
            for y in range(y0, y1 + 1):
                for v in range(v0, v1 + 1): self.put(u, y, v, name() if callable(name) else name)

    def stone(self): return self.rnd.choice(["cobblestone"] * 4 + ["stone_bricks"] * 2 + ["andesite", "packed_ice", "xmas:ice_bricks"])
    def slope(self, u): return 10 + self.half + 1 - abs(u)          # the height of the roof

    def build(self):
        h, d, rnd = self.half, self.deep, self.rnd
        course = ["spruce_log" if y % 3 == rnd.randrange(3) else "stripped_spruce_log" for y in range(12)]
        bark = lambda a, y: log(course[y], self.axis(a))
        self.box(-h, 0, 0, h, 0, d, lambda: rnd.choice(["spruce_planks"] * 5 + ["dark_oak_planks"] * 2 + ["stripped_spruce_wood[axis=y]"]))
        for y in range(1, 11):                                      # whole trees, laid on each other
            for v in range(d + 1):
                for u in (-h, h): self.put(u, y, v, self.stone() if y < 3 else bark("z", y))
            for u in range(-h, h + 1):
                for v in (0, d): self.put(u, y, v, self.stone() if y < 3 else bark("x", y))
            if y > 2:                                               # their ends stick out at the corners
                for u in (-h, h):
                    for v, o in ((0, -1), (d, 1)):
                        if y % 2: self.put(u, y, v + o, bark("z", y))
                        else: self.put(u + (1 if u > 0 else -1), y, v, bark("x", y))
        for u in range(-h + 1, h):                                  # the gables
            for y in range(11, self.slope(u)):
                for v in (0, d): self.put(u, y, v, rnd.choice(["spruce_planks", "spruce_planks", "stripped_spruce_wood[axis=y]"]))
        snow = ndimage.gaussian_filter(np.random.default_rng(rnd.randrange(1 << 30)).random((h * 2 + 5, d + 7)), 1.5)
        deep = np.quantile(snow, .6)
        for v in range(-2, d + 3):                                  # the roof, under patches of snow
            for u in range(-h - 1, h + 2):
                y = self.slope(u)
                if u == 0:
                    self.put(0, y - 1, v, log(self.roof + "_log", self.axis("z"))); self.put(0, y, v, log(self.roof + "_log", self.axis("z"))); continue
                # a player can't get in under the eaves, and it's two thick from inside
                self.put(u, y - 1, v, self.roof + "_planks")
                self.put(u, y, v, "snow_block" if snow[u + h + 2, v + 3] > deep else stairs(self.roof, self.face("east" if u < 0 else "west")))
        for v in (-3, d + 3):                                       # tusks, crossed at the ends of the ridge
            top = self.slope(0)
            for s in (-1, 1):
                for i, (a, b) in enumerate(((0, 0), (1, 1), (2, 2), (2, 3), (2, 4), (1, 5))): self.put(s * a, top + b - 1, v, bone("y" if i > 2 else self.axis("x") if i else "y"))
        for v in range(3, d - 1, 5):                                # beams across, and lanterns as big as a barrel
            self.box(-h + 1, 11, v, h - 1, 11, v, log("stripped_spruce_log", self.axis("x")))
            self.lantern(0, 10, v)
        # the way in, between two tusks, under a lintel
        self.box(-2, 1, 0, 2, 9, 0, "air")
        for s in (-1, 1):
            self.box(s * 3, 1, -1, s * 3, 8, -1, bone()); self.put(s * 3, 9, -2, bone()); self.put(s * 2, 10, -2, bone(self.axis("x"))); self.put(s * 3, 8, -2, bone())
            self.put(s * 5, 6, -1, f"wall_torch[facing={self.face('north')}]")
        self.box(-4, 10, -1, 4, 10, -1, log("stripped_dark_oak_log", self.axis("x")))
        self.box(-2, 1, 1, 2, 1, 1, "air")
        self.shield(0, 13, -1)
        for v in range(2, d, 4):                                    # light along the walls
            for s, f in ((-1, "east"), (1, "west")): self.put(s * (h - 1), 8, v, f"wall_torch[facing={self.face(f)}]")
        self.hearth(h - 3, 3)
        self.table(-h + 3, 5, 7 if not self.chief else 9)
        self.shelf(-1, d)
        if self.chief: self.throne(d)
        else: self.bed(h - 1, d)
        for u, v in ((0, 2), (1, 2), (0, 3), (-1, 3), (1, 3), (0, 4), (1, 4), (-1, 4), (0, 5)): self.put(u, 1, v, "brown_carpet" if (u + v) % 3 else "white_carpet")

    def lantern(self, u, y, v):
        self.put(u, y, v, CHAIN); self.put(u, y - 1, v, "shroomlight")
        for s, (du, dv) in {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}.items():
            self.put(u + du, y - 1, v + dv, trapdoor("spruce", self.face(s)))

    def shield(self, u, y, v):
        """Over the door: a round shield of planks, with an ice boss."""
        for a in range(-2, 3):
            for b in range(-2, 3):
                if abs(a) + abs(b) > 3: continue
                self.put(u + a, y + b, v, "blue_ice" if a == b == 0 else log("stripped_dark_oak_wood") if abs(a) + abs(b) > 2 or 2 in (abs(a), abs(b)) else ("light_blue_terracotta" if (a > 0) == (b > 0) else "white_terracotta"))

    def hearth(self, u, v):
        self.box(u - 1, 1, v - 1, u + 2, 1, v + 2, self.stone)
        self.box(u, 1, v, u + 1, 1, v + 1, "magma_block")
        self.put(u, 2, v, fire()); self.put(u + 1, 2, v + 1, fire())

    def table(self, u, v, long):
        plank = lambda: self.rnd.choice(["dark_oak_planks"] * 3 + ["spruce_planks"])
        self.box(u - 1, 3, v, u + 1, 3, v + long - 1, plank)        # high enough to walk about beneath
        for a in (-1, 1):
            for b in (v, v + long - 1): self.box(u + a, 1, b, u + a, 2, b, log("dark_oak_log"))
        for b in range(v, v + long): self.put(u + 2, 1, b, log("stripped_spruce_log", self.axis("z")))      # a bench, and so a step up
        self.put(u + 2, 2, v + 2, slab("spruce"))
        # a mug as big as you are, a roast, a loaf, and one small thing worth having
        m = v + 1
        self.box(u - 1, 4, m, u, 5, m + 1, log("stripped_dark_oak_log")); self.box(u - 1, 6, m, u, 6, m + 1, "snow_block")
        self.put(u + 1, 5, m, trapdoor("dark_oak", self.face("east")))
        self.box(u - 1, 4, v + 4, u, 4, v + 5, "brown_terracotta"); self.put(u, 5, v + 4, "granite"); self.put(u + 1, 4, v + 4, bone(self.axis("x")))
        self.put(u + 1, 4, v + long - 1, barrel(), larder())
        if long > 7: self.put(u - 1, 4, v + long - 1, "chest[facing=%s,type=single,waterlogged=false]" % self.face("east"), hoard())

    def shelf(self, side, d):
        """Along the wall above the table, over the heads of everyone but them: up the barrels stacked in the corner."""
        w = side * (self.half - 1)
        for v in range(4, d): self.put(w, 6, v, slab("spruce", "top"))
        for v in range(4, d - 5, 4): self.put(w, 5, v, stairs("spruce", self.face("west"), "top"))
        for n, v in enumerate(range(d - 5, d)):                      # 5, 4, 3, 2 and 1 high: the way up, from the corner
            for y in range(1, 6 - n):
                self.put(w, y, v, barrel() if y == 5 - n else self.rnd.choice(["spruce_planks", "hay_block[axis=y]", log("spruce_log", self.axis("x"))]), larder() if y == 5 - n and n in (0, 3) else None)
        for v in range(d - 5, d): self.put(w, 6, v, "air")
        goods = ["decorated_pot[cracked=false,facing=north,waterlogged=false]", "skeleton_skull[powered=false,rotation=4]", "amethyst_block", LAMP.replace("true", "false", 1), "blue_ice"]
        self.rnd.shuffle(goods)
        for v, n in zip(range(5, d - 6, 2), goods): self.put(w, 7, v, n)
        self.put(w, 7, 4, "chest[facing=%s,type=single,waterlogged=false]" % self.face("east"), hoard())

    def bed(self, u1, d):
        self.box(u1 - 4, 1, d - 9, u1, 1, d - 1, log("spruce_log", self.axis("z")))
        fur = lambda: self.rnd.choice(["brown_wool"] * 4 + ["gray_wool", "light_gray_wool"])
        self.box(u1 - 3, 2, d - 8, u1 - 1, 2, d - 4, fur); self.box(u1 - 4, 2, d - 9, u1, 2, d - 9, log("spruce_log", self.axis("x")))
        for u in (u1 - 4, u1): self.box(u, 2, d - 9, u, 2, d - 1, log("spruce_log", self.axis("z"))); self.box(u, 3, d - 1, u, 4, d - 1, bone())
        self.box(u1 - 3, 2, d - 3, u1 - 1, 2, d - 1, "white_wool")

    def throne(self, d):
        self.box(-2, 1, d - 4, 4, 1, d - 1, self.stone)
        self.box(0, 2, d - 3, 2, 3, d - 1, "packed_ice"); self.box(0, 4, d - 1, 2, 8, d - 1, "blue_ice")
        for u in (-1, 3): self.box(u, 2, d - 3, u, 5, d - 2, log("stripped_dark_oak_log")); self.box(u, 2, d - 1, u, 9, d - 1, bone())
        self.box(0, 4, d - 3, 2, 4, d - 2, "white_carpet")
        self.put(4, 2, d - 2, "chest[facing=%s,type=single,waterlogged=false]" % self.face("north"), hoard())


def hoard(): return {"id": "minecraft:chest", "LootTable": "xmas:chests/giants_hall"}
def larder(): return {"id": "minecraft:barrel", "LootTable": "xmas:chests/giants_larder"}


def build(folder, seed, chief):
    rnd = random.Random(seed)
    B = np.zeros((N, HIGH, N), np.uint16)
    PALETTE, ENTITIES = {"minecraft:air": 0}, {}

    def st(n): return PALETTE.setdefault(n if ":" in n else "minecraft:" + n, len(PALETTE))

    def put(x, y, z, n, nbt=None):
        p = (int(x) - X0, int(y) - Y0, int(z) - Z0)
        B[p] = st(n); ENTITIES.pop(p, None)
        if nbt is not None: ENTITIES[p] = nbt

    gx, gz = np.meshgrid(np.arange(N) + X0, np.arange(N) + Z0, indexing="ij")
    far, turn = np.hypot(gx, gz), np.arctan2(gz, gx)
    kept = far < 45 + 1.6 * np.sin(turn * 3 + seed) + 1.2 * np.sin(turn * 7 - seed)
    edge = np.where(kept, 0, np.minimum(255, np.ceil(ndimage.distance_transform_edt(~kept)))).astype(np.uint8)
    B.transpose(0, 2, 1)[kept, :6] = st("stone"); B.transpose(0, 2, 1)[kept, 6:9] = st("snow_block")
    g = dict(B=B, PALETTE=PALETTE, ENTITIES=ENTITIES, put=put, edge=edge, GIANTS=[])

    # ---- trodden ground: round the fire, to each door and out to the south
    wander = np.round(1.5 * np.sin(gz / 8 + seed))
    trod = far < 13.5 + np.sin(turn * 5 + seed)
    trod |= (np.abs(gx - wander) < 3.5) & (gz > 0) & kept
    sides = [chief] + [s for s in ("north", "east", "west") if s != chief]
    for s in sides: trod |= {"north": (np.abs(gx) < 3) & (gz < 0) & (gz > -18), "east": (np.abs(gz) < 3) & (gx > 0) & (gx < 18), "west": (np.abs(gz) < 3) & (gx < 0) & (gx > -18)}[s]
    for a, b in np.argwhere(trod): put(a + X0, 0, b + Z0, rnd.choice(["packed_mud"] * 3 + ["coarse_dirt"] * 3 + ["gravel"] * 2 + ["snow_block"]))

    halls = [Hall(g, s, 16, 7 if s == chief else 6, 20 if s == chief else 17, s == chief, rnd) for s in sides]
    for h in halls: h.build()

    # ---- the great fire: whole trees, leaning together over the flames
    for x in range(-5, 6):
        for z in range(-5, 6):
            r = math.hypot(x, z)
            if r < 5.4 and r > 4: put(x, 1, z, rnd.choice(["cobblestone", "blackstone", "basalt[axis=y]", "stone"]))
            elif r <= 4: put(x, 0, z, "magma_block" if r < 3 else "blackstone"); put(x, 1, z, fire() if r < 3.3 else "air")
    for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
        for y in range(1, 8):
            k = max(0, 4 - (y * 4 + 3) // 7); put(a * k, y, b * k, "spruce_log[axis=y]" if y > 2 else "basalt[axis=y]")
    # a log each side to sit on, and who sits there
    sitting = []
    for s, (nx, nz) in {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}.items():
        long = 5 if s != "south" else 0
        if not long: continue
        for i in range(-long, long + 1):
            for o in (10, 11): put(nx * o + nz * i, 1, nz * o + nx * i, log(rnd.choice(["spruce_log", "spruce_log", "stripped_spruce_log"]), "x" if nz else "z"))
        places = (-3, 3) if s == chief else ((-3, 3) if s == sides[1] else (0,))
        for i in places: sitting.append((nx * 8 + nz * i, nz * 8 + nx * i))
    looks = [0, 4, 1, 3, 2]; rnd.shuffle(looks)
    for (x, z), n in zip(sitting, looks): g["GIANTS"].append((x, z, n))

    # ---- between the halls
    corners = [(-1, -1), (1, -1), (-1, 1), (1, 1)]; rnd.shuffle(corners)
    for make, (a, b) in zip((rack, boulders, trees, sled), corners): make(g, a * 24, b * 24, rnd)
    for s in (-1, 1): gatepost(g, s * 7 + int(wander[0, 36 - Z0]), 35, s)
    for a, b in ((-15, 9), (15, 9)): brazier(g, a, b)
    for i, (a, b) in enumerate(((-12, 27), (12, 27), (-33, -13), (33, -13), (-13, -33), (13, -33), (34, 13), (-34, 13))): rock(g, a, b, rnd, 1.6 if i % 2 else 2.2)
    assert not (B.any(1) & ~kept).any(), "something's built over the edge"
    check(g, halls)
    write(folder, g); return g


def rock(g, x, z, rnd, r):
    for a in range(-3, 4):
        for b in range(-3, 4):
            for y in range(1, 5):
                if math.sqrt(a * a + b * b + (y - 1) ** 2 * 1.3) < r + rnd.random() * .5: g["put"](x + a, y, z + b, rnd.choice(["packed_ice", "packed_ice", "blue_ice", "snow_block"]))


def rack(g, x, z, rnd):
    """Hides and fish, hung up to dry out of everybody else's reach."""
    put = g["put"]
    for a in (-5, 5):
        for y in range(1, 8): put(x + a, y, z, "spruce_log[axis=y]")
    for a in range(-6, 7): put(x + a, 8, z, "stripped_spruce_log[axis=x]")
    for a, n in ((-3, "brown_wool"), (1, "white_wool")):
        for i in range(3):
            for y in range(4, 8):
                if not (y == 4 and i == 1): put(x + a + i, y, z, n)
    put(x + 4, 7, z, CHAIN); put(x + 4, 6, z, "dried_kelp_block"); put(x - 4, 7, z, CHAIN); put(x - 4, 6, z, "dried_kelp_block")
    put(x - 2, 1, z + 2, barrel(), larder())


def boulders(g, x, z, rnd):
    """What they throw, in a heap."""
    for a, b, r in ((0, 0, 2.6), (-4, 1, 1.7), (3, -3, 1.9), (2, 4, 1.4), (-3, -4, 1.3)): rock(g, x + a, z + b, rnd, r)


def trees(g, x, z, rnd):
    """Firewood: trunks, and the block they're split on with an axe as long as a boat."""
    put = g["put"]
    for y, w in ((1, 4), (2, 3), (3, 2), (4, 1)):
        for a in range(-w, w): 
            for b in range(-4, 5): put(x + a, y, z + b, "spruce_log[axis=z]")
    s = -1 if x > 0 else 1
    for a in (0, 1):
        for b in (0, 1):
            for y in (1, 2): put(x + s * 7 + a, y, z + b, "stripped_spruce_log[axis=y]" if y == 2 else "spruce_log[axis=y]")
    for y in range(4, 9): put(x + s * 7, y, z, "stripped_dark_oak_log[axis=y]")
    for b in (-1, 0, 1): put(x + s * 7, 3, z + b, "iron_block" if b else "stripped_dark_oak_log[axis=y]")


def sled(g, x, z, rnd):
    """A sledge with a load of logs and hay, its runners curling up in front."""
    put = g["put"]
    for a in (-2, 2):
        for b in range(-5, 6): put(x + a, 1, z + b, "stripped_dark_oak_log[axis=z]")
        put(x + a, 2, z + 6, "stripped_dark_oak_log[axis=y]"); put(x + a, 3, z + 6, "stripped_dark_oak_log[axis=y]"); put(x + a, 1, z + 6, "stripped_dark_oak_log[axis=y]")
    for a in range(-3, 4):
        for b in range(-5, 5): put(x + a, 2, z + b, "spruce_planks")
    for a in range(-2, 3):
        for b in range(-4, 4):
            for y in (3, 4):
                if y == 3 or abs(a) < 2: put(x + a, y, z + b, "hay_block[axis=y]" if b > 0 else "spruce_log[axis=z]")
    put(x, 5, z + 2, barrel(), larder())


def gatepost(g, x, z, s):
    """The way in is between two tusks as tall as trees."""
    for y in range(1, 4):
        for a in (0, 1):
            for b in (0, 1): g["put"](x + a * s, y, z + b, "stone_bricks" if y < 3 else "packed_ice")
    for y in range(4, 9): g["put"](x + s, y, z, bone())
    for i, y in ((0, 9), (-1, 10), (-2, 11), (-3, 11)): g["put"](x + s + i * s, y, z, bone("x" if i < -1 else "y"))
    g["put"](x - s * 2, 10, z, LAMP)


def brazier(g, x, z):
    for y in (1, 2, 3): g["put"](x, y, z, "blackstone" if y < 3 else "polished_blackstone")
    g["put"](x, 4, z, fire())


def check(g, halls):
    """Room for a giant at every seat and in every doorway; a way up to every chest and barrel for someone who can jump one block."""
    B = g["B"]; names = list(g["PALETTE"]); soft = {i for i, n in enumerate(names) if n == "minecraft:air" or "carpet" in n}
    free = np.isin(B, list(soft))
    for x, z, _ in g["GIANTS"]:
        room = free[x - X0 - 1:x - X0 + 2, 1 - Y0:9 - Y0, z - Z0 - 1:z - Z0 + 2]
        assert room.all(), ("no room to sit", x, z)
    for h in halls:
        for v in range(-4, 3):
            for u in (-1, 0, 1):
                for y in range(1, 9): assert h.get(u, y, v) in soft, ("no way in", u, y, v)
    low = {i for i, n in enumerate(names) if "trapdoor" in n or "torch" in n}
    open_ = free | np.isin(B, list(low))
    stand = np.zeros_like(free); stand[:, 1:-1] = open_[:, 1:-1] & open_[:, 2:] & ~open_[:, :-2]
    seen, todo = set(), [(0 - X0, 1 - Y0, 38 - Z0)]
    assert stand[todo[0]]
    while todo:
        p = todo.pop()
        if p in seen: continue
        seen.add(p); x, y, z = p
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for up in (1, 0, -1, -2, -3):
                q = x + a, y + up, z + b
                if stand[q] and (up < 1 or open_[x, y + 2, z]) and (up > -1 or open_[q[0], y + 1, q[2]]): todo.append(q)
    for (x, y, z), n in g["ENTITIES"].items():
        if "LootTable" not in n: continue
        assert any((x + a, y + c, z + b) in seen for a in range(-2, 3) for b in range(-2, 3) for c in (-1, 0, 1)), ("can't be reached", x + X0, y + Y0, z + Z0)
        if n["id"].endswith("chest"): assert open_[x, y + 1, z], ("the chest won't open", x + X0, y + Y0, z + Z0)
    print("giants:", len(g["GIANTS"]), "| chests and barrels:", sum("LootTable" in n for n in g["ENTITIES"].values()), "| blocks:", len(names))


if __name__ == "__main__":
    for design in DESIGNS:
        g = build(*design)
        if len(sys.argv) > 1:
            import pickle
            pickle.dump(dict(B=g["B"], P=list(g["PALETTE"]), edge=g["edge"], X0=X0, Y0=Y0, Z0=Z0), open(os.path.join(sys.argv[1], design[0] + ".pkl"), "wb"))
