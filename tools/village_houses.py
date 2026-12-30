"""The houses, shops and big buildings along the streets of Santa's village (FROSTHEIM.md), for build_village.py.

First a plan of plots, each facing a street; then each building, drawn as if it faced south: u runs along its front from left to
right as you look at it, v goes back from the front wall (0), y is up from the street (0). Floors are at 0 and 5, eaves at 9.
"""
import math
import random
import re

import numpy as np
from scipy import ndimage

from village_trim import DOWN, EAST, GARLAND, GOLD, GOLD_BERRY, ICICLE, MULTI, NORTH, RED, SOUTH, UP, WARM, WEST, WHITE_BERRY, Trim

rnd = random.Random(2026)
ROUND = ("south", "east", "north", "west")
FACE = {"south": SOUTH, "east": EAST, "north": NORTH, "west": WEST}
AIR, GLOW = "air", "ochre_froglight[axis=y]"
JOIN = "[east=false,north=false,south=false,waterlogged=false,west=false]"
HANG, STAND = "lantern[hanging=true,waterlogged=false]", "lantern[hanging=false,waterlogged=false]"
CHAIN = "iron_chain[axis=y,waterlogged=false]"
NEEDLES = "xmas:radiata_needles[distance=7,persistent=true,waterlogged=false]"
EAVE = 9
DYES = ("red", "green", "white", "yellow", "light_blue", "pink", "orange", "lime", "purple", "blue", "cyan", "magenta")


def stairs(kind, facing, half="bottom"): return f"{kind}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def slab(kind, half="bottom"): return f"{kind}_slab[type={half},waterlogged=false]"


def leaves(kind): return f"{kind}_leaves[distance=7,persistent=true,waterlogged=false]"


def trapdoor(kind, facing, half="bottom", open_=True): return f"{kind}_trapdoor[facing={facing},half={half},open={str(open_).lower()},powered=false,waterlogged=false]"


def log(kind, axis="y"): return f"{kind}[axis={axis}]"


# ---------------------------------------------------------------- looks: ground floor, upstairs, timbers, roof, its stairs, frames, door
class Look:
    def __init__(self, low, up, post, roof, tile, frame, door, leaf="xmas:radiata", floor="birch_planks", cane=False):
        self.low, self.up, self.post, self.roof, self.tile, self.frame, self.door, self.floor, self.cane = low, up, post, roof, tile, frame, door, floor, cane
        self.leaf = NEEDLES if leaf == "xmas:radiata" else leaves(leaf)


RED_ROOF, GINGER = ("xmas:red_roof_tiles", "xmas:red_roof_tile"), ("xmas:gingerbread_roof_tiles", "xmas:gingerbread_roof_tile")
GREEN_ROOF, BLUE_ROOF = ("waxed_oxidized_cut_copper", "waxed_oxidized_cut_copper"), ("prismarine_bricks", "prismarine_brick")
FROST_ROOF = "xmas:ice_bricks", "xmas:ice_brick"          # frosty blue (owner)
DARK_ROOF, PLUM_ROOF = ("dark_oak_planks", "dark_oak"), ("crimson_planks", "crimson")
OAK, SPRUCE, MANGROVE, BIRCH, CHERRY = (f"stripped_{k}_log" for k in ("dark_oak", "spruce", "mangrove", "birch", "cherry"))
HOMES = [
    Look("white_terracotta", "smooth_sandstone", OAK, *RED_ROOF, "dark_oak", "crimson"),
    Look("stone_bricks", "white_concrete", MANGROVE, *GREEN_ROOF, "warped", "mangrove", "flowering_azalea"),
    Look("red_terracotta", "calcite", SPRUCE, *RED_ROOF, "spruce", "warped"),
    Look("smooth_sandstone", "pink_terracotta", OAK, *GINGER, "cherry", "cherry", "cherry"),
    Look("light_blue_terracotta", "smooth_quartz", SPRUCE, *RED_ROOF, "birch", "birch"),
    Look("yellow_terracotta", "bone_block[axis=y]", MANGROVE, *GREEN_ROOF, "mangrove", "crimson", "flowering_azalea"),
    Look("bricks", "smooth_sandstone", OAK, *DARK_ROOF, "warped", "xmas:radiata"),
    Look("mangrove_planks", "mangrove_planks", BIRCH, *GREEN_ROOF, "birch", "birch"),
    Look("warped_planks", "smooth_quartz", BIRCH, *RED_ROOF, "warped", "crimson"),
    Look("xmas:gingerbread_block", "xmas:gingerbread_block", "xmas:candy_cane_block", *RED_ROOF, "cherry", "xmas:gingerbread", cane=True),
    Look("smooth_quartz", "smooth_quartz", "xmas:candy_cane_block", *RED_ROOF, "crimson", "crimson", "flowering_azalea", cane=True),
    Look("cherry_planks", "white_terracotta", CHERRY, *PLUM_ROOF, "cherry", "cherry", "cherry"),
    Look("stone_bricks", "yellow_terracotta", OAK, *BLUE_ROOF, "dark_oak", "warped"),
    Look("green_terracotta", "smooth_sandstone", BIRCH, *RED_ROOF, "crimson", "crimson"),
    Look("light_blue_terracotta", "white_terracotta", SPRUCE, *FROST_ROOF, "birch", "crimson"),
    Look("stone_bricks", "smooth_quartz", OAK, *FROST_ROOF, "dark_oak", "warped", "flowering_azalea"),
    Look("red_terracotta", "smooth_sandstone", MANGROVE, *FROST_ROOF, "crimson", "mangrove"),
    Look("smooth_quartz", "smooth_quartz", "xmas:candy_cane_block", *FROST_ROOF, "warped", "crimson", cane=True),
]

# ---------------------------------------------------------------- shops: sign, look, what's on the shelves (items), what stands about (blocks), where, size
x_ = lambda *n: [f"xmas:{k}" for k in n]
SHOPS = [
    ("The Humbug", "Jar", 10, x_("candy_cane", "glow_candy_cane", "chorus_candy_cane", "watermelon_candy_cane", "sour_apple_candy_cane"), x_("candy_cane_block[axis=y]", "sour_apple_candy_cane_block[axis=y]", "watermelon_candy_cane_block[axis=y]"), (-45, 42)),
    ("The Melting", "Mug", 0, x_("hot_chocolate", "santa_hot_chocolate", "reindeer_hot_chocolate", "snowman_hot_chocolate", "marshmallow"), ["barrel[facing=up,open=false]", "water_cauldron[level=3]", "smoker[facing=south,lit=true]"], (36, -14)),
    ("The Bauble", "Blower", 4, [f"xmas:{d}_bauble" for d in DYES], ["blast_furnace[facing=south,lit=true]", "red_stained_glass", "lime_stained_glass", "light_blue_stained_glass"], (60, 38)),
    ("The Itchy", "Jumper", 1, x_("santa_jumper", "holly_jumper", "reindeer_jumper", "penguin_jumper", "pudding_jumper", "snowman_jumper", "santa_hat"), ["loom[facing=south]", "red_wool", "green_wool", "white_wool"], (-58, 34)),
    ("Tinsel", "and Twine", 11, [f"xmas:{d}_tinsel" for d in ("gold", "silver", "red", "green", "blue", "pink")] + x_("pine_garland", "gold_berry_garland"), ["yellow_wool", "red_wool", "loom[facing=south]", "light_blue_wool"], (-30, -36)),
    ("Wick and", "Lantern", 5, x_("string_lights", "warm_white_string_lights", "icicle_lights", "star_lights") + ["lantern", "red_candle", "white_candle"], ["shroomlight", "red_candle[candles=4,lit=true,waterlogged=false]", "white_candle[candles=3,lit=true,waterlogged=false]", STAND], (24, 62)),
    ("The Star", "Maker", 12, [f"xmas:{d}_star" for d in ("gold", "diamond", "amethyst", "emerald", "ice", "radiant", "copper", "redstone")], ["anvil[facing=east]", "gold_block", "amethyst_block", "smithing_table"], (-112, 34)),
    ("The Toy", "Mender", 7, ["bundle", "minecart", "stick", "slime_ball", "music_disc_cat", "xmas:small_present"], ["crafting_table", "note_block[instrument=harp,note=0,powered=false]", "target[power=0]", "white_wool"], (-90, 62)),
    ("Crumb", "and Sons", 9, x_("gingerbread", "gingerbread_man", "gingerbread_woman", "chocolate_cake", "fruit_cake", "gingerbread_house"), x_("chocolate_cake[bites=0]", "gingerbread_house[facing=south]", "fruit_cake[bites=0]") + ["furnace[facing=south,lit=true]"], (10, 64)),
    ("Mugs and", "Plates", 8, x_("mug", "santa_mug", "reindeer_mug", "snowman_mug", "tree_mug", "candy_cane_mug", "plate"), ["decorated_pot[cracked=false,facing=south,waterlogged=false]", "xmas:set_down_mug", "xmas:plate"], (84, 40)),
    ("The Wreath", "Room", 13, x_("holly_wreath", "pine_garland", "white_berry_garland", "radiata_sapling") + ["sweet_berries"], ["moss_block", NEEDLES, "potted_spruce_sapling", "xmas:potted_radiata_sapling"], (66, -34)),
    ("The Snow", "Globe", 15, ["glass", "snowball", "xmas:ice_star", "powder_snow_bucket", "xmas:top_hat"], ["glass", "snow_block", "xmas:snowy_ice_bricks", "xmas:polished_ice"], (-76, -40)),
    ("Tick Tock", "Clocks", 6, ["clock", "compass", "recovery_compass", "clock", "spyglass"], ["waxed_copper_block", "smithing_table", "gold_block"], (-54, 8)),
    ("The Bell", "Foundry", 2, ["bell", "saddle", "lead", "gold_ingot", "iron_nugget"], ["blast_furnace[facing=south,lit=true]", "anvil[facing=east]", "gold_block", "bell[attachment=floor,facing=north,powered=false]"], (112, 22)),
    ("The Odd", "Sock", 3, x_("stocking", "small_present", "candy_cane", "red_bauble") + ["rabbit_foot"], ["red_wool", "white_wool", "chest[facing=south,type=single,waterlogged=false]"], (-66, 80)),
    ("Puff", "and Blow", 4, x_("inflatable", "top_hat", "bonnet") + ["wind_charge", "bundle"], ["piston[extended=false,facing=up]", "red_wool", "yellow_wool", "light_blue_wool"], (-20, 108)),
    ("The Warm", "Loaf", 0, ["bread", "cookie", "pumpkin_pie", "cake", "xmas:fruit_mince_pie", "wheat"], ["furnace[facing=south,lit=true]", "smoker[facing=south,lit=true]", "hay_block[axis=y]", "barrel[facing=up,open=false]"], (24, 32)),
    ("Pick", "and Mix", 10, [f"xmas:{d}_sugar" for d in DYES[:8]] + x_("candy_cane", "marshmallow", "gumdrop"), [f"xmas:gumdrop[colour={c}]" for c in ("red", "green", "yellow", "purple")] + ["pink_stained_glass", "lime_stained_glass"], (-34, 62)),
    ("Deck", "the Halls", 13, x_("red_bauble", "gold_star", "holly_wreath", "gold_tinsel", "string_lights", "stocking", "pine_garland", "small_present"), x_("medium_present", "small_present", "gumdrop[colour=red]") + [NEEDLES], (14, -40)),
    ("The Cocoa", "Pot", 6, ["cocoa_beans", "xmas:chocolate_cake_slice", "xmas:chocolate_cake", "xmas:hot_chocolate", "cookie"], ["brown_concrete", "water_cauldron[level=3]", "xmas:chocolate_cake[bites=0]", "smoker[facing=south,lit=true]"], (72, 2)),
    ("The Cold", "Edge", -1, ["diamond_sword", "iron_axe", "bow", "crossbow", "trident", "shield", "spectral_arrow", "mace"], ["anvil[facing=east]", "grindstone[face=floor,facing=north]", "enchanting_table", "xmas:chiseled_ice_bricks"], (118, -44)),
]
JACK = ("Jack in", "the Box", 1, ["minecart", "slime_ball", "firework_rocket", "xmas:small_present", "bundle", "music_disc_cat"], ["note_block[instrument=harp,note=0,powered=false]", "red_wool", "yellow_wool", "target[power=0]"], (-110, -86))
COLD = Look("polished_deepslate", "xmas:ice_bricks", "stripped_dark_oak_log", "deepslate_tiles", "deepslate_tile", "dark_oak", "dark_oak", "xmas:radiata", "spruce_planks")
# name, second line, look, width, depth, where, what it is
BIG = [("Santa's", "House", Look("smooth_sandstone", "smooth_sandstone", "xmas:candy_cane_block", *RED_ROOF, "crimson", "crimson", "flowering_azalea", cane=True), 24, 15, (-34, -58), "santa"),
       ("Post", "Office", Look("bricks", "smooth_sandstone", MANGROVE, *GREEN_ROOF, "warped", "crimson"), 16, 17, (-24, 40), "post"),
       ("Feast", "Hall", Look("stone_bricks", "white_terracotta", OAK, *RED_ROOF, "dark_oak", "mangrove"), 17, 22, (42, 22), "feast"),
       ("The Sleeping", "Reindeer", Look("stone_bricks", "yellow_terracotta", OAK, *GINGER, "dark_oak", "spruce", "flowering_azalea"), 18, 13, (-10, 104), "inn"),
       ("Guildhall", "", Look("smooth_sandstone", "red_terracotta", BIRCH, *GREEN_ROOF, "warped", "warped"), 22, 13, (-46, -8), "guild")]


class Plot:
    def __init__(self, x0, z0, w, d, face, level): self.x0, self.z0, self.w, self.d, self.face, self.level = x0, z0, w, d, face, level

    def at(self, u, v):
        nx, nz = (self.w, self.d) if self.face in ("south", "north") else (self.d, self.w)
        x1, z1 = self.x0 + nx - 1, self.z0 + nz - 1
        return {"south": (self.x0 + u, z1 - v), "north": (x1 - u, self.z0 + v), "east": (x1 - v, z1 - u), "west": (self.x0 + v, self.z0 + u)}[self.face]


# ---------------------------------------------------------------- the plan
def plan(g):
    """Packs plots along the streets: big buildings and shops near where they're wanted, then homes wherever they fit."""
    X0, Y0, Z0, B, H, street, built, posts = (g[k] for k in ("X0", "Y0", "Z0", "B", "H", "street", "built", "posts"))
    n, plots = g["N"], []
    walk = (street > 0) & (street != 6)
    lamps = np.zeros((n, n), bool)
    for x, z in posts: lamps[x - X0, z - Z0] = True

    def pack(free, level, jobs, sizes, reach, most):
        if not free.any(): return
        a, b = np.where(free.any(1))[0], np.where(free.any(0))[0]
        a0, a1, b0, b1 = a[0] - 3, a[-1] + 4, b[0] - 3, b[-1] + 4
        free, lamp = free[a0:a1, b0:b1].copy(), lamps[a0:a1, b0:b1]
        street_ = (walk & (H == level))[a0:a1, b0:b1]
        taken = np.zeros_like(free)
        mx, mz = np.meshgrid(np.arange(a0, a1) + X0, np.arange(b0, b1) + Z0, indexing="ij")

        def sums(m):
            s = np.zeros((m.shape[0] + 1, m.shape[1] + 1)); s[1:, 1:] = np.cumsum(np.cumsum(m, 0, dtype=float), 1); return s

        def total(s, w, h):
            """The sum over the w by h block that starts at each cell."""
            shape = s.shape[0] - 1, s.shape[1] - 1
            out = np.full(shape, 1e9)
            if shape[0] >= w and shape[1] >= h: out[:shape[0] - w + 1, :shape[1] - h + 1] = s[w:, h:] - s[:-w, h:] - s[w:, :-h] + s[:-w, :-h]
            return out

        far = sums(ndimage.distance_transform_edt(~street_))

        def shifted(m, i, j):
            """m as seen from i, j further on."""
            out = np.full(m.shape, 1e9); p, q = m.shape
            out[max(0, -i):p - max(0, i), max(0, -j):q - max(0, j)] = m[max(0, i):p - max(0, -i), max(0, j):q - max(0, -j)]
            return out

        def best(choices, wish=None):
            blocked, hard, near, top = sums(~free | taken | lamp), sums(taken | ~(free | street_)), sums(taken), None
            for w, d in choices:
                for face in ROUND:
                    nx, nz = (w, d) if face in ("south", "north") else (d, w)
                    ok = total(blocked, nx, nz) == 0
                    if not ok.any(): continue
                    strip = {"south": (nx, 2, 0, nz), "north": (nx, 2, 0, -2), "east": (2, nz, nx, 0), "west": (2, nz, -2, 0)}[face]
                    row = {"south": (nx, 1, 0, nz), "north": (nx, 1, 0, -1), "east": (1, nz, nx, 0), "west": (1, nz, -1, 0)}[face]
                    ok &= shifted(total(hard, *strip[:2]), *strip[2:]) == 0
                    away = shifted(total(far, *row[:2]), *row[2:]) / w
                    ok &= away <= reach
                    if not ok.any(): continue
                    beside = total(near, nx + 2, nz + 2); beside = shifted(np.where(beside > 1e8, 0, beside), -1, -1); beside = np.where(beside > 1e8, 0, beside)
                    score = 1.6 * away - .05 * w * d - .22 * np.minimum(beside, 18)
                    if wish: score = score + .55 * np.hypot(mx + nx / 2 - wish[0], mz + nz / 2 - wish[1])
                    score = np.where(ok, score, 1e9)
                    i, j = np.unravel_index(np.argmin(score), score.shape)
                    s = score[i, j] + rnd.random() * .8
                    if top is None or s < top[0]: top = (s, i, j, w, d, face, nx, nz, strip)
            return top

        def take(t, job):
            _, i, j, w, d, face, nx, nz, strip = t
            taken[i:i + nx, j:j + nz] = True
            free[i + strip[2]:i + strip[2] + strip[0], j + strip[3]:j + strip[3] + strip[1]] = False   # the ground in front stays open
            p = Plot(int(i + a0 + X0), int(j + b0 + Z0), w, d, face, level); p.job = job; plots.append(p)

        for job, choices, wish in jobs:
            t = best(choices, wish)
            if t is None: print("no room for", job)
            else: take(t, job)
        for _ in range(most):
            t = best(rnd.sample(sizes, min(4, len(sizes)))) or best(sizes)
            if t is None: break
            take(t, None)

    def bare(level):
        out = ~(B[:, level + 1 - Y0:level + 22 - Y0, :] != 0).any(1)
        for x, z in posts: out[x - X0, z - Z0] = True            # only the lamp posts stand there: kept clear by themselves
        return out

    lots = g["house"] & bare(0) & (H == 0)
    jobs = [(b, [(b[3], b[4]), (b[4], b[3])] if b[6] not in ("feast", "post") else [(b[3], b[4])], b[5]) for b in BIG]
    jobs += [(s, [(11, 11), (12, 10), (10, 11), (11, 10), (10, 10)], s[5]) for s in SHOPS]
    pack(lots, 0, jobs, [(11, 10), (10, 10), (9, 10), (9, 9), (10, 9), (12, 9), (8, 9), (8, 8), (9, 8), (11, 9)], 3.2, 200)
    for level, _ in g["LEVELS"]:
        ledge = built & (street != 5) & (H == level) & bare(level)
        jobs = [(JACK, [(12, 9), (11, 9), (10, 8)], JACK[5])] if level == 8 else []
        pack(ledge, level, jobs, [(9, 9), (10, 9), (8, 9), (8, 8), (10, 8), (9, 8)], 3.2, 12)
    return plots


# ---------------------------------------------------------------- one building
class House:
    def __init__(self, g, plot, look, name=(), kind="home", goods=(), props=()):
        self.g, self.p, self.look, self.name, self.kind, self.goods, self.props = g, plot, look, name, kind, goods, props
        self.w, self.d, self.k = plot.w, plot.d, ROUND.index(plot.face)
        self.B, self.o, self.deco = g["B"], (g["X0"], g["Y0"], g["Z0"]), g["DECO"]

    def turn(self, name):
        name = re.sub(r"facing=(south|east|north|west)", lambda m: "facing=" + ROUND[(ROUND.index(m[1]) + self.k) % 4], name)
        if name.startswith("rail"):                             # a rail's shape names the two sides it joins
            a, b = (ROUND[(ROUND.index(q) + self.k) % 4] for q in re.search(r"shape=(\w+?)_(\w+?),", name).groups())
            a, b = (a, b) if a in ("north", "south") and b != "north" else (b, a)
            name = f"rail[shape={'east_west' if {a, b} == {'east', 'west'} else a + '_' + b},waterlogged=false]"
        return re.sub(r"axis=([xz])", lambda m: "axis=" + ("xz"[m[1] == "x"] if self.k % 2 else m[1]), name)

    def put(self, u, y, v, name, nbt=None):
        x, z = self.p.at(u, v); self.g["put"](x, y + self.p.level, z, self.turn(name), nbt)

    def get(self, u, y, v):
        x, z = self.p.at(u, v); return self.B[x - self.o[0], y + self.p.level - self.o[1], z - self.o[2]]

    def air(self, u, y, v): return self.get(u, y, v) == 0

    def fill(self, u0, y0, v0, u1, y1, v1, name):
        for u in range(min(u0, u1), max(u0, u1) + 1):
            for v in range(min(v0, v1), max(v0, v1) + 1):
                for y in range(y0, y1 + 1): self.put(u, y, v, name)

    def face(self, name): return FACE[ROUND[(ROUND.index(name) + self.k) % 4]]

    def trim(self, u, y, v, host, light=MULTI, garland=0, ice=None):
        """Along the lower edge of the block towards host: lights and garland, and icing over it."""
        x, z = self.p.at(u, v); y += self.p.level; f = self.face(host)
        if light or garland: self.deco.run(x, y, z, f, DOWN, light, garland)
        if ice is not None: self.deco.ice(x, y, z, f, UP, ice)

    def open_(self, u, v, y=2):
        """Is it outdoors there, with nothing built or planned?"""
        x, z = self.p.at(u, v)
        a, b = x - self.o[0], z - self.o[2]
        return not self.g["PLOTS"][a, b] and self.g["H"][a, b] <= self.p.level and self.B[a, y + self.p.level - self.o[1], b] == 0

    def sign(self, u, y, v, facing, lines, hanging=False):
        lines = ([""] if len([q for q in lines if q]) < 3 else []) + [q for q in lines if q]; lines = (lines + [""] * 4)[:4]
        side = {"messages": lines, "color": "yellow", "has_glowing_text": True}
        kind = "dark_oak_wall_hanging_sign" if hanging else "dark_oak_wall_sign"
        self.put(u, y, v, f"{kind}[facing={facing},waterlogged=false]", {"id": "minecraft:hanging_sign" if hanging else "minecraft:sign", "front_text": side, "back_text": side if hanging else {"messages": [""] * 4, "color": "black"}})

    def shelf(self, u, y, v, facing, n=0):
        """One of the game's shelves, with three things for sale on it."""
        byte = self.g["Flag"]
        items = [{"Slot": byte(k), "id": q if ":" in q else "minecraft:" + q, "count": 1} for k, q in enumerate(self.goods[(n * 3 + k) % len(self.goods)] for k in range(3))]
        self.put(u, y, v, f"spruce_shelf[facing={facing},powered=false,side_chain=unconnected,waterlogged=false]", {"id": "minecraft:shelf", "Items": items, "align_items_to_bottom": byte(1)})

    # ------------------------------------------------------------ the outside
    def build(self):
        w, d, L = self.w, self.d, self.look
        self.big = self.kind not in ("home", "shop")
        jet = self.jet = int(not self.big and L.cane is False and all(self.open_(u, -1, 6) and self.open_(u, -2, 6) for u in range(w)) and rnd.random() < .7)
        gable = self.gable = w <= d + 1 if self.big else (w <= 11 and rnd.random() < .62)
        tall = EAVE + (w if gable else d + jet) // 2 + 1
        for u in range(w):
            for v in range(d): self.fill(u, 1, v, u, tall + 2, v, AIR)
        run = d + jet
        for u in range(w):
            for v in range(d):
                edge = u in (0, w - 1) or v in (0, d - 1)
                self.put(u, 0, v, "stone_bricks" if edge else self.floor(u, v, 0))
                if edge: self.fill(u, 1, v, u, 4, v, L.low if not L.cane or (u in (0, w - 1)) + (v in (0, d - 1)) < 2 else log(L.post))
        for u in range(w):
            for v in range(-jet, d):
                edge = u in (0, w - 1) or v in (-jet, d - 1)
                self.put(u, 5, v, log(L.post, "x") if v in (-jet, d - 1) and not L.cane else log(L.post, "z") if u in (0, w - 1) and not L.cane else "smooth_quartz" if edge else self.floor(u, v, 5))
                if edge: self.fill(u, 6, v, u, 8, v, L.up)
        for u in range(w):                                      # timbers
            for v in range(-jet, d):
                if (u in (0, w - 1)) + (v in (-jet, d - 1)) == 2: self.fill(u, 6, v, u, 8, v, log(L.post)); self.fill(u, 1, max(v, 0), u, 4, max(v, 0), log(L.post))
        self.bays = [u for u in range(3, w - 3) if not L.cane and (u % 4 == 0 or w < 10 and u == w // 2 and False)]
        self.roof(gable, run)
        self.door = u0 = min((u for u in range(3, w - 3)), key=lambda u: (not (self.air_front(u)), abs(u - (w - 1) / 2) if self.big or self.kind == "shop" else abs(u - (3 if w % 2 else w - 4))))
        self.front(u0)
        self.sides()
        if self.big: self.grand()

    def air_front(self, u): return all(self.open_(u, -k, 1) for k in (1, 2, 3))

    def floor(self, u, v, y):
        if self.kind == "shop" and y == 0 or self.kind in ("post", "guild") and y == 0: return ("smooth_quartz", "red_terracotta" if self.w % 2 else "dark_prismarine")[(u + v) % 2]
        return (self.look.floor, "oak_planks", "xmas:radiata_planks", self.look.floor)[(u // 4 + v * 7 + (u + v * 3) // 5) % 4] if y or self.kind != "feast" else "spruce_planks"

    def roof(self, gable, run):
        w, d, jet, L = self.w, self.d, self.jet, self.look
        span = w if gable else run
        for r in range(span):
            s = min(r, span - 1 - r); y, first = EAVE + s, r < span / 2
            middle = span % 2 and r == span // 2
            if gable:
                for v in range(-jet - 1, d): self.put(r, y, v, L.roof if middle else stairs(L.tile, "east" if first else "west"))
                for v in (-jet, d - 1): self.fill(r, EAVE, v, r, y - 1, v, L.up) if y > EAVE else None
                self.trim(r, y, -jet - 2, "north", MULTI if self.p.x0 % 2 else WARM, 0, 0)
            else:
                v = r - jet
                for u in range(w): self.put(u, y, v, L.roof if middle else stairs(L.tile, "north" if first else "south"))
                for u in (0, w - 1): self.fill(u, EAVE, v, u, y - 1, v, L.up) if y > EAVE else None
        if not gable:
            for u in range(w):
                self.put(u, EAVE - 1, -jet - 1, stairs(L.tile, "north"))
                self.trim(u, EAVE - 1, -jet - 2, "north", MULTI if self.p.x0 % 2 else WARM, 0, 0)
            for c in ([w // 2] if w < 16 else [w // 4, w - 1 - w // 4]) if w > 8 else []: self.dormer(c)
        else:                                                  # a window in the gable, or a round one's worth of gold
            c = w // 2
            for u in ({c, w - 1 - c}):
                if w >= 8: self.put(u, EAVE + 1, -jet, "yellow_stained_glass")
                if w >= 13: self.put(u, EAVE + 2, -jet, "yellow_stained_glass")

    def dormer(self, c):
        L, f = self.look, -self.jet
        for v in range(f - 1, self.d):
            main = EAVE + v - f
            for a in range(-2, 3):
                top = EAVE + 5 - abs(a)
                if main == top: self.put(c + a, top, v, L.roof)
                if main >= top: continue
                if abs(a) < 2 and v > f: self.fill(c + a, max(EAVE, main), v, c + a, top - 1, v, AIR)
                if abs(a) == 2 and v >= f: self.fill(c + a, main, v, c + a, top - 1, v, L.up)
                self.put(c + a, top, v, L.roof if a == 0 else stairs(L.tile, "east" if a < 0 else "west"))
                if v == f and abs(a) < 2: self.fill(c + a, EAVE, v, c + a, top - 1, v, L.up)
                if v == f - 1: self.trim(c + a, top, v - 1, "north", 0, 0, 0)
        for y in (EAVE + 1, EAVE + 2): self.put(c, y, f, "yellow_stained_glass")

    def pane(self, u, y, v, colour="yellow"): self.put(u, y, v, f"{colour}_stained_glass_pane{JOIN}")

    def front(self, c):
        w, L, f, shop = self.w, self.look, -self.jet, self.kind != "home"
        doors = [c, c + 1] if self.big and w % 2 == 0 or w >= 16 else [c]
        for n, u in enumerate(doors):
            for y, half in ((1, "lower"), (2, "upper")): self.put(u, y, 0, f"{L.door}_door[facing=north,half={half},hinge={'right' if n else 'left'},open=false,powered=false]")
            self.put(u, 3, 0, log(L.post, "x"))
        near = set(range(min(doors) - 1, max(doors) + 2))
        for u in (min(doors) - 1, max(doors) + 1): self.fill(u, 1, 0, u, 3, 0, log(L.post) if not L.cane else "xmas:candy_cane_block[axis=y]")
        groups, run = [], []
        for u in range(1, w):                                   # the ground floor windows: bigger for shops
            if u in near or u == w - 1 or len(run) == (4 if shop else 2):
                if len(run) > (1 if shop else 0): groups.append(run)
                run = [] if u in near or u == w - 1 or not shop else []
                continue
            run.append(u)
        for n, r in enumerate(groups):
            for u in r:
                for y in ((2, 3) if shop else (2, 3)): self.pane(u, y, 0, "yellow" if y == 2 or not shop else ("red", "lime", "light_blue")[(u + n) % 3])
                if self.open_(u, -1, 1): self.put(u, 1, -1, L.leaf) if not shop else self.put(u, 4, -1, slab(("xmas:red_roof_tile", "smooth_quartz")[u % 2], "bottom")) if self.jet == 0 else None
        # Upstairs: windows with shutters, and boxes of greenery under them.
        spots = [u for u in range(2, w - 2) if (u - 2) % 4 in (0, 1)] if w % 4 in (0, 1, 2) else [u for u in range(3, w - 3) if (u - 3) % 4 in (0, 1)]
        spots = [u for u in spots if (u + 1 in spots or u - 1 in spots)]
        for u in spots:
            for y in (6, 7): self.pane(u, y + (1 if self.big else 0), f)
            if self.open_(u, f - 1, 5): self.put(u, 5, f - 1, L.leaf)
        for u in range(1, w - 1):
            if u not in spots and (u - 1 in spots or u + 1 in spots):
                side = "east" if u + 1 in spots else "west"
                for y in ((7, 8) if self.big else (6, 7)):
                    if self.open_(u, f - 1, y): self.put(u, y, f - 1, trapdoor(L.frame, "south"))
        for u in range(w): self.trim(u, 5, f - 1, "north", 0, (GARLAND, GOLD_BERRY, WHITE_BERRY)[self.p.z0 % 3]) if u not in spots else None
        for u in (min(doors) - 1, max(doors) + 1):              # a lantern each side of the door
            if self.open_(u, -1, 3):
                self.put(u, 3, -1, HANG if self.jet else "wall_torch[facing=south]")
                if self.jet: self.put(u, 4, -1, CHAIN)
        if not self.jet and not self.big and not shop:
            for u in near: self.put(u, 4, -1, L.roof if False else stairs(L.tile, "north"))
        if self.name:
            u = max(doors) + 2 if max(doors) + 2 < w - 1 else min(doors) - 2
            if self.jet: self.sign(u, 4, -1, "east", self.name, True)
            else: self.sign(u, 5, -1, "south", self.name); self.sign(u, 4 if self.big else 6, -1, "east", self.name, True)
        self.doors = doors

    def sides(self):
        """The other walls: timbers, and windows wherever they'd look out on anything."""
        w, d, L, f = self.w, self.d, self.look, -self.jet
        seen = lambda u, v, a, b, y: self.open_(u + a, v + b, y) and self.open_(u + 2 * a, v + 2 * b, y)
        for a, b, host, line in ((-1, 0, "east", [(0, v) for v in range(1, d - 1)]), (1, 0, "west", [(w - 1, v) for v in range(1, d - 1)]), (0, 1, "north", [(u, d - 1) for u in range(1, w - 1)])):
            n = len(line); mid = n / 2 - .5
            panes = [k for k in range(1, n - 1) if (k - int(mid)) % 5 in (0, 1)]
            for k, (u, v) in enumerate(line):
                if not L.cane and k not in panes and (k - int(mid)) % 5 == 3: self.fill(u, 6, v, u, 8, v, log(L.post))
                if k in panes:
                    for y0 in (2, 6 + (1 if self.big else 0)):
                        if seen(u, v, a, b, y0) and seen(u, v, a, b, y0 + 1): self.pane(u, y0, v); self.pane(u, y0 + 1, v)
                elif (k + 1 in panes or k - 1 in panes) and seen(u, v, a, b, 6) and seen(u, v, a, b, 8) and self.solid(u, 6, v):
                    y0 = 7 if self.big else 6
                    for y in (y0, y0 + 1): self.put(u + a, y, v + b, trapdoor(L.frame, {"east": "west", "west": "east", "north": "north"}[host]))
            if all(seen(u, v, a, b, 5) for u, v in line):
                for u, v in line: self.trim(u + a, 5, v + b, host if host != "north" else "south", 0, (GARLAND, GOLD_BERRY, WHITE_BERRY)[self.p.z0 % 3]) if self.big or self.kind == "shop" else None

    def solid(self, u, y, v): return not self.air(u, y, v)

    def grand(self):
        """What sets the big buildings apart: a pillared porch, tall windows in a timbered front, and a belfry on the roof."""
        w, d, L = self.w, self.d, self.look
        c0, c1, cane = min(self.doors), max(self.doors), "xmas:candy_cane_block[axis=y]"
        if all(self.open_(u, -k, 1) for u in range(c0 - 2, c1 + 3) for k in (1, 2, 3)):
            for u in (c0 - 2, c1 + 2): self.fill(u, 1, -2, u, 4, -2, cane)
            for u in range(c0 - 3, c1 + 4):
                s = min(u - (c0 - 3), c1 + 3 - u); y = 5 + s
                for v in (-1, -2, -3): self.put(u, y, v, L.roof if s * 2 == c1 - c0 + 6 else stairs(L.tile, "east" if u - (c0 - 3) < c1 + 3 - u else "west"))
                if 0 < s: self.fill(u, 5, -2, u, y - 1, -2, L.up)
                self.trim(u, y, -4, "north", MULTI, 0, 0)
            for u in (c0 - 1, c1 + 1): self.put(u, 4, -2, stairs(L.tile, "west" if u < c0 else "east", "top"))
            for u in {(c0 + c1) // 2, (c0 + c1 + 1) // 2}: self.put(u, 4, -1, HANG)
        if self.gable:                                          # the front, up into the gable: timbers, and three tall windows
            m0, m1 = (w - 1) // 2, w // 2
            for u in range(1, w - 1):
                top = EAVE + min(u, w - 1 - u) - 1
                if not L.cane and u % 4 == 0 and self.open_(u, -1, 7): self.fill(u, 6, 0, u, top, 0, log(L.post))
                if top >= EAVE + 2 and self.solid(u, EAVE, 0): self.put(u, EAVE, 0, log(L.post, "x") if not L.cane else "smooth_quartz")
            for off, high in ((0, 5), (3, 3)):
                for u in {m0 - off, m1 + off}:
                    for y in range(EAVE + 1, min(EAVE + 1 + high, EAVE + min(u, w - 1 - u) - 1)): self.put(u, y, 0, "yellow_stained_glass")
        ridge = EAVE + (w if self.gable else d) // 2
        a, b = w // 2, (d // 2 if not self.gable else 3)
        for i in (-1, 0, 1):                                    # the belfry
            for k in (-1, 0, 1):
                edge = abs(i) + abs(k) == 2
                self.fill(a + i, ridge - 1, b + k, a + i, ridge + 1, b + k, L.up)
                if edge: self.fill(a + i, ridge + 2, b + k, a + i, ridge + 4, b + k, log(L.post) if not L.cane else cane)
        self.put(a, ridge + 4, b, "bell[attachment=ceiling,facing=north,powered=false]")
        for i in range(-2, 3):
            for k in range(-2, 3):
                m = max(abs(i), abs(k))
                self.put(a + i, ridge + 5, b + k, L.roof if m < 2 else stairs(L.tile, ("east" if i < 0 else "west") if abs(i) == 2 else ("north" if k < 0 else "south")))
                if m == 2: self.trim(a + i, ridge + 5, b + k - 1, "north", MULTI, 0, 0) if k == -2 else None
        for i in (-1, 0, 1):
            for k in (-1, 0, 1): self.put(a + i, ridge + 6, b + k, L.roof if (i, k) == (0, 0) else stairs(L.tile, ("east" if i < 0 else "west") if i else ("north" if k < 0 else "south")))
        self.fill(a, ridge + 7, b, a, ridge + 8, b, "gold_block" if False else cane); self.put(a, ridge + 9, b, "gold_block")

    def mug(self, u, y, v):
        """The Melting Mug's chimney: a great mug of hot chocolate, steaming."""
        for i in range(-2, 3):
            for k in range(-2, 3):
                m = math.hypot(i, k)
                if m > 2.5: continue
                self.put(u + i, y, v + k, "red_concrete")
                for q in range(1, 5): self.put(u + i, y + q, v + k, ("white_concrete" if q == 2 or q == 3 else "red_concrete") if m >= 1.9 else "brown_concrete" if q < 4 else AIR)
        for q, k in ((1, 3), (1, 4), (2, 4), (3, 4), (3, 3)): self.put(u, y + q, v - k, "red_concrete")
        self.put(u, y + 3, v, "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
        for i, k in ((1, 0), (-1, 1), (0, -1)): self.put(u + i, y + 4, v + k, "white_wool")

    # ------------------------------------------------------------ the inside
    def inside(self):
        w, d, L = self.w, self.d, self.look
        self.keep = {(u, v) for u in self.doors for v in (1, 2, 3)} | {(2, v) for v in range(1, 8)}
        wood = "birch"
        for k in range(5):                                      # up the left-hand wall
            v = 2 + k
            for y in range(6, 9): self.put(1, y, v, AIR)
            if k < 4: self.put(1, 5, v, AIR)
            self.put(1, 1 + k, v, stairs(wood, "north"))
            for y in range(1, 1 + k): self.put(1, y, v, "birch_planks")
        rail = "xmas:candy_cane_bars" + JOIN
        for v in (2, 3, 4, 5): self.put(2, 6, v, rail) if self.air(2, 6, v) else None
        self.put(1, 5, 2, AIR); self.put(1, 6, 1, rail)
        self.chimney()
        getattr(self, self.kind)()
        # Light: lanterns from the ceilings, lamps in the floors of bigger rooms, and garland round the top of the walls.
        for u in range(3, w - 1, 4):
            for v in range(2, d - 1, 4):
                if self.air(u, 4, v) and self.air(u, 3, v) and not self.air(u, 5, v): self.put(u, 4, v, HANG)
        y = EAVE + (min(w, d + self.jet) // 2 if self.gable else (d + self.jet) // 2) - 2
        for u, v in ([(w // 2, v) for v in range(2, d - 1, 4)] if self.gable else [(u, (d - self.jet) // 2) for u in range(3, w - 1, 4)]):
            top = next((q for q in range(EAVE, EAVE + 15) if not self.air(u, q, v)), None)
            if top is None or not self.air(u, 8, v): continue
            for q in range(9, top): self.put(u, q, v, CHAIN)
            self.put(u, 8, v, HANG)
        kinds = (GARLAND, GOLD_BERRY, WHITE_BERRY)[self.p.x0 % 3]
        for u in range(1, w - 1):
            for v in range(1, d - 1):
                for host, a, b in (("west", u - 1, v), ("east", u + 1, v), ("north", u, v + 1), ("south", u, v - 1)):
                    if a in (0, w - 1) or b in (0, d - 1):
                        x, z = self.p.at(u, v); self.deco.run(x, 4 + self.p.level, z, self.face(host), UP, MULTI if self.kind != "home" else 0, kinds)

    def chimney(self):
        """A hearth in the right-hand wall, its chimney up through the house."""
        w, d, L = self.w, self.d, self.look
        c, u = max(3, d // 2), w - 2
        self.hearth = c
        for v in (c - 1, c, c + 1): self.fill(u, 1, v, u, 3, v, "bricks")
        self.put(u, 1, c, "campfire[facing=west,lit=true,signal_fire=false,waterlogged=false]"); self.put(u, 2, c, AIR)
        self.put(u, 4, c, "bricks")
        top = next(y for y in range(EAVE + 16, EAVE, -1) if not self.air(u, y, c)) + 2
        self.fill(u, 5, c, u, max(top, EAVE + 4), c, "bricks")
        if "Mug" in self.name: self.mug(u - 1, max(top, EAVE + 4), c)
        else: self.put(u, max(top, EAVE + 4) + 1, c, "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        for v in (c - 1, c + 1): self.put(u - 1, 3, v, "xmas:stocking[facing=west]") if self.kind in ("home", "santa", "inn") else None
        self.keep |= {(u - 1, c), (u - 2, c)}

    def spot(self, u, y, v, name, nbt=None):
        """Puts it down unless it's in the way."""
        if (u, v) in self.keep and y < 5 or not self.air(u, y, v): return False
        self.put(u, y, v, name, nbt); return True

    def rug(self, u0, v0, u1, v1, y, colour):
        for u in range(u0, u1 + 1):
            for v in range(v0, v1 + 1):
                if self.air(u, y, v) and not self.air(u, y - 1, v): self.put(u, y, v, f"{colour}_carpet")

    def tree(self, u, y, v):
        if not all(self.air(u, y + k, v) for k in range(3)) or (u, v) in self.keep and y < 5: return
        seed = 900 + (self.p.x0 * 3 + self.p.z0) % 12   # a dozen shapes between them
        self.put(u, y, v, "xmas:christmas_tree", {"id": "xmas:christmas_tree", "tree": {"shape_version": 1, "seed": seed, "height": 4, "max_height": 10, "present": [1]}, "garland_format": 2, "garlands": (GOLD, RED)[seed % 2] | GOLD_BERRY << 8})
        for k in (1, 2): self.put(u, y + k, v, "xmas:christmas_tree_part")

    def bed(self, u, v, y, colour):
        if self.air(u, y, v) and self.air(u, y, v - 1): self.put(u, y, v, f"{colour}_bed[facing=north,occupied=false,part=head]"); self.put(u, y, v - 1, f"{colour}_bed[facing=north,occupied=false,part=foot]")

    def upstairs(self, beds=2):
        w, d, f = self.w, self.d, -self.jet
        colours = [rnd.choice(("red", "green", "white", "light_blue", "yellow", "pink")) for _ in range(9)]
        self.rug(4, 2, w - 4, d - 4, 6, colours[0]) if w < 12 else [self.rug(u, 3, u + 3, d - 5, 6, colours[u % 3]) for u in range(5, w - 6, 6)]
        for n in range(beds):
            u = 4 + 2 * n
            if u < w - 2: self.bed(u, d - 2, 6, colours[1 + n % 8])
        for n, u in enumerate(range(3, 3 + 2 * beds, 2)):
            if u < w - 2 and self.air(u, 6, d - 2) and u > 3: self.put(u, 6, d - 2, "barrel[facing=up,open=false]"); self.put(u, 7, d - 2, "red_candle[candles=2,lit=true,waterlogged=false]")
        for v in range(1 + f, min(3, self.hearth)):
            if self.air(w - 2, 6, v): self.fill(w - 2, 6, v, w - 2, 7, v, "bookshelf")
        self.put(w - 2, 6, d - 2, "chest[facing=west,type=single,waterlogged=false]") if self.air(w - 2, 6, d - 2) else None

    def home(self):
        w, d = self.w, self.d
        sort = rnd.randrange(4)
        c = rnd.choice(("red", "green", "white", "light_blue"))
        self.rug(w - 5, self.hearth - 1, w - 3, self.hearth + 1, 1, c)
        for n, u in enumerate(range(3, w - 2)):                 # the kitchen along the back
            thing = ("barrel[facing=south,open=false]", "smoker[facing=south,lit=true]", "crafting_table", "water_cauldron[level=3]", "composter[level=0]")[(n + sort) % 5]
            if self.spot(u, 1, d - 2, thing) and n % 2 and "cauldron" not in thing: self.spot(u, 2, d - 2, rnd.choice(["potted_red_tulip", "potted_fern", "xmas:plate", "xmas:set_down_mug", "xmas:gingerbread_house[facing=south]"]))
        self.goods = rnd.choice([x_("mug", "santa_mug", "plate"), ["bread", "apple", "xmas:fruit_mince_pie"], ["book", "clock", "xmas:candy_cane"], ["xmas:red_bauble", "xmas:gold_star", "xmas:green_bauble"]])
        for u in (4, 6): self.shelf(u, 3, d - 2, "south", u) if u < w - 2 and self.air(u, 3, d - 2) else None
        t = next(((u, v) for v in (d - 4, 3, 2) for u in (4, 5, 3) if u < w - 3 and (u, v) not in self.keep and self.air(u, 1, v)), None)
        if t:
            u, v = t; self.put(u, 1, v, "spruce_fence" + JOIN); self.put(u, 2, v, "spruce_pressure_plate[powered=false]")
            if (u + 1, v) not in self.keep and u + 1 < w - 2: self.put(u + 1, 1, v, stairs("spruce", "east"))
        if sort != 3: self.tree(w - 2, 1, 1 if self.hearth > 2 else d - 2)
        for u in range(3, w - 2): self.spot(u, 1, 1, rnd.choice(["potted_spruce_sapling", "xmas:small_present", "bookshelf"])) if rnd.random() < .4 else None
        self.upstairs(2 if w < 10 else 3)

    def shop(self):
        w, d = self.w, self.d
        v = d - 4
        for n, u in enumerate(range(4, w - 3)):                 # the counter, with room behind it
            if self.spot(u, 1, v, log(self.look.post, "x")) and n % 2: self.put(u, 2, v, rnd.choice(["xmas:plate", "xmas:set_down_mug", STAND, "xmas:small_present"]))
        for n, u in enumerate(range(3, w - 1)):                 # what's for sale behind it, on three rows
            self.spot(u, 1, d - 2, self.props[n % len(self.props)])
            for y in (2, 3):
                if self.air(u, y, d - 2): self.shelf(u, y, d - 2, "south", n + y)
        for n, q in enumerate(range(1, d - 4)):                 # and along the wall
            if abs(q - self.hearth) > 1:
                self.spot(w - 2, 1, q, self.props[(n + 1) % len(self.props)])
                if self.air(w - 2, 3, q): self.shelf(w - 2, 3, q, "west", n)
        for u in range(3, w - 2):                               # the window
            if (u, 1) not in self.keep: self.spot(u, 1, 1, self.props[u % len(self.props)])
        c = (w + 1) // 2
        if self.name[0] == "Jack in":                           # a train set round the tree
            self.keep -= {(u, v) for u in range(3, w - 3) for v in (1, 2, 3)}
            u0 = 4 if self.doors[0] >= 6 else self.doors[0] + 2
            ring = {(-1, -1): "south_east", (0, -1): "east_west", (1, -1): "south_west", (1, 0): "north_south", (1, 1): "north_west", (0, 1): "east_west", (-1, 1): "north_east", (-1, 0): "north_south"}   # sides, seen from the shop's own south
            self.tree(u0 + 1, 1, 3)
            for (i, q), shape in ring.items(): self.spot(u0 + 1 + i, 1, 3 - q, f"rail[shape={shape},waterlogged=false]")
        elif d >= 10:
            for u in (c - 1, c):
                if (u, 4) not in self.keep and abs(4 - self.hearth) < 9 and self.spot(u, 1, 4, "spruce_planks" if u % 2 else log(self.look.post, "x")): self.put(u, 2, 4, self.props[u % len(self.props)] if "facing" not in self.props[u % len(self.props)] and "water" not in self.props[u % len(self.props)] else "xmas:small_present")
        if "Humbug" in self.name[0] or "Jack" in self.name[0]:  # two giant canes at the door
            for u in (min(self.doors) - 2, max(self.doors) + 2):
                if self.open_(u, -1, 1):
                    for y in range(3): self.put(u, 1 + y, -1, f"xmas:giant_candy_cane[facing=north,part={y}]") if self.air(u, 1 + y, -1) else None
        self.rug(4, 6, w - 3, 6, 6, "red")
        for n, u in enumerate(range(3, w - 2)):                 # upstairs is the store, and somewhere to sleep
            if n % 3 != 2 and self.air(u, 6, d - 2): self.put(u, 6, d - 2, ("barrel[facing=up,open=false]", self.props[0])[n % 2]); self.shelf(u, 8, d - 2, "south", n) if self.air(u, 8, d - 2) else None
        self.bed(w - 3, 3 - self.jet, 6, "red")

    def table(self, u0, u1, v, y=1, food=()):
        for u in range(u0, u1 + 1):
            if (u, v) in self.keep or not self.air(u, y, v): continue
            self.put(u, y, v, slab("spruce", "top"))
            if u % 2 and food: self.put(u, y + 1, v, rnd.choice(food))
            for q, f in ((v - 1, "south"), (v + 1, "north")): self.spot(u, y, q, stairs("spruce", f)) if u % 2 == 0 else None

    def feast(self):
        w, d = self.w, self.d
        food = x_("ham[carved=0,facing=north]", "turkey[carved=0,facing=north]", "chocolate_cake[bites=0]", "fruit_cake[bites=0]", "pavlova[bites=0]", "plate", "set_down_mug") + ["red_candle[candles=3,lit=true,waterlogged=false]"]
        c = w // 2
        self.fill(5, 5, 5, w - 5, 5, d - 5, AIR)                # the gallery looks down on the long table
        for u in range(4, w - 3):
            for v in (4, d - 4): self.put(u, 6, v, "xmas:candy_cane_bars" + JOIN)
        for v in range(4, d - 3):
            for u in (4, w - 4): self.put(u, 6, v, "xmas:candy_cane_bars" + JOIN)
        self.keep |= {(u, d - 3) for u in range(w)}
        for v in range(5, d - 4):
            for u in (c, c + 1):
                self.put(u, 1, v, slab("spruce", "top"))
                if (u + v) % 2: self.put(u, 2, v, food[(v * 3 + u) % len(food)])
            for u, f in ((c - 1, "west"), (c + 2, "east")): self.put(u, 1, v, stairs("crimson" if v % 2 else "warped", f))
        for v in range(4, d - 2, 3):
            for u, f in ((1, "east"), (w - 2, "west")):
                if v > 8 or u > 1: self.put(u, 3, v, f"{DYES[v % 12]}_wall_banner[facing={f}]") if self.air(u, 3, v) and self.solid(u + (1 if u > 1 else -1), 3, v) else None
        for v in range(9, d - 1): self.spot(1, 1, v, ("barrel[facing=up,open=false]", "smoker[facing=east,lit=true]", "xmas:witch_oven" if False else "furnace[facing=east,lit=true]")[v % 3]); self.spot(1, 2, v, food[v % 4]) if v % 3 == 0 else None
        self.tree(3, 1, d - 2); self.tree(w - 3, 1, 1)
        for n in range(3, w - 2, 3): self.put(n, 6, d - 2, "bookshelf") if self.air(n, 6, d - 2) else None

    def post(self):
        w, d = self.w, self.d
        for u in range(4, w - 3): self.spot(u, 1, 6, log(self.look.post, "x")); self.spot(u, 2, 6, ("xmas:small_present", "red_candle[candles=2,lit=true,waterlogged=false]", STAND)[u % 3]) if u % 2 else None
        self.put(w - 3, 1, 6, AIR)
        self.goods = ["paper", "writable_book", "xmas:christmas_list", "map", "xmas:small_present"]
        for u in range(3, w - 2):
            self.spot(u, 1, d - 2, "barrel[facing=south,open=false]" if u % 3 else "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=true,slot_3_occupied=true,slot_4_occupied=true,slot_5_occupied=true]")
            for y in (2, 3): self.shelf(u, y, d - 2, "south", u + y) if self.air(u, y, d - 2) else None
        for v in (9, 12):
            if v < d - 3: self.table(5, w - 5, v, food=["xmas:small_present", "xmas:medium_present", "xmas:set_down_mug"])
        for u in (3, w - 3): self.spot(u, 1, 1, "xmas:north_pole_letterbox[facing=north]")
        for v in range(8, d - 1, 3):
            for u in range(4, w - 3, 2): self.put(u, 6, v, rnd.choice(["barrel[facing=up,open=false]", "xmas:large_present", "xmas:medium_present", "chest[facing=south,type=single,waterlogged=false]"])) if self.air(u, 6, v) else None

    def inn(self):
        w, d = self.w, self.d
        for n, u in enumerate(range(4, w - 4)): self.spot(u, 1, d - 4, log(self.look.post, "x")); self.spot(u, 2, d - 4, "xmas:set_down_mug") if n % 2 else None
        self.goods = x_("santa_mug", "reindeer_mug", "tree_mug", "hot_chocolate", "snowman_mug", "mug")
        for u in range(3, w - 2):
            self.spot(u, 1, d - 2, "barrel[facing=south,open=false]")
            self.shelf(u, 3, d - 2, "south", u) if self.air(u, 3, d - 2) else None
        for v in range(3, d - 6, 3):
            for u in range(5, w - 5, 4):
                if (u, v) in self.keep or not self.air(u, 1, v): continue
                self.put(u, 1, v, "spruce_fence" + JOIN); self.put(u, 2, v, "spruce_pressure_plate[powered=false]")
                self.spot(u - 1, 1, v, stairs("spruce", "west")); self.spot(u + 1, 1, v, stairs("spruce", "east"))
        self.tree(w - 2, 1, 1)
        self.upstairs(min(6, (w - 6) // 2))

    def guild(self):
        w, d = self.w, self.d
        self.table(5, w - 5, d // 2 + 1, food=["xmas:set_down_mug", "red_candle[candles=3,lit=true,waterlogged=false]", STAND])
        for u in range(3, w - 2): self.spot(u, 1, d - 2, "cartography_table" if u % 4 == 0 else "bookshelf"); self.spot(u, 2, d - 2, "bookshelf") if u % 4 else None
        for u in range(3, w - 2, 2): self.spot(u, 3, d - 2, f"{DYES[u % 12]}_wall_banner[facing=south]")
        self.tree(w - 2, 1, 1)
        self.table(5, w - 5, d // 2, 6, ["xmas:set_down_mug"])
        for u in range(4, w - 3): self.put(u, 6, d - 2, "bookshelf") if self.air(u, 6, d - 2) else None

    def santa(self):
        w, d = self.w, self.d
        m = w // 2 - 3                                          # the kitchen on the left, where Mrs Claus bakes; his chair by the fire on the right
        self.goods = ["bread", "cookie", "xmas:gingerbread_man", "xmas:fruit_mince_pie", "cake", "xmas:chocolate_cake_slice", "xmas:mug"]
        for n, u in enumerate(range(3, m + 3)):
            self.spot(u, 1, d - 2, ("furnace[facing=south,lit=true]", "smoker[facing=south,lit=true]", "barrel[facing=south,open=false]", "water_cauldron[level=3]", "crafting_table")[n % 5])
            self.shelf(u, 3, d - 2, "south", n) if self.air(u, 3, d - 2) else None
        self.table(4, m + 1, d - 5, food=x_("chocolate_cake[bites=0]", "gingerbread_house[facing=south]", "fruit_cake[bites=0]", "plate"))
        c = self.hearth
        self.rug(w - 8, c - 2, w - 3, c + 2, 1, "red")
        for v in (c - 1, c + 1): self.put(w - 6, 1, v, stairs("crimson", "west"))
        self.tree(w - 2, 1, d - 2); self.tree(w - 2, 1, 1)
        for u, n in ((w - 4, "large"), (w - 5, "medium")): self.spot(u, 1, d - 2, f"xmas:{n}_present")
        for u in range(m + 5, w - 6): self.spot(u, 1, d - 2, "bookshelf"); self.spot(u, 2, d - 2, "bookshelf")
        self.upstairs(2)
        for u in range(9, w - 6): self.put(u, 6, d - 2, "bookshelf") if self.air(u, 6, d - 2) else None
        self.put(w // 2, 6, 3, slab("dark_oak", "top")); self.put(w // 2 + 1, 6, 3, slab("dark_oak", "top")); self.put(w // 2, 7, 3, STAND)


# ---------------------------------------------------------------- all of it
def build(g):
    g["DECO"] = deco = Trim(g)
    put, X0, Z0, H, street = (g[k] for k in ("put", "X0", "Z0", "H", "street"))
    n = g["N"]
    plots = plan(g)
    taken = np.zeros((n, n), bool)
    for p in plots:
        nx, nz = (p.w, p.d) if p.face in ("south", "north") else (p.d, p.w)
        taken[p.x0 - X0:p.x0 - X0 + nx, p.z0 - Z0:p.z0 - Z0 + nz] = True
    g["PLOTS"] = taken
    houses, last = [], []
    for p in plots:
        j = p.job
        if j is None:
            look = rnd.choice([q for q in HOMES if q not in last[-3:]]); last.append(look)
            h = House(g, p, look)
        elif len(j) == 7: h = House(g, p, j[2], j[:2], j[6])
        else: h = House(g, p, HOMES[j[2]] if j[2] >= 0 else COLD, j[:2], "shop", j[3], j[4])
        h.build(); houses.append(h)
    for h in houses: h.inside()
    pave(g, houses)
    gardens(g, houses)
    g["HOUSES"] = houses
    print("buildings:", len(houses), "|", sum(h.kind == "home" for h in houses), "homes,", sum(h.kind == "shop" for h in houses), "shops | lights, garland and icing:", deco.finish())
    dark = light(g, houses, True)
    print("unseen lights in the houses:", dark)


def pave(g, houses):
    """From each door to the street, by the shortest open way, and along the fronts."""
    from collections import deque
    X0, Z0, H, street, B, Y0, put = (g[k] for k in ("X0", "Z0", "H", "street", "B", "Y0", "put"))
    done = 0
    for h in houses:
        for u in range(h.w):
            x, z = h.p.at(u, -1)
            if street[x - X0, z - Z0] == 0: put(x, h.p.level, z, rnd.choice(["cobblestone"] * 3 + ["stone_bricks"] * 2 + ["andesite"]))
        start = h.p.at(h.doors[0], -1)
        todo, came = deque([start]), {start: None}
        while todo:
            q = todo.popleft(); a, b = q[0] - X0, q[1] - Z0
            if street[a, b] and street[a, b] != 6:
                while q:
                    for i in (-1, 0, 1):
                        for k in (-1, 0, 1):
                            c, e = q[0] + i, q[1] + k
                            if street[c - X0, e - Z0] == 0 and not g["PLOTS"][c - X0, e - Z0] and H[c - X0, e - Z0] == h.p.level: put(c, h.p.level, e, rnd.choice(["cobblestone"] * 3 + ["stone_bricks"] * 2 + ["andesite"]))
                    q = came[q]
                done += 1; break
            for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                c = q[0] + i, q[1] + k
                if c in came or g["PLOTS"][c[0] - X0, c[1] - Z0] or H[c[0] - X0, c[1] - Z0] != h.p.level or B[c[0] - X0, h.p.level + 1 - Y0, c[1] - Z0] != 0 or abs(c[0] - start[0]) + abs(c[1] - start[1]) > 14: continue
                came[c] = q; todo.append(c)
        else: print("no way to the street from", h.name or "a home", start)
    print("doors with a way to the street:", done, "of", len(houses))


def gardens(g, houses):
    """Trees, snowmen and wood piles in the ground that's left between the houses."""
    X0, Z0, B, Y0, put = (g[k] for k in ("X0", "Z0", "B", "Y0", "put"))
    tall = (B[:, 1 - Y0:20 - Y0, :] != 0).any(1)
    snow = g["house"] & ~tall & (B[:, -Y0, :] == g["st"]("snow_block"))
    room = ndimage.distance_transform_edt(~(tall | (g["street"] > 0) | (B[:, -Y0, :] != g["st"]("snow_block"))))
    spots = [tuple(q) for q in np.argwhere(snow & (room >= 1.5))]; rnd.shuffle(spots)
    had, trees, things = [], 0, 0
    for a, b in spots:
        x, z = int(a) + X0, int(b) + Z0
        if any(math.dist((x, z), q) < 5.5 for q in had): continue
        had.append((x, z))
        if room[a, b] >= 3:
            r, high = min(3, int(room[a, b]) - 1), rnd.randrange(6, 10); trees += 1
            for y in range(1, high): put(x, y, z, "xmas:radiata_log[axis=y]")
            for y in range(2, high + 2):
                wide = (r + .4) * (1 - (y - 2) / high) + (.4 if y % 2 == 0 else 0)
                for i in range(-3, 4):
                    for k in range(-3, 4):
                        if math.hypot(i, k) <= wide and ((i, k) != (0, 0) or y >= high) and B[x + i - X0, y - Y0, z + k - Z0] == 0: put(x + i, y, z + k, NEEDLES)
        else:
            things += 1; pick = rnd.randrange(5)
            if pick == 0:
                put(x, 1, z, "xmas:snowman[half=lower]", {"id": "xmas:snowman", "parts": 15, "turn": rnd.randrange(16)}); put(x, 2, z, "xmas:snowman[half=upper]")
            elif pick == 1:
                for i in (0, 1): put(x + i, 1, z, "xmas:radiata_log[axis=z]") if B[x + i - X0, 1 - Y0, z - Z0] == 0 else None
                put(x, 2, z, "xmas:radiata_log[axis=z]")
            elif pick == 2: put(x, 1, z, "sweet_berry_bush[age=3]") if False else put(x, 1, z, NEEDLES)
            elif pick == 3: put(x, 1, z, "barrel[facing=up,open=false]"); put(x, 2, z, STAND)
            else: put(x, 1, z, f"xmas:{rnd.choice(('small', 'medium', 'large'))}_present")
    print("gardens:", trees, "trees,", things, "other things")


# ---------------------------------------------------------------- checks
def kinds(g):
    base = [n.split("[")[0].split(":")[-1] for n in g["PALETTE"]]
    soft = np.array([n in ("air", "light", "lights", "wall_torch", "campfire_", "stocking", "rail") or n.endswith(("_carpet", "_door", "_sign", "_banner", "_pressure_plate")) and "trap" not in n for n in base])
    thin = np.array([n.endswith(("_pane", "_fence", "lantern", "_slab", "_stairs", "chain", "present", "campfire", "candle", "_bars", "_tree", "tree_part", "_leaves", "_needles", "_bed", "chest", "_shelf", "_trapdoor", "mug", "glass")) or n.startswith("potted") or n in ("plate", "bell", "lectern", "gumdrop", "gingerbread_house", "snowman", "ham", "turkey", "chocolate_cake", "fruit_cake", "pavlova", "anvil", "grindstone", "enchanting_table", "water_cauldron", "decorated_pot", "north_pole_letterbox", "composter") for n in base])
    glow = np.array([{"campfire": 15, "lantern": 15, "ochre_froglight": 15, "shroomlight": 15, "wall_torch": 14, "light": 9, "smoker": 13, "furnace": 13, "blast_furnace": 13}.get(n, 0) if n != "light" else 9 for n in base])
    for k, full in enumerate(g["PALETTE"]):
        if full.startswith("xmas:lights[lit=true"): glow[k] = 14
        if "candle[" in full: glow[k] = 3 * int(re.search(r"candles=(\d)", full)[1])
    return base, soft, soft | thin, glow


def light(g, houses, mend=False):
    """Floors in the houses that no light reaches get an unseen one. Returns how many it took, or the floors still dark."""
    B, X0, Y0, Z0 = (g[k] for k in ("B", "X0", "Y0", "Z0"))
    base, soft, clear, glow = kinds(g)
    added = 0
    for _ in range(6 if mend else 1):
        base, soft, clear, glow = kinds(g)
        part = B[:, :70, :]
        lit, thru = glow[part].astype(np.int8), clear[part]
        for _ in range(14):
            up = lit.copy()
            up[1:] = np.maximum(up[1:], lit[:-1] - 1); up[:-1] = np.maximum(up[:-1], lit[1:] - 1)
            up[:, 1:] = np.maximum(up[:, 1:], lit[:, :-1] - 1); up[:, :-1] = np.maximum(up[:, :-1], lit[:, 1:] - 1)
            up[:, :, 1:] = np.maximum(up[:, :, 1:], lit[:, :, :-1] - 1); up[:, :, :-1] = np.maximum(up[:, :, :-1], lit[:, :, 1:] - 1)
            lit = np.where(thru, np.maximum(up, lit), lit)
        dark = []
        for h in houses:
            for u in range(1, h.w - 1):
                for v in range(1 - h.jet, h.d - 1):
                    for y in (1, 6):
                        x, z = h.p.at(u, v); i, j, k = x - X0, y + h.p.level - Y0, z - Z0
                        if (y > 5 or v > 0) and B[i, j, k] == 0 and not clear[B[i, j - 1, k]] and lit[i, j, k] <= 0: dark.append((x, j + Y0, z))
        if not mend: return dark
        if not dark: break
        had = []
        for q in dark:
            if all(math.dist(q, o) > 5 for o in had): had.append(q); g["put"](*q, "light[level=9,waterlogged=false]"); added += 1
    return added


def check(g):
    """Can you walk from the street in at every door, and up every staircase?"""
    from collections import deque
    B, X0, Y0, Z0, H = (g[k] for k in ("B", "X0", "Y0", "Z0", "H"))
    base, soft, clear, glow = kinds(g)
    tall = np.array([n.endswith(("_fence", "_pane", "_bars")) for n in base])
    bad = {"in": [], "up": []}
    for h in g["HOUSES"]:
        if any(B[x - X0, h.p.level + y - Y0, z - Z0] and not soft[B[x - X0, h.p.level + y - Y0, z - Z0]] for x, z in [h.p.at(h.doors[0], -1)] for y in (1, 2)): bad["in"].append((h.name, h.p.at(h.doors[0], -1)))
        ok = lambda u, y, v: soft[h.get(u, y, v)] and soft[h.get(u, y + 1, v)] and not soft[h.get(u, y - 1, v)] and not tall[h.get(u, y - 1, v)]
        start = (h.doors[0], 1, 0); todo, seen = deque([start]), {start}
        while todo:
            u, y, v = todo.popleft()
            for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                p, q = u + a, v + b
                if not (0 < p < h.w - 1 and -h.jet < q < h.d - 1): continue
                near = [y] + ([y + 1] if soft[h.get(u, y + 2, v)] else []) + ([y - 1] if soft[h.get(p, y + 1, q)] else [])
                for t in near:
                    if (p, t, q) not in seen and ok(p, t, q): seen.add((p, t, q)); todo.append((p, t, q))
        down, up = sum(s[1] == 1 for s in seen), sum(s[1] == 6 for s in seen)
        if down < 6: bad["in"].append((h.name or h.kind, start, h.p.at(*start[::2]), down))
        if up < 6: bad["up"].append((h.name or h.kind, h.w, h.d, h.p.face, h.p.at(1, 6), up))
    print("houses you can't get into:", bad["in"][:6], len(bad["in"]), "| or up the stairs of:", bad["up"][:6], len(bad["up"]), "| dark floors:", len(light(g, g["HOUSES"])))
    worst = max((len(np.unique(B[a:a + 16, :, b:b + 16])), a // 16 - 12, b // 16 - 12) for a in range(0, 400, 16) for b in range(0, 400, 16))
    print("most kinds of block in one chunk (256 at most, and joined-up fences add some):", worst)
