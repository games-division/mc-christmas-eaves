"""The houses, shops and big buildings along the streets of Santa's village (FROSTHEIM.md), for build_village.py.

First a plan of plots, each facing a street; then each building, drawn as if it faced south: u runs along its front from left to
right as you look at it, v goes back from the front wall (0), y is up from the street (0). Floors are at 0 and 5, eaves at 9.
"""
import json
import math
import os
import random
import re

import numpy as np
from scipy import ndimage

from village_rooms import Rooms
from village_trim import DOWN, EAST, GARLAND, GOLD, GOLD_BERRY, ICICLE, MULTI, NORTH, RED, SOUTH, UP, WARM, WEST, WHITE_BERRY, Trim

rnd = random.Random(2026)
from village_street import SCHEMES, SOLID, boards

ROUND = ("south", "east", "north", "west")
FACE = {"south": SOUTH, "east": EAST, "north": NORTH, "west": WEST}
AIR, GLOW = "air", "ochre_froglight[axis=y]"
JOIN = "[east=false,north=false,south=false,waterlogged=false,west=false]"
HANG, STAND = "lantern[hanging=true,waterlogged=false]", "lantern[hanging=false,waterlogged=false]"
SOIL = "grass_block[snowy=false]"
CHAIN = "iron_chain[axis=y,waterlogged=false]"
NEEDLES = "xmas:radiata_needles[distance=7,persistent=true,waterlogged=false]"
DYES = ("red", "green", "white", "yellow", "light_blue", "pink", "orange", "lime", "purple", "blue", "cyan", "magenta")


def stairs(kind, facing, half="bottom"): return f"{kind}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def slab(kind, half="bottom"): return f"{kind}_slab[type={half},waterlogged=false]"


def leaves(kind): return f"{kind}_leaves[distance=7,persistent=true,waterlogged=false]"


def post(kind): return f"{kind}_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"


# what a chimney is made of, and the wall on top that lets its smoke out
STACKS = [("bricks", "brick")] * 4 + [("deepslate_tiles", "deepslate_tile")] * 2 + [("stone_bricks", "stone_brick"), ("mud_bricks", "mud_brick"), ("cobblestone", "cobblestone"), ("red_nether_bricks", "red_nether_brick"),
          ("deepslate_bricks", "deepslate_brick"), ("tuff_bricks", "tuff_brick"), ("polished_blackstone_bricks", "polished_blackstone_brick"), ("mossy_stone_bricks", "mossy_stone_brick")]
POT = "brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"     # on top of a chimney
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
BIG = [("Santa's", "House", Look("smooth_sandstone", "smooth_sandstone", "xmas:candy_cane_block", *RED_ROOF, "crimson", "crimson", "flowering_azalea", cane=True), 24, 15, (-54, -53), "santa"),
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
    walk = (street > 0) & (street != 6) & ~g["yard"]                # no house leans out where the gates swing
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

        def best(choices, wish=None, faces=ROUND):
            blocked, hard, near, top = sums(~free | taken | lamp), sums(taken | ~(free | street_)), sums(taken), None
            for w, d in choices:
                for face in faces:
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
            t = best(choices, wish, ("east",) if job[-1] == "santa" else ROUND)      # Santa's looks across at the workshop's door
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
    jobs = [(b, [(b[3], b[4])], b[5]) for b in BIG]
    jobs += [(s, [(11, 11), (12, 10), (10, 11), (11, 10), (10, 10)], s[5]) for s in SHOPS]
    pack(lots, 0, jobs, [(11, 10), (10, 10), (9, 10), (9, 9), (10, 9), (12, 9), (8, 9), (8, 8), (9, 8), (11, 9)], 3.2, 200)
    for level, _ in g["LEVELS"]:
        ledge = built & (street != 5) & (H == level) & bare(level)
        jobs = [(JACK, [(12, 9), (11, 9), (10, 8)], JACK[5])] if level == 8 else []
        pack(ledge, level, jobs, [(9, 9), (10, 9), (8, 9), (8, 8), (10, 8), (9, 8)], 3.2, 12)
    return plots


# ---------------------------------------------------------------- one building
class House(Rooms):
    def __init__(self, g, plot, look, name=(), kind="home", goods=(), props=()):
        self.g, self.p, self.look, self.name, self.kind, self.goods, self.props = g, plot, look, name, kind, goods, props
        self.w, self.d, self.k = plot.w, plot.d, ROUND.index(plot.face)
        self.keep, self.outside = set(), set()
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
        if self.g["yard"][x - self.o[0], z - self.o[2]] and y < 14: return     # the city gates swing there
        if light or garland: self.deco.run(x, y, z, f, DOWN, light, garland)
        if ice is not None: self.deco.ice(x, y, z, f, UP, ice)

    def open_(self, u, v, y=2):
        """Is it outdoors there, with nothing built or planned?"""
        x, z = self.p.at(u, v)
        a, b = x - self.o[0], z - self.o[2]
        return not self.g["PLOTS"][a, b] and not self.g["yard"][a, b] and self.g["H"][a, b] <= self.p.level and self.B[a, y + self.p.level - self.o[1], b] == 0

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

    def flowers(self, u0, u1, y, v, scheme=None):
        """A box of soil held in by trapdoors, as the owner made the clock tower's, with flowers in it."""
        scheme, wood = scheme or self.scheme, "xmas:gingerbread" if "gingerbread" in self.look.up else boards(self.look.frame)
        for u in range(u0, u1 + 1):
            self.put(u, y, v, SOIL); self.put(u, y, v - 1, trapdoor(wood, "south", "top"))
            if self.air(u, y + 1, v): self.put(u, y + 1, v, scheme[(u + y) % len(scheme)])
            if y > 1 and self.air(u, y - 1, v): self.put(u, y - 1, v, trapdoor(wood, "south", "top", False))
        for u, f in ((u0 - 1, "west"), (u1 + 1, "east")):
            if self.air(u, y, v): self.put(u, y, v, trapdoor(wood, f, "top"))

    # ------------------------------------------------------------ the outside
    big, stoop = False, None

    @property
    def scheme(self): return SCHEMES[(self.p.x0 * 5 + self.p.z0 * 3) % len(SCHEMES)]

    def build(self):
        w, d, L = self.w, self.d, self.look
        self.outside = set()
        self.stoop = None                                       # the balcony's door, if there is one
        self.n = 3 if self.p.level == 0 and w * d >= 72 and rnd.random() < (.45 if self.kind == "shop" else .2) else 2
        E = self.E = 5 * self.n - 1
        jet = self.jet = int(L.cane is False and all(self.open_(u, -1, 6) and self.open_(u, -2, 6) for u in range(w)) and rnd.random() < .7)
        gable = self.gable = w <= 11 and rnd.random() < .62
        for u in range(w):
            for v in range(d): self.fill(u, 1, v, u, E + (w if gable else d + jet) // 2 + 3, v, AIR)
        run = d + jet
        for u in range(w):
            for v in range(d):
                edge = u in (0, w - 1) or v in (0, d - 1)
                self.put(u, 0, v, "stone_bricks" if edge else self.floor(u, v, 0))
                if edge: self.fill(u, 1, v, u, 4, v, L.low if not L.cane or (u in (0, w - 1)) + (v in (0, d - 1)) < 2 else log(L.post))
        for u in range(w):
            for v in range(-jet, d):
                edge, corner = u in (0, w - 1) or v in (-jet, d - 1), (u in (0, w - 1)) + (v in (-jet, d - 1)) == 2
                for y in range(5, E, 5):
                    self.put(u, y, v, log(L.post, "x") if v in (-jet, d - 1) and not L.cane else log(L.post, "z") if u in (0, w - 1) and not L.cane else "smooth_quartz" if edge else self.floor(u, v, y))
                    if edge: self.fill(u, y + 1, v, u, min(y + 4, E - 1), v, log(L.post) if corner else L.up)
                if corner: self.fill(u, 1, max(v, 0), u, 4, max(v, 0), log(L.post))
        self.hearth = max(3, d // 2)
        self.roof(gable, run)
        self.front_low(min((u for u in range(3, w - 3)), key=lambda u: (not (self.air_front(u)), abs(u - (w - 1) / 2) if self.kind == "shop" else abs(u - (3 if w % 2 else w - 4)))))
        for y in range(5, E, 5): self.front_high(y)
        self.sides_high()

    def air_front(self, u): return all(self.open_(u, -k, 1) for k in (1, 2, 3))

    def floor(self, u, v, y):
        if self.kind == "shop" and y == 0 or self.kind in ("post", "guild") and y == 0: return ("smooth_quartz", "red_terracotta" if self.w % 2 else "dark_prismarine")[(u + v) % 2]
        return (self.look.floor, "oak_planks", "xmas:radiata_planks", self.look.floor)[(u // 4 + v * 7 + (u + v * 3) // 5) % 4] if y or self.kind != "feast" else "spruce_planks"

    def roof(self, gable, run):
        w, d, jet, L = self.w, self.d, self.jet, self.look
        span = w if gable else run
        for r in range(span):
            s = min(r, span - 1 - r); y, first = self.E + s, r < span / 2
            middle = span % 2 and r == span // 2
            if gable:
                for v in range(-jet - 1, d): self.put(r, y, v, L.roof if middle else stairs(L.tile, "east" if first else "west"))
                for v in (-jet, d - 1): self.fill(r, self.E, v, r, y - 1, v, L.up) if y > self.E else None
                self.trim(r, y, -jet - 2, "north", MULTI if self.p.x0 % 2 else WARM, 0, 0)
            else:
                v = r - jet
                for u in range(w): self.put(u, y, v, L.roof if middle else stairs(L.tile, "north" if first else "south"))
                for u in (0, w - 1): self.fill(u, self.E, v, u, y - 1, v, L.up) if y > self.E else None
        if not gable:
            for u in range(w):
                self.put(u, self.E - 1, -jet - 1, stairs(L.tile, "north"))
                self.trim(u, self.E - 1, -jet - 2, "north", MULTI if self.p.x0 % 2 else WARM, 0, 0)
            for c in ([w // 2] if w < 16 else [w // 4, w - 1 - w // 4]) if w > 8 else []: self.dormer(c)
        else:                                                  # a window in the gable, or a round one's worth of gold
            c = w // 2
            for u in ({c, w - 1 - c}):
                if w >= 8: self.put(u, self.E + 1, -jet, "yellow_stained_glass")
                if w >= 13: self.put(u, self.E + 2, -jet, "yellow_stained_glass")

    def dormer(self, c):
        L, f = self.look, -self.jet
        peak = min(5, (self.d + self.jet - 1) // 2)               # never above the ridge, or the back would be open
        for v in range(f - 1, self.d):
            main = self.E + v - f
            for a in range(-2, 3):
                top = self.E + peak - abs(a)
                if main == top: self.put(c + a, top, v, L.roof)
                if main >= top: continue
                if abs(a) < 2 and v > f: self.fill(c + a, max(self.E, main), v, c + a, top - 1, v, AIR)
                if abs(a) == 2 and v >= f: self.fill(c + a, main, v, c + a, top - 1, v, L.up)
                self.put(c + a, top, v, L.roof if a == 0 else stairs(L.tile, "east" if a < 0 else "west"))
                if v == f and abs(a) < 2: self.fill(c + a, self.E, v, c + a, top - 1, v, L.up)
                if v == f - 1: self.trim(c + a, top, v - 1, "north", 0, 0, 0)
        for y in (self.E + 1, self.E + 2): self.put(c, y, f, "yellow_stained_glass")

    def pane(self, u, y, v, colour="yellow"): self.put(u, y, v, f"{colour}_stained_glass_pane{JOIN}")

    def front_low(self, c):
        """The door and the ground floor's windows, bigger for shops, with flower boxes under them."""
        w, L, shop = self.w, self.look, self.kind != "home"
        doors = [c, c + 1] if self.big and w % 2 == 0 or w >= 16 else [c]
        self.doors = doors
        for n, u in enumerate(doors):
            for y, half in ((1, "lower"), (2, "upper")): self.put(u, y, 0, f"{L.door}_door[facing=north,half={half},hinge={'right' if n else 'left'},open=false,powered=false]")
            self.put(u, 3, 0, log(L.post, "x"))
        near = set(range(min(doors) - 1, max(doors) + 2))
        for u in (min(doors) - 1, max(doors) + 1): self.fill(u, 1, 0, u, 3, 0, log(L.post) if not L.cane else "xmas:candy_cane_block[axis=y]")
        groups, run = [], []
        for u in range(1, w):
            if u in near or u == w - 1 or len(run) == (4 if shop else 2):
                if len(run) > (1 if shop else 0): groups.append(run)
                run = []
                continue
            run.append(u)
        for n, r in enumerate(groups):
            for u in r:
                for y in (2, 3): self.pane(u, y, 0, "yellow" if y == 2 or not shop else ("red", "lime", "light_blue")[(u + n) % 3])
                if shop and self.open_(u, -1, 4) and self.jet == 0 and not self.big: self.put(u, 4, -1, slab(("xmas:red_roof_tile", "smooth_quartz")[u % 2], "bottom"))
            r = [u for u in r if u not in (min(doors) - 2, max(doors) + 2)] if len(r) > 1 else r
            if all(self.open_(u, -k, y) for u in r for k in (1, 2) for y in (1, 2)) and (not shop or n % 2 == 0 or self.big): self.flowers(min(r), max(r), 1, -1)
        for u in (min(doors) - 1, max(doors) + 1):              # a lantern each side of the door
            if self.open_(u, -1, 3):
                self.put(u, 3, -1, HANG if self.jet else "wall_torch[facing=south]")
                if self.jet: self.put(u, 4, -1, CHAIN)
        if not self.jet and not self.big and not shop:
            for u in near: self.put(u, 4, -1, stairs(L.tile, "north"))
            ends = (min(near) - 1, "east", "outer_left"), (max(near) + 1, "west", "outer_right")
            if (self.p.x0 * 3 + self.p.z0) % 5 < 2 and all(self.open_(u, -1, 4) for u, _, _ in ends):    # some are broader, and turn the corner (owner)
                for u, f, shape in ends: self.put(u, 4, -1, stairs(L.tile, f).replace("straight", shape))
        if self.name:
            u = max(doors) + 2 if max(doors) + 2 < w - 1 else min(doors) - 2
            if self.jet: self.sign(u, 4, -1, "east", self.name, True)
            else: self.sign(u, 5, -1, "south", self.name); self.sign(u, 4 if self.big else 6, -1, "east", self.name, True) if self.air(u, 4 if self.big else 6, -1) else None

    def front_high(self, y):
        """An upper floor's front: windows with shutters, a box of flowers under each pair, garland along the beam."""
        w, L, f = self.w, self.look, -self.jet
        spots = [u for u in range(2, w - 2) if (u - 2) % 4 in (0, 1)] if w % 4 in (0, 1, 2) else [u for u in range(3, w - 3) if (u - 3) % 4 in (0, 1)]
        spots = [u for u in spots if (u + 1 in spots or u - 1 in spots)]
        for u in spots:
            for q in (y + 1, y + 2): self.pane(u, q, f)
        if y == 5 and not self.jet and self.balcony(spots): spots = [u for u in spots if u not in self.stoop[1]]
        for u in range(1, w - 1):
            if u not in spots and (u - 1 in spots or u + 1 in spots):
                for q in (y + 1, y + 2):
                    if self.open_(u, f - 1, q): self.put(u, q, f - 1, trapdoor(L.frame, "south"))
        for u in spots:
            if u + 1 in spots and all(self.open_(q, f - k, y) for q in (u, u + 1) for k in (1, 2)): self.flowers(u, u + 1, y, f - 1)
        for u in range(w): self.trim(u, y, f - 1, "north", 0, (GARLAND, GOLD_BERRY, WHITE_BERRY)[self.p.z0 % 3])

    def balcony(self, spots):
        """A few have one in place of a window over the street, with a door out to it (owner)."""
        w, L = self.w, self.look
        if self.kind != "home" or (self.p.x0 + self.p.z0 * 2) % 7 > 2: return False
        for u in sorted((u for u in spots if u + 1 in spots), key=lambda u: abs(u + .5 - w / 2)):
            line = range(u - 1, u + 3)
            deep = next((k for k in (2, 1) if all(self.open_(a, -v, y) for a in line for v in range(1, k + 2) for y in (4, 5, 6, 7))), 0)
            if not deep: continue
            self.stoop = (u, set(line))
            for v in range(1, deep + 1):
                for a in line:
                    self.put(a, 5, -v, slab(L.frame, "top"))
                    if v == deep or a in (line[0], line[-1]): self.put(a, 6, -v, "xmas:candy_cane_bars" + JOIN)
            for a in line: self.trim(a, 5, -deep - 1, "north", MULTI, 0)
            for a in (line[0], line[-1]):
                if self.open_(a, -1, 4): self.put(a, 4, -1, stairs(L.frame, "north", "top"))
            for y, half in ((6, "lower"), (7, "upper")): self.put(u, y, 0, f"{L.door}_door[facing=north,half={half},hinge=left,open=false,powered=false]")
            return True
        return False

    def sides_high(self, most=99):
        """The other walls: timbers, and windows with shutters wherever they'd look out on anything."""
        w, d, L = self.w, self.d, self.look
        seen = lambda u, v, a, b, y: self.open_(u + a, v + b, y) and self.open_(u + 2 * a, v + 2 * b, y)
        for a, b, line in ((-1, 0, [(0, v) for v in range(1, d - 1)]), (1, 0, [(w - 1, v) for v in range(1, d - 1)]), (0, 1, [(u, d - 1) for u in range(1, w - 1)])):
            n = len(line); mid = int(n / 2 - .5)
            panes = [k for k in range(1, n - 1) if (k - mid) % 5 in (0, 1)]
            out = {(-1, 0): "west", (1, 0): "east", (0, 1): "north"}[a, b]
            for base in range(0, min(self.E, most), 5):
                y = base + (1 if base and not self.big else 2)
                free = lambda k: 0 < k < n - 1 and not any((line[k][0] + i, line[k][1] + q) in self.outside for i in (-1, 0, 1) for q in (-1, 0, 1)) and all(seen(*line[k], a, b, q) for q in (y, y + 1))
                whole = {k for k in panes if all(free(q) for q in ((k, k + 1) if (k - mid) % 5 == 0 else (k - 1, k)) if q in panes)}    # a window is both its panes or none, and its shutters go with it
                for k, (u, v) in enumerate(line):
                    if any((u + i, v + q) in self.outside for i in (-1, 0, 1) for q in (-1, 0, 1)): continue
                    if base and not L.cane and k not in panes and (k - mid) % 5 == 3 and "glass" not in self.at(u, y, v): self.fill(u, base + 1, v, u, min(base + 4, self.E - 1), v, log(L.post))
                    if k in whole: self.pane(u, y, v); self.pane(u, y + 1, v)
                    elif base and k not in panes and (k + 1 in whole or k - 1 in whole) and seen(u, v, a, b, y) and seen(u, v, a, b, y + 1):
                        for q in (y, y + 1): self.put(u + a, q, v + b, trapdoor(L.frame, out))

    def solid(self, u, y, v): return not self.air(u, y, v)

    def at(self, u, y, v):
        names = self.g["NAMES"](); return names[self.get(u, y, v)]

    def mug(self, u, y, v):
        """The Melting Mug's chimney: a great mug of hot chocolate, steaming."""
        for i in range(-2, 3):
            for k in range(-2, 3):
                m = math.hypot(i, k)
                if m > 2.5: continue
                self.put(u + i, y, v + k, "red_concrete")
                for q in range(1, 5): self.put(u + i, y + q, v + k, ("white_concrete" if q == 2 or q == 3 else "red_concrete") if m >= 1.9 else "brown_concrete" if q < 4 else AIR)
        for q, k in ((1, 3), (1, 4), (2, 4), (3, 4), (3, 3)): self.put(u, y + q, v - k, "red_concrete")
        self.fill(u + 1, y, v, u + 1, y + 2, v, "bricks"); self.put(u + 1, y + 3, v, POT)     # over the chimney
        for i, k in ((-1, 0), (0, 1), (0, -1)): self.put(u + i, y + 4, v + k, "white_wool")

    # ------------------------------------------------------------ the inside
    def lane(self, s):
        """Kept clear on floor s so you can get from one staircase to the next, and to the hearth."""
        c = {(1, 6), (1, 7), (2, 6), (2, 7), (3, 6), (3, 7), (1, 1), (2, 1)} | {(3, v) for v in range(1, 8)}
        if s == 1 and self.stoop: c |= {(self.stoop[0], v) for v in (1, 2, 3)}
        return c | {(2, v) for v in range(2, 6)} | {(self.w - 3, self.hearth)}

    def flight(self, s, u=1, v0=2, last=None):
        """Stairs up to floor s, against the left-hand wall."""
        b, last = 5 * (s - 1), s == self.n - 1 if last is None else last
        for k in range(5):
            v = v0 + k
            for y in range(b + 5, b + 9 if last else b + 5): self.put(u, y, v, AIR)
            if k < 4: self.put(u, b + 5, v, AIR)
            self.put(u, b + 1 + k, v, stairs("birch", "north"))
            if s == 1:
                for y in range(1, 1 + k): self.put(u, y, v, "birch_planks")
        rail = "xmas:candy_cane_bars" + JOIN
        for v in range(v0, v0 + 4): self.put(u + 1, b + 6, v, rail)
        if last: self.put(u, b + 6, v0 - 1, rail)

    def hang(self, u, y, v):
        """A lantern from whatever is overhead."""
        if (u, v) in self.outside or not all(self.air(u, y + k, v) for k in range(3)): return
        top = next((q for q in range(y + 3, y + 26) if not self.air(u, q, v)), None)
        if top is None or "glass" in self.at(u, top, v): return
        low = y + 3 if top == y + 4 else min(top - 1, y + 3)
        for q in range(low + 1, top): self.put(u, q, v, CHAIN)
        self.put(u, low, v, HANG)

    def cornice(self, u, v, y, light=0):
        kinds = (GARLAND, GOLD_BERRY, WHITE_BERRY)[self.p.x0 % 3]
        for host, a, b in (("west", u - 1, v), ("east", u + 1, v), ("north", u, v + 1), ("south", u, v - 1)):
            if a in (0, self.w - 1) or b in (-self.jet if y > 5 else 0, self.d - 1):
                x, z = self.p.at(u, v); self.deco.run(x, y + self.p.level, z, self.face(host), UP, light, kinds)

    def inside(self):
        w, d = self.w, self.d
        self.keep = {(u, v) for u in self.doors for v in (1, 2, 3)} | {(2, v) for v in range(1, 8)}
        for s in range(1, self.n): self.flight(s)
        self.chimney()
        self.beams()
        getattr(self, self.kind)()
        plans = {"home": ["bedroom", "family", "nursery"], "shop": ["store", "workroom"]}[self.kind]
        for s in range(1, self.n):
            top = s == self.n - 1
            theme = rnd.choice(plans if s == 1 and not (self.kind == "shop" and top) else ["flat", "workroom"] if self.kind == "shop" else ["nursery", "study", "sewing", "music"])
            self.furnish(5 * s + 1, theme, self.lane(s))
        for s in range(self.n):
            for u in range(3, w - 1, 4):
                for v in range(2, d - 1, 4): self.hang(u, 5 * s + 1, v)
        for u in range(1, w - 1):
            for v in range(1 - self.jet, d - 1):
                if v > 0: self.cornice(u, v, 4, MULTI if self.kind != "home" else 0)
                if self.n > 2: self.cornice(u, v, 9)

    def oven(self, u, y, v, facing="west"):
        """Chimneys smoke from an oven at the bottom, through a wall at the top: no flames on the roofs (owner)."""
        for q, half in enumerate(("lower", "upper")): self.put(u, y + q, v, f"xmas:witch_oven[facing={facing},half={half}]")

    def chimney(self):
        """A hearth in the right-hand wall, its chimney up through the house, with a stove on each floor it passes."""
        w, c, u = self.w, self.hearth, self.w - 2
        brick, pot = ("xmas:candy_cane_block[axis=y]", "xmas:candy_cane_wall") if self.look.cane and "gingerbread" not in self.look.up else ("xmas:gingerbread_block", "xmas:gingerbread") if "gingerbread" in self.look.up else STACKS[(self.p.x0 * 7 + self.p.z0 * 5) % len(STACKS)]
        pot = post(pot.replace("_wall", ""))
        if "Mug" in self.name: brick, pot = "bricks", POT
        for v in (c - 1, c, c + 1): self.fill(u, 1, v, u, 3, v, brick)
        self.oven(u, 1, c)
        self.put(u, 4, c, brick)
        top = max(next(y for y in range(self.E + 24, self.E, -1) if not self.air(u, y, c)) + 2, self.E + 4)
        style = (self.p.x0 + self.p.z0 * 3) % 4
        if style == 1: top += 1
        self.fill(u, 5, c, u, top, c, brick)
        if style == 2 and "Mug" not in self.name:                # a collar near the top
            for a, b, f in ((-1, 0, "east"), (1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
                if self.air(u + a, top, c + b) and self.air(u + a, top - 1, c + b): self.put(u + a, top, c + b, trapdoor("spruce", {"east": "west", "west": "east", "south": "north", "north": "south"}[f], "top"))
        if style == 3 and "Mug" not in self.name and self.air(u, top, c + 1):      # a second, lower flue beside it
            q = top
            while self.air(u, q, c + 1): q -= 1
            self.fill(u, q + 1, c + 1, u, top - 1, c + 1, brick); self.put(u, top, c + 1, pot)
        for s in range(1, self.n):
            self.put(u, 5 * s + 1, c, "smoker[facing=west,lit=true]")
            if self.air(u - 1, 5 * s + 2, c): self.put(u - 1, 5 * s + 2, c, "xmas:stocking[facing=west]")
        if "Mug" in self.name: self.mug(u - 1, top, c)
        else: self.put(u, top + 1, c, pot)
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
        for v in range(9, d - 1): self.spot(1, 1, v, ("barrel[facing=up,open=false]", "smoker[facing=east,lit=true]", "furnace[facing=east,lit=true]")[v % 3]); self.spot(1, 2, v, food[v % 4]) if v % 3 == 0 else None
        self.tree(3, 1, d - 2); self.tree(w - 3, 1, 1)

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

    def inn(self):
        w, d = self.w, self.d
        # The way home (owner: a one-way fireplace in the inn): a hearth in the right-hand wall with the magic fire already lit. See FireplaceTravel.
        for v in (3, 4, 5, 6): self.fill(w - 2, 1, v, w - 2, 4, v, "bricks")
        self.fill(w - 2, 0, 4, w - 2, 0, 5, "bricks"); self.fill(w - 2, 1, 4, w - 2, 3, 5, "xmas:fireplace_portal[axis=z]")
        self.sign(w - 3, 4, 4, "west", ("The way", "home"))
        self.keep |= {(u, v) for u in (w - 3, w - 4) for v in (3, 4, 5, 6)}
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

    def guild(self):
        w, d = self.w, self.d
        self.table(5, w - 5, d // 2 + 1, food=["xmas:set_down_mug", "red_candle[candles=3,lit=true,waterlogged=false]", STAND])
        for u in range(3, w - 2): self.spot(u, 1, d - 2, "cartography_table" if u % 4 == 0 else "bookshelf"); self.spot(u, 2, d - 2, "bookshelf") if u % 4 else None
        for u in range(3, w - 2, 2): self.spot(u, 3, d - 2, f"{DYES[u % 12]}_wall_banner[facing=south]")
        self.tree(w - 2, 1, 1)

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


# ---------------------------------------------------------------- all of it
def build(g):
    swing = g["B"].transpose(0, 2, 1)[g["yard"]].copy()
    import village_grand
    import village_street
    names = []                                                  # the kinds of block by number, as they are now
    def known():
        if len(names) < len(g["PALETTE"]): names[:] = list(g["PALETTE"])
        return names
    g["NAMES"] = known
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
        elif len(j) == 7: h = village_grand.DESIGNS[j[6]](g, p, j[2], j[:2], j[6])
        else: h = House(g, p, HOMES[j[2]] if j[2] >= 0 else COLD, j[:2], "shop", j[3], j[4])
        h.build(); houses.append(h)
    for h in houses: h.inside()
    ways = pave(g, houses)
    g["SWING"] = swing
    village_street.dress(g, houses, House, Plot, HOMES[0], ways)
    g["HOUSES"] = houses
    print("buildings:", len(houses), "|", sum(h.kind == "home" for h in houses), "homes,", sum(h.kind == "shop" for h in houses), "shops | lights, garland and icing:", deco.finish())
    dark = light(g, houses, True)
    print("unseen lights in the houses:", dark)


def pave(g, houses):
    """From each door to the street, by the shortest open way, and along the fronts."""
    from collections import deque
    X0, Z0, H, street, B, Y0, put = (g[k] for k in ("X0", "Z0", "H", "street", "B", "Y0", "put"))
    done, ways = 0, set()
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
                    ways.add(q)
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
    return ways


# ---------------------------------------------------------------- checks
FLAT = ("poppy", "allium", "fern", "lily_of_the_valley", "rose_bush", "firefly_bush", "snow", "ladder")


def kinds(g):
    base = [n.split("[")[0].split(":")[-1] for n in g["PALETTE"]]
    soft = np.array([n in ("air", "light", "lights", "wall_torch", "campfire_", "stocking", "rail") or n.endswith(("_banister", "_carpet", "_door", "_sign", "_banner", "_pressure_plate", "_tulip", "flower", "flowers", "orchid", "bluet")) or n in FLAT and "trap" not in n for n in base])
    thin = np.array([n.endswith(("_pane", "_fence", "_fence_gate", "_wall", "lantern", "_slab", "_stairs", "chain", "present", "campfire", "candle", "_bars", "_tree", "tree_part", "_leaves", "_needles", "_bed", "chest", "_shelf", "_trapdoor", "mug", "glass")) or n.startswith("potted") or n in ("plate", "bell", "lectern", "gumdrop", "gingerbread_house", "snowman", "ham", "turkey", "chocolate_cake", "fruit_cake", "pavlova", "anvil", "grindstone", "enchanting_table", "water_cauldron", "decorated_pot", "north_pole_letterbox", "composter") for n in base])
    glow = np.array([{"campfire": 15, "witch_oven": 13, "lantern": 15, "ochre_froglight": 15, "shroomlight": 15, "wall_torch": 14, "light": 9, "smoker": 13, "furnace": 13, "blast_furnace": 13}.get(n, 0) if n != "light" else 9 for n in base])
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
        part = B[:, :84, :]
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
                    for y in range(1, h.E, 5):
                        if (u, v) in h.outside: continue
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
        for y in range(1, h.E, 5):                              # every floor, and nearly all of it, not just the top of the stairs
            stand = {(u, y, v) for u in range(1, h.w - 1) for v in range(1 - h.jet, h.d - 1) if (y > 5 or v > 0) and (u, v) not in h.outside and ok(u, y, v)}
            got = len(stand & seen)
            if got < 6 or got < .7 * len(stand): bad["in" if y == 1 else "up"].append((h.name or h.kind, y, h.p.at(*start[::2]), got, len(stand)))
    print("in the way of the gates:", int((g["B"].transpose(0, 2, 1)[g["yard"]][:, 1 - g["Y0"]:] != 0)[g["SWING"][:, 1 - g["Y0"]:] == 0].sum()))
    holes = np.array([n.endswith("_trapdoor") and n[:-9] not in {k.split(":")[-1] for k in SOLID} for n in base]); earth = np.array([n == "grass_block" for n in base])[B]
    beside = np.zeros_like(earth); beside[1:] |= earth[:-1]; beside[:-1] |= earth[1:]; beside[:, :, 1:] |= earth[:, :, :-1]; beside[:, :, :-1] |= earth[:, :, 1:]; beside[:, :-1] |= earth[:, 1:]
    print("flower box sides with holes in:", int((holes[B] & beside).sum()))
    tag = json.load(open(os.path.join(os.path.dirname(__file__), "../src/main/resources/data/xmas/tags/block/chimney_bricks.json")))["values"]
    brick = {k.split(":")[-1] for k in tag} | {"mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks"}
    chimney, wall = (np.array([n in k if k else n.endswith("_wall") for n in base]) for k in (brick, None))
    # Shutters belong beside a window: the owner found some that weren't.
    shut, out_, NAMES = [], ndimage.binary_erosion(g["PLOTS"], iterations=1), list(g["PALETTE"])
    for i, n in enumerate(NAMES):
        if "_trapdoor[" not in n or "half=bottom" not in n or "open=true" not in n: continue
        dx, dz = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[re.search(r"facing=(\w+)", n)[1]]
        for x, y, z in np.argwhere(B == i):
            low = y - 1 if B[x, y - 1, z] != i else y - 2       # a wardrobe's doors stand on the floor, two side by side
            if any(B[x + dz * k, y, z + dx * k] == i for k in (-1, 1)) and B[x, low, z]: continue
            if out_[x, z] or y + Y0 < H[x, z] + 5 or z + Z0 < -66: continue
            if not any(q in NAMES[B[x - dx + dz * k, y, z - dz + dx * k]] for q in ("glass", "_door") for k in (-1, 1)): shut.append((int(x) + X0, int(y) + Y0, int(z) + Z0))
    print("shutters with no window beside them:", len(shut), shut[:6])
    out, stuck = 0, []
    for x, y, z in zip(*np.nonzero(np.isin(B, [i for i, n in enumerate(g["PALETTE"]) if "witch_oven" in n and "half=upper" in n]))):
        y += 1; top = False                                     # as the game does it: WitchOvenBlock.chimneyTop
        while True:
            k = B[x, y, z]
            if wall[k] or chimney[k]: top = wall[k]
            elif k == 0 or not (wall | chimney)[B[x, y + 1, z]]: break
            y += 1
        if top and k == 0: out += 1
        else: stuck.append((int(x) + X0, int(y) + Y0, int(z) + Z0))
    fires = [(int(x) + X0, int(y) + Y0, int(z) + Z0) for x, y, z in zip(*np.nonzero(np.array([n == "campfire" for n in base])[B])) if not B[x, y + 1:, z].any()]
    print("chimneys smoking:", out, "| ovens with no way out for the smoke:", stuck[:6], len(stuck), "| open fires under the sky:", len(fires), [f for f in fires if f[1] > 3])
    print("houses you can't get into:", bad["in"][:6], len(bad["in"]), "| or up the stairs of:", bad["up"][:6], len(bad["up"]), "| dark floors:", len(light(g, g["HOUSES"])))
    worst = max((len(np.unique(B[a:a + 16, :, b:b + 16])), a // 16 - g["TILES"], b // 16 - g["TILES"]) for a in range(0, g["N"], 16) for b in range(0, g["N"], 16))
    print("most kinds of block in one chunk (256 at most, and joined-up fences add some):", worst)
