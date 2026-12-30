"""The ground of Santa's village (FROSTHEIM.md): the mountain, streets, ice wall and gates, one file for each chunk.

    uv run --with numpy --with scipy --with shapely python tools/build_village.py [preview.png]

This makes the rough version, then puts back what the owner has changed by building in the game (village_owner.json). To take in
a new save from /frostheim village save, run village_owner.py on it before changing anything here.

Map coordinates are the ones in the plan: x east, z south, 0,0 in the middle of the square. y 0 is the top of the ground.
"""
import gzip, math, os, random, struct, sys
import numpy as np
from scipy import ndimage
from shapely import affinity, contains_xy, distance, points
from shapely.geometry import LineString, Point, Polygon, box
from shapely.ops import unary_union

OUT = os.path.join(os.path.dirname(__file__), "../src/main/resources/data/xmas/village")
TILES, N = 12, 25 * 16             # tiles each way from the middle one; blocks across
X0, Z0 = -200, -212                # the corner of the first tile, on the plan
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


def put(x, y, z, name, nbt=None):
    p = (x - X0, y - Y0, z - Z0)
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
    r, out, amp = np.random.default_rng(seed), np.zeros((N, N)), 1.0
    for o in range(octaves):
        n = int(N * 2 ** o / scale) + 4
        big = ndimage.zoom(r.uniform(-1, 1, (n, n)), scale / 2 ** o, order=3)
        out += amp * big[:N, :N]
        amp /= 2
    return out / 1.75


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


WALL = [(math.cos(math.radians(a)) * 101 * (1 + .035 * math.sin(a / 19)), 12 + math.sin(math.radians(a)) * 88 * (1 + .03 * math.cos(a / 13))) for a in range(-14, 197, 4)]
# Where the wall goes on into the rock: on the right straight in, on the left round the lowest cliff street first.
TO_ROCK = [(101, -26), (103, -42), (103, -56), (101, -68)], [(-102, -26), (-110, -42), (-117, -56), (-120, -70), (-119, -83), (-113, -93)]
FOOT = [(-107, -36), (-88, -44), (-70, -40), (-52, -50), (-36, -56), (36, -56), (50, -46), (70, -42), (88, -46), (102.5, -36)]
WALL, FOOT, TO_ROCK = big(WALL), big(FOOT), [big(q) for q in TO_ROCK]
core = LineString(WALL)             # round the town
wall = LineString(TO_ROCK[0][::-1] + WALL + TO_ROCK[1])
inside = Polygon(WALL + FOOT).buffer(0)
MAIN = [([(4, 100), (12, 84), (-4, 68), (9, 50), (0, 26)], 9), ([(0, -18), (-9, -32), (5, -44), (0, -60)], 9),
        ([(-24, 6), (-42, 16), (-58, 6), (-76, 16), (-92, 4)], 7), ([(24, 4), (42, -6), (60, 6), (78, -2), (93, 8)], 7),
        ([(-76, 16), (-66, 36), (-72, 54), (-50, 62), (-32, 60), (-16, 74), (-3, 69)], 6), ([(4, 60), (26, 68), (40, 58), (56, 64), (68, 44), (60, 24), (60, 6)], 6),
        ([(22, -12), (36, -26), (54, -30), (58, -46)], 7)]
MAIN = [(big(l), w) for l, w in MAIN]
ALLEYS = [[(-42, 16), (-40, 32), (-24, 38), (-34, 48), (-32, 60)], [(-24, 38), (-10, 46), (7, 53)], [(52, 1), (50, 16), (29, 31), (40, 42), (40, 58)], [(29, 31), (16, 38), (6, 46)],
          [(60, 24), (50, 16)], [(-58, 6), (-52, -12), (-64, -26), (-52, -46)], [(-21, -12), (-36, -24), (-50, -30), (-62, -24)], [(-36, -24), (-22, -34), (-8, -34)],
          [(36, -26), (22, -36), (4, -42)], [(60, 6), (68, -14), (56, -30)], [(-76, 16), (-82, -10), (-64, -26)], [(78, -2), (84, -22), (66, -14)], [(-66, 36), (-52, 38), (-40, 32)],
          [(68, 44), (82, 30), (78, -2)], [(-50, 62), (-44, 78), (-20, 86), (-16, 74)], [(26, 68), (30, 84), (12, 84)], [(-72, 54), (-86, 34), (-76, 16)]]
ALLEYS = [big(l) for l in ALLEYS]
ALLEY = 2.5                         # half as wide as an alley
SQUARE = Polygon([(-27, -4), (-20, -17), (-4, -20), (14, -18), (25, -9), (28, 6), (21, 21), (6, 27), (-14, 25), (-27, 17)]).buffer(6).buffer(-3)
SQUARE = affinity.scale(SQUARE, 1.12, 1.12, origin=(0, 3))      # this grows less, so the plots round it grow more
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
MOUNTAIN = Polygon(FOOT + big([(110, -36), (111, -70), (104, -98), (82, -120), (34, -130), (-36, -130), (-90, -124), (-122, -108), (-127, -80), (-124, -56), (-114, -38)])).buffer(0)
hill = within(MOUNTAIN) & ~city
rise = np.clip(far(inside) / (34 * K), 0, 1)
fall = np.clip((far(MOUNTAIN.exterior) + 13 * noise(34, 11) - 6) / 42, 0, 1)   # an uneven foot, not the outline's straight sides
fall = np.where(far(inside) < far(MOUNTAIN.exterior) + 1, 1, fall)
envelope = rise ** 0.8 * fall ** 0.8                       # multiplied, so there is no crease along the top
bump = lambda x, z, r, h: h * np.exp(-((gx - x * K) ** 2 + (gz - z * K) ** 2) / (2 * r * r * K * K))
wx, wz = noise(40, 5) * 9, noise(40, 6) * 9
warp = lambda a: ndimage.map_coordinates(a, [np.arange(N)[:, None] + wx, np.arange(N)[None, :] + wz], order=1, mode="nearest")
ridges = warp(1 - 2 * np.abs(noise(46, 7, 4)))
H = 1.15 * envelope * (40 + bump(2, -96, 20, 40) + bump(-34, -104, 17, 24) + bump(46, -98, 18, 28) + bump(76, -84, 16, 10) + 17 * ridges) + 2.2 * noise(9, 8) * np.minimum(1, envelope * 3)
# Ledges and cliffs, not a smooth slope: more in some places than others.
lift = 7 * noise(26, 41)
step_, part = np.divmod(np.maximum(H, 0) + lift + 10, 11)
ledge = 11 * (step_ + np.clip((part / 11 - .42) / .3, 0, 1)) - lift - 10
rocky = np.clip(.75 + 1.1 * noise(38, 43), .3, .95) * np.clip(H / 14, 0, 1)
H = H * (1 - rocky) + ledge * rocky + 1.6 * noise(5, 44, 1) * np.clip(H / 20, 0, 1)
# Outside the wall the rock starts with a sheer face, so nobody strolls round the end of it.
behind = hill & ~within(Polygon(wall.coords).buffer(0))
H = H + np.where(behind & (H > 2), 16 * np.clip(1 - (H - 20) / 40, 0, 1), 0)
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
yard_, barn_ = box(55, -70, 114, -54), box(60, -91, 92, -69)     # the sleigh barn: open in front, the rock sloping up from its roof
H = np.where(hill & (gz > -92), np.minimum(H, np.rint(1.1 * far(yard_) + 1.5 * noise(7, 51) * (far(yard_) > 3))), H)
H = np.where(hill, np.minimum(H, np.rint(17 + 1.7 * far(barn_) + 3 * noise(8, 52) + 9 * noise(19, 53) * (far(barn_) > 4))), H)
H = np.maximum(H, 0).astype(int)
for q in TO_ROCK:                    # a crag where each end of the wall goes in, too steep to climb
    d = far(Point(q[-1])) + 3 * noise(9, 47)
    H = np.where(hill & (d < 24), np.maximum(H, np.rint(25 - 2.2 * np.maximum(0, d - 9))), H).astype(int)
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
                put(x, y, z, "tuff" if v < 4 else "calcite" if v < 5.2 else "packed_ice" if rough[a, b] > .52 else "stone")
            if near[a, b] <= 3 or near[a, b] <= 5 and rough[a, b] > -.05:
                for y in range(max(Y0, lowest[a, b] if near[a, b] <= 3 else h - 1), h + 1): put(x, y, z, "snow_block")
        s = street[a, b]
        put(x, h, z, rnd.choice(PAVING[s])) if s else put(x, h, z, "snow_block") if not hill[a, b] or built[a, b] else None
        if half[a, b]: put(x, h + 1, z, "stone_brick_slab[type=bottom,waterlogged=false]")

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
for k in range(12):
    p = SQUARE.exterior.interpolate(k / 12, normalized=True)
    x, z = math.floor(p.x * .95), math.floor((p.y - 3) * .95 + 3)
    if all(math.dist((x, z), o) > 6 for o in posts): posts.append((x, z)); lamp(x, z)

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


class Flag(int):
    """Saved as a byte."""


village_workshop.build(globals())

import village_houses
village_houses.build(globals())

# ---------------------------------------------------------------- the ice, not all alike
def cloud(scale, seed):
    r = np.random.default_rng(seed)
    big_ = ndimage.zoom(r.uniform(-1, 1, (N // scale + 3, HIGH // scale + 3, N // scale + 3)).astype(np.float32), scale, order=1)
    return big_[:N, :HIGH, :N]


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

# ---------------------------------------------------------------- checks
village_workshop.check(globals())
village_houses.check(globals())
top = HIGH - 1 - np.argmax(B[:, ::-1, :] > 0, 1) + Y0
assert not (B.any(1) & (edge > 0)).any(), "something is built outside the village's edge, where it would be left off"
seen = np.zeros((N, N), bool); todo = [tuple(q) for q in np.argwhere(edge == 1)]   # can you walk in from outside, except by climbing the mountain?
for q in todo: seen[q] = True
high = np.where(edge > 0, 0, top)
while todo:
    a, b = todo.pop()
    for c, d in ((a + 1, b), (a - 1, b), (a, b + 1), (a, b - 1)):
        if 0 <= c < N and 0 <= d < N and not seen[c, d] and edge[c, d] < BLEND and high[c, d] <= min(high[a, b] + 1, 30): seen[c, d] = True; todo.append((c, d))
ways = seen & ((street > 0) & (street != 6) | house) & (gz < GATE - 2)
print("ways in round the wall:", int(ways.sum()), [(int(a) + X0, int(b) + Z0, int(high[a, b])) for a, b in np.argwhere(ways)[:6]])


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


def write():
    os.makedirs(OUT, exist_ok=True)
    names = list(PALETTE); total = 0
    for i in range(TILES * 2 + 1):
        for j in range(TILES * 2 + 1):
            e = edge[i * 16:i * 16 + 16, j * 16:j * 16 + 16]
            path = os.path.join(OUT, f"{i - TILES}_{j - TILES}.nbt")
            if e.min() > BLEND:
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


write()
if len(sys.argv) > 1: preview(sys.argv[1])
