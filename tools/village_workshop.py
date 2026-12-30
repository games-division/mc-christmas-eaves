"""Santa's workshop, the sleigh barn and the take-off ramp (FROSTHEIM.md), for build_village.py.

Plan coordinates as there: x east, z south, y 0 the top of the ground. The workshop faces south, dug into the mountain.
Storeys are 9 apart: floors at 0, 9, 18 and 27, with the clock room at 37.
"""
import math
import random

from village_trim import DOWN, EAST, GARLAND, GOLD, GOLD_BERRY, ICICLE, MULTI, NORTH, RED, SOUTH, STAR, UP, WARM, WEST, Trim

rnd = random.Random(2512)
AIR = "air"
WALL, TRIM, BAND, POST = "smooth_sandstone", "stone_bricks", "smooth_quartz", "stripped_mangrove_log[axis=y]"
CANE, GREEN, PAINT = "xmas:candy_cane_block[axis=y]", "dark_prismarine", "mangrove_planks"     # PAINT: red boards
ROOF, TILE, COPPER = "xmas:red_roof_tiles", "xmas:red_roof_tile", "waxed_oxidized_cut_copper"
GLOW, NEEDLES = "ochre_froglight[axis=y]", "xmas:radiata_needles[distance=7,persistent=true,waterlogged=false]"
JOIN = "[east=false,north=false,south=false,waterlogged=false,west=false]"
GLASS, FENCE, BARS = "yellow_stained_glass_pane" + JOIN, "spruce_fence" + JOIN, "xmas:candy_cane_bars" + JOIN
HANG, STAND = "lantern[hanging=true,waterlogged=false]", "lantern[hanging=false,waterlogged=false]"
CHAIN = "iron_chain[axis=y,waterlogged=false]"
WOOLS = [f"{c}_wool" for c in ("red", "green", "white", "yellow", "light_blue", "purple", "orange", "lime")]
FLOORS = (0, 9, 18, 27)
HALF, FRONT, BACK = 38, -79, -101          # the main building
BAY = 12                                   # the middle hall's side walls
RIDGE = -90
TOP = 127
# For the checks: places you must be able to walk to, from in front of the doors.
ROOMS = {"toy hall": (-24, 1, -89), "wrapping hall": (24, 1, -89), "present store": (0, 1, -115), "painting room": (-24, 10, -89), "testing room": (24, 10, -90),
         "elves' lounge": (-24, 19, -90), "archive": (24, 19, -90), "attic": (-24, 28, -92), "Santa's office": (0, 28, -86), "clock room": (0, 38, -86),
         "west tower top": (-38, 37, -79), "east tower top": (38, 37, -79), "sleigh barn": (76, 1, -74), "hay loft": (66, 10, -86), "end of the ramp": (122, 41, 6)}


def stairs(kind, facing, half="bottom"):
    return f"{kind}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def slab(kind, half="bottom"):
    return f"{kind}_slab[type={half},waterlogged=false]"


def build(g):
    put, fill, H, X0, Z0, B, Y0 = (g[k] for k in ("put", "fill", "H", "X0", "Z0", "B", "Y0"))
    air = lambda x, y, z: B[x - X0, y - Y0, z - Z0] == 0
    deco = Trim(g)
    boards = lambda x: "stripped_mangrove_log[axis=z]" if x % 6 == 0 else "birch_planks"
    glows = lambda x, z: x % 6 == 3 and z % 4 == 1                 # lights set in the floors, which light the room below too

    def panel(x, z, y0, y1):
        """An inside wall: painted boards to waist height, red or green by the storey, then a white rail and cream."""
        for y in range(y0, y1 + 1):
            up, storey = (y - 1) % 9, (y - 1) // 9
            post = x % 6 == 0 if z == BACK else z % 5 == 0        # timbers, in line with the beams
            put(x, y, z, POST if post else (PAINT, GREEN)[storey % 2] if up < 2 else BAND if up == 2 else WALL)

    def wreath(x, y, z, bow="red_wool", along="x"):
        """On the wall behind, three across."""
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                q = (x + a, y + b, z) if along == "x" else (x, y + b, z + a)
                if (a or b) and air(*q): put(*q, bow if (a, b) == (0, -1) else NEEDLES)

    def tree(x, y, z, seed):
        """One of the mod's own Christmas trees, wound with garland and tinsel, on a rug with presents."""
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                if air(x + a, y, z + b): put(x + a, y, z + b, "red_carpet")
        put(x, y, z, "xmas:christmas_tree", {"id": "xmas:christmas_tree", "tree": {"shape_version": 1, "seed": seed, "height": 6, "max_height": 10, "present": [1]},
                                              "garland_format": 2, "garlands": (GOLD, RED)[seed % 2] | GOLD_BERRY << 8})
        for k in (1, 2): put(x, y + k, z, "xmas:christmas_tree_part")
        for a, b, n in ((1, 1, "small"), (-1, 1, "medium")): put(x + a, y, z + b, f"xmas:{n}_present")

    def lamp(x, y, z, drop=1):
        """Hangs from the ceiling at y."""
        for k in range(1, drop): put(x, y - k, z, CHAIN)
        put(x, y - drop, z, HANG)

    def window(x0, x1, y0, y1, z0, z1, frame=GREEN, box=False):
        """Panes with coloured glass along the top, a white sill and a painted frame, in a wall one block thick. box: greenery and lights in front."""
        for y in range(y0, y1 + 1):
            for x, z in ((x0 - 1, z0), (x1 + 1, z0)) if z0 == z1 and x0 <= x1 and not (x0 == x1 and air(x0 + 1, y, z0) and air(x0 - 1, y, z0)) else ((x0, z0 - 1), (x0, z1 + 1)): put(x, y, z, frame)
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                for y in range(y0, y1 + 1): put(x, y, z, GLASS if y < y1 or y1 - y0 < 3 else GLASS.replace("yellow", ("red", "lime")[(x + z) % 2]))
                put(x, y0 - 1, z, BAND); put(x, y1 + 1, z, frame)
                if box:
                    put(x, y0 - 1, z + 1, NEEDLES)
                    deco.run(x, y1 + 1, z + 1, NORTH, DOWN, MULTI)

    def door(x, y, z, facing, hinge="left", kind="spruce"):
        for up, half in ((0, "lower"), (1, "upper")):
            put(x, y + up, z, f"{kind}_door[facing={facing},half={half},hinge={hinge},open=false,powered=false]")

    def rail(cells, y, gaps=()):
        """A fence round a hole in the floor at y, on the floor beside it."""
        cells = set(cells)
        for x, z in cells:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, z + dz)
                if q not in cells and q not in gaps and not air(q[0], y, q[1]) and air(q[0], y + 1, q[1]): put(q[0], y + 1, q[1], BARS)

    def sign(x, y, z, facing, *lines):
        lines = (list(lines) + [""] * 4)[:4]
        side = lambda m: {"messages": m, "color": "black"}
        put(x, y, z, f"spruce_wall_sign[facing={facing},waterlogged=false]", {"id": "minecraft:sign", "front_text": {**side(lines), "has_glowing_text": True, "color": "yellow"}, "back_text": side([""] * 4)})

    # ------------------------------------------------------------ room for it
    roof_at = lambda z: 28 + (FRONT - z) if z >= RIDGE else 28 + (FRONT - RIDGE) - (RIDGE - z)
    for x in range(-48, 49):                                    # level ground in front
        for z in range(FRONT + 1, -66):
            if H[x - X0, z - Z0] > 0 or z <= -77:
                fill(x, 1, z, x, TOP, z, AIR); put(x, 0, z, rnd.choice(["stone_bricks"] * 5 + ["cobblestone"] * 2 + ["andesite"]))
    for x in range(-HALF, HALF + 1):
        for z in range(BACK, FRONT + 1):
            fill(x, 1, z, x, TOP if z >= RIDGE else roof_at(z), z, AIR)
            fill(x, -3, z, x, -1, z, TRIM)
    fill(-10, 1, -92, 10, TOP, -76, AIR)

    # ------------------------------------------------------------ the main building
    for y in FLOORS:
        for x in range(-HALF, HALF + 1):
            for z in range(BACK, FRONT + 1):
                put(x, y, z, GLOW if glows(x, z) else (BAND if (x // 2 + z // 2) % 2 else PAINT) if y == 0 and abs(x) < BAY else boards(x))
    for x in range(-HALF, HALF + 1):
        for z in (FRONT, BACK):
            if z == BACK: panel(x, z, 1, 27)
            else: fill(x, 1, z, x, 27, z, WALL); fill(x, 1, z, x, 2, z, TRIM)
            for y in FLOORS[1:]: put(x, y, z, BAND)
    for x in (-HALF, HALF):
        for z in range(BACK, FRONT + 1): fill(x, 1, z, x, roof_at(z) - 1, z, WALL)
    for z in range(BACK, FRONT + 2):                            # red tiles, which snow doesn't settle on
        fill(-HALF - 1 if z >= -96 else -HALF, roof_at(z), z, HALF + 1 if z >= -96 else HALF, roof_at(z), z, ROOF if z == RIDGE else stairs(TILE, "north" if z > RIDGE else "south"))
        if z not in (FRONT + 1, BACK): fill(-HALF, roof_at(z) - 1, z, HALF, roof_at(z) - 1, z, "birch_planks")
    for s in (-1, 1):
        for k in (12, 17, 22, 27, 32):
            for y in range(1, 27): put(s * k, y, FRONT + 1, POST)
            fill(s * k, 1, FRONT + 1, s * k, 2, FRONT + 1, TRIM)
        for k in (14, 19, 24, 29):
            a, b = sorted((s * k, s * (k + 1)))
            for y in FLOORS[:3]: window(a, b, y + 3, y + 6, FRONT, FRONT, box=True)
        # Dormers: a gable on the front with the attic behind it.
        c = s * 22
        for x in range(c - 7, c + 8):
            d, ridge = abs(x - c), 41 - abs(x - c)
            for z in range(-88, FRONT + 2):
                if ridge > roof_at(z): put(x, ridge, z, ROOF if d == 0 else stairs(TILE, "east" if x < c else "west"))
                if d <= 5 and roof_at(z) < ridge: fill(x, 28, z, x, ridge - 1, z, AIR)
                if d == 6 and roof_at(z) < ridge: fill(x, roof_at(z), z, x, ridge - 1, z, GREEN)
            if d <= 6: fill(x, 28, FRONT, x, ridge - 1, FRONT, GREEN)
        for a in (c - 4, c + 2): window(a, a + 2, 30, 33, FRONT, FRONT, PAINT, True)
        window(c, c, 36, 37, FRONT, FRONT, PAINT)
        put(c, 42, FRONT + 1, "gold_block")
        # Chimneys, smoking.
        fill(s * 31, 28, -92, s * 32 if s > 0 else s * 31 + 1, 45, -91, "bricks")
        for x in (min(s * 31, s * 32), max(s * 31, s * 32)):
            for z in (-92, -91): put(x, 46, z, "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
    for s in (-1, 1):                                           # the middle hall's walls, with ways through on every floor
        for y in FLOORS:
            for z in range(BACK + 1, FRONT):
                high = min(y + 8, roof_at(z) - 2)
                if high > y: panel(s * BAY, z, y + 1, high)
            for z0, z1 in ((-83, -81), (-98, -96)): fill(s * BAY, y + 1, z0, s * BAY, y + 4, z1, AIR)

    def cone(cx, cz, y, wide, high, over, long=1, swirl=False):
        """A pointed roof with a flared brim, eight-sided, iced and lit along the edge, with a gold star on top. over: what it stands on."""
        rows = [(wide, wide + wide - 3), (wide - 1, wide + wide - 4)] + [(wide - 1.5) * (1 - k / high) ** 1.25 + .5 for k in range(high)]
        for k, row in enumerate(rows):
            w, corner = row if k < 2 else (row, row * 1.45)
            cells = set()
            for dx in range(-wide, wide + 1):
                for dz in range(-wide, wide + 1):
                    a, b = abs(dx), abs(dz) * long
                    if a <= w and b <= w and a + b <= corner: cells.add((cx + dx, cz + dz))
            if k == 1: cells |= over                            # nothing under it left open
            for x, z in cells:
                if k == 0 and (x, z) in over: continue
                turn = (math.atan2(z - cz, x - cx) / math.tau * 3 + k / 9) % 1
                put(x, y + k, z, BAND if swirl and k > 1 and turn < .36 else ROOF)
            if k == 0:
                deco.around(cells | over, y, UP, 0, 0, 0); deco.around(cells | over, y, DOWN, MULTI)
        top = y + len(rows)
        for dx, dy in ((0, 0), (0, 1), (0, 2), (-1, 2), (1, 2), (0, 3)): put(cx + dx, top + dy, cz, "gold_block")

    # ------------------------------------------------------------ the corner towers, with the stairs in
    for s in (-1, 1):
        c, zc = s * HALF, FRONT
        x0, x1, z0, z1 = c - 5, c + 5, zc - 5, zc + 5
        fill(x0, 1, z0, x1, TOP, z1, AIR); fill(x0, -3, z0, x1, -1, z1, TRIM); fill(x0, 0, z0, x1, 0, z1, BAND)
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                e = (x in (x0, x1)) + (z in (z0, z1))
                if e: fill(x, 1, z, x, 44, z, WALL if e == 1 else CANE); fill(x, 1, z, x, 2, z, TRIM)
                for y in (9, 18, 27, 36):
                    if e < 2: put(x, y, z, BAND if e else "birch_planks")
                put(x, 45, z, BAND if e else "birch_planks")
        for y in (0, 9, 18, 27, 36):
            window(c - 1, c + 1, y + 3, y + 6, z1, z1, box=True)
            outer = x1 if s > 0 else x0
            if y > 9 or H[outer + s - X0, zc - Z0] < y: window(outer, outer, y + 3, y + 6, zc - 1, zc + 1)
            if y == 36:
                window(c - 1, c + 1, y + 3, y + 6, z0, z0); window(x0 if s > 0 else x1, x0 if s > 0 else x1, y + 3, y + 6, zc - 1, zc + 1)
        inner = x0 if s > 0 else x1
        for y in FLOORS[:3]: fill(inner, y + 1, zc - 4, inner, y + 3, zc - 2, AIR)            # into the rooms
        fill(inner - 0, 28, zc - 4, inner, 30, zc - 2, AIR)                                   # and the attic
        for y in FLOORS:                                                                      # a flight by the outer wall, storey above storey
            a, b = sorted((c + s * 3, c + s * 4))
            hole = [(x, z) for x in (a, b) for z in range(zc - 4, zc + 4)]
            for x, z in hole: put(x, y + 9, z, AIR)
            for k in range(9):
                for x in (a, b):
                    put(x, y + 1 + k, zc - 4 + k, stairs("birch", "south"))
                    if k: put(x, y + k, zc - 4 + k, "birch_planks")
            rail(hole, y + 9, gaps=[(c + s * 2, zc - 4), (c + s * 2, zc - 3)] + [(x, zc + 4) for x in (a, b)] + ([(c + s * 2, zc + 3)] if y == 27 else []))
        for y in (9, 18, 27, 36, 45): lamp(c - s, y, zc, 2)
        for y in (0, 9, 18, 27, 36): put(c - s * 2, y, zc, GLOW); put(c - s * 2, y, zc + 3, GLOW)
        tower = {(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)}
        for y in (9, 18, 27, 36): deco.around(tower, y, UP, WARM, GARLAND)
        cone(c, zc, 45, 7, 17, tower)

    # ------------------------------------------------------------ the clock tower
    zf, zb = -76, -92
    fill(-10, 28, zb, 10, TOP, zf, AIR)                         # the roof stops at its walls
    for x in range(-10, 11):
        for z in range(zb, zf + 1):
            e = (x in (-10, 10)) + (z in (zb, zf))
            if e: fill(x, 28 if z <= FRONT else 1, z, x, 55, z, WALL if e == 1 else CANE)
            if z > FRONT:
                fill(x, -3, z, x, -1, z, TRIM); put(x, 0, z, BAND if (x // 2 + z // 2) % 2 else PAINT)
                for y in FLOORS[1:]: put(x, y, z, BAND if e else GLOW if glows(x, z) else "birch_planks")
            put(x, 27, z, BAND if e else GLOW if glows(x, z) else boards(x))
            put(x, 37, z, BAND if e else GLOW if glows(x, z) else "birch_planks"); put(x, 56, z, BAND)
    fill(-9, 1, FRONT, 9, 8, FRONT, AIR); fill(-9, 10, FRONT, 9, 17, FRONT, AIR); fill(-9, 19, FRONT, 9, 26, FRONT, AIR)   # one room with the hall behind
    for y in FLOORS[1:]: fill(-9, y, FRONT, 9, y, FRONT, "birch_planks")
    for x in (-10, 10):
        for y in (1, 2): put(x, y, zf, TRIM)
        for y in range(3, 56): put(x, y, zf + 1, CANE)
        for y in (0, 1, 2): put(x, y, zf + 1, TRIM)
    for y in (19, 28):
        for c in (-6, 0, 6): window(c - 1, c + 1, y + 2, y + 5, zf, zf, box=True)
    for c in (-6, 6): window(c - 1, c + 1, 12, 15, zf, zf, box=True)
    for s in (-10, 10): window(s, s, 41, 50, -85, -83)
    tower = {(x, z) for x in range(-10, 11) for z in range(zb, zf + 1)}
    cone(0, -84, 56, 12, 26, tower, 1.2, True)
    # The way in: a stepped arch with a striped cane each side, and doors set back in a glass screen.
    for x in range(-3, 4): fill(x, 1, zf, x, 8 - max(0, abs(x) - 1), zf, AIR)
    for s in (-4, 4):
        for y in range(1, 10): put(s, y, zf + 1, "xmas:candy_cane_block[axis=y]")
        put(s, 10, zf + 1, STAND)
    for x in range(-3, 4):
        put(x, 9 if abs(x) < 2 else 8, zf + 1, "xmas:candy_cane_block[axis=x]")
        for y in range(1, 9): put(x, y, zf - 2, POST if x in (-3, 0, 3) else PAINT if y == 3 else GLASS)
    for y in range(1, 9):
        for x in [q for q in range(-9, 10) if abs(q) > 3]: put(x, y, zf - 2, PAINT if y < 3 else BAND if y == 3 else WALL)
    for x, hinge in ((-2, "left"), (-1, "right"), (1, "left"), (2, "right")): door(x, 1, zf - 2, "north", hinge)
    sign(-5, 3, zf + 1, "south", "", "Santa's", "Workshop"); sign(5, 3, zf + 1, "south", "", "Visitors", "welcome")
    # A wreath over the door, with a red bow.
    for x in range(-4, 5):
        for y in range(10, 19):
            d = math.hypot(x, y - 14)
            if 2.3 < d <= 4.2: put(x, y, zf + 1, "red_concrete" if (x, y) in ((-3, 16), (3, 16), (-3, 12), (3, 12)) else "gold_block" if (x, y) in ((0, 17), (-3, 14), (3, 14)) else NEEDLES)
    for x, y in ((0, 11), (-1, 11), (1, 11), (-1, 10), (1, 10), (-2, 11), (2, 11)): put(x, y, zf + 1, "red_wool")
    # The clock: it glows, so you can read it from the gates.
    cy = 46
    for x in range(-8, 9):
        for y in range(cy - 8, cy + 9):
            d = math.hypot(x, y - cy)
            if 7.6 < d <= 8.6: put(x, y, zf + 1, PAINT if (x + y) % 2 else BAND)          # a candy-striped rim
            if d <= 7.6: put(x, y, zf + 1, "gold_block" if d > 6.5 else "ochre_froglight[axis=z]")
    for n in range(12):
        a = n * math.pi / 6
        put(round(5.6 * math.sin(a)), cy + round(5.6 * math.cos(a)), zf + 1, "black_concrete")
    for k in range(4): put(0, cy + k, zf + 1, "black_concrete")                              # five to midnight
    for x, y in ((-1, 1), (-1, 2), (-2, 3), (-2, 4), (-3, 5)): put(x, cy + y, zf + 1, "black_concrete")
    # Inside it: the works, a bell, and a ladder up from the office.
    for x0, y0, r in ((-3, 45, 4), (3, 49, 3), (4, 42, 2)):
        for x in range(x0 - r, x0 + r + 1):
            for y in range(y0 - r, y0 + r + 1):
                d = math.hypot(x - x0, y - y0)
                if r - .7 < d <= r + .4 or d < 1 or abs(x - x0) + abs(y - y0) <= r and (x == x0 or y == y0): put(x, y, -79 + (r == 3), "waxed_cut_copper" if r != 2 else "gold_block")
    for y in range(41, 56): put(0, y, -86, CHAIN)
    put(0, 40, -86, "gold_block")
    put(-5, 55, -88, "bell[attachment=ceiling,facing=north,powered=false]")
    put(7, 37, -91, AIR)
    for y in range(28, 38): put(7, y, -91, "ladder[facing=south,waterlogged=false]")
    for x, z in ((-7, -89), (7, -80), (-7, -80), (6, -88)): put(x, 38, z, STAND)

    # ------------------------------------------------------------ the middle hall: up from floor to floor
    hole = [(x, z) for x in range(-5, 6) for z in range(-92, -80)]
    for x, z in hole: put(x, 9, z, AIR)
    for k in range(9):
        for x in range(-3, 4):
            fill(x, 1, -84 - k, x, k, -84 - k, "birch_planks") if k else None
            put(x, 1 + k, -84 - k, stairs("birch", "north") if abs(x) > 1 else stairs("red_wool", "north"))
        for x in (-4, 4): fill(x, 1, -84 - k, x, 1 + k, -84 - k, BAND if k % 3 else GREEN); put(x, 2 + k, -84 - k, BARS)
    rail(hole, 9, gaps=[(x, -93) for x in range(-3, 4)])
    hole = [(x, z) for x in range(-11, 12) for z in range(-92, -83)]
    for x, z in hole: put(x, 18, z, AIR)
    for s in (-1, 1):
        for k in range(9):
            for x in (9, 10, 11):
                put(s * x, 10 + k, -92 + k, stairs("birch", "south"))
                if k: put(s * x, 9 + k, -92 + k, BAND)
    rail(hole, 18, gaps=[(s * x, -83) for s in (-1, 1) for x in (9, 10, 11)])
    hole = [(x, z) for x in range(-9, -1) for z in (-97, -96)]
    for x, z in hole: put(x, 27, z, AIR)
    for k in range(9):
        for z in (-97, -96):
            put(-9 + k, 19 + k, z, stairs("birch", "east"))
            if k: put(-9 + k, 18 + k, z, "birch_planks")
    rail(hole, 27, gaps=[(-1, -97), (-1, -96)])
    for x, z, y, drop in ((-7, -88, 9, 2), (7, -88, 9, 2), (0, -79, 9, 1), (-8, -96, 9, 2), (8, -96, 9, 2), (0, -97, 9, 2),
                          (-7, -79, 18, 2), (7, -79, 18, 2), (0, -97, 18, 2), (-8, -98, 18, 2), (8, -97, 18, 2), (-7, -80, 27, 2), (7, -80, 27, 2), (0, -99, 27, 2), (8, -97, 27, 2), (-10, -99, 27, 2)):
        lamp(x, y, z, drop)
    fill(0, 21, -88, 0, 26, -88, CHAIN); put(0, 20, -88, "gold_block")      # a great wheel of lights over the stairs
    for a in range(-4, 5):
        for b in range(-4, 5):
            d = math.hypot(a, b)
            if 3.4 < d <= 4.4: put(a, 20, b - 88, GLOW if (a + b) % 3 == 0 else NEEDLES); deco.run(a, 19, b - 88, UP, NORTH, MULTI)
            elif 0 < d <= 3.4 and (a == 0 or b == 0): put(a, 20, b - 88, POST)
    for s in (-1, 1):                                           # a present each side of the stairs
        put(s * 6, 1, -82, "xmas:large_present"); put(s * 10, 1, -80, "xmas:medium_present")
        put(s * 7, 1, -82, "xmas:small_present")
    for x, z, a, b in ((-11, -86, "Toy Hall", "Painting: up 1"), (11, -86, "Wrapping", "Testing: up 1")): sign(x, 3, z, "east" if x < 0 else "west", "", a, b)

    # ------------------------------------------------------------ the rooms
    def bench(x0, x1, z, y, tools, stool="north"):
        for x in range(x0, x1 + 1):
            put(x, y, z, slab("birch", "top") if (x - x0) % 4 else POST)
            if (x - x0) % 3 == 1: put(x, y + 1, z, rnd.choice(tools))
            if (x - x0) % 3 == 1: put(x, y, z + (1 if stool == "north" else -1), stairs(("crimson", "warped")[x % 2], "south" if stool == "north" else "north"))

    def shelves(cells, y, high, goods, chance=.8):
        for x, z in cells:
            for k in range(high): put(x, y + k, z, rnd.choice(goods) if rnd.random() < chance else "birch_planks")

    def lamps(x0, x1, z0, z1, y, step=6, drop=2):
        for x in range(x0, x1 + 1, step):
            for z in range(z0, z1 + 1, step):
                if not air(x, y, z) and air(x, y - 1, z) and air(x, y - 2, z): lamp(x, y, z, drop)

    pots = [f"potted_{n}" for n in ("fern", "red_tulip", "spruce_sapling")]
    toys = ["xmas:small_present", "xmas:medium_present", "xmas:gingerbread_house[facing=south]"] + pots
    left, right = [(x, BACK + 1) for x in range(-36, -13)], [(x, BACK + 1) for x in range(14, 37)]
    gap = lambda cells: [q for q in cells if q[0] % 6]
    # Ground floor, left: the toy hall.
    for z in (-84, -88, -92, -96): bench(-31, -16, z, 1, toys + ["crafting_table", "stonecutter[facing=north]", "xmas:gumdrop[colour=red]", "xmas:gumdrop[colour=green]"])
    shelves(gap(left), 1, 4, WOOLS + ["barrel[facing=south,open=false]", "note_block[instrument=harp,note=0,powered=false]", "jukebox[has_record=false]", "target[power=0]"])
    for x in (-36, -35): put(x, 1, -88, "crafting_table"); put(x, 1, -92, "smithing_table"); put(x, 1, -95, "cartography_table")
    # Ground floor, right: wrapping, on a belt that runs round and back to the store.
    for x in range(16, 34):
        for z in (-86, -96): put(x, 1, z, "polished_blackstone" if x % 2 else "smooth_stone")
        for z in (-86, -96):
            if x % 3 == 0: put(x, 2, z, rnd.choice(["xmas:small_present", "xmas:medium_present"] + WOOLS[:2]))
    for z in range(-95, -86): put(33, 1, z, "polished_blackstone" if z % 2 else "smooth_stone")
    bench(17, 29, -91, 1, ["loom[facing=south]", "red_carpet", "green_carpet", "xmas:small_present", "white_carpet"])
    shelves(gap(right), 1, 4, ["red_wool", "green_wool", "white_wool", "barrel[facing=south,open=false]", "red_wool"])
    # First floor: painting on the left, testing on the right with a train to try.
    for z in (-86, -94): bench(-31, -16, z, 10, pots + ["water_cauldron[level=3]", "red_candle[candles=3,lit=false,waterlogged=false]", "xmas:gumdrop[colour=yellow]", "loom[facing=south]"])
    for n, x in enumerate(range(-35, -14, 3)): put(x, 10, -100, "water_cauldron[level=3]"); put(x + 1, 10, -100, f"{('red', 'yellow', 'green', 'blue', 'white', 'purple', 'orange')[n % 7]}_concrete"); put(x + 1, 11, -100, f"{('red', 'yellow', 'green', 'blue', 'white', 'purple', 'orange')[n % 7]}_concrete")
    x0, x1, z0, z1 = 16, 31, -97, -86
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                shape = {(x0, z0): "south_east", (x1, z0): "south_west", (x0, z1): "north_east", (x1, z1): "north_west"}.get((x, z), "east_west" if z in (z0, z1) else "north_south")
                put(x, 10, z, f"rail[shape={shape},waterlogged=false]")
    for x, z, h, c in ((21, -93, 3, "red"), (26, -93, 3, "red"), (21, -90, 3, "red"), (26, -90, 3, "red")): fill(x, 10, z, x, 9 + h, z, f"{c}_concrete"); put(x, 10 + h, z, "yellow_concrete")
    for x in range(22, 26): fill(x, 10, -93, x, 11, -93, "white_concrete")
    for x, z in ((18, -95), (29, -88), (18, -88)): put(x, 10, z, "xmas:gingerbread_house[facing=south]")
    for x in range(34, 37): put(x, 10, -99, WOOLS[x % 8]); put(x, 10, -98, WOOLS[(x + 3) % 8])
    # Second floor: the elves' lounge on the left, Santa's lists on the right.
    for x in (-30, -24, -18):
        for z in (-86, -92):
            put(x, 19, z, FENCE); put(x, 20, z, "spruce_pressure_plate[powered=false]")
            for dx, f in ((-1, "west"), (1, "east")): put(x + dx, 19, z, stairs("spruce", f))
    for x in range(-35, -15, 4):
        put(x, 19, -100, "red_bed[facing=north,occupied=false,part=head]"); put(x, 19, -99, "red_bed[facing=north,occupied=false,part=foot]"); put(x + 1, 19, -100, "barrel[facing=up,open=false]")
        put(x + 1, 20, -100, STAND)
    fill(-37, 19, -95, -37, 23, -91, "bricks"); fill(-37, 19, -94, -37, 20, -92, AIR)
    for z in (-94, -93, -92): put(-37, 19, z, "campfire[facing=east,lit=true,signal_fire=false,waterlogged=false]")
    for z in range(-96, -84, 3): shelves([(x, z) for x in range(17, 32) if x != 24], 19, 4, ["bookshelf"] * 5 + ["chiseled_bookshelf[facing=south,slot_0_occupied=false,slot_1_occupied=false,slot_2_occupied=false,slot_3_occupied=false,slot_4_occupied=false,slot_5_occupied=false]"], 1)
    for z in (-98, -88): put(35, 19, z, "lectern[facing=west,has_book=false,powered=false]")
    for x in (-30, -24, -18):                                   # rugs, and cocoa on the tables
        for z in (-86, -92):
            c = ("red", "green")[(x // 6 + z // 6) % 2]
            for a in range(-2, 3):
                for b in (-1, 0, 1):
                    if air(x + a, 19, z + b): put(x + a, 19, z + b, f"{c}_carpet")
    for x in range(-22, -13):                                   # the cocoa bar
        put(x, 19, -97, "stripped_mangrove_log[axis=x]"); put(x, 20, -97, "xmas:set_down_mug" if x % 3 else "xmas:gingerbread_house[facing=south]")
    for x in range(-21, -13, 2): put(x, 19, -95, stairs("oak", "south"))
    for x, z in ((-36, -87), (-36, -98)): put(x, 19, z, "potted_spruce_sapling")
    # Testing: a castle of bricks, a slide of coloured wool, and floor squares to jump on.
    for x in range(21, 27):
        for z in (-93, -90): fill(x, 10, z, x, 12, z, "red_concrete" if x in (21, 26) else ("white_concrete", "light_blue_concrete")[x % 2]) if z == -93 or x not in (23, 24) else None
    for z in (-92, -91):
        for x in (21, 26): fill(x, 10, z, x, 11, z, "yellow_concrete")
    for k in range(5): fill(34, 10, -96 + k, 35, 14 - k, -96 + k, WOOLS[k])
    for x in range(14, 16):
        for z in range(-95, -84):
            if air(x, 10, z): put(x, 10, z, f"{('red', 'yellow', 'lime', 'light_blue')[(x + z) % 4]}_carpet")
    # The attic: things put by.
    for s in (-1, 1):
        for _ in range(34):
            x, z = s * rnd.randrange(15, 37), rnd.randrange(-99, -88)
            if abs(abs(x) - 31.5) < 2.5 and z < -88 or z == -92 or abs(x) % 8 == 0: continue
            if air(x, 28, z) and air(x, 29, z) and roof_at(z) > 31: put(x, 28, z, rnd.choice(["barrel[facing=up,open=false]", "hay_block[axis=y]", "spruce_planks", "xmas:medium_present"] + WOOLS[:4]))
    # Santa's office, at the foot of the clock.
    fill(-1, 28, zb, 0, 29, zb, AIR); door(-1, 28, zb, "south", "right"); door(0, 28, zb, "south", "left")
    for x in range(-5, 6):
        for z in range(-88, -80): put(x, 28, z, "red_carpet" if abs(x) < 5 and -88 < z < -81 else "white_carpet")
    for x in range(-2, 3): put(x, 28, -81, slab("dark_oak", "top") if abs(x) < 2 else "stripped_dark_oak_log[axis=y]")
    put(0, 28, -79, stairs("red_wool", "south")); put(-1, 29, -81, "xmas:set_down_mug"); put(1, 29, -81, STAND); put(2, 29, -81, "xmas:plate")
    for z in range(-90, -78): shelves([(-9, z)], 28, 4, ["bookshelf"], 1)
    fill(9, 28, -87, 9, 33, -81, "bricks"); fill(9, 28, -85, 9, 30, -83, AIR)
    for z in (-85, -84, -83): put(9, 28, z, "campfire[facing=west,lit=true,signal_fire=false,waterlogged=false]")
    put(6, 28, -89, "lectern[facing=west,has_book=false,powered=false]"); put(-6, 28, -90, "cartography_table"); put(4, 28, -78, "xmas:large_present"); put(-5, 28, -78, "xmas:medium_present")
    for x, z in ((-5, -84), (5, -84), (0, -89), (0, -78)): lamp(x, 37, z, 3)
    lamp(-10 + 6, 56, -81, 6); lamp(4, 56, -88, 6)
    # Lights and garland round the top of every room, trees, and stockings by the fires.
    in_tower = lambda x, z: abs(x) >= 33 and z >= -84
    for n, y in enumerate((8, 17, 26)):
        for s in (-1, 1): deco.room(min(s * 13, s * 37), max(s * 13, s * 37), -100, -80, y, MULTI, GARLAND if (n + s) % 2 else GOLD_BERRY, in_tower)
        deco.room(-11, 11, -100, -77, y, MULTI, GARLAND)
    deco.room(-9, 9, -91, -77, 36, WARM, GARLAND); deco.room(-9, 9, -91, -77, 55, WARM, 0)
    for x, y, z in ((-7, 1, -79), (7, 1, -79), (-34, 1, -98), (35, 1, -98), (-34, 10, -88), (34, 10, -88), (-14, 19, -90), (34, 19, -93), (-6, 28, -79), (0, 1, -119)): tree(x, y, z, 700 + abs(x) + y)
    for n, y in enumerate((6, 15, 24)):
        for x in range(-33, 34, 6):
            if abs(x) > 12: wreath(x, y, BACK + 1, ("red_wool", "yellow_wool")[(x // 6 + n) % 2])
    for x in (-9, 9): wreath(x, 6, BACK + 1); wreath(x, 15, BACK + 1)
    for s in (-1, 1):                                           # the end walls, where there's no fire
        for y in (6, 15, 24):
            for z in (-97, -93, -89): wreath(s * 37, y, z, "red_wool" if z == -93 else "yellow_wool", "z") if (s, y) != (-1, 24) else None
    for x in (-5, 4): wreath(x, 32, -91)
    for z in (-95, -91): put(-36, 22, z, "xmas:stocking[facing=east]")
    for z in (-86, -84, -82): put(8, 32, z, "xmas:stocking[facing=west]")
    for s in (-1, 1):
        for x in (16, 22, 28, 35):
            for z in (-90, -84 if x != 35 else -90, -97):
                y = 28 if z != -90 else 28
                if air(s * x, y, z): put(s * x, y, z, STAND)
    for x in (-6, 6): put(x, 28, -95, STAND)

    # ------------------------------------------------------------ the present store, back in the rock
    for x in range(-22, 23):
        high = 8 + round(6 * math.cos(x / 22 * math.pi / 2))
        for z in range(-129, -101):
            edge = abs(x) == 22 or z in (-129, -102)
            fill(x, 1, z, x, high, z, AIR)
            if edge: fill(x, 1, z, x, high, z, WALL); fill(x, 1, z, x, 2, z, PAINT); put(x, 3, z, BAND)
            put(x, 0, z, GLOW if x % 4 == 0 and z % 5 == 2 and x % 8 == 0 else BAND if (x // 2 + z // 2) % 2 else GREEN)
            if not edge: put(x, high, z, GLOW if x % 7 == 0 and z % 5 == 2 else "birch_planks" if z % 5 else POST.replace("axis=y", "axis=x"))
    for z in (-102, BACK):
        for x in range(-3, 4): fill(x, 1, z, x, 7 - max(0, abs(x) - 1), z, AIR)
    for z in range(-125, -105, 5):
        for x in (-6, 6): fill(x, 1, z, x, 12, z, CANE); put(x, 9, z + 1, HANG); put(x, 10, z + 1, slab("birch")); deco.around({(x, z)}, 6, UP, MULTI, GARLAND)
    for s in (-1, 1):
        for x in (9, 13, 17):
            for z in range(-126, -105):
                if z in (-116, -115): continue                 # a way through the racks
                for y in (1, 3, 5):
                    put(s * x, y, z, slab("birch", "top") if (z % 6) else POST); put(s * (x + 1), y, z, slab("birch", "top") if (z % 6) else POST)
                    for q in (x, x + 1):
                        if z % 6 and rnd.random() < .62: put(s * q, y + 1, z, rnd.choice(WOOLS) if rnd.random() < .6 else rnd.choice(["xmas:small_present", "xmas:medium_present"]))
                        elif z % 6 == 0: put(s * q, y + 1, z, POST)
        for x in (11, 15, 20):
            for z in range(-126, -104, 5): put(s * x, 1, z, STAND) if air(s * x, 1, z) else None
    for x in (-12, 0, 12): lamp(x, 8 + round(6 * math.cos(x / 22 * math.pi / 2)), -116, 3)
    for x in (-15, -9, -3, 3, 9, 15): wreath(x, 7, -128)
    for n in range(16):                                        # a heap of presents at the far end
        x, z = rnd.randrange(-4, 5), rnd.randrange(-127, -122)
        put(x, 1, z, rnd.choice(["xmas:large_present", "xmas:medium_present"] + WOOLS[:3]))

    for x in (-9, 9): put(x, 1, -77, STAND); put(x, 1, -80, STAND)
    # Outside: icicles and lights along the eaves, garland along each storey, gumdrops on the ridge.
    for x in range(-HALF, HALF + 1):
        deco.drape(x, 26, FRONT + 1, SOUTH, ICICLE)
        deco.ice(x, 27, FRONT + 2, NORTH, UP); deco.run(x, 27, FRONT + 2, NORTH, DOWN, MULTI)
        for y in (9, 18): deco.run(x, y, FRONT + 1, NORTH, UP, WARM, GARLAND)
        if abs(x) % 4 == 0 and 11 < abs(x) < 33: put(x, 40, RIDGE, f"xmas:gumdrop[colour={('red', 'green', 'yellow', 'purple')[abs(x) // 4 % 4]}]")
    for y in (9, 18, 27, 37): deco.around(tower, y, UP, WARM, GARLAND if y != 9 else 0)
    for s in (-1, 1):
        for x in range(s * 22 - 7, s * 22 + 8): deco.ice(x, 41 - abs(x - s * 22), FRONT + 2, NORTH, UP); deco.run(x, 41 - abs(x - s * 22), FRONT + 2, NORTH, DOWN, MULTI)
        for z in (-73, -69):                                    # giant canes up to the door, and a big tree each side
            for k in range(3): put(s * 6, 1 + k, z, f"xmas:giant_candy_cane[facing={'west' if s > 0 else 'east'},part={k}]")
        fill(s * 17, 1, -71, s * 17, 2, -71, "xmas:radiata_log[axis=y]")
        for y in range(2, 14):
            wide = 4.3 * (1 - (y - 2) / 12) + (.5 if y % 3 == 2 else 0)
            around = {(s * 17 + a, b - 71) for a in range(-5, 6) for b in range(-5, 6) if math.hypot(a, b) <= wide}
            for x, z in around: put(x, y, z, NEEDLES)
            if y % 3 == 2: deco.around(around, y, UP, MULTI, 0)
        put(s * 17, 14, -71, "gold_block"); put(s * 17, 15, -71, "gold_block")
        for a, b, n in ((3, 3, "large"), (-3, 3, "medium"), (0, 4, "small"), (4, 0, "medium"), (-4, 1, "large")): put(s * 17 + a, 1, b - 71, f"xmas:{n}_present")
    barn(g, lamp, window, door, rail, sign, deco)
    ramp(g)
    print("lights, garland and icing:", deco.finish())
    # Corners the lanterns don't reach get an unseen light, so nothing nasty turns up indoors.
    for n in range(120):
        dark = check(g, quiet=True)[1]
        if not dark: break
        had = []                                                # a few at a time, well apart
        for x, y, z in dark[len(dark) // 2:] + dark[:len(dark) // 2]:
            if all(math.dist((x, y, z), q) > 12 for q in had): had.append((x, y, z)); put(x, y + 1, z, "light[level=9,waterlogged=false]")


# ---------------------------------------------------------------- not all alike, as with the ice wall
# Each runs from the palest to the deepest. Weights say how much of the surface each one gets.
CREAM = (("bone_block[axis=y]", 7), (WALL, 45), ("cut_sandstone", 30), ("sandstone", 18))
REDS = (("red_terracotta", 20), (PAINT, 52), ("stripped_mangrove_wood[axis=y]", 28))
GREENS = (("warped_planks", 24), (GREEN, 60), ("green_terracotta", 16))
BOARDS = (("birch_planks", 46), ("xmas:radiata_planks", 22), ("oak_planks", 20), ("stripped_birch_wood[axis=x]", 12))
WHITES = ((BAND, 60), ("quartz_bricks", 28), ("calcite", 12))
STONES = ((TRIM, 50), ("polished_andesite", 18), ("cracked_stone_bricks", 14), ("andesite", 12), ("mossy_stone_bricks", 6))
YARD = (("coarse_dirt", 50), ("packed_mud", 25), ("rooted_dirt", 25))


def mix(g):
    """Patches of nearly the same colour through the big plain walls and floors: drifting areas, with single blocks out of place."""
    import numpy as np
    B, X0, Y0, Z0, st, gx, gz, cloud = (g[k] for k in ("B", "X0", "Y0", "Z0", "st", "gx", "gz", "cloud"))
    x, z, y = gx[:, None, :], gz[:, None, :], np.arange(B.shape[1])[None, :, None] + Y0
    shop = (abs(x) <= 45) & (z >= -130) & (z <= -73)
    shed = (x >= 59) & (x <= 93) & (z >= -92) & (z <= -68)
    was = B.copy()

    def spread(where, tones, value):
        """Shares the tones out by weight, in order, over the values found there."""
        v = np.broadcast_to(value, B.shape)[where]
        if not len(v): return
        cuts = np.quantile(v, np.cumsum([w for _, w in tones])[:-1] / sum(w for _, w in tones))
        B[where] = np.array([st(n) for n, _ in tones], B.dtype)[np.searchsorted(cuts, v)]

    grain = lambda seed: np.random.default_rng(seed).random(B.shape, np.float32) - .5
    drift = lambda scale, seed, loose: cloud(scale, seed) + loose * grain(seed + 1)
    is_ = lambda name: was == st(name)
    clock = (z == -75) & (y > 30)                               # its rim is a pattern
    spread(shop & is_(WALL), CREAM, drift(5, 71, .7))
    spread((shop & ~clock | shed) & is_(PAINT), REDS, drift(4, 73, .8))
    spread(shop & is_(GREEN) & ((z == BACK) | (abs(x) == BAY) & (z < FRONT) | (z < -101) | (z == FRONT) & (y >= 28)), GREENS, drift(4, 75, .8))
    spread(shop & (y == 0) & is_(BAND), WHITES, drift(4, 77, .9))
    spread((shop | shed) & is_(TRIM) & (y > 0), STONES, drift(4, 79, .9))
    spread(shed & is_("coarse_dirt"), YARD, drift(3, 81, .8))
    # Floorboards: each row is laid in lengths of four to seven, each length from one kind of wood.
    r = np.random.default_rng(83)
    lengths = np.zeros(B.shape, np.float32)
    for b in range(B.shape[1]):
        for c in range(-131 - Z0, -67 - Z0):
            a = int(r.integers(0, 7))
            while a < B.shape[0]:
                n = int(r.integers(4, 8)); lengths[a:a + n, b, c] = r.random(); a += n
    spread((shop | shed) & is_("birch_planks"), BOARDS, lengths + .25 * cloud(8, 85))
    print("mixed:", int((B != was).sum()), "blocks changed")


NAMES = ("Dasher", "Dancer", "Prancer", "Vixen", "Comet", "Cupid", "Donner", "Blitzen", "Rudolph")


def barn(g, lamp, window, door, rail, sign, deco):
    put, fill, H, X0, Z0, B, Y0 = (g[k] for k in ("put", "fill", "H", "X0", "Z0", "B", "Y0"))
    x0, x1, z0, z1, mid = 61, 91, -90, -70, -80
    prof = lambda z: (lambda d: 10 + 2 * d if d <= 4 else 18 + (d - 4))(10 - abs(z - mid))
    for x in range(x0 - 2, x1 + 3):
        for z in range(z0 - 1, z1 + 2):
            y = prof(max(z0, min(z1, z)))
            inside = x0 <= x <= x1 and z0 <= z <= z1
            fill(x, 1, z, x, TOP if z >= -84 else y + 1, z, AIR)
            fill(x, -3, z, x, -1, z, TRIM)
            put(x, 0, z, ("birch_planks" if z > -86 else "coarse_dirt") if inside else "stone_bricks")
            if inside:
                wall = x in (x0, x1) or z in (z0, z1)
                if wall: fill(x, 1, z, x, y - 1, z, "mangrove_planks"); put(x, 1, z, TRIM); put(x, 9, z, BAND)
                if x in (x0, x1) and z in (z0, z1): fill(x, 1, z, x, 9, z, CANE)
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0, z1 + 1):
            if 0 < 10 - abs(z - mid) <= 4: put(x, prof(z) - 1, z, COPPER)
            put(x, prof(z), z, COPPER if z == mid else stairs(COPPER, "south" if z < mid else "north"))
            if x in (x0 - 1, x1 + 1): deco.ice(x + (1 if x > 80 else -1), prof(z), z, WEST if x > 80 else EAST, UP)
        for z in (z0 - 1, z1 + 1): put(x, 9, z, stairs(COPPER, "south" if z < mid else "north"))
        deco.ice(x, 9, z1 + 2, NORTH, UP); deco.run(x, 9, z1 + 2, NORTH, DOWN, MULTI); deco.drape(x, 8, z1 + 1, SOUTH, ICICLE)
    for x in range(x0 + 4, x1 - 2, 6):                          # posts and white cross braces on the front
        if not 73 <= x <= 79:
            window(x, x + 1, 3, 6, z1, z1, "smooth_quartz", True)
    for x in (75, 80): fill(x, 1, z1 + 1, x, 8, z1 + 1, CANE)     # 75, the doorway and the wall between are the owner's
    deco.room(x0 + 1, x1 - 1, z0 + 1, z1 - 1, 8, MULTI, GARLAND)
    # A big door each way: people from the street, the sleigh on to its ramp.
    fill(75, 1, z1, 79, 6, z1, AIR); fill(75, 7, z1, 79, 7, z1, BAND)
    fill(x1, 1, mid - 4, x1, 8, mid + 4, AIR); fill(x1, 9, mid - 5, x1, 9, mid + 5, BAND); fill(x1, 1, mid - 5, x1, 9, mid - 5, BAND); fill(x1, 1, mid + 5, x1, 9, mid + 5, BAND)
    for x in (x0, x1): window(x, x, 13, 16, mid - 1, mid + 1)
    sign(74, 4, z1 + 1, "south", "", "Sleigh Barn")
    # Nine stalls along the back, under a loft for the hay.
    for n in range(10):
        x = x0 + 1 + 3 * n
        for z in range(-89, -86): put(x, 1, z, FENCE)
        if n < 9:
            for q in (x + 1, x + 2):
                put(q, 1, -89, "hay_block[axis=x]" if q == x + 1 else "water_cauldron[level=3]")
                put(q, 1, -86, "spruce_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
            put(x, 1, -86, POST); put(x, 2, -86, POST); sign(x, 2, -85, "south", "", NAMES[n])
        else: put(x, 1, -86, POST)
    fill(x0 + 1, 9, z0 + 1, x1 - 1, 9, -84, "birch_planks")
    for x in range(x0 + 2, x1, 5): put(x, 9, -87, GLOW)
    for x in range(x0 + 3, x1, 6): put(x, 0, -74, GLOW); put(x, 0, -83, GLOW)
    for x in range(x0 + 1, x1): put(x, 10, -84, FENCE)
    for x in range(x0 + 6, x1 - 1):
        for z in (-88, -87):
            for y in (10, 11):
                if (x * 5 + z + y * 3) % 7 and (y == 10 or not air_below(g, x, y, z)): put(x, y, z, "hay_block[axis=x]")
    put(x0 + 2, 9, -84, AIR); put(x0 + 2, 10, -84, AIR)
    for y in range(1, 11): put(x0 + 1, y, -83, "ladder[facing=east,waterlogged=false]")
    put(x0 + 1, 10, -84, AIR)
    # The sleigh, facing its door. Built from blocks: the one he flies is drawn by the game.
    for z in (mid - 2, mid + 2):
        for x in range(69, 82): put(x, 1, z, "gold_block" if x in (69, 81) else slab("waxed_cut_copper"))
        put(82, 2, z, "gold_block"); put(82, 1, z, "gold_block")
    fill(70, 2, mid - 2, 80, 2, mid + 2, "red_concrete")
    for x in range(70, 81):
        for z in (mid - 2, mid + 2): put(x, 3, z, "red_concrete"); put(x, 4, z, slab("smooth_quartz")) if x > 72 else fill(x, 4, z, x, 5, z, "red_concrete")
    fill(70, 3, mid - 2, 70, 5, mid + 2, "red_concrete"); fill(70, 6, mid - 2, 70, 6, mid + 2, slab("smooth_quartz")); fill(80, 3, mid - 1, 80, 3, mid + 1, "red_concrete")
    for z in (mid - 1, mid, mid + 1): put(77, 3, z, stairs("red_wool", "west"))
    for x in (71, 72, 73, 74):
        for z in (mid - 1, mid, mid + 1): put(x, 3, z, rnd.choice(WOOLS)); put(x, 4, z, rnd.choice(["xmas:medium_present", "xmas:small_present", "brown_wool"])) if x < 74 else None
    # A workbench and tack by the front wall.
    for x, n in ((63, "smithing_table"), (64, "anvil[facing=east]"), (66, "grindstone[face=floor,facing=north]"), (67, "barrel[facing=up,open=false]"), (86, "barrel[facing=up,open=false]"), (87, "crafting_table")): put(x, 1, -71, n)
    for x in range(64, 90, 6):
        lamp(x, prof(-78) - 1, -78, 10); lamp(x, 9, -87, 1)
    for x in (66, 74, 82, 88): lamp(x, prof(-86) - 1, -86, 4)
    for x in (71, 81): put(x, 1, z1 + 3, FENCE); put(x, 2, z1 + 3, STAND)
    for x in range(72, 81):                                     # out to the street
        for z in range(z1 + 1, -57):
            if H[x - X0, z - Z0] <= 1: fill(x, 1, z, x, 6, z, AIR) if z > z1 + 1 else None; put(x, 0, z, rnd.choice(["stone_bricks"] * 4 + ["cobblestone"] * 3))


def air_below(g, x, y, z): return g["B"][x - g["X0"], y - 1 - g["Y0"], z - g["Z0"]] == 0


WAY = [(90, -80), (99, -79), (110, -73), (119, -61), (124, -45), (126, -26), (125, -8), (122, 8)]
HEIGHT = 40


def ramp(g):
    import numpy as np
    from shapely.geometry import Point
    put, fill, H, X0, Z0, B, Y0, street = (g[k] for k in ("put", "fill", "H", "X0", "Z0", "B", "Y0", "street"))
    line = g["curve"](WAY, 0)
    long = line.length
    rise = lambda t: HEIGHT * (max(0, t - 5) / (long - 5)) ** 1.55
    away = g["far"](line)
    cells = []
    for a, b in np.argwhere(away <= 6.5):
        x, z = int(a) + X0, int(b) + Z0
        t = line.project(Point(x + .5, z + .5))
        if t <= 0 or t >= long: continue
        cells.append((x, z, t, float(away[a, b])))
    deck = {}
    for x, z, t, d in cells:                                    # first the way through the rock: open where it's thin, a tunnel where it isn't
        y = round(rise(t)); h = int(H[x - X0, z - Z0])
        if x <= 93 and -91 <= z <= -69: continue
        if h > y + 14: fill(x, y + 1, z, x, y + 10 - int(max(0, d - 3) * 1.3), z, AIR)
        elif h > y: fill(x, y + 1, z, x, max(h, y + 1), z, AIR)
        if h > y + 14 and int(t) % 9 == 0 and d <= 5.6: put(x, y + 10 - int(max(0, d - 3) * 1.3), z, POST)
    for x, z, t, d in cells:
        if d > 5: continue
        two = round(rise(t) * 2); y, half = two // 2, two % 2
        deck[x, z] = y
        ground = int(H[x - X0, z - Z0])
        if d > 4:                                               # a striped kerb
            fill(x, y - 1, z, x, y + 1, z, "red_concrete" if int(t / 2.5) % 2 else "white_concrete")
            low = y - 2
        else:
            put(x, y, z, "smooth_quartz" if d < 1 else "xmas:polished_ice")
            if half: put(x, y + 1, z, slab("smooth_quartz") if d < 1 else "xmas:ice_brick_slab[type=bottom,waterlogged=false]")
            if y > 0: put(x, y - 1, z, "dark_oak_planks")
            low = y - 2
        if y > 1 and y - ground < 7 and ground < y and not street[x - X0, z - Z0]:
            fill(x, min(ground, low), z, x, low, z, TRIM)       # masonry while it's low
        elif y > 1 and ground >= y - 6 and ground < y: fill(x, min(ground, low), z, x, low, z, TRIM)
    # Trestles, clear of the streets.
    for t in np.arange(30, long - 2, 9):
        p, q = line.interpolate(t), line.interpolate(t + .5)
        n = math.hypot(q.x - p.x, q.y - p.y); nx, nz = -(q.y - p.y) / n, (q.x - p.x) / n
        for side in (-1, 1):
            for shift in (0, 2, -2, 4, -4):
                r = line.interpolate(t + shift)
                x, z = math.floor(r.x + side * 3.4 * nx), math.floor(r.y + side * 3.4 * nz)
                if (x, z) in deck and street[x - X0, z - Z0] == 0: break
            else: continue
            h = int(H[x - X0, z - Z0])
            if deck[x, z] - h < 7: continue
            fill(x, h + 1, z, x, deck[x, z] - 2, z, POST); fill(x, h + 1, z, x, h + 2, z, TRIM)
            for k in range(1, 5):                                # a brace leaning in under the deck
                bx, bz = math.floor(x + .5 - side * nx * k), math.floor(z + .5 - side * nz * k)
                if (bx, bz) in deck and k < 4: put(bx, deck[x, z] - 7 + k, bz, "dark_oak_planks")
    # Lanterns on the kerb, and a pair at the end.
    done = []
    for x, z, t, d in sorted(cells, key=lambda c: c[2]):
        if 4.4 < d <= 5 and all(math.dist((x, z), o) > 7.5 for o in done): done.append((x, z)); put(x, deck[x, z] + 2, z, STAND)
    g["RAMP"] = deck


# ---------------------------------------------------------------- checks
def check(g, quiet=False):
    """Can every room be walked to, and is any floor you can stand on in there dark enough for monsters?"""
    from collections import deque
    B, X0, Y0, Z0, PALETTE = (g[k] for k in ("B", "X0", "Y0", "Z0", "PALETTE"))
    names = [n.split(":")[-1] if ":" in n else n for n in PALETTE]
    base = [n.split("[")[0] for n in names]
    soft = [n in ("air", "ladder", "rail", "light", "lights") or n.endswith(("_carpet", "_door", "_sign", "_gate", "_pressure_plate")) for n in base]
    clear = [s or n.endswith(("_pane", "_fence", "lantern", "_slab", "_stairs", "chain", "present", "campfire", "candle", "stocking", "mug", "_bars", "_tree", "tree_part", "_needles")) or n in ("plate", "bell", "lectern", "gumdrop", "gingerbread_house") or n.startswith("potted")
             for s, n in zip(soft, base)]
    glow = [14 if full == "lights[lit=true]" else 9 if n == "light" else 15 if n == "campfire" or "froglight" in n or n == "lantern" else 0 for full, n in zip(names, base)]
    at = lambda x, y, z: B[x - X0, y - Y0, z - Z0]
    tall = lambda i: base[i].endswith(("_fence", "_pane", "_bars"))
    stand = lambda x, y, z: soft[at(x, y, z)] and soft[at(x, y + 1, z)] and (not soft[at(x, y - 1, z)] and not tall(at(x, y - 1, z)) or base[at(x, y, z)] == "ladder" or base[at(x, y - 1, z)] == "ladder")
    todo, seen = deque([(0, 1, -72)]), {(0, 1, -72)}
    assert stand(0, 1, -72)
    while todo:
        x, y, z = todo.popleft()
        near = [(x, y + 1, z), (x, y - 1, z)] if base[at(x, y, z)] == "ladder" or base[at(x, y - 1, z)] == "ladder" else []
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            near.append((x + dx, y, z + dz))
            if soft[at(x, y + 2, z)]: near.append((x + dx, y + 1, z + dz))
            if soft[at(x + dx, y + 1, z + dz)] and soft[at(x + dx, y, z + dz)]: near += [(x + dx, y - k, z + dz) for k in (1, 2, 3)]
        for q in near:
            if q in seen or not (-60 < q[0] < 135 and -131 < q[2] < 12 and 0 < q[1] < 60) or not stand(*q): continue
            seen.add(q); todo.append(q)
    lost = [n for n, (x, y, z) in ROOMS.items() if not any((x + a, y + c, z + b) in seen for a in range(-3, 4) for b in range(-3, 4) for c in (0, 1))]
    light, queue = {}, deque()
    for a, b, c in zip(*[q.tolist() for q in __import__("numpy").nonzero(__import__("numpy").isin(B, [i for i, v in enumerate(glow) if v]))]):
        p = (a + X0, b + Y0, c + Z0); light[p] = glow[B[a, b, c]]; queue.append(p)
    while queue:
        x, y, z = queue.popleft(); v = light[x, y, z] - 1
        if v <= 0: continue
        for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            q = (x + dx, y + dy, z + dz)
            if light.get(q, 0) < v and clear[at(*q)]: light[q] = v; queue.append(q)
    within = lambda x, y, z: abs(x) < 38 and -101 < z < -79 or abs(x) < 10 and -80 < z < -76 or abs(x) < 22 and -129 < z < -100 or 33 < abs(x) < 43 and -84 < z < -74 or 61 < x < 91 and -90 < z < -70
    roofed = lambda x, y, z: (B[x - X0, y + 2 - Y0:, z - Z0] != 0).any()     # out on the roof is not indoors
    inside = [q for q in seen if within(*q) and roofed(*q)]
    dark = sorted(q for q in seen if within(*q) and light.get(q, 0) == 0)
    if not quiet: print("rooms you can't walk to:", lost, "| dark floor inside:", len(dark), dark[:12], "| places to stand:", len(inside), "| unseen lights:", int((B == PALETTE.get("minecraft:light[level=9,waterlogged=false]", -1)).sum()))
    return lost, dark
