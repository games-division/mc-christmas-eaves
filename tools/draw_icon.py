"""
Draw the XMAS mod icon: a lit Christmas tree with presents in the snow at dusk, Santa's sleigh crossing the moon.
A small voxel ray caster (perspective, shadows, ambient occlusion, glow); all original art, no game assets.
Usage: uv run --with pillow --with numpy python -I tools/draw_icon.py <out.png> [render size, default 1536]
Writes <out.png> at 1024 px and <out>-512.png (the size the mod ships).
"""
import sys
import numpy as np
from PIL import Image, ImageFilter

out = sys.argv[1]
R = int(sys.argv[2]) if len(sys.argv) > 2 else 1536
rnd = np.random.default_rng(25)

# ---------------------------------------------------------------- the scene, in voxels (x right, y up, z towards us)
NX, NY, NZ = 150, 120, 150
col = np.zeros((NX, NY, NZ, 3), np.float32)
solid = np.zeros((NX, NY, NZ), bool)
glow = np.zeros((NX, NY, NZ), np.float32)
lights = []  # (position, colour, strength)
CX = CZ = 75
G = 6  # the top of the snow


def box(x0, y0, z0, x1, y1, z1, colour, vary=0.06, emit=0.0):
    s = np.s_[x0:x1, y0:y1, z0:z1]
    shape = solid[s].shape
    n = 1 + rnd.choice([-1.0, -0.4, 0.0, 0.0, 0.5, 1.0], shape)[..., None] * vary
    col[s] = np.clip(np.array(colour, np.float32) / 255 * n, 0, 1)
    solid[s] = True
    glow[s] = emit


box(0, 0, 0, NX, G, NZ, (226, 238, 252), 0.035)
for _ in range(26):  # low drifts, so the snow isn't flat
    x, z, w, d = rnd.integers(0, 128), rnd.integers(0, 128), rnd.integers(8, 22), rnd.integers(8, 22)
    if abs(x + w / 2 - CX) > 34 or abs(z + d / 2 - CZ) > 34:
        box(x, G, z, x + w, G + 1, z + d, (236, 245, 255), 0.03)

# The pot and trunk.
box(CX - 8, G, CZ - 8, CX + 8, G + 9, CZ + 8, (150, 74, 46), 0.08)
box(CX - 9, G + 7, CZ - 9, CX + 9, G + 10, CZ + 9, (176, 90, 56), 0.07)
box(CX - 3, G + 9, CZ - 3, CX + 3, G + 17, CZ + 3, (92, 62, 38), 0.10)

# The tree: four skirts, each stepping in as it rises, with ragged hems and a dusting of snow.
GREENS = np.array([(28, 104, 52), (36, 122, 58), (46, 140, 66), (22, 88, 46), (62, 158, 76)]) / 255
SKIRTS = [(G + 13, 35, 14, 23), (G + 32, 28, 10, 20), (G + 48, 21, 6, 18), (G + 62, 14, 2, 17)]
hem = []
for base, r0, r1, height in SKIRTS:
    for i in range(height):
        r = int(round(r0 + (r1 - r0) * (i / (height - 1)) ** 0.85))
        r -= r % 2
        cut = r + max(2, r // 4)  # clipped corners: an octagon, rounder than a pyramid
        for x in range(-r, r):
            for z in range(-r, r):
                ax, az = abs(x + .5), abs(z + .5)
                if ax + az > cut + r * 0.35:
                    continue
                edge = max(ax, az) > r - 2 or ax + az > cut + r * 0.35 - 2
                if i < 3 and edge and ((x // 3 + z // 3) % 2 == 0) and i < 1 + (x // 3 * 7 + z // 3 * 5) % 3:
                    continue
                p = (CX + x, base + i, CZ + z)
                solid[p] = True
                c = GREENS[rnd.choice(5, p=[.27, .3, .2, .13, .1])]
                col[p] = c * (0.80 + 0.32 * i / height)
    hem.append((base, r0, r1, height))
# Snow lying in clumps on the ledges the tree leaves open to the sky.
for x in range(CX - 36, CX + 36):
    for z in range(CZ - 36, CZ + 36):
        ys = np.nonzero(solid[x, G + 13:, z])[0]
        if len(ys):
            y = G + 13 + ys[-1]
            a = np.arctan2(z - CZ, x - CX)
            if np.sin(a * 5 + y * .21) + .7 * np.sin(a * 11 - y * .13) > 0.35:
                for yy_ in (y - 1, y, y + 1):
                    solid[x, yy_, z] = True
                    col[x, yy_, z] = (0.90, 0.95, 1.0)


def surface(base, r0, r1, height, i, angle):
    """Where the skirt's surface is at a height and angle: walk in from outside until something is hit."""
    dx, dz = np.cos(angle), np.sin(angle)
    y = base + i
    for t in np.arange(48, 0, -0.5):
        x, z = int(CX + dx * t), int(CZ + dz * t)
        if solid[x, y, z]:
            return x, y, z, dx, dz
    return CX, y, CZ, dx, dz


RED, GOLD, BLUE, PINK, LIME, ORANGE = (255, 62, 52), (255, 206, 74), (70, 160, 255), (255, 104, 196), (140, 240, 84), (255, 146, 40)
# String lights: a rope winding down each skirt, one glowing bulb every so often.
k = 0
for s, (base, r0, r1, height) in enumerate(hem):
    count = [15, 12, 9, 6][s]
    for j in range(count):
        a = 2 * np.pi * (j + 0.3 * s) / count + 0.2
        i = int(height * (0.38 + 0.16 * np.sin(a * 2 + s)))
        x, y, z, dx, dz = surface(base, r0, r1, height, i, a)
        x, z = int(round(x + dx)), int(round(z + dz))
        c = [RED, GOLD, BLUE, LIME, PINK, ORANGE][k % 6]
        k += 1
        box(x - 1, y, z - 1, x + 2, y + 3, z + 2, c, 0, 1.0)
        lights.append(((x + dx * 4, y + 1, z + dz * 4), c, 42))
# Baubles under each hem: chunky round balls with a gold cap.
for s, (base, r0, r1, height) in enumerate(hem[:3]):
    count = [10, 8, 6][s]
    for j in range(count):
        a = 2 * np.pi * (j + 0.5 * (s % 2)) / count + 0.46
        x, y, z, dx, dz = surface(base, r0, r1, height, 4, a)
        x, z, y = int(round(x + dx * 2)), int(round(z + dz * 2)), base + 1
        c = [(214, 32, 40), (244, 184, 48), (52, 116, 226), (190, 62, 200)][(j + s) % 4]
        for u in range(-3, 4):
            for v in range(-3, 4):
                for w in range(-3, 4):
                    if u * u + v * v + w * w <= 10.5:
                        solid[x + u, y + v, z + w] = True
                        glow[x + u, y + v, z + w] = 0.10
                        col[x + u, y + v, z + w] = np.array(c) / 255
        for u, v, w in ((-1, 2, 2), (-1, 1, 2), (-2, 1, 2)):  # a shine
            if solid[x + u, y + v, z + w]:
                col[x + u, y + v, z + w] = np.array(c) / 255 * .35 + .65
        box(x - 1, y + 3, z - 1, x + 2, y + 5, z + 2, (250, 206, 92), 0.03)

# The star, facing us and glowing.
STAR = ["......#......", "......#......", ".....###.....", ".....###.....", "#############", ".###########.", "..#########..",
        "...#######...", "...#######...", "..####.####..", "..###...###..", ".##.......##."]
top = hem[3][0] + hem[3][3]
for r, row in enumerate(STAR):
    for c, ch in enumerate(row):
        if ch == "#":
            y = top + 11 - r + 0
            mid = abs(c - 6) + abs(r - 6) < 5
            box(CX - 7 + c, y, CZ - 2, CX - 6 + c, y + 1, CZ + 2, (255, 244, 170) if mid else (255, 208, 66), 0, 1.0)
lights.append(((CX, top + 6, CZ + 8), (255, 206, 100), 240))


def present(x, z, w, h, paper, ribbon):
    box(x, G, z, x + w, G + h, z + w, paper, 0.06)
    lid = tuple(min(255, int(v * 1.14 + 8)) for v in paper)
    box(x - 1, G + h - 4, z - 1, x + w + 1, G + h, z + w + 1, lid, 0.05)
    m, t = w // 2, max(2, w // 7)
    for a, b in ((m - t // 2 - t % 2, m + t // 2 + 1),):
        box(x + a, G, z + w, x + b, G + h - 4, z + w + 1, ribbon, 0.04)
        box(x + w, G, z + a, x + w + 1, G + h - 4, z + b, ribbon, 0.04)
        box(x + a, G + h - 4, z - 2, x + b, G + h + 1, z + w + 2, ribbon, 0.04)
        box(x - 2, G + h - 4, z + a, x + w + 2, G + h + 1, z + b, ribbon, 0.04)
    cx, cz, y = x + m, z + m, G + h + 1  # a two-looped bow
    q = max(4, w // 4)
    for sgn in (-1, 1):
        for i in range(1, q + 2):
            rise = int(round(q * 0.75 * np.sin(np.pi * min(1, i / (q + 1)) * .8)))
            xx = cx + sgn * i
            box(xx, y, cz - 2, xx + 1, y + 1 + rise, cz + 2, ribbon, 0.05)
            if 1 < i < q and rise > 2:
                box(xx, y + 1, cz + 1, xx + 1, y + rise, cz + 2, tuple(int(v * .55) for v in ribbon), 0.03)
    box(cx - 1, y, cz - 2, cx + 2, y + 3, cz + 3, tuple(min(255, int(v * 1.1)) for v in ribbon), 0.03)


present(37, 100, 23, 20, (206, 32, 40), (255, 206, 70))
present(93, 99, 20, 16, (40, 104, 214), (244, 246, 252))
present(67, 113, 14, 10, (52, 168, 70), (226, 40, 48))

# ---------------------------------------------------------------- the camera
eye = np.array([92.0, 47.0, 262.0])
look = np.array([76.0, 44.5, 75.0])
f = look - eye; f /= np.linalg.norm(f)
right = np.cross(f, [0, 1, 0]); right /= np.linalg.norm(right)
up = np.cross(right, f)
FOV = 0.318
u = (np.arange(R) + .5) / R * 2 - 1
U, V = np.meshgrid(u, -u)
D = (f + FOV * (U[..., None] * right + V[..., None] * up)).reshape(-1, 3)
D /= np.linalg.norm(D, axis=1, keepdims=True)
dims = np.array([NX, NY, NZ])


def cast(O, D, limit):
    """Walk each ray through the grid; returns the voxel hit (or -1), the axis crossed last and the distance."""
    n = len(D)
    D = np.where(np.abs(D) < 1e-9, 1e-9, D)
    t0, t1 = (0 - O) / D, (dims - O) / D
    near, far = np.minimum(t0, t1), np.maximum(t0, t1)
    tn, tf = np.maximum(near.max(1), 0), far.min(1)
    hit = np.full((n, 3), -1, np.int16); axis = near.argmax(1).astype(np.int8); dist = np.zeros(n, np.float32)
    idx = np.nonzero(tn < tf)[0]
    P = O[idx] + D[idx] * (tn[idx, None] + 1e-4)
    d = D[idx]; step = np.sign(d).astype(int)
    c = np.clip(np.floor(P).astype(int), 0, dims - 1)
    tm = (c + (step > 0) - O[idx]) / d
    td = np.abs(1 / d); ax = axis[idx].astype(int); t = tn[idx].copy()
    for _ in range(limit):
        if not len(idx):
            break
        s = solid[c[:, 0], c[:, 1], c[:, 2]]
        if s.any():
            h = idx[s]; hit[h] = c[s]; axis[h] = ax[s]; dist[h] = t[s]
        keep = ~s
        idx, c, tm, td, step, ax = idx[keep], c[keep], tm[keep], td[keep], step[keep], ax[keep]
        ax = tm.argmin(1); r = np.arange(len(idx)); t = tm[r, ax]
        c[r, ax] += step[r, ax]; tm[r, ax] += td[r, ax]
        ok = ((c >= 0) & (c < dims)).all(1)
        idx, c, tm, td, step, ax, t = idx[ok], c[ok], tm[ok], td[ok], step[ok], ax[ok], t[ok]
    return hit, axis, dist


O = np.broadcast_to(eye, D.shape)
hit, axis, dist = cast(O, D, 420)
H = np.nonzero(hit[:, 0] >= 0)[0]
c, ax = hit[H].astype(int), axis[H].astype(int)
N = np.zeros((len(H), 3)); N[np.arange(len(H)), ax] = -np.sign(D[H, ax])
P = eye + D[H] * dist[H, None]

# Ambient occlusion from a blurred copy of the grid, moonlight with shadows, and the glow of every bulb.
occ = solid.astype(np.float32)
for r in (1, 2, 3):
    for a in range(3):
        occ = (np.roll(occ, r, a) + occ + np.roll(occ, -r, a)) / 3
q = np.clip((P + N * 2.5).astype(int), 0, dims - 1)
ao = np.clip(1.22 - occ[q[:, 0], q[:, 1], q[:, 2]] * 1.35, 0.25, 1)
moon = np.array([-0.50, 0.62, 0.60]); moon /= np.linalg.norm(moon)
facing = np.clip(N @ moon, 0, None)
sh, _, _ = cast(P + N * 0.02, np.broadcast_to(moon, P.shape).copy(), 260)
lit = facing * (sh[:, 0] < 0)
base = col[c[:, 0], c[:, 1], c[:, 2]] ** 2.2
em = glow[c[:, 0], c[:, 1], c[:, 2]]
light = np.array([0.30, 0.36, 0.58]) * ao[:, None] * (0.72 + 0.28 * N[:, 1:2]) + np.array([1.25, 1.12, 0.98]) * lit[:, None]
for p, k_, power in lights:
    v = np.array(p) - P
    d2 = (v * v).sum(1)
    lam = np.clip((v * N).sum(1) / np.sqrt(d2 + 1e-6), 0, 1) * .8 + .2
    light += (np.array(k_) / 255) ** 2.2 * (power * lam / (d2 + 22) * .55 * ao)[:, None]
rgb = base * light * (1 - em[:, None]) + base * em[:, None] * 1.9

# ---------------------------------------------------------------- the sky: dusk, moon, sleigh, far pines, stars
CELL = 128  # background pixels: chunky, like the blocks
g = (np.arange(CELL) + .5) / CELL
stops = [(0.0, (15, 20, 62)), (0.35, (38, 42, 112)), (0.60, (110, 66, 142)), (0.76, (232, 120, 104)), (1.0, (255, 190, 110))]
sky = np.zeros((CELL, CELL, 3))
for ch in range(3):
    sky[..., ch] = np.interp(np.floor(g * 40) / 40, [s for s, _ in stops], [v[ch] for _, v in stops])[:, None]
for _ in range(70):
    x, y = rnd.integers(0, CELL), rnd.integers(0, 62)
    sky[y, x] = sky[y, x] * .3 + np.array([235, 240, 255]) * .7
yy, xx = np.mgrid[0:CELL, 0:CELL]
MX, MY, MR = 98, 27, 19
d = np.hypot(xx + .5 - MX, yy + .5 - MY)
halo = np.clip(1 - (d - MR) / 24, 0, 1)[..., None] ** 2 * .45
sky = sky * (1 - halo) + np.array([255, 236, 190]) * halo
disc = d < MR
sky[disc] = (255, 243, 208)
for mx, my, mr in ((90, 20, 3.6), (106, 36, 4.4), (108, 17, 2.4), (92, 37, 2.6)):
    sky[(np.hypot(xx + .5 - mx, yy + .5 - my) < mr) & disc] = (240, 220, 176)
SLEIGH = [  # flying left: two reindeer, the reins, Santa in his sleigh
    "..#.#...........#.#.....................",
    "...##............##...........##........",
    "..###...........###..........####.......",
    ".####..........####...........###....##.",
    "...##............##..........#####..###.",
    "...#########......#########.######.####.",
    "...##########################.#########.",
    "...#######.#......#######..############.",
    "..##...##........##...##...###########..",
    ".#.#..#.#.......#.#..#.#....#########...",
    "#...#.#..#.....#...#.#..#.#..#.....#....",
    "...........................############.",
]
for r, row in enumerate(SLEIGH):
    for i, ch in enumerate(row):
        x, y = 76 + i, 21 + r
        if ch == "#" and x < CELL:
            sky[y, x] = (42, 26, 52)
for shade, seed, lo, hi, foot in (((92, 62, 128), 3, 20, 34, 98), ((46, 44, 92), 8, 24, 42, 106)):  # two rows of far pines
    r2 = np.random.default_rng(seed)
    x = -4
    while x < CELL + 6:
        h = int(r2.integers(lo, hi)); w = h * .30
        for y in range(foot - h, CELL):
            t = (y - (foot - h)) / h
            half = w * (0.35 + 0.65 * ((t * 4) % 1)) * min(1, .25 + t)
            a, b = int(max(0, x - half)), int(min(CELL, x + half + 1))
            if b > a:
                sky[y, a:b] = shade
                if (t * 4) % 1 < .16 and t < 1:
                    sky[y, a:b] = np.array(shade) * .55 + np.array([200, 214, 250]) * .45
        x += int(r2.integers(8, 13))
bg = np.array(Image.fromarray(sky.clip(0, 255).astype(np.uint8)).resize((R, R), Image.NEAREST), np.float64) / 255

img = (bg ** 2.2).reshape(-1, 3)
fade = np.clip((dist[H] - 215) / 50, 0, 1)[:, None] * (c[:, 1] < G + 2)[:, None]  # the snow melts into the dusk far off
img[H] = rgb * (1 - fade * .55) + np.array([0.42, 0.22, 0.34]) * fade * .55
mask = np.zeros(R * R, bool); mask[H[c[:, 1] >= G + 1]] = True
img, mask = img.reshape(R, R, 3), mask.reshape(R, R)


def blur(a, r):
    q = R // 4
    small = a.reshape(q, 4, q, 4, 3).mean((1, 3))
    sigma = r * R / 4096
    n = int(sigma * 3) + 1
    k = np.exp(-np.arange(-n, n + 1) ** 2 / (2 * sigma ** 2)); k /= k.sum()
    for axis_ in (0, 1):
        small = np.apply_along_axis(np.convolve, axis_, small, k, "same")
    chans = [Image.fromarray(small[..., i].astype(np.float32)).resize((R, R), Image.BICUBIC) for i in range(3)]
    return np.stack([np.asarray(x) for x in chans], -1)


# Glow round everything bright, and a warm rim round the tree and presents (as on the other mods' icons).
bright = np.zeros((R * R, 3)); bright[H] = (base * (em > .5)[:, None]) * 1.6
bright = bright.reshape(R, R, 3)
img = img + blur(bright, 14) * .75 + blur(bright, 50) * .75
m = Image.fromarray((mask * 255).astype(np.uint8))
w = max(3, R // 340 | 1)
rim = np.asarray(m.filter(ImageFilter.MaxFilter(w)), float) / 255 * ~mask
img += blur(np.repeat(rim[..., None], 3, 2) * np.array([1.0, .62, .18]), 8) * 1.3
img = img * (1 - rim[..., None] * .8) + np.array([1.0, .68, .22]) * rim[..., None] * .8

# Snowflakes: square, a few large and near.
px = R // CELL
for _ in range(64):
    s = int(rnd.choice([px // 2, px, px, px * 3 // 2])); x, y = rnd.integers(0, R - s, 2)
    a = .85 if s >= px else .6
    if mask[y:y + s, x:x + s].any() or np.hypot((x + s / 2) / px - MX, (y + s / 2) / px - MY) < MR + 3:
        continue
    img[y:y + s, x:x + s] = img[y:y + s, x:x + s] * (1 - a) + np.array([.92, .96, 1.0]) * a

img = np.where(img > .7, .7 + (1 - np.exp(-(img - .7) / .45)) * .3, img)  # soft highlights instead of clipping
im = Image.fromarray((np.clip(img, 0, 1) ** (1 / 2.2) * 255 + .5).astype(np.uint8))
im.resize((1024, 1024), Image.LANCZOS).save(out)
im.resize((512, 512), Image.LANCZOS).save(out.replace(".png", "-512.png"))
print("drawn", out)
