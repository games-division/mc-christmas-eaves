"""The ground of Santa's village (FROSTHEIM.md): the mountain, streets, ice wall and gates, one file for each chunk.

    uv run --with numpy --with scipy --with shapely python tools/build_village.py [preview.png]

This made the first, rough version. Once the owner has changed the village in the game and it's been saved with
/frostheim village save, the saved files are the village: running this again would undo that work.

Map coordinates are the ones in the plan: x east, z south, 0,0 in the middle of the square. y 0 is the top of the ground.
"""
import gzip, math, os, random, struct, sys
import numpy as np
from scipy import ndimage
from shapely import affinity, contains_xy, distance, points
from shapely.geometry import LineString, Point, Polygon, box
from shapely.ops import unary_union

OUT = os.path.join(os.path.dirname(__file__), "../src/main/resources/data/xmas/village")
TILES, N = 9, 19 * 16              # tiles each way from the middle one; blocks across
X0, Z0 = -152, -164                # the corner of the first tile, on the plan
Y0, HIGH = -8, 136                 # the lowest layer kept, and how many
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
def curve(pts, w):
    P, o = [pts[0]] + list(pts) + [pts[-1]], []
    for i in range(1, len(P) - 2):
        a, b, c, d = P[i - 1:i + 3]
        for k in range(12):
            t = k / 12
            o.append(tuple(.5 * (2 * b[j] + (c[j] - a[j]) * t + (2 * a[j] - 5 * b[j] + 4 * c[j] - d[j]) * t * t + (3 * b[j] - a[j] - 3 * c[j] + d[j]) * t ** 3) for j in (0, 1)))
    o.append(pts[-1])
    return LineString(o).buffer(w / 2) if w else LineString(o)


WALL = [(math.cos(math.radians(a)) * 101 * (1 + .035 * math.sin(a / 19)), 12 + math.sin(math.radians(a)) * 88 * (1 + .03 * math.cos(a / 13))) for a in range(-32, 213, 4)]
FOOT = [(-104, -36), (-88, -44), (-70, -40), (-52, -50), (-36, -56), (36, -56), (50, -46), (70, -42), (88, -46), (104, -36)]
wall = LineString(WALL)
inside = Polygon(WALL + FOOT).buffer(0)
MAIN = [([(4, 100), (12, 84), (-4, 68), (9, 50), (0, 26)], 7), ([(0, -18), (-9, -32), (5, -44), (0, -60)], 8),
        ([(-24, 6), (-42, 16), (-58, 6), (-76, 16), (-92, 4)], 5.5), ([(24, 4), (42, -6), (60, 6), (78, -2), (93, 8)], 5.5),
        ([(-76, 16), (-66, 36), (-72, 54), (-50, 62), (-32, 60), (-16, 74), (-3, 69)], 4.5), ([(4, 60), (26, 68), (40, 58), (56, 64), (68, 44), (60, 24), (60, 6)], 4.5),
        ([(22, -12), (36, -26), (54, -30), (58, -46)], 5.5)]
ALLEYS = [[(-42, 16), (-40, 32), (-24, 38), (-34, 48), (-32, 60)], [(-24, 38), (-10, 46), (7, 53)], [(52, 1), (50, 16), (29, 31), (40, 42), (40, 58)], [(29, 31), (16, 38), (6, 46)],
          [(60, 24), (50, 16)], [(-58, 6), (-52, -12), (-64, -26), (-52, -46)], [(-21, -12), (-36, -24), (-50, -30), (-62, -24)], [(-36, -24), (-22, -34), (-8, -34)],
          [(36, -26), (22, -36), (4, -42)], [(60, 6), (68, -14), (56, -30)], [(-76, 16), (-82, -10), (-64, -26)], [(78, -2), (84, -22), (66, -14)], [(-66, 36), (-52, 38), (-40, 32)],
          [(68, 44), (82, 30), (78, -2)], [(-50, 62), (-44, 78), (-20, 86), (-16, 74)], [(26, 68), (30, 84), (12, 84)], [(-72, 54), (-86, 34), (-76, 16)]]
SQUARE = Polygon([(-27, -4), (-20, -17), (-4, -20), (14, -18), (25, -9), (28, 6), (21, 21), (6, 27), (-14, 25), (-27, 17)]).buffer(6).buffer(-3)
FORECOURT = box(-40, -60, 40, -50)
# The cliff streets: three levels, joined by steps.
LEVELS = [(8, [(-58, -52), (-72, -58), (-90, -56), (-104, -64)]), (20, [(-46, -66), (-62, -72), (-80, -70), (-98, -80)]), (32, [(-44, -84), (-60, -88), (-76, -86), (-90, -96)])]
STEPS = [(0, 8, [(-50, -42), (-49, -50), (-58, -52)]), (8, 20, [(-104, -64), (-109, -73), (-98, -80)]), (20, 32, [(-46, -66), (-37, -75), (-44, -84)]), (8, 20, [(-72, -58), (-68, -65), (-62, -72)])]
# The gates: LEFT is the hinge of the left door, seen from outside (the south); the doors stand in the plane z GATE.
LEFT, GATE = -3, 101
RIGHT, BACK = LEFT + 13, GATE - 5

# ---------------------------------------------------------------- the lie of the land
city = within(inside) | (far(wall) <= 4)
MOUNTAIN = Polygon(FOOT + [(110, -36), (111, -70), (104, -98), (82, -120), (34, -130), (-36, -130), (-86, -122), (-106, -102), (-111, -72), (-110, -36)]).buffer(0)
hill = within(MOUNTAIN) & ~city
rise = np.clip(far(inside) / 34, 0, 1)
fall = np.clip((far(MOUNTAIN.exterior) + 13 * noise(34, 11) - 6) / 36, 0, 1)   # an uneven foot, not the outline's straight sides
fall = np.where(far(inside) < far(MOUNTAIN.exterior) + 1, 1, fall)
envelope = rise ** 0.8 * fall ** 0.8                       # multiplied, so there is no crease along the top
bump = lambda x, z, r, h: h * np.exp(-((gx - x) ** 2 + (gz - z) ** 2) / (2 * r * r))
wx, wz = noise(40, 5) * 9, noise(40, 6) * 9
warp = lambda a: ndimage.map_coordinates(a, [np.arange(N)[:, None] + wx, np.arange(N)[None, :] + wz], order=1, mode="nearest")
ridges = warp(1 - 2 * np.abs(noise(46, 7, 4)))
H = envelope * (40 + bump(2, -96, 20, 40) + bump(-34, -104, 17, 24) + bump(46, -98, 18, 28) + bump(76, -84, 16, 10) + 17 * ridges) + 2.2 * noise(9, 8) * np.minimum(1, envelope * 3)
# Ledges and cliffs, not a smooth slope: more in some places than others.
lift = 7 * noise(26, 41)
step_, part = np.divmod(np.maximum(H, 0) + lift + 10, 11)
ledge = 11 * (step_ + np.clip((part / 11 - .42) / .3, 0, 1)) - lift - 10
rocky = np.clip(.55 + 1.1 * noise(38, 43), 0, .95) * np.clip(H / 14, 0, 1)
H = H * (1 - rocky) + ledge * rocky + 1.6 * noise(5, 44, 1) * np.clip(H / 20, 0, 1)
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
    front = hill & (gz > at) & (gx > min(xs) - 14) & (gx < max(xs) + 6) & (ahead < 24)
    H = np.where(front, np.minimum(H, np.maximum(low, np.rint(level - 1 - ahead * .55 + 1.5 * noise(8, 40 + k)))).astype(int), H)
for level, line in LEVELS:
    plots = far(curve([(x, z - 4.6) for x, z in line], 0)) <= 5.6
    path = far(curve(line, 0)) <= 2.2
    H[plots | path] = level
    built |= plots | path
    street[path] = 5
for low, high, line in STEPS:
    c = curve(line, 0)
    on = (far(c) <= 1.6)
    along = np.array([[c.project(Point(a + .5, b + .5)) if o else 0 for a, b, o in zip(r, s, t)] for r, s, t in zip(gx, gz, on)])
    h2 = np.rint(2 * (low + (high - low) * np.clip((along - 2) / (c.length - 4), 0, 1))).astype(int)
    H[on] = (h2 // 2)[on]
    half[on] = (h2 % 2 == 1)[on]
    street[on] = 5
    built |= on
H[city & ~built] = 0

for (line, w) in MAIN: street[(far(curve(line, 0)) <= w / 2) & city & ~built] = 1
for line in ALLEYS: street[(far(curve(line, 0)) <= 1.6) & city & (street == 0) & ~built] = 2
ring = (far(wall) <= 8.5) & within(inside)
street[ring & (street == 0) & ~built] = 4
street[within(FORECOURT) & city & ~built] = 1
street[within(SQUARE)] = 3
yard = within(box(LEFT - 6, BACK - 10, RIGHT + 7, BACK + 1))   # room for the doors to swing
street[yard] = 1
road = (np.abs(gx + .5 - (LEFT + 7)) <= 4.5 + noise(7, 21)) & (gz >= GATE) & (gz <= GATE + 9)
street[road] = 6

footprint = city | (hill & (H > 0)) | built | within(box(LEFT - 20, GATE - 8, RIGHT + 21, GATE + 9))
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

# The skating pond.
pond = lambda k: affinity.scale(Point(-14, 9).buffer(1), 10 + k, 7.5 + k)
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
for line, w, gap in [(l, w, 12) for l, w in MAIN] + [(l, 3, 17) for l in ALLEYS]:
    c = curve(line, 0)
    side, t = 1, 5
    while t < c.length - 3:
        p, q = c.interpolate(t), c.interpolate(t + .5)
        d = math.dist((p.x, p.y), (q.x, q.y))
        x, z = (math.floor(p.x - side * (q.y - p.y) / d * (w / 2 + .4)), math.floor(p.y + side * (q.x - p.x) / d * (w / 2 + .4)))
        if city[x - X0, z - Z0] and not built[x - X0, z - Z0] and not yard[x - X0, z - Z0] and wall.distance(Point(x, z)) > 5 and all(math.dist((x, z), o) > 8 for o in posts) and street[x - X0, z - Z0] != 3:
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
outer = ~within(Polygon(WALL + [(-60, -40), (60, -40)]).buffer(0))
gatehouse = (gx >= LEFT - 12) & (gx <= RIGHT + 12)
for a, b in np.argwhere((off <= 3.3) & ~(gatehouse & (gz > 60))):
    x, z = a + X0, b + Z0
    fill(x, -3, z, x, TOP, z, ICE)
    if off[a, b] > 2.3:
        put(x, TOP + 1, z, ICE)
        if outer[a, b] and int(wall.project(Point(x + .5, z + .5)) // 2) % 2 == 0: put(x, TOP + 2, z, ICE)

along = wall.project(Point(LEFT + 7, GATE))
TOWERS = [p for p in (wall.interpolate(t) for t in [0] + [wall.length * k / 12 for k in range(1, 12)] + [wall.length]) if abs(wall.project(p) - along) > 28]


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
            for y in (7, 8, 17, 18): put(cx + ox * k, y, cz + oz * k, "air")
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
        z = math.floor(min((p for p in (wall.interpolate(t) for t in np.arange(0, wall.length, .5)) if p.y > 60), key=lambda p: abs(p.x - x)).y)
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
        if doorway(x, up): continue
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


# ---------------------------------------------------------------- files
class Bytes(bytes): pass
class Ints(list): pass
class Flag(int): pass


def tag(v): return 1 if isinstance(v, (bool, Flag)) else 3 if isinstance(v, int) else 7 if isinstance(v, Bytes) else 8 if isinstance(v, str) else 9 if isinstance(v, list) else 10


def pay(v):
    t = tag(v)
    if t == 1: return struct.pack(">b", v)
    if t == 3: return struct.pack(">i", v)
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
    from PIL import Image
    col_ = {"snow_block": (244, 248, 250), "stone": (125, 125, 128), "tuff": (100, 104, 98), "calcite": (222, 222, 218), "packed_ice": (150, 185, 240), "blue_ice": (110, 160, 240), "stone_bricks": (128, 122, 118), "cobblestone": (110, 108, 106),
            "andesite": (140, 138, 136), "polished_andesite": (165, 165, 165), "gravel": (135, 128, 124), "xmas:ice_bricks": (125, 180, 225), "lantern": (255, 190, 60), "xmas:sugar_block": (200, 50, 50), "spruce_fence": (90, 60, 35)}
    names = list(PALETTE); top = HIGH - 1 - np.argmax(B[:, ::-1, :] > 0, 1)
    im = np.zeros((N, N, 3))
    for a in range(N):
        for b in range(N):
            n = names[B[a, top[a, b], b]].split("[")[0].replace("minecraft:", "")
            im[b, a] = (185, 205, 200) if edge[a, b] else col_.get(n, (255, 0, 255))
    t = top.astype(float); shade = np.clip(1 + .07 * (t - np.roll(np.roll(t, 1, 0), 1, 1)), .45, 1.25)
    Image.fromarray(np.clip(im * np.where(edge > 0, 1, shade).T[..., None], 0, 255).astype(np.uint8)).resize((N * 4, N * 4), 0).save(path)


write()
if len(sys.argv) > 1: preview(sys.argv[1])
