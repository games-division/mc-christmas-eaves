"""The ground of Santa's village (FROSTHEIM.md): the mountain, streets, ice wall and gates, one file for each chunk.

    uv run --with numpy --with scipy --with shapely python tools/build_village.py [preview.png]

This makes the rough version, then puts back what the owner has changed by building in the game (village_owner.json). To take in
a new save from /frostheim village save, run village_owner.py on it before changing anything here.

Map coordinates are the ones in the plan: x east, z south, 0,0 in the middle of the square. y 0 is the top of the ground.
"""
import gzip, io, math, os, random, struct, sys
import numpy as np
from scipy import ndimage
from shapely import affinity, contains_xy, distance, points
from shapely.geometry import LineString, Point, Polygon, box
from shapely.ops import unary_union

OUT = os.environ.get("VILLAGE_OUT") or os.path.join(os.path.dirname(__file__), "../src/main/resources/data/xmas")
TILES, N = 15, 31 * 16             # tiles each way from the middle one; blocks across. As in Village.java
X0, Z0 = -248, -260                # the corner of the first tile, on the plan
PAD = 48                           # it was 25 tiles: what's scattered by chance is still drawn at that size, so the town stays as it is
Y0, HIGH = -8, 136                 # the lowest layer kept, and how many
K = float(os.environ.get("VILLAGE_K", 1.35))   # how much bigger than the first plan, whose numbers these are; road widths and buildings are in blocks
BLEND = 24                         # how far the land round it is reshaped to meet it: as in Village.java
rnd = random.Random(1224)

B = np.zeros((N, HIGH, N), np.uint16)  # x, y, z
PALETTE = {"minecraft:air": 0}
ENTITIES = {}


def st(name):
    name = name if ":" in name else "minecraft:" + name
    return PALETTE.setdefault(name, len(PALETTE))


class Flag(int):
    """Saved as a byte."""


def filled(name, n):
    """What's in a mug or on a plate: an empty mug can't be seen (the owner found one on Santa's desk)."""
    mug = name.endswith("mug")
    good = ["xmas:hot_chocolate", "xmas:santa_hot_chocolate", "xmas:reindeer_hot_chocolate", "xmas:snowman_hot_chocolate"] if mug else ["minecraft:cookie", "xmas:gingerbread_man", "xmas:fruit_mince_pie", "xmas:candy_cane", "xmas:gingerbread_woman", "minecraft:cookie", "minecraft:carrot"]
    return {"id": "xmas:treats", "Items": [{"Slot": Flag(k), "id": good[(n + k * (1 + n % 3)) % len(good)], "count": 1} for k in range(1 if mug else 2 + n % 3)], "turn": n * 5 % 16}


def put(x, y, z, name, nbt=None):
    p = (x - X0, y - Y0, z - Z0)
    if nbt is None and name in ("xmas:set_down_mug", "xmas:plate"): nbt = filled(name, x * 7 + z * 3 + y)
    B[p] = st(name)
    ENTITIES.pop(p, None)
    if nbt is not None:
        ENTITIES[p] = nbt


def fill(x0, y0, z0, x1, y1, z1, name):
    B[x0 - X0:x1 - X0 + 1, y0 - Y0:y1 - Y0 + 1, z0 - Z0:z1 - Z0 + 1] = st(name)


gx, gz = np.meshgrid(np.arange(N) + X0, np.arange(N) + Z0, indexing="ij")
PTS = points(gx + 0.5, gz + 0.5)
within = lambda g: contains_xy(g, gx + 0.5, gz + 0.5)
far = lambda g: distance(g, PTS)


def noise(scale, seed, octaves=3):
    M = N - 2 * PAD
    r, out, amp = np.random.default_rng(seed), np.zeros((M, M)), 1.0
    for o in range(octaves):
        n = int(M * 2 ** o / scale) + 4
        big = ndimage.zoom(r.uniform(-1, 1, (n, n)), scale / 2 ** o, order=3)
        out += amp * big[:M, :M]
        amp /= 2
    return np.pad(out / 1.75, PAD, "reflect")


def cloud(scale, seed):
    """The same in three dimensions, between -1 and 1."""
    r, M = np.random.default_rng(seed), N - 2 * PAD
    big_ = ndimage.zoom(r.uniform(-1, 1, (M // scale + 3, HIGH // scale + 3, M // scale + 3)).astype(np.float32), scale, order=1)
    return np.pad(big_[:M, :HIGH, :M], ((PAD, PAD), (0, 0), (PAD, PAD)), "reflect")


# ---------------------------------------------------------------- the plan
big = lambda pts: [(x * K, z * K) for x, z in pts]


def curve(pts, w):
    P, o = [pts[0]] + list(pts) + [pts[-1]], []
    for i in range(1, len(P) - 2):
        a, b, c, d = P[i - 1:i + 3]
        for k in range(12):
            t = k / 12
            o.append(tuple(.5 * (2 * b[j] + (c[j] - a[j]) * t + (2 * a[j] - 5 * b[j] + 4 * c[j] - d[j]) * t * t + (3 * b[j] - a[j] - 3 * c[j] + d[j]) * t ** 3) for j in (0, 1)))
    o.append(pts[-1])
    return LineString(o).buffer(w / 2) if w else LineString(o)


WALL = [(math.cos(math.radians(a)) * 101 * (1 + .035 * math.sin(a / 19)), 12 + math.sin(math.radians(a)) * 88 * (1 + .03 * math.cos(a / 13))) for a in range(12, 170, 4)]
# North of there it opens out towards the mountain (owner, 2026-12-31), a little uneven.
WALL = [(117.5, -36), (112.5, -20), (108.5, -3), (104, 14)] + WALL + [(-103.5, 14), (-107, -3), (-109.5, -20), (-113.5, -36)]
# Where the wall goes on into the rock: on the right straight in, on the left round the lowest cliff street first.
TO_ROCK = [(120, -46), (121.5, -57), (120, -68)], [(-117, -48), (-119, -60), (-120, -72), (-119, -83), (-113, -93)]
FOOT = [(-113.5, -36), (-98, -46), (-84, -45), (-70, -43), (-54, -52), (-36, -56), (40, -56), (52, -52.5), (72, -52), (90, -51), (104, -45), (117.5, -36)]
WALL, FOOT, TO_ROCK = big(WALL), big(FOOT), [big(q) for q in TO_ROCK]
core = LineString(WALL)             # round the town
wall = LineString(TO_ROCK[0][::-1] + WALL + TO_ROCK[1])
inside = Polygon(WALL + FOOT).buffer(0)
MAIN = [([(4, 100), (12, 84), (-4, 68), (9, 50), (0, 26)], 9), 
        ([(-24, 6), (-42, 16), (-58, 6), (-76, 16), (-90, 5), (-100, 7)], 7), ([(24, 4), (42, -6), (60, 6), (78, -2), (92, 7), (99, 5)], 7),
        ([(-76, 16), (-66, 36), (-72, 54), (-50, 62), (-32, 60), (-16, 74), (-3, 69)], 6), ([(4, 60), (26, 68), (40, 58), (56, 64), (68, 44), (60, 24), (60, 6)], 6),
        ([(22, -12), (37, -20), (54, -26), (70, -36), (82, -46)], 7)]
MAIN = [(big(l), w) for l, w in MAIN]
ALLEYS = [[(-42, 16), (-40, 32), (-24, 38), (-34, 48), (-32, 60)], [(-24, 38), (-10, 46), (7, 53)], [(52, 1), (50, 16), (29, 31), (40, 42), (40, 58)], [(29, 31), (16, 38), (6, 46)],
          [(60, 24), (50, 16)], [(-58, 6), (-52, -12), (-64, -26), (-58, -44)], [(-24, -14), (-38, -22), (-50, -27), (-64, -26)],
          [(54, -26), (50, -36), (44, -44)], [(60, 6), (68, -14), (56, -30)], [(-76, 16), (-82, -10), (-64, -26)], [(78, -2), (84, -22), (66, -14)], [(-66, 36), (-52, 38), (-40, 32)],
          [(68, 44), (82, 30), (78, -2)], [(-50, 62), (-44, 78), (-20, 86), (-16, 74)], [(26, 68), (30, 84), (12, 84)], [(-72, 54), (-86, 34), (-76, 16)],
          [(-82, -10), (-94, -8), (-103, -14)], [(-64, -26), (-80, -30), (-92, -26), (-107, -30)], [(-80, -30), (-86, -40)], [(-94, -8), (-92, -26)],
          [(84, -22), (96, -14), (105, -12)], [(70, -36), (84, -34), (98, -36), (111, -32)], [(96, -14), (98, -36)], [(98, -36), (100, -44)]]
ALLEYS = [big(l) for l in ALLEYS]
ALLEY = 2.5                         # half as wide as an alley
# Open all the way up to the workshop, and wider the nearer it gets, so you see all of it, the barn and Santa's house (owner, 2026-12-31). In blocks.
SQUARE = Polygon([(-45, -78), (-45, -40), (-37, -27), (-39, -6), (-32, 17), (-15, 29), (6, 32), (24, 25), (33, 7), (34, -13), (37, -27), (55, -43), (69, -55), (95, -61), (95, -70), (54, -72), (54, -78)]).buffer(6).buffer(-6).buffer(-3).buffer(3)
for l in [l for l, w in MAIN] + ALLEYS:                         # so the streets have to reach further to meet it
    for end, at in ((0, 0), (-1, len(l))):
        if SQUARE.distance(Point(l[end])) < 14: l.insert(at, (l[end][0] * .62, l[end][1] * .62))
FORECOURT = box(-40 * K, -57 * K, 40 * K, -50 * K)
# The cliff streets: three levels, joined by steps.
LEVELS = [(8, [(-58, -52), (-72, -58), (-90, -56), (-104, -64)]), (20, [(-46, -66), (-62, -72), (-80, -70), (-98, -80)]), (32, [(-44, -84), (-60, -88), (-76, -86), (-90, -96)])]
STEPS = [(0, 8, [(-50, -42), (-49, -50), (-58, -52)]), (8, 20, [(-104, -64), (-109, -73), (-98, -80)]), (20, 32, [(-46, -66), (-37, -75), (-44, -84)]), (8, 20, [(-72, -58), (-68, -65), (-62, -72)])]
LEVELS = [(y, big(l)) for y, l in LEVELS]
STEPS = [(a, b, big(l)) for a, b, l in STEPS]
# The gates: LEFT is the hinge of the left door, seen from outside (the south); the doors stand in the plane z GATE.
LEFT, GATE = -3, round(wall.interpolate(wall.project(Point(4, 101 * K))).y) + 2     # so the wall meets the middle of its towers
RIGHT, BACK = LEFT + 13, GATE - 5

# ---------------------------------------------------------------- the lie of the land
city = within(inside) | (far(core) <= 4)
MOUNTAIN = Polygon(FOOT + big([(125, -37), (131, -62), (129, -92), (117, -120), (92, -143), (46, -160), (-4, -164), (-48, -159), (-98, -143), (-126, -118), (-133, -84), (-126, -56), (-114, -38)])).buffer(0)
hill = within(MOUNTAIN) & ~city
rise = np.clip(far(inside) / (34 * K), 0, 1)
fall = np.clip((far(MOUNTAIN.exterior) + 13 * noise(34, 11) - 6) / 42, 0, 1)   # an uneven foot, not the outline's straight sides
fall = np.where(far(inside) < far(MOUNTAIN.exterior) + 1, 1, fall)
envelope = rise ** 0.8 * fall ** 0.8                       # multiplied, so there is no crease along the top
bump = lambda x, z, r, h: h * np.exp(-((gx - x * K) ** 2 + (gz - z * K) ** 2) / (2 * r * r * K * K))
wx, wz = noise(40, 5) * 9, noise(40, 6) * 9
warp = lambda a: ndimage.map_coordinates(a, [np.arange(N)[:, None] + wx, np.arange(N)[None, :] + wz], order=1, mode="nearest")
ridges = warp(1 - 2 * np.abs(noise(46, 7, 4)))
H = 1.15 * envelope * (38 + bump(3, -131, 21, 44) + bump(-40, -126, 17, 30) + bump(47, -122, 18, 30) + bump(76, -84, 16, 10) + bump(-84, -112, 13, 16) + bump(90, -110, 14, 18) + 19 * ridges) + 2.2 * noise(9, 8) * np.minimum(1, envelope * 3)
# Ledges and cliffs, not a smooth slope: more in some places than others.
lift = 7 * noise(26, 41)
step_, part = np.divmod(np.maximum(H, 0) + lift + 10, 11)
ledge = 11 * (step_ + np.clip((part / 11 - .42) / .3, 0, 1)) - lift - 10
rocky = np.clip(.75 + 1.1 * noise(38, 43), .3, .95) * np.clip(H / 14, 0, 1)
H = H * (1 - rocky) + ledge * rocky + 1.6 * noise(5, 44, 1) * np.clip(H / 20, 0, 1)
# Round the back runs a band of cliff nobody can climb (owner, 2026-12-31): it wanders in and out and up and down, now low, now high.
behind = hill & ~within(Polygon(wall.coords).buffer(0))
arc = far(MOUNTAIN.exterior.difference(Polygon(wall.coords).buffer(3)))
within_ = arc - np.clip(12 + 9 * noise(37, 61) + 4 * noise(11, 62), 3, 26)      # above 0: past the band
kept = hill & (within_ > 0)
H = H + np.where(kept, np.clip(7 + 9 * noise(19, 63), 3, 15) * np.clip(1 - within_ / 38, 0, 1), 0)
H = np.where(hill, np.maximum(H, 0), 0)
H = np.rint(ndimage.gaussian_filter(H, 0.7) * hill).astype(int)

street = np.zeros((N, N), int)     # 1 main, 2 alley, 3 square, 4 ring, 5 cliff
half = np.zeros((N, N), bool)      # a slab on top, for walking up
built = np.zeros((N, N), bool)     # held up by masonry
for k, (level, line) in enumerate(LEVELS):                    # nothing in front of a cliff street stands higher than it
    road_, low = curve(line, 0), LEVELS[k - 1][0] if k else 0
    ahead = far(road_)
    xs = [q[0] for q in road_.coords]; zs = [q[1] for q in road_.coords]
    order = np.argsort(xs); at = np.interp(gx, np.array(xs)[order], np.array(zs)[order])
    front = hill & (gz > at) & ~behind
    beyond = 2 * (np.maximum(0, min(xs) - 6 - gx) + np.maximum(0, gx - max(xs) - 4) + np.maximum(0, ahead - 26))   # and rises again past its ends
    H = np.where(front, np.minimum(H, np.maximum(low, np.rint(level - 1 - ahead * .55 + 1.5 * noise(8, 40 + k))) + beyond).astype(int), H)
# Behind the cliff streets the rock goes up in steps, with room to see it, and not straight up from the back of the houses (owner, 2026-12-31).
for level, line in LEVELS:
    d = far(curve([(x, z - 3) for x, z in line], 0)) - 11
    H = np.where(hill & ~(gz > -40 * K), np.minimum(H, np.rint(level + 5 + 1.75 * np.maximum(0, d) + 6 * noise(10, 64) + 5 * noise(23, 65))), H)
yard_, barn_ = box(55, -70, 114, -54), box(60, -91, 92, -69)     # the sleigh barn: open in front, the rock sloping up from its roof
H = np.where(hill & (gz > -92), np.minimum(H, np.rint(1.1 * far(yard_) + 1.5 * noise(7, 51) * (far(yard_) > 3))), H)
H = np.where(hill, np.minimum(H, np.rint(17 + 1.7 * far(barn_) + 3 * noise(8, 52) + 9 * noise(19, 53) * (far(barn_) > 4))), H)
# Over the factory and the present store behind the workshop there's always rock (village_factory.py).
import village_factory
cover = village_factory.cover(gx, gz, far, box) + 3 * noise(13, 55) + 2 * noise(5, 56, 1)
H = np.where(hill & (gz < -103), np.maximum(H, np.minimum(cover, 3.2 * far(MOUNTAIN.exterior))), H)
H = np.where(hill & (gz < -79), np.minimum(H, village_factory.cutting(gx, gz) + (3 * noise(6, 57) + 7 * noise(15, 58)) * (np.abs(gx) > 36)), H)
H = np.maximum(H, 0).astype(int)
for q in TO_ROCK:                    # a crag where each end of the wall goes in, too steep to climb
    d = far(Point(q[-1])) + 3 * noise(9, 47)
    H = np.where(kept & (d < 26), np.maximum(H, np.rint(24 + 7 * noise(8, 48) - 1.9 * np.maximum(0, d - 6))), H).astype(int)
for level, line in LEVELS:
    plots = far(curve([(x, z - 6) for x, z in line], 0)) <= 7.4
    path = far(curve(line, 0)) <= 2.6
    H[plots | path] = level
    built |= plots | path
    street[path] = 5
for low, high, line in STEPS:
    c = curve(line, 0)
    on = (far(c) <= 2.1)
    along = np.array([[c.project(Point(a + .5, b + .5)) if o else 0 for a, b, o in zip(r, s, t)] for r, s, t in zip(gx, gz, on)])
    h2 = np.rint(2 * (low + (high - low) * np.clip((along - 2) / (c.length - 4), 0, 1))).astype(int)
    H[on] = (h2 // 2)[on]
    half[on] = (h2 % 2 == 1)[on]
    street[on] = 5
    built |= on
H[city & ~built] = 0
# Below it lies fallen rock, sloping up from nothing, so the mountain doesn't start as a wall on flat ground.
scree = np.rint(np.clip(.75 * (arc - 1.5) + 4 * noise(7, 68) + 3 * noise(3, 69), 0, 11)).astype(int)
H = np.where(hill & ~kept & ~built & (street == 0), np.minimum(H, scree), H)
# Make sure of the band: wherever you could stand below it, it's at least 3 higher. Next to the ice wall the rock outside stays well below the walk.
H = np.where(hill & ~kept & (far(wall) <= 7), np.minimum(H, 8), H)
ground_ = np.where(hill & ~kept, H, np.where(kept | city | built, -99, 0))
need = ndimage.maximum_filter(ground_, 3) + 3 + np.rint(np.clip(2.5 + 7 * noise(8, 66) + 3 * noise(3, 70), 0, 10)).astype(int)
brink = kept & ndimage.binary_dilation(ground_ > -99, np.ones((3, 3)), border_value=0) & ~built
H = np.where(brink, np.maximum(H, need), H)
near_ = kept & ~built & (street == 0) & ndimage.binary_dilation(ground_ > -99, np.ones((9, 9)))     # nor with a running jump, and thick enough not to look like a fence
H = np.where(near_, np.maximum(H, ndimage.maximum_filter(ground_, 9) + 3 + np.rint(2 + 6 * noise(6, 67)).astype(int).clip(0, 8)), H)

for (line, w) in MAIN: street[(far(curve(line, 0)) <= w / 2) & city & ~built] = 1
for line in ALLEYS: street[(far(curve(line, 0)) <= ALLEY) & city & (street == 0) & ~built] = 2
ring = (far(core) <= 9) & within(inside)
street[ring & (street == 0) & ~built] = 4
street[within(FORECOURT) & city & ~built] = 1
street[within(SQUARE)] = 3
yard = within(box(LEFT - 6, BACK - 10, RIGHT + 7, BACK + 1))   # room for the doors to swing
street[yard] = 1
road = (np.abs(gx + .5 - (LEFT + 7)) <= 4.5 + noise(7, 21)) & (gz >= GATE) & (gz <= GATE + 9)
street[road] = 6

# Every plot has to take a house: corners and slivers too narrow for one are paved.
ROOM = 9                            # blocks clear, whichever way the house faces
plot = city & (street == 0) & ~built & (far(core) > 4)
deep = ndimage.distance_transform_edt(plot)
house = plot & (ndimage.distance_transform_edt(deep < ROOM / 2) <= ROOM / 2)
spare = plot & ~house
street[spare] = 2
lots, count = ndimage.label(house)
SIZES = sorted(round(2 * float(deep[lots == n].max())) for n in range(1, count + 1))
print("plots:", count, "| widest circle in each:", SIZES, "| paved over:", int(spare.sum()), "of", int(plot.sum()))
walk = (street > 0) & (street < 5)
parts, count = ndimage.label(ndimage.binary_opening(walk, np.ones((4, 4))))
print("streets joined by ways 4 or more wide:", sorted((int((parts == n).sum()) for n in range(1, count + 1)), reverse=True))

along = wall.project(Point(LEFT + 7, GATE))
count = round(wall.length / 36)
TOWERS = [p for p in (wall.interpolate(wall.length * k / count) for k in range(count + 1)) if abs(wall.project(p) - along) > 40]
TOWERS = [p for p in TOWERS if H[far(p) <= 8].max() <= 6]
stands = (far(wall) <= 4) | np.any([far(Point(math.floor(p.x), math.floor(p.y))) <= 8.5 for p in TOWERS], 0)   # they stand out in front of it
footprint = city | stands | (hill & (H > 0)) | built | within(box(LEFT - 20, GATE - 8, RIGHT + 21, GATE + 9))
footprint = ndimage.binary_fill_holes(footprint)
edge = np.minimum(np.ceil(ndimage.distance_transform_edt(~footprint)), BLEND + 1).astype(np.uint8)
rim = np.concatenate([edge[0], edge[-1], edge[:, 0], edge[:, -1]])
assert rim.min() >= BLEND - 1, rim.min()

# ---------------------------------------------------------------- ground
near = np.max([np.abs(H - np.roll(H, s, a)) for s in (1, -1) for a in (0, 1)], 0)
lowest = np.min([np.roll(H, s, a) for s in (1, -1) for a in (0, 1)], 0)
rough, band = noise(11, 31), noise(30, 33)
PAVING = {1: ["stone_bricks"] * 5 + ["cobblestone"] * 2 + ["andesite"], 2: ["cobblestone"] * 5 + ["andesite"] * 2 + ["stone_bricks"],
          3: ["polished_andesite"] * 4 + ["stone_bricks"] * 3, 4: ["cobblestone"] * 3 + ["andesite"] * 3, 5: ["stone_bricks"] * 3 + ["cobblestone"] * 2, 6: ["gravel", "gravel", "cobblestone", "andesite", "snow_block"]}
for a in range(N):
    for b in range(N):
        if edge[a, b]: continue
        x, z, h = a + X0, b + Z0, H[a, b]
        fill(x, Y0, z, x, h, z, "stone")
        if built[a, b]:
            for y in range(max(Y0, lowest[a, b] - 1), h + 1): put(x, y, z, rnd.choice(["stone_bricks"] * 4 + ["cracked_stone_bricks", "cobblestone"]))
        elif hill[a, b]:
            for y in range(max(Y0, lowest[a, b] - 2), h + 1):
                v = (y + 5 * band[a, b] + 1.5 * rough[a, b]) % 19
                put(x, y, z, "tuff" if v < 4 else "calcite" if v < 5.2 else "andesite" if 11 < v < 12.6 else "stone")
            if near[a, b] <= 3 or near[a, b] <= 5 and rough[a, b] > -.05:
                for y in range(max(Y0, lowest[a, b] if near[a, b] <= 3 else h - 1), h + 1): put(x, y, z, "snow_block")
        s = street[a, b]
        put(x, h, z, rnd.choice(PAVING[s])) if s else put(x, h, z, "snow_block") if not hill[a, b] or built[a, b] else None
        if half[a, b]: put(x, h + 1, z, "stone_brick_slab[type=bottom,waterlogged=false]")

# ---------------------------------------------------------------- the rock, worn
# Layers wear back by different amounts, so a cliff has ledges, hollows and overhangs, and never a flat cut face (owner, 2026-12-31).
rock = hill & ~built & (street == 0)
high = np.arange(HIGH)[None, :, None] + Y0
layer = np.floor((high + 5 * band[:, None, :] + 2.5 * rough[:, None, :]) / 4.3).astype(int)
worn = np.random.default_rng(71).uniform(-.9, 2.5, 64)[layer % 64] + 2.3 * cloud(9, 72) + 1.0 * cloud(4, 73)
worn = np.clip(np.rint(worn), 0, 4).astype(np.int8)
foot = ndimage.maximum_filter(np.where(ground_ > -99, ground_, 0), 11)      # in the band nobody can climb, only above anyone's reach
worn[(ndimage.binary_dilation(brink, iterations=5) & ~(hill & ~kept))[:, None, :] & (high <= (foot + 3 + np.clip(3 + 7 * noise(6, 77), 0, 9))[:, None, :]) | ~hill[:, None, :]] = 0
worn[village_factory.hidden(gx, gz, high)] = 0
drop_ = np.zeros(B.shape, bool)
for r in range(1, 5): drop_ |= (worn == r) & (high > ndimage.minimum_filter(H, 2 * r + 1)[:, None, :])
drop_ &= rock[:, None, :] & (high > 0)
was_ = B > 0
B[drop_] = 0
loose, _ = ndimage.label(B > 0)                               # nothing left hanging in the air
count = np.bincount(loose.ravel()); count[0] = 1 << 30
drop_ |= (count[loose] < 400) & rock[:, None, :]
B[drop_] = 0
veins = np.broadcast_to(rock[:, None, :], B.shape) & (B == st("stone")) & (high > 2)
ice3 = cloud(6, 74)
B[veins & (ice3 > .5)] = st("packed_ice")
B[veins & (cloud(4, 75) > .52)] = st("cobblestone")
bare = (B > 0) & ~np.concatenate([B[:, 1:, :] > 0, np.zeros((N, 1, N), bool)], 1) & rock[:, None, :]
fresh = bare & np.concatenate([was_[:, 1:, :], np.zeros((N, 1, N), bool)], 1) & (cloud(5, 76) > -.35)           # snow on the new ledges
B[fresh] = st("snow_block")
H = np.where(rock, HIGH - 1 - np.argmax(B[:, ::-1, :] > 0, 1) + Y0, H)
print("rock worn away:", int((drop_ & was_).sum()), "| ledges:", int(fresh.sum()), "| the band round the back is", int((H - np.maximum(ndimage.maximum_filter(ground_, 3), 0))[brink].min()), "to", int((H - np.maximum(ndimage.maximum_filter(ground_, 3), 0))[brink].max()), "high")

# The skating pond, curving round the place kept for the North Pole (0, 0), with room to walk all the way round it.
oval = lambda x, z, a, b: affinity.scale(Point(x, z).buffer(1), a, b)
POND = oval(-16, 7, 14, 14).union(oval(0, 18, 15, 9)).difference(Point(0, 0).buffer(9)).buffer(-3).buffer(6).buffer(-3).intersection(SQUARE.buffer(-5))
pond = lambda k: POND.buffer(k)
for g, name in ((pond(1.2), "polished_andesite"), (pond(0), None)):
    for a, b in np.argwhere(within(g)): put(a + X0, 0, b + Z0, name or "packed_ice")

# Railings along the drops, with a lamp now and then.
FENCE = "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
LAMP = "lantern[hanging=false,waterlogged=false]"


def clear(x, z): return B[x - X0, 1 - Y0 + H[x - X0, z - Z0], z - Z0] == 0


for a, b in np.argwhere(street == 5):
    drop = max(H[a, b] - H[a + i, b + j] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
    if drop > 2 and not half[a, b]:
        x, z, y = a + X0, b + Z0, H[a, b] + 1
        put(x, y, z, FENCE)
        if (x * 7 + z * 3) % 11 == 0: put(x, y + 1, z, LAMP)


def lamp(x, z):
    h = H[x - X0, z - Z0]
    for y in range(1, 4): put(x, h + y, z, FENCE)
    put(x, h + 4, z, LAMP)


posts = []
for line, w, gap in [(l, w, 12) for l, w in MAIN] + [(l, 2 * ALLEY, 17) for l in ALLEYS]:
    c = curve(line, 0)
    side, t = 1, 5
    while t < c.length - 3:
        p, q = c.interpolate(t), c.interpolate(t + .5)
        d = math.dist((p.x, p.y), (q.x, q.y))
        x, z = (math.floor(p.x - side * (q.y - p.y) / d * (w / 2 + .4)), math.floor(p.y + side * (q.x - p.x) / d * (w / 2 + .4)))
        if city[x - X0, z - Z0] and not built[x - X0, z - Z0] and not yard[x - X0, z - Z0] and wall.distance(Point(x, z)) > 9 and all(math.dist((x, z), o) > 8 for o in posts) and street[x - X0, z - Z0] != 3:
            posts.append((x, z)); lamp(x, z)
        side, t = -side, t + gap
walk_ = SQUARE.buffer(-2.5).exterior
for k in range(round(walk_.length / 13)):
    p = walk_.interpolate(k * 13)
    x, z = math.floor(p.x), math.floor(p.y)
    if z > -64 and all(math.dist((x, z), o) > 6 for o in posts): posts.append((x, z)); lamp(x, z)
# The way up to the workshop's doors: a white path edged in red brick, with a pair of striped lamp posts every so often.
for z in range(-75, -14):
    for x in range(-4, 5): put(x, 0, z, "bricks" if abs(x) == 4 else rnd.choice(["quartz_bricks", "quartz_bricks", "quartz_block"]))
for z in range(-60, -20, 9):
    for x in (-8, 8):
        for y in (1, 2, 3): put(x, y, z, "xmas:candy_cane_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
        put(x, 4, z, LAMP); posts.append((x, z))

# ---------------------------------------------------------------- the ice wall
ICE = "xmas:ice_bricks"
TOP = 13                            # the walk along it is on this layer
off = far(wall)
outer = ~within(Polygon(list(wall.coords) + big([(-60, -60), (60, -60)])).buffer(0))
gatehouse = (gx >= LEFT - 12) & (gx <= RIGHT + 12)
for a, b in np.argwhere((off <= 3.3) & ~(gatehouse & (gz > 60 * K))):
    x, z = a + X0, b + Z0
    if H[a, b] >= TOP: continue                              # the rock has taken over
    fill(x, -3, z, x, TOP, z, ICE)
    if off[a, b] > 2.3:
        put(x, TOP + 1, z, ICE)
        if outer[a, b] and int(wall.project(Point(x + .5, z + .5)) // 2) % 2 == 0: put(x, TOP + 2, z, ICE)



def tower(cx, cz):
    """Round, with a ladder up the pillar in the middle to the walk and the roof."""
    for x in range(cx - 7, cx + 8):
        for z in range(cz - 7, cz + 8):
            d = math.hypot(x - cx, z - cz)
            if d > 6.4: continue
            fill(x, -3, z, x, 21, z, ICE)
            if d <= 4.4:
                fill(x, 1, z, x, TOP - 1, z, "air"); fill(x, TOP + 1, z, x, 19, z, "air"); fill(x, 21, z, x, 21, z, "air")
                put(x, 0, z, "polished_andesite")
            elif d <= 5.4: put(x, 21, z, "air")
            elif int((math.degrees(math.atan2(z - cz, x - cx)) + 360) // 24) % 2 == 0: put(x, 22, z, ICE)
    dx, dz = -cx, 5 - cz                                     # the door looks into the village
    ax, az = (int(math.copysign(1, dx)), 0) if abs(dx) > abs(dz) else (0, int(math.copysign(1, dz)))
    for k in range(3, 9):
        for w in (-1, 0, 1):
            x, z = cx + ax * k + az * w, cz + az * k + ax * w
            h = H[x - X0, z - Z0]
            if k <= 6: fill(x, 1, z, x, 3 if w else 4, z, "air"); put(x, 0, z, "polished_andesite")
            elif h > 0 and hill[x - X0, z - Z0]: fill(x, 1, z, x, 4, z, "air"); put(x, 0, z, "cobblestone")
    for a, b in np.argwhere((off <= 1.5) & (np.hypot(gx - cx, gz - cz) <= 7.5) & (np.hypot(gx - cx, gz - cz) > 4)):   # out on to the walk
        if off[a, b] <= 1.5 and 0 < wall.project(Point(a + X0 + .5, b + Z0 + .5)) < wall.length: fill(a + X0, TOP + 1, b + Z0, a + X0, TOP + 3, b + Z0, "air")
    for ox, oz in ((1, 0), (-1, 0), (0, 1), (0, -1)):         # arrow slits
        for k in (5, 6):
            for y in (7, 8, 17, 18):
                # Not over a way out to the walk, where it would be two blocks missing from the top of the doorway.
                if y > TOP and any(B[cx + ox * q + oz * w - X0, TOP + 3 - Y0, cz + oz * q + ox * w - Z0] == 0 for q in (5, 6) for w in (-1, 0, 1)): continue
                put(cx + ox * k, y, cz + oz * k, "air")
    fill(cx, 1, cz, cx, 20, cz, ICE)
    for y in range(1, 21): put(cx, y, cz + 1, "ladder[facing=south,waterlogged=false]")
    put(cx, 21, cz, LAMP)
    for y in (TOP - 1, 19):
        for ox in (-2, 2): put(cx + ox, y, cz, "lantern[hanging=true,waterlogged=false]")


for p in TOWERS: tower(math.floor(p.x), math.floor(p.y))

# ---------------------------------------------------------------- the gates
GT = 16
fill(LEFT - 13, -3, BACK, RIGHT + 13, GT, GATE, ICE)
for x in range(LEFT - 13, RIGHT + 14):
    put(x, GT + 1, BACK, ICE); put(x, GT + 1, GATE, ICE)
    if (x - LEFT) % 4 < 2: put(x, GT + 2, GATE, ICE)
for x0 in (LEFT - 14, RIGHT + 5):                              # a square tower each side
    x1 = x0 + 9
    fill(x0, -3, BACK - 2, x1, 24, GATE + 1, ICE)
    fill(x0 + 2, 1, BACK, x1 - 2, TOP - 1, GATE - 1, "air"); fill(x0 + 2, TOP + 1, BACK, x1 - 2, 22, GATE - 1, "air")
    fill(x0 + 2, 0, BACK, x1 - 2, 0, GATE - 1, "polished_andesite")
    fill(x0 + 1, 24, BACK - 1, x1 - 1, 24, GATE, "air")
    for x in range(x0, x1 + 1):
        for z in range(BACK - 2, GATE + 2):
            if x in (x0, x1) or z in (BACK - 2, GATE + 1):
                if ((x - x0) // 2 + (z - BACK) // 2) % 2 == 0: put(x, 25, z, ICE)
    m = x0 + 4
    fill(m, 1, BACK - 2, m + 1, 3, BACK - 1, "air"); fill(m, 0, BACK - 2, m + 1, 0, BACK - 1, "polished_andesite")
    # Up to the walk on the wall (13), and on to the one over the gates (16).
    for y in range(1, 24): put(x0 + 2, y, BACK + 2, "ladder[facing=east,waterlogged=false]")
    out, way = (x0, -1) if x0 < LEFT else (x1, 1)
    for k in range(0, 9):
        x = out + way * (k - 2)
        z = math.floor(min((p for p in (wall.interpolate(t) for t in np.arange(0, wall.length, .5)) if p.y > 60 * K), key=lambda p: abs(p.x - x)).y)
        fill(x, TOP + 1, z - 1, x, TOP + 3, z + 1, "air")
        if k > 1 and B[x - X0, TOP - Y0, z - Z0] == 0: fill(x, -3, z - 3, x, TOP, z + 3, ICE)
    inn, way = (x1, 1) if x0 < LEFT else (x0, -1)
    fill(min(inn, inn - way), GT + 1, BACK + 2, max(inn, inn - way), GT + 3, BACK + 3, "air")
    fill(x0 + 3, GT, BACK, x1 - 2, GT, GATE - 1, "spruce_planks")
    for z in (GATE, GATE + 1):
        for y in (7, 8, 19, 20): put(m, y, z, "air"); put(m + 1, y, z, "air")
    put(m, TOP - 1, BACK + 3, "lantern[hanging=true,waterlogged=false]"); put(m, 22, BACK + 3, "lantern[hanging=true,waterlogged=false]")
fill(LEFT, 1, BACK, RIGHT, 11, GATE, "air")                    # square behind the arch, or the doors' tops couldn't swing
for x in range(LEFT, RIGHT + 1):
    for z in range(BACK - 1, GATE + 2): put(x, 0, z, rnd.choice(PAVING[1]))
for x in (LEFT + 3, RIGHT - 3): put(x, 11, BACK + 1, "lantern[hanging=true,waterlogged=false]")


def doorway(x, up):
    out, step = (x - LEFT) % 7, max(0, up - 8)
    return LEFT <= x <= RIGHT and 0 <= up < 11 and step <= out < 7 - step


# The owner's arch: canes 2 wide, standing a block out from the wall. The right half shows the blocks' backs, so its stripes mirror.
for up in range(13):
    step = max(0, up - 10)
    for x in range(LEFT - 2 + step, RIGHT + 3 - step):
        if doorway(x, up) or up == 12 and x in (LEFT + 6, LEFT + 7): continue   # the canes dip where they meet (owner)
        left = x < LEFT + 7
        across = x - LEFT - 7 + 100 if left else LEFT + 6 - x + 100
        cells = "SSSSSRSRR" if (across - up) % 2 == 0 else "RRRRRSRSS"
        for z in (GATE, GATE + 1):
            put(x, up + 1, z, f"xmas:sugar_block[facing={'south' if left else 'north'}]", {"id": "xmas:sugar_block", "pattern": ["red" if c == "R" else "sugar" for c in cells]})
for hinge, way in ((LEFT, 1), (RIGHT, -1)):
    for up in range(11):
        step = max(0, up - 8)
        for out in range(step, 7 - step):
            put(hinge + way * out, up + 1, GATE, "xmas:grand_door[facing=south]", {"id": "xmas:grand_door", "out": out, "up": up, "right": way > 0, "open": False})


# The works, under the ground: a button each side turns a copper bulb on or off. While it's lit, the torches under the hinges are out and the doors are shut.
def dust(x, y, z, power, **sides):
    s = {k: sides.get(k, "none") for k in ("east", "north", "south", "west")}
    put(x, y, z, f"redstone_wire[east={s['east']},north={s['north']},power={power},south={s['south']},west={s['west']}]")


S, U = "side", "up"
col, mid = RIGHT + 4, GATE - 2
for z, inward in ((GATE + 5, "north"), (BACK - 5, "south")):
    put(col + 2, 1, z, "chiseled_stone_bricks"); put(col + 2, 2, z, "stone_button[face=floor,facing=north,powered=false]")
    put(col + 2, -1, z, "stone"); dust(col + 2, 0, z, 0, west=S, east=S)
    put(col + 1, 0, z, "stone_brick_slab[type=top,waterlogged=false]"); dust(col + 1, -1, z, 0, east=U, west=S)
    put(col, -1, z, "air"); dust(col, -2, z, 0, east=U, **{inward: S})
for z in range(BACK - 4, GATE + 5): dust(col, -2, z, 0, north=S, south=S, **({"west": S} if z == mid else {}))
dust(col - 1, -2, mid, 0, east=S, west=S)
put(col - 2, -2, mid, "waxed_copper_bulb[lit=true,powered=false]")
put(col - 3, -2, mid, "comparator[facing=east,mode=compare,powered=true]", {"id": "minecraft:comparator", "OutputSignal": 15})
dust(col - 4, -2, mid, 15, east=S, west=S); dust(col - 5, -2, mid, 14, east=S, west=S); dust(col - 6, -2, mid, 13, east=S, south=S)
put(col - 6, -2, GATE - 1, "repeater[delay=1,facing=north,locked=false,powered=true]")
for x in range(LEFT + 1, RIGHT): dust(x, -2, GATE, 15 - abs(x - (col - 6)), east=S, west=S, **({"north": S} if x == col - 6 else {}))
for x in (LEFT, RIGHT): put(x, -1, GATE, "redstone_torch[lit=false]"); put(x, 0, GATE, "stone_bricks"); put(x, -2, GATE, "stone")


# ---------------------------------------------------------------- the buildings
import village_trim
import village_workshop


village_workshop.build(globals())

import village_houses
village_houses.build(globals())
village_workshop.piers(globals())

# ---------------------------------------------------------------- the ice, not all alike
village_workshop.mix(globals())
up = np.arange(HIGH)[None, :, None] + Y0
ice = B == st(ICE)
patch, grain = cloud(5, 61), np.random.default_rng(62).random((N, HIGH, N), np.float32)
open_above = np.concatenate([B[:, 1:, :] == 0, np.ones((N, 1, N), bool)], 1)
outside_ = np.zeros_like(ice)                                 # faces the open air on some side
for ax_ in (0, 2):
    for s in (1, -1): outside_ |= np.roll(B, s, ax_) == 0
foot_ = up <= 2 + (patch > .1) + (grain > .8)                  # big blocks at the bottom, with a ragged top edge
wear = ice & (patch > .18) & (grain < .6)
drift = ice & (patch < -.22) & (grain < .55) | ice & open_above & outside_ & (grain < .45) | ice & (up == 3) & (grain < .3)
bands = (up == TOP - 1) | (up == 19)
sign = (gx + gz)[:, None, :] % 4 == 0
for where, name in ((wear, "cracked_ice_bricks"), (ice & (grain > .93), "polished_ice"), (drift, "snowy_ice_bricks"), (ice & foot_, "polished_ice"), (ice & bands, "polished_ice"),
                    (ice & bands & outside_ & sign, "chiseled_ice_bricks")):
    B[where] = st("xmas:" + name)
# Every other snowflake is a head instead, and there's one at eye level on each side of both gate towers.
HEADS = ("santa", "elf", "mrs_claus", "reindeer")
turn_ = ((gx + gz) // 4)[:, None, :]
for n, name in enumerate(HEADS): B[ice & bands & outside_ & sign & (turn_ % 8 == 2 * n)] = st(f"xmas:{name}_ice_carving")
for x, name in ((LEFT - 11, "santa"), (LEFT - 8, "mrs_claus"), (RIGHT + 8, "elf"), (RIGHT + 11, "reindeer")):
    for z in (GATE + 1, BACK - 2): put(x, 3, z, f"xmas:{name}_ice_carving")
# Two posts by the road outside, with all four heads.
for x in (LEFT - 2, RIGHT + 2):
    put(x, 1, GATE + 7, "xmas:polished_ice"); put(x, 2, GATE + 7, "xmas:ice_carving[facing=south]"); put(x, 3, GATE + 7, LAMP)

# ---------------------------------------------------------------- what the owner has built
import village_owner
village_owner.apply(globals(), village_trim.Long, lambda v: Flag(v))

import village_finish
village_finish.tidy(globals())

import village_folk
folk = village_folk.plan(globals())

# ---------------------------------------------------------------- files
class Bytes(bytes): pass
class Ints(list): pass


def tag(v): return 4 if isinstance(v, village_trim.Long) else 1 if isinstance(v, (bool, Flag)) else 3 if isinstance(v, int) else 7 if isinstance(v, Bytes) else 8 if isinstance(v, str) else 9 if isinstance(v, list) else 10


def pay(v):
    t = tag(v)
    if t == 1: return struct.pack(">b", v)
    if t == 3: return struct.pack(">i", v)
    if t == 4: return struct.pack(">q", v)
    if t == 7: return struct.pack(">i", len(v)) + v
    if t == 8: s = v.encode(); return struct.pack(">H", len(s)) + s
    if t == 9: return struct.pack(">bi", tag(v[0]) if v else 0, len(v)) + b"".join(map(pay, v))
    return b"".join(struct.pack(">bH", tag(q), len(k)) + k.encode() + pay(q) for k, q in v.items()) + b"\0"


def state(s):
    name, _, rest = s.partition("[")
    out = {"id": name}
    if rest: out["properties"] = dict(p.split("=") for p in rest[:-1].split(","))
    return out


def write(folder, plain=None):
    """Every tile; for another look, only those that aren't the same as the plain design's."""
    os.makedirs(folder, exist_ok=True)
    names = list(PALETTE); total = 0
    for i in range(TILES * 2 + 1):
        for j in range(TILES * 2 + 1):
            e = edge[i * 16:i * 16 + 16, j * 16:j * 16 + 16]
            path = os.path.join(folder, f"{i - TILES}_{j - TILES}.nbt")
            if e.min() > BLEND or plain is not None and (B[i * 16:i * 16 + 16, :, j * 16:j * 16 + 16] == plain[i * 16:i * 16 + 16, :, j * 16:j * 16 + 16]).all():
                if os.path.exists(path): os.remove(path)
                continue
            part = B[i * 16:i * 16 + 16, :, j * 16:j * 16 + 16].transpose(1, 2, 0)     # y, z, x
            tall = int(max(np.flatnonzero(part.any((1, 2))), default=-1)) + 1
            part = part[:tall]
            used, idx = np.unique(np.append(part.ravel(), 0), return_inverse=True)
            assert len(used) <= 256
            idx = idx[:-1]
            root = {"y": Y0, "palette": [state(names[k]) for k in used], "blocks": Bytes(idx.astype(np.uint8).tobytes()), "edge": Bytes(e.T.tobytes()),
                    "entities": [{"x": a % 16, "y": b, "z": c % 16, "nbt": n} for (a, b, c), n in sorted(ENTITIES.items(), key=lambda q: q[0]) if a // 16 == i and c // 16 == j]}
            data = gzip.compress(b"\x0a\0\0" + pay(root), mtime=0); total += len(data)
            open(path, "wb").write(data)
    print("tallest", H.max(), "| blocks", int((B > 0).sum()), "|", total // 1024, "KB |", len(TOWERS), "towers,", len(posts), "lamps")


def preview(path):
    import zlib
    from PIL import Image
    col_ = {"snow_block": (244, 248, 250), "stone": (125, 125, 128), "tuff": (100, 104, 98), "calcite": (222, 222, 218), "packed_ice": (150, 185, 240), "blue_ice": (110, 160, 240), "stone_bricks": (128, 122, 118), "cobblestone": (110, 108, 106),
            "andesite": (140, 138, 136), "polished_andesite": (165, 165, 165), "gravel": (135, 128, 124), "xmas:ice_bricks": (125, 180, 225), "xmas:cracked_ice_bricks": (115, 170, 215), "xmas:snowy_ice_bricks": (205, 225, 245), "xmas:polished_ice": (120, 170, 215), "xmas:chiseled_ice_bricks": (150, 190, 225), **{f"xmas:{n}_ice_carving": (150, 190, 225) for n in HEADS}, "xmas:ice_carving": (150, 190, 225), "lantern": (255, 190, 60), "xmas:sugar_block": (200, 50, 50), "spruce_fence": (90, 60, 35)}
    names = list(PALETTE); top = HIGH - 1 - np.argmax(B[:, ::-1, :] > 0, 1)
    im = np.zeros((N, N, 3))
    for a in range(N):
        for b in range(N):
            n = names[B[a, top[a, b], b]].split("[")[0].replace("minecraft:", "")
            im[b, a] = (185, 205, 200) if edge[a, b] else col_.get(n) or tuple(90 + (zlib.crc32(n.encode()) >> s) % 110 for s in (0, 8, 16))
    t = top.astype(float); shade = np.clip(1 + .07 * (t - np.roll(np.roll(t, 1, 0), 1, 1)), .45, 1.25)
    Image.fromarray(np.clip(im * np.where(edge > 0, 1, shade).T[..., None], 0, 255).astype(np.uint8)).resize((N * 4, N * 4), 0).save(path)


# ---------------------------------------------------------------- the three looks, each checked and written by a process of its own
import village_styles
plain, bad = B.copy(), 0
os.makedirs(OUT, exist_ok=True)
open(os.path.join(OUT, "village_folk.nbt"), "wb").write(gzip.compress(b"\x0a\0\0" + pay(village_folk.nbt(folk)), mtime=0))
children = []
for style in ("", *village_styles.LOOKS):
    sys.stdout.flush()
    child = os.fork()
    if child: children.append(child); continue
    log = io.StringIO(); sys.stdout, told = log, sys.stdout
    code = 1
    try:
        print("----", style or "cream")
        village_styles.dress(globals(), style)
        village_workshop.check(globals())
        village_houses.check(globals())
        village_finish.check(globals())
        village_folk.check(globals(), folk.w.S)
        top = HIGH - 1 - np.argmax(B[:, ::-1, :] > 0, 1) + Y0
        assert not (B.any(1) & (edge > 0)).any(), "something is built outside the village's edge, where it would be left off"
        write(os.path.join(OUT, "village" + (style and "_" + style)), plain if style else None)
        if os.environ.get("VILLAGE_DUMP"):
            import pickle
            pickle.dump(dict(B=B, P=list(PALETTE), H=H, edge=edge, kept=kept, seen=CLIMB[0], come=CLIMB[1], X0=X0, Y0=Y0, Z0=Z0), open(os.environ["VILLAGE_DUMP"] + (style or "cream") + ".pkl", "wb"))
        if len(sys.argv) > 1 and not style: preview(sys.argv[1])
        code = 0
    except BaseException:
        import traceback
        print(traceback.format_exc())
    sys.stdout = told
    os.write(1, log.getvalue().encode())
    os._exit(code)
for child in children: bad += os.waitpid(child, 0)[1] != 0
sys.exit(f"{bad} of the looks failed" if bad else 0)
