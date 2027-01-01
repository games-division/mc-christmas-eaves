"""The great factory hall behind Santa's workshop, dug into the mountain (owner, 2026-12-31; FROSTHEIM.md), and the rooms off it.

Built like a barn: timber posts and trusses, three galleries round the walls level with the workshop's own floors (9, 18, 27), and
at the top the landing outside Santa's office, which looks down on all of it. Behind it, the present store. Called by village_workshop.py.
"""
import math
import random

from village_trim import DOWN, EAST, GARLAND, GOLD_BERRY, MULTI, NORTH, SOUTH, UP, WARM, WEST

rnd = random.Random(1226)
WIDE, FRONT, END = 31, -101, -168            # half as long again (owner, 2026-12-31: to look cavernous): its side walls at x, its front wall (the workshop's back one) and its far wall
LEVELS = (9, 18, 27)
ROOF_END = -150                              # its own roof shows as far as here; past that it's under the mountain
STORE = 16, -190                             # the present store: its side walls, its far wall
LANDING = 12                                 # half as wide as the way through to the office
TRUSSES = (-112, -120, -128, -136, -144, -152, -160)
TREE = -136                                  # the great tree, in the middle of the floor
RIB = "red_nether_brick"                     # the ridges down the roof (owner's choice, so it isn't all one red)
ROOMS = {"factory floor": (-24, 1, -124), "present store": (0, 1, END - 6), "train room": (-37, 1, -150), "music room": (37, 1, -150), "toy hospital": (-37, 1, -117), "coal cellar": (-37, 1, -133), "sweet kitchen": (37, 1, -117), "sack room": (37, 1, -133),
         "first gallery": (29, 10, -124), "second gallery": (-29, 19, -124), "third gallery": (29, 28, -124), "far gallery": (0, 19, END + 3), "Santa's landing": (0, 28, -106)}


def roof(x):
    """The underside's height: steep at the sides, then shallower, like a barn's."""
    d = abs(x)
    return 31 + (WIDE - d) if d >= 22 else 40 + (22 - d) // 2


def cover(gx, gz, far, box):
    """How high the rock has to be to hide it, sloping off all round."""
    import numpy as np
    hall = 41 + .62 * np.maximum(0, WIDE - np.abs(gx)) - 1.55 * far(box(-WIDE - 1, END - 2, WIDE + 1, FRONT))
    return np.maximum(hall, 24 - 1.4 * far(box(-STORE[0] - 1, STORE[1] - 2, STORE[0] + 1, END)))


def outside(x):
    """Its roof as seen from the village: steep red tiles, well above the rafters, so that it shows behind the workshop (owner: more depth)."""
    return 32 + round((WIDE + 1 - abs(x)) * 1.12)


def cutting(gx, gz):
    """How high the rock may be: cut back so that the roof stands clear, then up to the peaks behind and beside."""
    import numpy as np
    return 26 + 1.7 * np.maximum(0, np.abs(gx) - WIDE - 3) + 3.2 * np.maximum(0, -132 - gz)


def hidden(gx, gz, y):
    """Rock that keeps the hall and what's off it out of sight, which mustn't wear away."""
    import numpy as np
    d = np.abs(gx)[:, None, :]; z = gz[:, None, :]
    top = np.where(z >= ROOF_END, 34 + (WIDE + 1 - d) * 1.12, 35 + np.maximum(0, WIDE + 1 - d))
    return (d <= WIDE + 2) & (z >= END - 3) & (z <= FRONT) & (y <= top) | (d <= WIDE + 14) & (z >= END - 3) & (z <= FRONT) & (y <= 10) | (d <= STORE[0] + 2) & (z >= STORE[1] - 3) & (z <= END) & (y <= 17)


def build(g, w):
    """w: village_workshop, for its colours and helpers."""
    put, fill, H, X0, Y0, Z0, B, byte = (g[k] for k in ("put", "fill", "H", "X0", "Y0", "Z0", "B", "Flag"))
    deco, lamp, wreath, sign, shelves, tree, air = (w[k] for k in ("deco", "lamp", "wreath", "sign", "shelves", "tree", "air"))
    AIR, WALL, BAND, POST, CANE, GREEN, PAINT, GLOW, NEEDLES, BARS, HANG, STAND, CHAIN, WOOLS, TRIM = (w[k] for k in "AIR WALL BAND POST CANE GREEN PAINT GLOW NEEDLES BARS HANG STAND CHAIN WOOLS TRIM".split())
    stairs, slab, shelf = w["stairs"], w["slab"], w["shelf"]
    beam = lambda axis: f"stripped_mangrove_log[axis={axis}]"
    COPPER, LAMP = "waxed_oxidized_cut_copper", "waxed_copper_bulb[lit=true,powered=false]"

    # ------------------------------------------------------------ the shell
    for x in range(-WIDE, WIDE + 1):
        top = roof(x)
        for z in range(END, FRONT + 1):
            side, end = abs(x) == WIDE, z in (END, FRONT)
            if z < FRONT:
                fill(x, 1, z, x, top - 1, z, AIR); fill(x, -2, z, x, -1, z, TRIM)
                put(x, 0, z, GLOW if x % 8 == 4 and z % 6 == 0 else BAND if abs(x) <= 6 and (x // 2 + z // 2) % 2 else PAINT if abs(x) <= 6 else "birch_planks")
                if side or end: panel(put, x, z, 1, top - 1, w)
            elif abs(x) > LANDING: panel(put, x, z, 28, top - 1, w)
            put(x, top, z, "birch_planks" if z % 8 else beam("x")); put(x, top + 1, z, "spruce_planks")
    for z in range(END + 3, FRONT, 5):                           # lit from the rafters
        for x in (-20, -10, 0, 10, 20): put(x, roof(x), z, GLOW)
    # Where the mountain takes over from the roof you see: rock right up to the tiles, or you'd look in under them from behind.
    for x in range(-WIDE - 1, WIDE + 2):
        fill(x, roof(min(abs(x), WIDE)) + 1, ROOF_END - 1, x, outside(x), ROOF_END - 1, "stone")
        put(x, outside(x) + 1, ROOF_END - 1, "snow_block")
    # The roof you see from the village, its front gable, and two candy-striped stacks.
    for x in range(-WIDE - 1, WIDE + 2):
        y = outside(x)
        jump = y - outside(abs(x) + 1) > 1                      # two up from the row below: the side of it shows
        up = "east" if x < 0 else "west"
        for z in range(ROOF_END, FRONT + 2):
            rib = z % 12 == 5
            put(x, y, z, RIB + "s" if rib else stairs("xmas:red_roof_tile", up) if x else "xmas:red_roof_tiles")
            if abs(x) <= WIDE: put(x, y - 1, z, RIB + "s" if jump and rib else "xmas:red_roof_tiles" if jump else "spruce_planks")
            if x and rib: put(x, y + 1, z, stairs(RIB, up))
            if rib and abs(x) > WIDE: put(x, y - 1, z, stairs(RIB, up, "top"))
        if abs(x) <= WIDE:
            fill(x, roof(x) + 1, FRONT, x, y - 2, FRONT, POST if x % 6 == 0 else WALL)
            for h in (42, 51):
                if roof(x) < h < y - 1: put(x, h, FRONT, BAND)
            for h in (46, 47, 48):
                if abs(abs(x) - 15) <= 1 and h < y - 2: put(x, h, FRONT, "yellow_stained_glass"); put(x, h, FRONT - 1, "sea_lantern")
        deco.ice(x, y, FRONT + 2, NORTH, UP); deco.run(x, y, FRONT + 2, NORTH, DOWN, MULTI)
    for z in range(ROOF_END, FRONT, 4): put(0, outside(0) + 1, z, f"xmas:gumdrop[colour={('red', 'green', 'yellow', 'purple')[z // 4 % 4]}]")
    for s in (-1, 1):
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                if a or b: fill(s * 21 + a, 43, -108 + b, s * 21 + a, 65, -108 + b, CANE); put(s * 21 + a, 66, -108 + b, BAND)
        for y, half in ((43, "lower"), (44, "upper")): put(s * 21, y, -108, f"xmas:witch_oven[facing=south,half={half}]")
        fill(s * 21, 45, -108, s * 21, 66, -108, CANE); put(s * 21, 67, -108, "xmas:candy_cane_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
        ring = {(s * 21 + a, -108 + b) for a in (-1, 0, 1) for b in (-1, 0, 1)}
        for y in (60, 66): deco.around(ring, y, UP, WARM, GARLAND)
    # The way through to the landing: the workshop's roof opens up into a hall of its own.
    nave = lambda x: 36 + (LANDING - abs(x)) // 2
    for z in range(FRONT, -92):
        low = 28 + 11 - (-90 - z)                                # the workshop's roof there
        for x in range(-LANDING - 1, LANDING + 2):
            if abs(x) > LANDING: fill(x, low, z, x, 37, z, WALL if z % 4 else POST); continue
            fill(x, 28, z, x, nave(x) - 1, z, AIR); put(x, nave(x), z, "birch_planks" if z % 4 else beam("x")); put(x, nave(x) + 1, z, "xmas:red_roof_tiles")
    for x in range(-LANDING, LANDING + 1): fill(x, nave(x), FRONT, x, roof(x) - 1, FRONT, WALL)
    for s in (-1, 1): fill(s * LANDING, 28, FRONT, s * LANDING, nave(LANDING) - 1, FRONT, CANE)

    # ------------------------------------------------------------ the galleries
    flights = {}                                                 # where each flight stands: (x, z) -> step
    for s in (-1, 1):
        for k in range(9):
            for z in (-107, -106): flights[s * (24 - k), z] = k
    for n, y in enumerate(LEVELS):
        floor = {(x, z) for x in range(-WIDE + 1, WIDE) for z in range(END + 1, FRONT) if abs(x) >= 27 or z >= -105 or z <= END + 4}
        for s in (-1, 1):
            floor |= {(s * x, z) for x in (13, 14, 15) for z in (-107, -106)}
            if y < 27: floor |= {(s * x, z) for x in (25, 26) for z in (-107, -106)}
        if y == 27: floor |= {(x, z) for x in range(-9, 10) for z in range(-111, -105) if math.hypot(x / 9, (z + 105) / 6) <= 1 or z == -111 and abs(x) <= 2}     # the tip as the owner made it
        for x, z in floor: put(x, y, z, GLOW if (x + z) % 7 == 0 and (x - z) % 5 == 0 else "birch_planks")
        for x, z in floor:
            for dx, dz, face in ((1, 0, WEST), (-1, 0, EAST), (0, 1, NORTH), (0, -1, SOUTH)):
                q = x + dx, z + dz
                if q in floor or not (abs(q[0]) < WIDE and END < q[1] < FRONT): continue
                put(x, y, z, beam("z" if dx else "x"))           # a beam along the edge, with lights under it
                deco.run(q[0], y, q[1], face, DOWN, MULTI if n % 2 == 0 else WARM, (GARLAND, GOLD_BERRY, GARLAND)[n])
                way = q in flights and (flights[q] == 8 or flights[q] == 0 and y < 27)
                if not way: put(x, y + 1, z, BARS)
        for x, z in floor:                                      # the beam goes round the inside corners too (owner)
            if all((x + a, z + b) in floor or not (abs(x + a) < WIDE and END < z + b < FRONT) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) and any((x + a, z + b) not in floor and abs(x + a) < WIDE and END < z + b < FRONT for a in (1, -1) for b in (1, -1)): put(x, y, z, "stripped_mangrove_wood[axis=y]")
        for x, z in floor:                                      # brackets against the walls
            if abs(x) == WIDE - 1 and z % 8 == 0 and z > END + 2: put(x, y - 1, z, stairs("mangrove", "west" if x < 0 else "east", "top"))
    for s in (-1, 1):                                            # and the stairs between them, one over another
        for b in (0, 9, 18):
            for k in range(9):
                x = s * (24 - k)
                for z in (-107, -106):
                    put(x, b + 1 + k, z, stairs("birch", "west" if s > 0 else "east"))
                    if k: put(x, b + k, z, "birch_planks")
                    if b == 0 and k > 1: fill(x, 1, z, x, k - 1, z, PAINT if k % 2 else GREEN)
                put(x, b + 1 + k, -108, BAND if k % 3 else CANE)
                if b == 0 and k: fill(x, 1, -108, x, k, -108, PAINT)

    # ------------------------------------------------------------ posts and trusses
    for z in TRUSSES:
        for s in (-1, 1):
            fill(s * 26, 1, z, s * 26, roof(26) - 1, z, POST); fill(s * 26, 1, z, s * 26, 2, z, TRIM)
            for y in (*LEVELS, 36):                              # braces under each floor and beam
                for k in (1, 2): put(s * (26 - k), y - 3 + k, z, stairs("mangrove", "east" if s > 0 else "west", "top"))
        for x in range(-25, 26): put(x, 36, z, beam("x"))
        for x in range(-21, 22):
            d = abs(x)
            if d in (7, 14): fill(x, 37, z, x, roof(x) - 1, z, POST)
            for k in (0, 1):
                y = 37 + (21 - d) * 12 // 21 + k                # the slanting ones
                if d and 37 <= y < roof(x): put(x, y, z, "stripped_mangrove_wood[axis=x]")
        fill(0, 37, z, 0, roof(0) - 1, z, POST)
        for x in range(-25, 26): deco.run(x, 36, z + 1, NORTH, DOWN, WARM, GARLAND); deco.run(x, 36, z - 1, SOUTH, DOWN, WARM, GARLAND)
        for x in (-17, 17): lamp(x, 36, z, 4)
        for s in (-1, 1): put(s * 25, 5, z, stairs("mangrove", "east" if s > 0 else "west", "top")); put(s * 25, 4, z, HANG)
    for cz in (-116, -136, -156):                                      # wheels of lights
        for x in (-14, 14):
            fill(x, 24, cz, x, roof(x) - 1, cz, CHAIN); put(x, 23, cz, "gold_block")
            for a in range(-4, 5):
                for b in range(-4, 5):
                    d = math.hypot(a, b)
                    if 3.4 < d <= 4.4: put(x + a, 23, cz + b, GLOW if (a + b) % 3 == 0 else NEEDLES); deco.run(x + a, 22, cz + b, UP, NORTH, MULTI)
                    elif 0 < d <= 3.4 and (a == 0 or b == 0): put(x + a, 23, cz + b, POST)

    # ------------------------------------------------------------ ways in from every floor of the workshop, and out at the back
    def arch(x0, x1, y, high, z0, z1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1): fill(x, y, z, x, y + high - 1 - (x in (x0, x1)), z, AIR)
    arch(-4, 4, 1, 7, FRONT, FRONT)
    for y in (10, 19): arch(-4, 4, y, 6, FRONT, FRONT)
    for s in (-1, 1):
        for y in (1, 10, 19): arch(s * 24 - 1, s * 24 + 1, y, 4, FRONT, FRONT)
    arch(-3, 3, 1, 6, END, END)

    # The far wall's great window: a tree at night, in coloured glass, lit from behind.
    for x in range(-8, 9):
        for y in range(29, 48 - (abs(x) * abs(x)) // 9):
            d, up = abs(x), y - 31
            edge = d == 8 or y == 29 or y == 47 - (d * d) // 9
            if edge: put(x, y, END, POST if d == 8 else BAND); continue
            tier = 6 - (up % 5) - up // 5 * 1.3 if 0 <= up < 14 else -1
            name = "yellow" if d + abs(up - 14) <= 1 else ("red" if (x * 3 + y * 5) % 11 == 0 else "orange" if (x * 5 + y * 3) % 13 == 0 else "lime" if (d + up) % 4 == 0 else "green") if d <= tier else "brown" if up < 0 and d < 2 else "white" if up < 0 or (x * 7 + y * 11) % 17 == 0 else "blue" if y < 40 else "light_blue" if (x + y) % 3 else "blue"
            put(x, y, END, f"{name}_stained_glass"); put(x, y, END - 1, "sea_lantern")
    for s in (-1, 1):                                            # and tall frosty ones each side, and down the galleries
        for c in (14, 21):
            for x in range(-2, 3):
                for y in range(30, 40 - abs(x) - (2 if c == 21 else 0)):
                    if y >= roof(s * c + x) - 1: continue
                    put(s * c + x, y, END, BAND if abs(x) == 2 or y == 30 else ("light_blue_stained_glass" if (x + y) % 2 else "white_stained_glass")); put(s * c + x, y, END - 1, "sea_lantern")
        for z in (-116, -124, -132, -140, -148, -156):
            for y0 in (11, 20):
                for a in (-1, 0, 1):
                    for y in range(y0, y0 + 5 - abs(a)): put(s * WIDE, y, z + a, "light_blue_stained_glass" if (a + y) % 2 else "white_stained_glass"); put(s * (WIDE + 1), y, z + a, "sea_lantern")

    # ------------------------------------------------------------ the floor: a tree in the middle, and a line of machines each side with a belt round it
    for y in range(1, 26):
        wide = 4.4 * (1 - (y - 3) / 23) + (.6 if y % 4 == 3 else 0) if y > 2 else 2.9
        ring = {(a, b + TREE) for a in range(-5, 6) for b in range(-5, 6) if math.hypot(a, b) <= wide}
        for x, z in ring: put(x, y, z, "bricks" if y == 1 else "snow_block" if y == 2 else NEEDLES)
        if y % 4 == 3 and y > 2: deco.around(ring, y, UP, MULTI, 0)
        elif y % 4 == 1 and y > 2: deco.around(ring, y, UP, 0, GOLD_BERRY)
    put(0, 26, TREE, "gold_block"); put(0, 27, TREE, GLOW); put(0, 28, TREE, "end_rod[facing=up]")
    gifts = ["xmas:small_present", "xmas:medium_present", "xmas:small_present", "red_wool", "xmas:gingerbread_house[facing=south]", "yellow_wool", "xmas:gumdrop[colour=red]", "light_blue_wool", "xmas:large_present", "xmas:gumdrop[colour=green]"]
    for s in (-1, 1):
        x0, x1, z0, z1 = 8, 21, END + 7, -112
        ring = [(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1) if x in (x0, x1) or z in (z0, z1)]
        for x, z in ring:
            put(s * x, 1, z, "polished_blackstone" if (x + z) % 2 else "smooth_stone")
            if (x + z) % 3 == 0: put(s * x, 2, z, rnd.choice(gifts))
        for x, z in ((x0, z0), (x0, z1), (x1, z0), (x1, z1)): put(s * x, 1, z, "gold_block"); put(s * x, 2, z, STAND)
        for n, cz in enumerate((-116, -122, -129, -135, -142, -148, -155)): machine(put, fill, s, 14 if n % 2 else 15, cz, (n * 2 + n // 2 + (s > 0)) % 4, COPPER, LAMP, CANE, WOOLS, POST)
        for z in range(END + 8, -112, 5):                           # benches along the outside, with stools
            for k in range(3): put(s * 23, 1, z + k, slab("birch", "top") if k != 1 else POST)
            put(s * 23, 2, z, rnd.choice(gifts[:7])); put(s * 23, 2, z + 2, rnd.choice(["crafting_table", "potted_red_tulip", "red_candle[candles=3,lit=true,waterlogged=false]", "xmas:set_down_mug"]))
            put(s * 24, 1, z + 1, stairs(("crimson", "warped")[z % 2], "east" if s > 0 else "west"))
    # Along the walls, under the galleries and on them.
    goods = WOOLS + ["barrel[facing=up,open=false]", "note_block[instrument=harp,note=0,powered=false]", "target[power=0]", "xmas:medium_present"]
    for s in (-1, 1):
        for z in range(END + 5, -108):
            door = min(abs(z + 117), abs(z + 133), abs(z + 150)) <= 3
            if not door and z % 8 and rnd.random() < .85:
                for y in range(1, 4): put(s * 30, y, z, rnd.choice(goods) if rnd.random() < .8 else "birch_planks")
            for y in LEVELS:
                near = min(abs(z + c) for c in (116, 124, 132, 140, 148, 156)) <= 2
                if near or z % 8 == 0: continue
                if z % 8 in (3, 4, 5): put(s * 30, y + 1, z, "bookshelf" if y == 27 else rnd.choice(goods)); shelf(s * 30, y + 2, z, "west" if s > 0 else "east", y + z)
                elif z % 8 == 6 and y != 18: put(s * 30, y + 1, z, "potted_spruce_sapling" if y == 27 else "xmas:small_present")
                elif z % 8 == 1 and y == 18: put(s * 30, y + 1, z, stairs("crimson", "west" if s < 0 else "east"))
        for y in (0, *LEVELS[:2]):
            for z in range(END + 6, -105, 6):
                if air(s * 28, y + 8, z) and not air(s * 28, y + 9, z): put(s * 28, y + 8, z, HANG)
        for z in (END + 5, -109): tree(s * 24, 1, z + (1 if z < -120 else -2), 730 + s + z % 5) if air(s * 24, 1, z + (1 if z < -120 else -2)) else None
        for x in (13, 21): wreath(s * x, 6, END + 1)
        for x in (12, 20): wreath(s * x, 15, END + 1); wreath(s * x, 24, END + 1)
        for x in range(8, 26, 6): lamp(s * x, 9, END + 3, 1); lamp(s * x, 18, END + 3, 1); lamp(s * x, 27, END + 3, 1)
        for x in (6, 18, 28): lamp(s * x, 9, -103, 1); lamp(s * x, 18, -103, 1); lamp(s * x, 27, -103, 1)
    for x in (-5, 5): sign(x, 3, FRONT - 1, "north", "", "Toy Hall", "Way out"); sign(x, 3, END + 1, "south", "", "Present Store")
    # The landing: benches to wait on, a rug to the door, and the balcony's trees.
    for x in range(-1, 2):
        for z in range(-108, -92): put(x, 28, z, "red_carpet") if air(x, 28, z) else None
    for s in (-1, 1):
        for z in range(-99, -95): put(s * 9, 28, z, stairs("crimson", "west" if s < 0 else "east"))
        put(s * 9, 28, -95, "xmas:large_present"); put(s * 9, 28, -100, "bookshelf"); put(s * 9, 29, -100, STAND)
        tree(s * 6, 28, -94, 741 + s); lamp(s * 5, nave(5), -97, 4); lamp(s * 8, nave(8), -100, 3)
        for z in range(FRONT + 1, -93): deco.run(s * LANDING, 35, z, EAST if s > 0 else WEST, UP, WARM, GOLD_BERRY)
        sign(s * 5, 30, -93, "north", "", "Santa's Office", "Please knock")

    # ------------------------------------------------------------ the rooms off it, in the rock
    def room(s, cz, title, rug):
        for x in range(WIDE, 44):
            for z in range(cz - 5, cz + 6):
                edge = x in (WIDE, 43) or abs(z - cz) == 5
                if x > WIDE:
                    fill(s * x, 0, z, s * x, 7, z, AIR)
                    put(s * x, 0, z, "stone_bricks" if edge else GLOW if x == 37 and z in (cz - 3, cz + 3) else rug if (x + z) % 2 else "birch_planks"); put(s * x, 7, z, beam("z") if x % 4 == 0 else "birch_planks")
                    if edge: panel(put, s * x, z, 1, 6, w)
        for z in range(cz - 2, cz + 3): fill(s * WIDE, 1, z, s * WIDE, 5 - (abs(z - cz) == 2), z, AIR)
        for x in (35, 40): lamp(s * x, 7, cz, 2)
        lo, hi = sorted((s * 32, s * 42)); deco.room(lo, hi, cz - 4, cz + 4, 6, MULTI, GARLAND)
        sign(s * 30, 3, cz + 3, "west" if s > 0 else "east", "", *title); sign(s * 30, 3, cz - 3, "west" if s > 0 else "east", "", *title)

    out = lambda s: ("west", "east") if s > 0 else ("east", "west")      # facing into the hall, and away from it
    room(-1, -117, ("Toy Hospital",), "white_terracotta")
    for z in (-120, -118, -116, -114):
        put(-42, 1, z, f"{('red', 'light_blue', 'yellow', 'lime')[(z // 2) % 4]}_bed[facing=west,occupied=false,part=head]"); put(-41, 1, z, f"{('red', 'light_blue', 'yellow', 'lime')[(z // 2) % 4]}_bed[facing=west,occupied=false,part=foot]")
        if z < -114: put(-42, 1, z + 1, "barrel[facing=up,open=false]"); put(-42, 2, z + 1, ("xmas:gingerbread_house[facing=east]", "potted_poppy", "xmas:small_present")[z % 3])
    for x in range(-39, -33): put(x, 1, -121, ("smooth_quartz", "loom[facing=south]", "smooth_quartz", "water_cauldron[level=3]", "smooth_quartz", "anvil[facing=east]")[x % 6]); put(x, 1, -113, ("white_wool", "red_wool")[x % 2]); shelf(x, 2, -113, "north", x, ["slime_ball", "shears", "string"])
    room(-1, -133, ("Coal Cellar", "For the", "naughty list"), "polished_deepslate")
    for x in range(-42, -32):
        for z in range(-137, -128):
            high = max(0, round(4.4 - math.hypot(x + 42, (z + 133) / 1.2) * .75 + rnd.random()))
            for y in range(1, min(5, high) + 1): put(x, y, z, rnd.choice(["coal_block"] * 5 + ["black_concrete_powder", "coal_ore"]))
    for x in range(-37, -26): put(x, 1, -131, "rail[shape=east_west,waterlogged=false]") if air(x, 1, -131) else None
    room(1, -117, ("Sweet Kitchen",), "pink_terracotta")
    for z in range(-121, -112): put(42, 1, z, ("furnace[facing=west,lit=true]", "water_cauldron[level=3]", "smoker[facing=west,lit=true]", "barrel[facing=up,open=false]")[z % 4]); shelf(42, 3, z, "west", z, ["xmas:candy_cane", "xmas:gumdrop", "xmas:marshmallow", "xmas:gingerbread_man", "cookie", "sugar"])
    for x in range(35, 40): put(x, 1, -117, slab("smooth_quartz", "top")); put(x, 2, -117, ("xmas:chocolate_cake[bites=0]", "xmas:gumdrop[colour=red]", "xmas:plate", "xmas:gumdrop[colour=yellow]", "xmas:gingerbread_house[facing=west]")[x % 5])
    for x in (33, 35, 37, 39):
        for y in (1, 2, 3): put(x, y, -121, ("xmas:candy_cane_block", "xmas:sour_apple_candy_cane_block", "xmas:watermelon_candy_cane_block")[(x // 2 + y) % 3] + "[axis=y]")
        put(x, 1, -113, "xmas:gumdrop[colour=purple]")
    room(1, -133, ("Sack Room",), "spruce_planks")
    for x, z, high in ((41, -136, 3), (41, -130, 3), (38, -136, 2), (36, -130, 2), (42, -133, 2)):
        for a in (0, 1):
            for b in (0, 1): fill(x + a - 1, 1, z + b, x + a - 1, high, z + b, "brown_wool")
        put(x, high + 1, z, "xmas:medium_present"); put(x - 1, high + 1, z + 1, ("red_wool", "xmas:small_present")[x % 2]); put(x - 1, high + 1, z, "yellow_carpet")
    for z in (-137, -129):
        for x in (33, 34): put(x, 1, z, "loom[facing=west]"); shelf(x, 3, z, "south" if z < -133 else "north", x, ["string", "leather", "bundle"])

    room(-1, -150, ("Train Room",), "red_terracotta")
    for x in range(-41, -34):                                   # a line round a little village, and engines on the shelves
        for z in range(-153, -146):
            if x in (-41, -35) or z in (-153, -147):
                bend = {(-41, -153): "south_east", (-35, -153): "south_west", (-41, -147): "north_east", (-35, -147): "north_west"}.get((x, z))
                put(x, 1, z, f"rail[shape={bend or ('north_south' if x in (-41, -35) else 'east_west')},waterlogged=false]")
            elif (x, z) in ((-39, -151), (-37, -149)): put(x, 1, z, "xmas:gingerbread_house[facing=east]")
            elif (x, z) in ((-37, -151), (-39, -149)): put(x, 1, z, "potted_spruce_sapling")
            else: put(x, 1, z, "white_carpet")
    for x in range(-41, -34): shelf(x, 3, -154, "south", x, ["minecart", "xmas:small_present", "chest_minecart", "clock"])
    room(1, -150, ("Music Room",), "light_blue_terracotta")
    for z in range(-153, -147): put(42, 1, z, "note_block[instrument=harp,note=0,powered=false]" if z % 2 else "jukebox[has_record=false]"); shelf(42, 3, z, "west", z, ["bell", "goat_horn", "clock", "xmas:gold_star"])
    for x in (35, 38):
        for z in (-152, -148): put(x, 1, z, stairs(("crimson", "warped")[x % 2], "west"))
    for x, z in ((34, -154), (40, -154)): put(x, 1, z, "xmas:medium_present"); put(x + 1, 1, z, "note_block[instrument=harp,note=0,powered=false]"); put(x + 1, 2, z, "bell[attachment=floor,facing=north,powered=false]")

    # ------------------------------------------------------------ the present store
    sx, sz = STORE
    top = lambda x: 9 + round(5 * math.cos(x / sx * math.pi / 2))
    for x in range(-sx, sx + 1):
        for z in range(sz, END):
            edge = abs(x) == sx or z == sz
            fill(x, 1, z, x, top(x) - 1, z, AIR)
            if edge: panel(put, x, z, 1, top(x) - 1, w)
            put(x, 0, z, GLOW if x % 8 == 0 and z % 5 == 2 else BAND if (x // 2 + z // 2) % 2 else GREEN)
            put(x, top(x), z, GLOW if x % 7 == 0 and z % 5 == 2 and not edge else "birch_planks" if z % 5 else beam("x"))
    for z in range(sz + 5, END - 2, 5):
        for x in (-5, 5): fill(x, 1, z, x, top(x) - 1, z, CANE); deco.around({(x, z)}, 6, UP, MULTI, GARLAND)
    for s in (-1, 1):
        for x in (8, 12):
            for z in range(sz + 2, END - 2):
                if z in (sz + 10, sz + 11): continue                  # a way through the racks
                for y in (1, 3, 5):
                    for q in (x, x + 1):
                        put(s * q, y, z, slab("birch", "top") if z % 6 else POST)
                        if z % 6 and rnd.random() < .7: put(s * q, y + 1, z, rnd.choice(["xmas:small_present", "xmas:medium_present"] + WOOLS[:3]))
                        elif z % 6 == 0: put(s * q, y + 1, z, POST)
        for x in (10,): [lamp(s * x, top(x), z, 5) for z in range(sz + 4, END - 2, 7)]
    for z in (END - 5, END - 14): lamp(0, top(0), z, 5)
    for x in (-12, -6, 0, 6, 12): wreath(x, 7, sz + 1)
    for n in range(18):                                          # a heap of presents at the far end
        put(rnd.randrange(-4, 5), 1, rnd.randrange(sz + 1, sz + 6), rnd.choice(["xmas:large_present", "xmas:medium_present"] + WOOLS[:3]))


def panel(put, x, z, y0, y1, w):
    """The workshop's painted walls, with a timber where each truss meets them."""
    AIR, WALL, BAND, POST, GREEN, PAINT = (w[k] for k in "AIR WALL BAND POST GREEN PAINT".split())
    for y in range(y0, y1 + 1):
        up, storey = (y - 1) % 9, (y - 1) // 9
        put(x, y, z, POST if (z % 8 == 0 if abs(x) >= STORE[0] and z != END and z != STORE[1] and z != FRONT else x % 6 == 0) else (PAINT, GREEN)[storey % 2] if up < 2 else BAND if up == 2 or up == 8 and y < 28 else WALL)


def machine(put, fill, s, cx, cz, kind, COPPER, LAMP, CANE, WOOLS, POST):
    """Bright and round-cornered, each doing one thing. s: which side of the hall; they feed the belt nearest the middle."""
    X = lambda x: s * x
    box = lambda x0, y0, z0, x1, y1, z1, name: fill(min(X(x0), X(x1)), y0, z0, max(X(x0), X(x1)), y1, z1, name)
    side = lambda a, b: a if s > 0 else b
    if kind == 0:                                               # the wool mixer: a drum of colours with a funnel
        box(cx - 3, 1, cz - 2, cx + 3, 1, cz + 2, "smooth_stone")
        box(cx - 3, 2, cz - 1, cx + 3, 5, cz + 1, COPPER); box(cx - 2, 2, cz - 2, cx + 2, 5, cz + 2, COPPER)
        for x in range(cx - 2, cx + 3):
            for y in (3, 4): put(X(x), y, cz + 2, ("red", "yellow", "lime", "light_blue", "pink")[(x + y) % 5] + "_stained_glass"); put(X(x), y, cz - 2, ("red", "yellow", "lime", "light_blue", "pink")[(x + y) % 5] + "_stained_glass"); put(X(x), y, cz + 1, WOOLS[(x + y) % 8]); put(X(x), y, cz - 1, WOOLS[(x * 3 + y) % 8])
        box(cx - 1, 6, cz - 1, cx + 1, 6, cz + 1, "red_concrete"); box(cx - 2, 7, cz - 2, cx + 2, 7, cz + 2, "yellow_concrete"); box(cx - 1, 7, cz - 1, cx + 1, 7, cz + 1, WOOLS[4])
    elif kind == 1:                                             # the press: two striped pillars and a red block that comes down
        box(cx - 3, 1, cz - 2, cx + 3, 2, cz + 2, COPPER); box(cx - 1, 3, cz - 1, cx + 1, 3, cz + 1, "smooth_quartz")
        for x in (cx - 3, cx + 3):
            for z in (cz - 1, cz + 1): fill(X(x), 3, z, X(x), 8, z, CANE)
        box(cx - 3, 9, cz - 2, cx + 3, 9, cz + 2, "gold_block"); box(cx - 1, 6, cz - 1, cx + 1, 7, cz + 1, "red_concrete"); fill(X(cx), 8, cz, X(cx), 8, cz, "waxed_cut_copper")
        put(X(cx), 4, cz, "xmas:gingerbread_house[facing=south]"); put(X(cx - 1), 4, cz, "xmas:small_present")
        for x in (cx - 3, cx + 3): put(X(x), 10, cz, LAMP)
    elif kind == 2:                                             # the bauble blower: a glass globe with a horn
        box(cx - 2, 1, cz - 2, cx + 2, 2, cz + 2, "red_concrete"); box(cx - 3, 1, cz - 1, cx + 3, 1, cz + 1, "gold_block")
        for x in range(-3, 4):
            for y in range(-3, 4):
                for z in range(-3, 4):
                    d = math.sqrt(x * x + y * y + z * z)
                    if 2.4 < d <= 3.3: put(X(cx + x), 6 + y, cz + z, "white_stained_glass" if y else "yellow_stained_glass")
                    elif d <= 1.2: put(X(cx + x), 6 + y, cz + z, "ochre_froglight[axis=y]" if d < .5 else ("red", "green", "yellow", "light_blue")[(x + y * 2 + z * 3) % 4] + "_concrete")
        put(X(cx), 10, cz, "gold_block"); put(X(cx), 11, cz, "gold_block")
    else:                                                       # the works: cogwheels and a boiler with a striped chimney
        box(cx - 3, 1, cz - 2, cx + 3, 4, cz + 2, COPPER); box(cx - 3, 5, cz - 1, cx + 3, 5, cz + 1, COPPER)
        for x, y, r in ((cx - 1, 4, 3), (cx + 3, 6, 2)):
            for a in range(-r, r + 1):
                for b in range(-r, r + 1):
                    d = math.hypot(a, b)
                    if (r - .7 < d <= r + .4 or d < 1 or (a == 0 or b == 0)) and y + b > 1:
                        for z in (cz + 3, cz - 3): put(X(x + a), y + b, z, "waxed_cut_copper" if r == 3 else "gold_block")
        for y in range(6, 11): put(X(cx - 2), y, cz, CANE)
        put(X(cx - 2), 11, cz, "gold_block"); put(X(cx + 1), 6, cz, LAMP); put(X(cx + 2), 6, cz, LAMP)
    # A chute down on to the belt, towards the middle.
    for n, x in enumerate(range(9, cx - 2)): put(X(x), 2, cz, "waxed_cut_copper_slab[type=bottom,waterlogged=false]") if x > 8 else None
    put(X(cx - 4), 3, cz, LAMP)
