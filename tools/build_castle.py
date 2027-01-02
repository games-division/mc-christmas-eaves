"""The frozen castles of Frostheim (FROSTHEIM.md): two designs, one file for each chunk.

    uv run --with numpy --with scipy --with pillow python tools/build_castle.py [folder for the finished blocks]

A castle climbs a mountainside in three steps: a walled court behind the gatehouse, ten blocks up a great hall, and ten above that
the keep, with a tower for a Freeze on each side of it. Held by winter piglins, each at a post of their own; the keep has a spawner.
x is east and z south of the middle, with the gate to the south; y 0 is the top of the ground there. They go where Hamlets.java finds a
slope like this one: rises() is the same in both.
"""
import math, os, random, sys
import numpy as np
from scipy import ndimage

from build_hamlet import write
from village_houses import slab, stairs, trapdoor
from village_nbt import filled

TILES, N, X0, Z0, Y0, HIGH = 5, 11 * 16, -88, -88, -8, 104
L0, L1, L2 = 0, 10, 20             # the court, the hall and the keep: the tops of their floors
GUARD, BOWMAN, CAPTAIN, FREEZE = range(4)
IB, CRACK, SNOWY, FACE, SMOOTH = "xmas:ice_bricks", "xmas:cracked_ice_bricks", "xmas:snowy_ice_bricks", "xmas:chiseled_ice_bricks", "xmas:polished_ice"
SOUL = "soul_lantern[hanging=false,waterlogged=false]"
HUNG = "soul_lantern[hanging=true,waterlogged=false]"
CHAIN = "iron_chain[axis=y,waterlogged=false]"
FIRE = "soul_campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"
SLATE = "deepslate_tile"
DESIGNS = [("castle_1", 41, False), ("castle_2", 67, True)]     # folder, seed, and whether it's all spires and round towers
STEP = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}
BACK = {"south": "north", "north": "south", "east": "west", "west": "east"}


def rises(z): return 20 * np.clip((14 - z) / 52.0, 0, 1)         # as in Hamlets.java


def barrel(facing="up"): return f"barrel[facing={facing},open=false]"
def chest(facing): return f"chest[facing={facing},type=single,waterlogged=false]"
def loot(kind, what): return {"id": f"minecraft:{kind}", "LootTable": f"xmas:chests/{what}"}
def ladder(facing): return f"ladder[facing={facing},waterlogged=false]"
def bars(ns): return "iron_bars[east=%s,north=%s,south=%s,waterlogged=false,west=%s]" % (("false", "true", "true", "false") if ns else ("true", "false", "false", "true"))


class Castle:
    def __init__(self, folder, seed, spires):
        self.rnd, self.spires, self.seed = random.Random(seed), spires, seed
        self.B = np.zeros((N, HIGH, N), np.uint16)
        self.PALETTE, self.ENTITIES, self.posts = {"minecraft:air": 0}, {}, []
        gx, gz = np.meshgrid(np.arange(N) + X0, np.arange(N) + Z0, indexing="ij")
        turn = np.arctan2(gz, gx)
        reach = (np.abs(gx) / 58) ** 4 + (np.abs(gz) / 61) ** 4
        self.kept = reach < 1 + .10 * np.sin(turn * 5 + seed) + .06 * np.sin(turn * 11 - seed)
        self.edge = np.where(self.kept, 0, np.minimum(255, np.ceil(ndimage.distance_transform_edt(~self.kept)))).astype(np.uint8)
        self.rim = np.round(rises(gz)).astype(np.uint8)

    # ---------------------------------------------------------------- putting blocks down

    def st(self, n): return self.PALETTE.setdefault(n if ":" in n else "minecraft:" + n, len(self.PALETTE))

    def put(self, x, y, z, n, nbt=None):
        p = (int(x) - X0, int(y) - Y0, int(z) - Z0)
        if nbt is None and n in ("xmas:set_down_mug", "xmas:plate"): 
            nbt = filled(n, int(x) * 7 + int(z) * 3 + int(y))
            if "mug" in n: nbt["Items"][0]["id"] = "xmas:hot_chocolate"     # no Santa's face in here
        self.B[p] = self.st(n); self.ENTITIES.pop(p, None)
        if nbt is not None: self.ENTITIES[p] = nbt

    def get(self, x, y, z): return self.B[x - X0, y - Y0, z - Z0]

    def box(self, x0, y0, z0, x1, y1, z1, name):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1): self.put(x, y, z, name(x, y, z) if callable(name) else name)

    def brick(self, x=0, y=0, z=0):
        r = self.rnd.random()
        return CRACK if r < .13 else SNOWY if r < .24 else "packed_ice" if r < .29 else IB

    def floor(self, x, y, z):
        return "packed_ice" if (x + z) % 6 == 0 and self.rnd.random() < .6 else SMOOTH if self.rnd.random() < .85 else IB

    def flags(self, x, y, z): return self.rnd.choice([SMOOTH] * 4 + [IB, IB, CRACK, "snow_block", "packed_ice"])

    def post(self, x, y, z, yaw, kind): self.posts.append((x, y, z, yaw, kind))

    def light(self, x, y, z, drop=2):
        """Hung from a ceiling at y, or on a longer chain."""
        for k in range(drop): self.put(x, y - 1 - k, z, CHAIN)
        self.put(x, y - 1 - drop, z, "sea_lantern")
        for f, (a, b) in STEP.items(): self.put(x + a, y - 1 - drop, z + b, trapdoor("spruce", f))

    def banner(self, x, y, z, facing, colour="blue"):
        # a white point on a field, with a border: no crosses (owner)
        self.put(x, y, z, f"{colour}_wall_banner[facing={facing}]", {"id": "minecraft:banner", "patterns": [
            {"pattern": "minecraft:gradient_up", "color": "light_blue"}, {"pattern": "minecraft:triangles_top", "color": "white"}, {"pattern": "minecraft:rhombus", "color": "white"}, {"pattern": "minecraft:border", "color": "black"}]})

    def brazier(self, x, y, z):
        self.put(x, y, z, FACE); self.put(x, y + 1, z, FIRE)

    def merlons(self, cells, y):
        """Teeth on the outside edge of a wall or a tower: cells in order round it."""
        for k, (x, z) in enumerate(cells):
            self.put(x, y, z, self.brick())
            if k % 4 < 2: self.put(x, y + 1, z, self.brick())
            elif k % 4 == 2: self.put(x, y + 1, z, slab("xmas:ice_brick"))

    def flight(self, x0, x1, y, z, rise, kind="xmas:ice_brick"):
        """Steps going up northwards: the first at height y, z. Solid beneath."""
        for i in range(rise):
            for x in range(x0, x1 + 1):
                for u in range(y - 1, y + i): self.put(x, u, z - i, self.brick())
                self.put(x, y + i, z - i, stairs(kind, "north"))
                for u in range(1, 4): self.put(x, y + i + u, z - i, "air")

    # ---------------------------------------------------------------- the ground it stands on

    def ground(self):
        rock = ndimage.gaussian_filter(np.random.default_rng(self.seed).random((N, N)), 2.5); rock = (rock - rock.mean()) / rock.std()
        inside = ndimage.distance_transform_edt(self.kept)
        for a, b in np.argwhere(self.kept):
            x, z = a + X0, b + Z0
            h = round(float(rises(z)) + rock[a, b] * 1.3 * min(1, inside[a, b] / 8))
            if abs(x) < 6 and z > 45: h = 0                         # the way up to the gate
            self.B[a, :h - Y0 - 2, b] = self.st("stone")
            self.B[a, h - Y0 - 2:h - Y0 + 1, b] = self.st("packed_ice" if rock[a, b] > 1.1 else "snow_block")
        self.top = lambda x, z: int(np.flatnonzero(self.B[x - X0, :, z - Z0])[-1]) + Y0

    def crag(self, x, z, r, tall):
        """A spike of ice, leaning a little."""
        rnd = self.rnd; lx, lz = rnd.uniform(-.15, .15), rnd.uniform(-.15, .15); y0 = self.top(x, z) - 2
        for y in range(tall):
            w = r * (1 - y / tall) ** .8
            for a in range(-4, 5):
                for b in range(-4, 5):
                    px, pz = x + a + round(lx * y), z + b + round(lz * y)
                    if math.hypot(a, b) <= w and self.kept[px - X0, pz - Z0] and y0 + y - Y0 < HIGH: self.put(px, y0 + y, pz, "blue_ice" if rnd.random() < .18 else "packed_ice")

    # ---------------------------------------------------------------- round towers

    def tower(self, cx, cz, r, base, top, doors=(), cap="teeth", lit=True, rung="north"):
        """A round tower: rooms every five, a ladder up one side, and somebody can stand on the roof. base is the top of its bottom floor."""
        cells = [(a, b) for a in range(-r - 1, r + 2) for b in range(-r - 1, r + 2)]
        out = {(a, b) for a, b in cells if math.hypot(a, b) < r + .5}
        room = {(a, b) for a, b in cells if math.hypot(a, b) < r - .6}
        low = min(self.top(cx + a, cz + b) for a, b in out)
        levels = list(range(base, top - 4, 5)) + [top]
        for a, b in out:
            for y in range(min(low, base) - 2, top + 1):
                wall = (a, b) not in room
                self.put(cx + a, y, cz + b, ("blue_ice" if y == top - 2 else SMOOTH if y in levels else self.brick()) if wall or y < base else SMOOTH if y in levels else "air")
        la, lb = STEP[rung]
        for y in range(base + 1, top + 1): self.put(cx + la * (r - 1), y, cz + lb * (r - 1), ladder(BACK[rung]))     # through each floor
        for lv in levels[:-1]:
            for f, (a, b) in STEP.items():
                if lv > base and f != rung and (cx + a * r, lv, cz + b * r) not in doors:
                    self.put(cx + a * r, lv + 2, cz + b * r, "light_blue_stained_glass")
            if lit: self.put(cx + 1, (levels[levels.index(lv) + 1]) - 1, cz, HUNG)
        rim = sorted(out - {(a, b) for a, b in out if all((a + i, b + j) in out for i, j in STEP.values())}, key=lambda q: math.atan2(q[1], q[0]))
        belt = {(a, b) for a, b in cells if r + .5 <= math.hypot(a, b) < r + 1.45}
        for a, b in belt:                                           # the top's wider, on brackets
            if self.kept[cx + a - X0, cz + b - Z0]: self.put(cx + a, top, cz + b, self.brick()); self.put(cx + a, top - 1, cz + b, stairs("xmas:ice_brick", "east" if abs(a) > abs(b) and a < 0 else "west" if abs(a) > abs(b) else "south" if b < 0 else "north", "top"))
        ring = sorted(belt, key=lambda q: math.atan2(q[1], q[0]))
        self.merlons([(cx + a, cz + b) for a, b in ring], top + 1)
        if cap == "spire":
            for i, k in enumerate(range(0, len(ring), max(1, len(ring) // 6))):
                a, b = ring[k]
                for y in range(top + 1, top + 5): self.put(cx + a, y, cz + b, FACE if y == top + 1 else "packed_ice")
            self.cone(cx, cz, r + 2, top + 5)
        for (x, y, z) in doors:
            dx, dz = x - cx, z - cz; f = max(STEP, key=lambda k: STEP[k][0] * dx + STEP[k][1] * dz); a, b = STEP[f]
            for k in range(-1, 2):
                for u in (1, 2): self.put(x + a * k, y + u, z + b * k, "air")
        return levels

    def cone(self, cx, cz, r, y, steep=1.7):
        """A spire of slate, white at the top where the snow's blown off everything else."""
        tall = int((r + .5) * steep) + 2
        for u in range(tall):
            w = (r + .5) * (1 - u / tall)
            for a in range(-r - 1, r + 2):
                for b in range(-r - 1, r + 2):
                    d = math.hypot(a, b)
                    if d < w: self.put(cx + a, y + u, cz + b, ("snow_block" if self.rnd.random() < .16 else SLATE + "s") if d > w - 1.8 else "air")
        for u in range(3): self.put(cx, y + tall - 1 + u, cz, "blue_ice" if u < 2 else "end_rod[facing=up]")

    # ---------------------------------------------------------------- the curtain wall and the gate

    def curtain(self):
        """Ten high round the court, with a walk along the top level with the hall; higher behind, and a parapet only."""
        for s in (-1, 1):
            for z in range(-46, 47):
                walk = z > 13
                h = L1 if walk else L1 + 5 if z > -12 else L2 + 5
                for x in range(34, 38):
                    low = min(self.top(s * x, z), L0) - 2
                    self.box(s * x, low, z, s * x, h, z, lambda *q: "blue_ice" if q[1] == h - 1 and z % 8 in (3, 4, 5) else SMOOTH if q[1] == h else self.brick())
                if z % 8 == 0:                                     # buttresses
                    for y in range(self.top(s * 38, z) - 1, h - 2): self.put(s * 38, y, z, self.brick())
                    self.put(s * 38, h - 2, z, stairs("xmas:ice_brick", "west" if s > 0 else "east"))
                if walk and z % 9 == 0: self.put(s * 34, L1 - 2, z, IB); self.put(s * 33, L1 - 3, z, f"soul_wall_torch[facing={'west' if s > 0 else 'east'}]")
            for lo, hi, h in ((14, 46, L1), (-11, 13, L1 + 5), (-46, -12, L2 + 5)): self.merlons([(s * 37, z) for z in range(lo, hi + 1)], h + 1)
        for x in range(-34, 35):
            for z in range(43, 47): self.box(x, min(self.top(x, z), 0) - 2, z, x, L1, z, self.brick)
            for z in range(-47, -43): self.box(x, self.top(x, z) - 6, z, x, L2 + 5, z, self.brick)
        self.merlons([(x, 46) for x in range(-34, 35)], L1 + 1); self.merlons([(x, -47) for x in range(-34, 35)], L2 + 6)
        cap = "spire" if self.spires else "teeth"
        for s in (-1, 1):
            # the corner towers: you get into the front ones from the court, or from the walk
            self.tower(s * 36, 45, 5, L0, 15, doors=[(s * 32, L1, 45), (s * 36, L1, 41), (s * 36, L0, 41)], cap=cap, rung="south")
            for z in (40, 39): self.box(s * 36, 1, z, s * 36, 2, z, "air")
            self.box(s * 32, 1, 39, s * 36, 2, 39, "air")
            self.post(s * 36, 16, 46, 0, BOWMAN)
            self.tower(s * 36, -45, 5, L2, 31, doors=[(s * 32, L2, -45)], cap=cap)
            self.box(s * 30, L2 + 1, -45, s * 31, L2 + 2, -45, "air")

    def gate(self):
        for x in range(-9, 10):
            for z in range(41, 51): self.box(x, -2, z, x, 16, z, self.brick)
        self.box(-2, 1, 40, 2, 6, 52, "air"); self.box(-1, 7, 40, 1, 7, 52, "air")
        self.box(-2, 0, 41, 2, 0, 54, self.flags)
        for x in range(-2, 3):                                      # a portcullis, drawn up
            self.put(x, 6, 48, bars(False)); self.put(x, 5, 48, bars(False) if x % 2 == 0 else "air")
        for x in range(-1, 2): self.put(x, 7, 48, bars(False))
        for z in (42, 45): self.put(0, 8, z, "sea_lantern")
        # the room over the gate, off the walk along the wall: holes in its floor, for whoever's below
        self.box(-7, L1, 43, 7, L1, 48, self.floor); self.box(-7, L1 + 1, 43, 7, L1 + 4, 48, "air")
        for s in (-1, 1):
            self.box(s * 8, L1 + 1, 45, s * 9, L1 + 2, 45, "air")
            self.put(s * 4, L1 + 4, 45, HUNG); self.put(s * 6, L1 + 1, 43, barrel(), loot("barrel", "castle_stores"))
            self.put(s * 3, L1 + 2, 49, "air"); self.put(s * 3, L1 + 2, 50, bars(False))
            self.put(s * 1, L1, 47, "iron_trapdoor[facing=north,half=top,open=false,powered=false,waterlogged=false]")
            self.put(s * 1, 8, 47, "air"); self.put(s * 1, 9, 47, "air")
            self.post(s * 5, L1 + 1, 46, 0, BOWMAN)
        self.put(-7, L1 + 1, 46, ladder("east"))
        for y in range(L1 + 1, 17): self.put(-7, y, 46, ladder("east"))
        for s in (-1, 1): self.tower(s * 9, 51, 4, L0, 21, cap="spire" if self.spires else "teeth", doors=[(s * 9, 16, 47)], rung="south")
        for s in (-1, 1): self.box(s * 9, 17, 46, s * 9, 18, 46, "air")
        self.merlons([(x, 50) for x in range(-5, 6)], 17); self.merlons([(x, 41) for x in range(-9, 10)], 17)
        for s in (-1, 1): self.banner(s * 4, 14, 51, "south"); self.put(s * 4, 4, 51, "soul_wall_torch[facing=south]") if self.get(s * 4, 4, 51) == 0 else None
        # a snowflake over the gate, as wide as it's high and nothing under it: it mustn't look like a cross (owner)
        for a in range(-3, 4):
            for b in range(-3, 4):
                if a == b == 0 or abs(a) + abs(b) == 2: self.put(a, 12 + b, 50, "sea_lantern")
                elif abs(a) + abs(b) < 4: self.put(a, 12 + b, 50, "blue_ice" if a and b else FACE)
        for s in (-1, 1): self.post(s * 2, 1, 42, 0, GUARD); self.brazier(s * 5, 1, 58)
        for z in range(53, 62):                                     # the way up to it
            for x in range(-3, 4):
                if self.kept[x - X0, z - Z0] and (abs(x) < 3 or self.rnd.random() < .5): self.put(x, 0, z, self.rnd.choice(["packed_ice", "gravel", "snow_block", IB]))

    # ---------------------------------------------------------------- the court

    def court(self):
        self.box(-33, -3, 14, 33, 0, 42, "stone"); self.box(-33, 0, 14, 33, 0, 42, self.flags); self.box(-33, 1, 15, 33, 14, 42, "air")
        for x in range(-33, 34):                                    # the side of the next step up
            for z in (13, 14): self.box(x, -1, z, x, L1, z, self.brick)
            if x % 6 == 0 and abs(x) > 5: self.box(x, 1, 15, x, L1 - 2, 15, self.brick); self.put(x, L1 - 1, 15, stairs("xmas:ice_brick", "north"))
            if x % 6 == 3 and abs(x) > 5: self.put(x, 5, 15, "soul_wall_torch[facing=south]"); self.put(x, 8, 14, "blue_ice")
        self.flight(-3, 3, 1, 24, 10)
        for s in (-1, 1):
            for i in range(10): self.box(s * 4, 0, 24 - i, s * 4, 2 + i, 24 - i, self.brick); self.put(s * 4, 3 + i, 24 - i, slab("xmas:ice_brick"))
            self.box(s * 4, 1, 25, s * 4, 2, 25, IB); self.put(s * 4, 3, 25, FIRE)
            self.post(s * 7, 1, 27, 0, GUARD)
        flip = self.rnd.choice((-1, 1))
        self.shed(flip * 25, 18, 36, "barracks", "east" if flip < 0 else "west")
        self.shed(-flip * 25, 18, 36, "stores", "west" if flip < 0 else "east")
        # a well of blue ice in front of the steps, and places to practise
        wx, wz = flip * 10, 35
        self.box(wx - 1, 1, wz - 1, wx + 1, 1, wz + 1, IB); self.put(wx, 1, wz, "blue_ice")
        for a in (-1, 1): self.box(wx + a, 2, wz, wx + a, 4, wz, "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
        for a in range(-1, 2): self.put(wx + a, 5, wz, slab("spruce"))
        self.put(wx, 4, wz, HUNG)
        for k, z in enumerate((30, 34, 38)):
            self.put(-flip * 12, 1, z, "hay_block[axis=y]"); self.put(-flip * 12, 2, z, "target[power=0]" if k % 2 == 0 else "hay_block[axis=y]")
        for x, z in ((-9, 19), (9, 19)): self.brazier(x, 1, z)

    def shed(self, cx, z0, z1, kind, door):
        """Against the side of the court: 11 across and a slate roof."""
        x0, x1 = cx - 6, cx + 6; s = 1 if door == "east" else -1; dx = x1 if s > 0 else x0; mid = (z0 + z1) // 2
        self.box(x0, 1, z0, x1, 5, z1, self.brick); self.box(x0 + 1, 1, z0 + 1, x1 - 1, 5, z1 - 1, "air"); self.box(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, self.floor)
        for x in range(x0 - 1, x1 + 2):
            h = 6 + (6 - abs(x - cx)) if abs(x - cx) < 7 else 5
            for z in range(z0 - 1, z1 + 2):
                self.put(x, h, z, "snow_block" if self.rnd.random() < .3 and x != cx else stairs(SLATE, "east" if x < cx else "west") if x != cx else SLATE + "s")
                if z in (z0, z1) and abs(x - cx) < 6: self.box(x, 6, z, x, h - 1, z, self.brick)
        for z in range(z0 + 3, z1 - 1, 4):
            self.box(x0 + 1, 6, z, x1 - 1, 6, z, "stripped_dark_oak_log[axis=x]"); self.put(cx, 5, z, HUNG)
        for z in (mid - 5, mid + 5): self.put(dx, 3, z, "light_blue_stained_glass"); self.put(dx, 2, z, "light_blue_stained_glass")
        self.box(dx, 1, mid, dx, 2, mid, "air"); self.put(dx, 3, mid, FACE); self.put(dx + s, 3, mid - 1, f"soul_wall_torch[facing={door}]"); self.put(dx + s, 3, mid + 1, f"soul_wall_torch[facing={door}]")
        for z in (z0 + 1, z1 - 1): self.put(cx - 4, 3, z, f"soul_wall_torch[facing={'south' if z < mid else 'north'}]"); self.put(cx + 4, 3, z, f"soul_wall_torch[facing={'south' if z < mid else 'north'}]")
        self.light(cx, 6, mid, 0)
        far, face = (x0 + 1, "east") if s > 0 else (x1 - 1, "west")
        if kind == "barracks":
            for z in range(z0 + 2, z1 - 1, 3):                       # beds down the far wall, a chest between
                self.put(far, 1, z, f"blue_bed[facing={BACK[face]},occupied=false,part=head]"); self.put(far + s, 1, z, f"blue_bed[facing={BACK[face]},occupied=false,part=foot]")
            self.put(far, 1, z0 + 3, chest(face), loot("chest", "castle_stores"))
            self.table(cx + 2 * s, mid - 2, 5); self.post(cx, 1, mid + 5, 180, GUARD); self.post(cx, 1, mid - 5, 0, GUARD)
        else:
            for z in range(z0 + 1, z1):
                for y in range(1, 4):
                    if self.rnd.random() < (.95, .7, .35)[y - 1] and (y == 1 or self.get(far, y - 1, z)): self.put(far, y, z, self.rnd.choice([barrel(face)] * 2 + ["spruce_planks", "packed_ice", "hay_block[axis=z]"]))
            for z in (z0 + 3, z1 - 3): self.put(far, 1, z, barrel(face), loot("barrel", "castle_stores"))
            for z, n in ((z0 + 1, f"blast_furnace[facing={face},lit=false]"), (z0 + 2, f"anvil[facing=north]")): self.put(cx, 1, z, n)
            self.put(cx - 1, 1, z1 - 1, "smithing_table"); self.put(cx + 1, 1, z1 - 1, "grindstone[face=floor,facing=north]")
            self.put(cx, 1, mid, "powder_snow_cauldron[level=3]")

    def table(self, x, z, long):
        for b in range(z, z + long):
            self.put(x, 1, b, stairs("dark_oak", "west", "top") if b in (z, z + long - 1) else slab("dark_oak", "top"))
            if self.rnd.random() < .45: self.put(x, 2, b, self.rnd.choice(["xmas:set_down_mug", "xmas:set_down_mug", "xmas:plate", "light_blue_candle[candles=3,lit=true,waterlogged=false]", "white_candle[candles=2,lit=true,waterlogged=false]"]))

    # ---------------------------------------------------------------- the great hall

    def hall(self):
        for x in range(-33, 34):
            for z in range(-11, 13):
                self.box(x, min(self.top(x, z), L0 - 1), z, x, L1 - 1, z, "stone"); self.put(x, L1, z, self.flags(x, 0, z))
                for y in range(L1 + 1, L2 + 8): self.put(x, y, z, "air")
        for x in range(-33, 34):                                    # the last step up, behind it
            for z in (-12, -13): self.box(x, L1 - 2, z, x, L2, z, self.brick)
        for s in (-1, 1):
            self.flight(*sorted((s * 19, s * 23)), L1 + 1, -2, 10)
            for i in range(10):
                for x in (18, 24): self.box(s * x, L1, -2 - i, s * x, L1 + 2 + i, -2 - i, self.brick)
            for x in (18, 24): self.box(s * x, L1 + 1, -1, s * x, L1 + 2, -1, IB); self.put(s * x, L1 + 3, -1, SOUL)
            self.brazier(s * 28, L1 + 1, 6)
        for x in range(-33, 34):                                    # a low wall along the edge, open at the steps
            if abs(x) > 4: self.put(x, L1 + 1, 14, IB if x % 4 else FACE); self.put(x, L1 + 2, 14, slab("xmas:ice_brick")) if x % 4 else self.put(x, L1 + 2, 14, SOUL)
        W, top = 14, L1 + 11                                        # the hall itself: z -11 to 9
        self.box(-W, L1 + 1, -11, W, top, 9, self.brick); self.box(-W + 1, L1 + 1, -10, W - 1, top, 8, "air")
        self.box(-W + 1, L1, -10, W - 1, L1, 8, self.floor)
        for x in range(-W - 1, W + 2):
            h = top + 1 + (W + 1 - abs(x)) * 2 // 3
            for z in range(-11, 11):
                self.box(x, h - 1 if abs(x) <= W else h, z, x, h, z, lambda *q: "snow_block" if self.rnd.random() < .3 and q[1] == h else SLATE + "s")
                if z in (-11, 9) and abs(x) <= W: self.box(x, top + 1, z, x, h - 1, z, self.brick)
        for z in range(-8, 9, 4):                                   # pillars, with a light in each, and a gallery behind them
            for s in (-1, 1):
                for y in range(L1 + 1, top + 4): self.put(s * 9, y, z, FACE if y in (L1 + 1, L1 + 6) else "sea_lantern" if y == L1 + 4 else "blue_ice" if y == L1 + 9 else IB)
            self.box(-W + 1, top + 1, z, W - 1, top + 1, z, "stripped_dark_oak_log[axis=x]")
        for s in (-1, 1):
            for z in range(-10, 9):
                for x in range(10, W): self.put(s * x, L1 + 6, z, "dark_oak_planks")
                if z % 4: self.put(s * 9, L1 + 6, z, "dark_oak_planks"); self.put(s * 9, L1 + 7, z, "dark_oak_fence[east=false,north=true,south=true,waterlogged=false,west=false]")
                if z % 4 == 2: self.box(s * W, L1 + 8, z, s * W, L1 + 10, z, "light_blue_stained_glass"); self.box(s * W, L1 + 2, z, s * W, L1 + 4, z, "blue_ice")
            for y in range(L1 + 1, L1 + 7): self.put(s * (W - 1), y, 7, ladder("west" if s > 0 else "east"))
            self.post(s * 12, L1 + 7, -2, 0, BOWMAN)
        self.box(-2, L1 + 1, 9, 2, L1 + 6, 9, "air"); self.box(-1, L1 + 7, 9, 1, L1 + 7, 9, "air")
        self.box(-3, L1 + 1, 10, -3, L1 + 7, 10, IB); self.box(3, L1 + 1, 10, 3, L1 + 7, 10, IB); self.box(-3, L1 + 8, 10, 3, L1 + 8, 10, FACE)
        for s in (-1, 1): self.banner(s * 5, L1 + 7, 10, "south"); self.put(s * 5, L1 + 3, 10, "soul_wall_torch[facing=south]"); self.banner(s * 3, L1 + 9, -10, "south", "purple")
        for z in range(-4, 9): self.box(-1, L1 + 1, z, 1, L1 + 1, z, lambda x, y, z: "light_blue_carpet" if x == 0 else "blue_carpet")
        for s in (-1, 1): self.table(s * 5, -3, 9); [self.put(s * 6, L1 + 1, z, stairs("dark_oak", "east" if s < 0 else "west")) for z in range(-2, 5, 2)]
        for s in (-1, 1):                                           # (the tables are at the hall's height)
            for z in range(-3, 6):
                for y in (1, 2):
                    n = self.get(s * 5, y, z)
                    if y == 1: self.put(s * 5, L1 + 1, z, slab("dark_oak", "top") if z not in (-3, 5) else stairs("dark_oak", "west", "top"))
                    self.put(s * 5, L1 + 2, z, self.rnd.choice(["air", "air", "light_blue_candle[candles=3,lit=true,waterlogged=false]", "xmas:plate", "xmas:set_down_mug"]))
                    self.put(s * 5, y, z, "stone")
        # the captain's seat, on two steps, under a great shard
        for k, (w, zz) in enumerate(((5, -5), (4, -6))):
            self.box(-w, L1 + 1 + k, -10, w, L1 + 1 + k, zz - 1, SMOOTH)
            for x in range(-w, w + 1): self.put(x, L1 + 1 + k, zz, stairs("xmas:ice_brick", "north"))
        y = L1 + 3
        self.put(0, y, -9, stairs("quartz", "north")); self.box(-1, y, -10, 1, y + 3, -10, "blue_ice"); self.box(0, y + 4, -10, 0, y + 6, -10, "blue_ice")
        for s in (-1, 1): self.put(s, y, -9, FACE); self.put(s, y + 1, -9, SOUL); self.put(s * 2, y, -10, "packed_ice"); self.put(s * 2, y + 1, -10, "packed_ice"); self.brazier(s * 4, y, -8)
        self.put(3, y, -10, chest("south"), loot("chest", "castle_hall")); self.put(-3, y, -10, "blue_ice")
        self.light(0, top + 2, -2, 4); self.light(0, top + 2, 5, 4)
        self.post(0, y, -7, 0, CAPTAIN)
        for s in (-1, 1): self.post(s * 3, L1 + 1, 7, 0, GUARD)

    # ---------------------------------------------------------------- the keep

    def keep(self):
        for x in range(-33, 34):
            for z in range(-43, -13):
                self.box(x, min(self.top(x, z), L1 - 2), z, x, L2 - 1, z, "stone"); self.put(x, L2, z, self.flags(x, 0, z))
                for y in range(L2 + 1, L2 + 9): self.put(x, y, z, "air")
        for x in range(-33, 34):
            if abs(x) < 18 or abs(x) > 24: self.put(x, L2 + 1, -12, IB if x % 4 else FACE); self.put(x, L2 + 2, -12, slab("xmas:ice_brick") if x % 4 else SOUL)
        cz, storeys, high = -29, 4, 7
        if self.spires: whole, room = (lambda a, b: math.hypot(a, b) < 11.5), (lambda a, b: math.hypot(a, b) < 9.6)
        else: whole, room = (lambda a, b: max(abs(a), abs(b)) <= 10), (lambda a, b: max(abs(a), abs(b)) <= 8)
        span, roof = range(-12, 13), L2 + storeys * high
        for a in span:
            for b in span:
                if not whole(a, b): continue
                for y in range(L2 - 2, roof + 1):
                    inside = room(a, b)
                    ribs = not inside and not self.spires and (abs(a) == 10) != (abs(b) == 10) and (a if abs(b) == 10 else b) % 5 == 0
                    self.put(a, y, cz + b, (self.floor(a, y, b) if (y - L2) % high == 0 else "air") if inside else FACE if ribs and (y - L2) % high == 0 else SMOOTH if (y - L2) % high == 0 else "blue_ice" if y == roof - 3 else self.brick())
        for k in range(storeys):                                    # stairs up one side and then the other
            s, y = (-1 if k % 2 == 0 else 1), L2 + k * high
            xs = sorted((s * 6, s * 7))
            for i in range(high):
                for x in range(xs[0], xs[1] + 1):
                    for u in range(y + 1, y + 1 + i): self.put(x, u, cz + 3 - i, self.brick())
                    self.put(x, y + 1 + i, cz + 3 - i, stairs("xmas:ice_brick", "north"))
                    for u in range(2, 5): self.put(x, y + 1 + i + u - 1, cz + 3 - i, "air")
            for b in (-1, 1):
                out = 10 if not self.spires else 11
                for w in (-4, 4): self.box(b * (out - 2), y + 3, cz + w, b * out, y + 4, cz + w, "air"); self.box(b * out, y + 3, cz + w, b * out, y + 4, cz + w, "light_blue_stained_glass")
                if k: self.box(w, y + 3, cz + b * (out - 2), w, y + 4, cz + b * out, "air") if False else None
            if k:
                for w in (-3, 3): self.box(w, y + 3, cz + 9, w, y + 5, cz + 11, "air"); self.box(w, y + 3, cz + 10, w, y + 5, cz + 10, "light_blue_stained_glass")
            for a, b in ((-4, 5), (4, 5), (-4, -5), (4, -5)):
                if k == 2: self.put(a, y + high - 1, cz + b, HUNG)        # the cold room's kept dim
                else: self.light(a, y + high, cz + b, 1)
            wall = cz - (9 if self.spires else 8)
            for a in (-5, 5): self.banner(a if not self.spires else a * 3 // 5, y + 4, wall + (1 if self.spires else 0), "south", ("blue", "purple", "blue", "purple")[k]) if self.get(a if not self.spires else a * 3 // 5, y + 4, wall - (0 if self.spires else 1)) else None
        front = cz + (11 if self.spires else 10)
        self.box(-1, L2 + 1, cz + 9, 1, L2 + 4, front + 1, "air")
        for s in (-1, 1): self.box(s * 2, L2 + 1, front + 1, s * 2, L2 + 5, front + 1, IB); self.put(s * 2, L2 + 6, front + 1, SOUL); self.brazier(s * 5, L2 + 1, front + 3); self.post(s * 3, L2 + 1, front + 3, 0, GUARD)
        self.box(-2, L2 + 5, front + 1, 2, L2 + 5, front + 1, FACE)
        for s in (-1, 1): self.banner(s * 3, L2 + 12, front + 1, "south", "purple") if self.get(s * 3, L2 + 12, front) else None

        # the ground floor: the guards; then the armoury; then the cold room; and at the top what it's all for
        y = L2
        self.table(0, 0, 1); self.put(0, 1, 0, "stone"); self.put(0, 2, 0, "stone")
        for b in range(-2, 3): self.put(0, y + 1, cz + b, slab("dark_oak", "top"))
        for a in (-1, 1): self.put(a, y + 1, cz, stairs("dark_oak", "west" if a < 0 else "east"))
        self.put(0, y + 2, cz, "light_blue_candle[candles=4,lit=true,waterlogged=false]")
        for a in (-2, -1, 1, 2): self.put(a, y + 1, cz - 8, barrel("south"), loot("barrel", "castle_stores") if a == 2 else None)
        self.post(3, y + 1, cz + 1, 90, GUARD); self.post(-3, y + 1, cz + 2, 0, GUARD)
        y += high
        for a in (-4, -3, -2, 2, 3, 4):
            for u in (1, 2, 3): self.put(a, y + u, cz - 7, self.rnd.choice(["bookshelf", "bookshelf", "chiseled_bookshelf[facing=south,slot_0_occupied=false,slot_1_occupied=false,slot_2_occupied=false,slot_3_occupied=false,slot_4_occupied=false,slot_5_occupied=false]", "cobweb"]))
        self.put(0, y + 1, cz - 7, chest("south"), loot("chest", "castle_stores"))
        for a, n in ((-1, "anvil[facing=north]"), (0, "smithing_table"), (1, "fletching_table")): self.put(a, y + 1, cz, n)
        self.post(2, y + 1, cz + 4, 180, BOWMAN); self.post(-2, y + 1, cz + 4, 180, BOWMAN)
        y += high
        for a in range(-3, 4):
            for b in range(-3, 4):
                if math.hypot(a, b) < 3.3: self.put(a, y, cz + b, "blue_ice" if math.hypot(a, b) > 1.8 else FACE)
        for a, b in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
            for u in range(1, high): self.put(a, y + u, cz + b, "blue_ice" if u < 3 else "packed_ice")
        self.put(0, y + 1, cz, "spawner", {"id": "minecraft:mob_spawner", "SpawnData": {"entity": {"id": "xmas:freeze"}}, "SpawnCount": 2, "SpawnRange": 4, "MaxNearbyEntities": 3, "RequiredPlayerRange": 12, "MinSpawnDelay": 300, "MaxSpawnDelay": 700, "Delay": 60})
        y += high
        self.put(0, y + 2, cz - 6, chest("south"), loot("chest", "castle_treasury"))
        self.box(-2, y + 1, cz - 7, 2, y + 1, cz - 5, SMOOTH)
        for a in range(-2, 3): self.put(a, y + 1, cz - 4, stairs("xmas:ice_brick", "north"))
        for a, n in ((-2, "iron_block"), (2, "lapis_block"), (-1, "amethyst_block"), (1, "iron_block")): self.put(a, y + 2, cz - 7, n)
        self.put(-2, y + 3, cz - 7, "amethyst_cluster[facing=up,waterlogged=false]"); self.put(2, y + 3, cz - 7, SOUL)
        for b in range(-3, 6): self.put(0, y + 1, cz + b, "blue_carpet")
        self.post(0, y + 1, cz - 2, 0, CAPTAIN); self.post(3, y + 1, cz + 4, 0, GUARD)

        # the roof: teeth all round, and somewhere for a Freeze to hang about
        ring = sorted(((a, b) for a in range(-13, 14) for b in range(-13, 14) if not whole(a, b) and any(whole(a + i, b + j) for i, j in STEP.values())), key=lambda q: math.atan2(q[1], q[0]))
        for a, b in ring: self.put(a, roof, cz + b, self.brick()); self.put(a, roof - 1, cz + b, stairs("xmas:ice_brick", "east" if abs(a) > abs(b) and a < 0 else "west" if abs(a) > abs(b) else "south" if b < 0 else "north", "top"))
        self.merlons([(a, cz + b) for a, b in ring], roof + 1)
        if self.spires:
            for a, b in ((-8, -5), (8, -5), (-8, 5), (8, 5), (0, 9), (0, -9), (-4, 9), (4, 9)): self.box(a, roof + 1, cz + b, a, roof + 6, cz + b, IB)
            self.cone(0, cz, 11, roof + 7, 1.9)
            for s in (-1, 1): self.light(s * 4, roof + 8, cz, 1)
        else:
            for a in (-1, 1):
                for b in (-1, 1):                                   # a turret at each corner
                    x, z = a * 10, cz + b * 10
                    self.box(x - 1, roof - 5, z - 1, x + 1, roof + 6, z + 1, self.brick)
                    for i in range(-2, 3):
                        for j in range(-2, 3): self.put(x + i, roof + 7, z + j, SLATE + "s"); self.put(x + i, roof + 8, z + j, SLATE + "s") if max(abs(i), abs(j)) < 2 else None
                    for u in range(9, 13): self.put(x, roof + u, z, "packed_ice" if u < 12 else "blue_ice")
            for u, r in ((1, 2.5), (2, 2.3), (3, 1.6), (4, 1.5), (5, 1.1), (6, 1.1), (7, .6), (8, .6), (9, .6)):
                for a in range(-2, 3):
                    for b in range(-2, 3):
                        if math.hypot(a, b) < r: self.put(a, roof + u, cz + b, "blue_ice" if u % 3 else "packed_ice")
            for a, b in ((-5, 5), (5, 5), (5, -5)): self.brazier(a, roof + 1, cz + b)
        self.post(0, roof + 3, cz + 5, 0, FREEZE)

        for s in (-1, 1):                                           # the Freezes' towers, open at the top, and a great shard over each
            x, z, top = s * 25, -30, 40
            self.tower(x, z, 5, L2, top, doors=[(x, L2, z + 5)], cap="open")
            self.box(x, L2 + 1, z + 5, x, L2 + 2, z + 6, "air")
            for a in (-3, 3):
                for b in (-3, 3): self.box(x + a, top + 1, z + b, x + a, top + 6, z + b, "packed_ice")
            self.cone(x, z, 5, top + 7, 2.0) if self.spires else self.cone(x, z, 5, top + 7, 1.1)
            self.put(x + 1, top + 6, z, HUNG) if self.get(x + 1, top + 7, z) else None
            self.put(x - 2, 31, z, barrel(), loot("barrel", "castle_stores"))
            self.post(x, top + 2, z, 0, FREEZE)

    def outside(self):
        rnd, n = self.rnd, 0
        for _ in range(900):
            x, z = rnd.randrange(-58, 59), rnd.randrange(-60, 61)
            if not (abs(x) > 44 or z < -53 or z > 55) or abs(x) < 9 and z > 0 or not self.kept[x - X0, z - Z0]: continue
            r, tall = rnd.choice(((1.6, 7), (2.2, 11), (3, 16), (1.3, 5))); 
            if self.edge[max(0, x - X0 - 3):x - X0 + 4, max(0, z - Z0 - 3):z - Z0 + 4].any() or any(math.hypot(x - a, z - b) < 7 for a, b in self.crags): continue
            self.crags.append((x, z)); self.crag(x, z, r, tall); n += 1
            if n == 16: break

    def build(self):
        self.crags = []
        self.ground(); self.court(); self.hall(); self.keep(); self.curtain(); self.gate(); self.outside()
        self.ENTITIES = {p: n for p, n in self.ENTITIES.items()}
        # the throne room's tables borrowed the court's height for a moment: nothing of it's left in the rock
        over = (self.B.any(1) & ~self.kept)
        assert not over.any(), ("something's built over the edge", [(int(a) + X0, int(b) + Z0) for a, b in np.argwhere(over)[:9]])

    # ---------------------------------------------------------------- can it all be got to?

    def check(self):
        names = list(self.PALETTE); B = self.B
        ids = lambda *words: np.isin(B, [i for i, n in enumerate(names) if any(w in n for w in words)])
        climb = ids("ladder")
        open_ = (B == 0) | climb | ids("carpet", "torch", "lantern[", "candle", "wall_banner", "chain", "cobweb")
        stand = np.zeros_like(open_); stand[:, 1:-1] = open_[:, 1:-1] & open_[:, 2:] & (~open_[:, :-2] | climb[:, 1:-1] | climb[:, :-2])
        seen, todo = set(), [(0 - X0, 1 - Y0, 57 - Z0)]
        assert stand[todo[0]], "nowhere to start"
        while todo:
            p = todo.pop()
            if p in seen: continue
            seen.add(p); x, y, z = p
            if climb[p] and open_[x, y + 2, z]: todo.append((x, y + 1, z))
            if climb[x, y - 1, z]: todo.append((x, y - 1, z))
            for a, b in STEP.values():
                for up in (1, 0, -1, -2, -3):
                    q = x + a, y + up, z + b
                    if stand[q] and (up < 1 or open_[x, y + 2, z]) and (up > -1 or open_[q[0], y + 1, q[2]] and open_[q[0], y, q[2]]): todo.append(q)
        lost = []
        for (x, y, z), n in self.ENTITIES.items():
            if "LootTable" not in n and "spawner" not in n["id"]: continue
            if not any((x + a, y + c, z + b) in seen for a in range(-2, 3) for b in range(-2, 3) for c in (-1, 0, 1)): lost.append((n["id"], x + X0, y + Y0, z + Z0))
            if n["id"].endswith("chest") and not open_[x, y + 1, z]: lost.append(("won't open", x + X0, y + Y0, z + Z0))
        for x, y, z, yaw, kind in self.posts:
            p = x - X0, y - Y0, z - Z0
            if not (open_[p] and open_[p[0], p[1] + 1, p[2]] and (kind != CAPTAIN or open_[p[0], p[1] + 2, p[2]])): lost.append(("no room", x, y, z, kind, names[B[p]]))
            elif kind != FREEZE and p not in seen: lost.append(("can't be got to", x, y, z, kind))
        print("posts:", len(self.posts), "| chests and barrels:", sum("LootTable" in n for n in self.ENTITIES.values()), "| kinds of block:", len(names), "| places to stand:", len(seen), "| tallest:", int(np.flatnonzero(B.any((0, 2)))[-1]) + Y0)
        print("lost:", lost)
        return lost


if __name__ == "__main__":
    bad = False
    for folder, seed, spires in DESIGNS:
        c = Castle(folder, seed, spires); c.build(); bad |= bool(c.check())
        if len(sys.argv) > 1:
            import pickle
            pickle.dump(dict(B=c.B, P=list(c.PALETTE), edge=c.edge, X0=X0, Y0=Y0, Z0=Z0), open(os.path.join(sys.argv[1], folder + ".pkl"), "wb"))
        write(folder, dict(B=c.B, PALETTE=c.PALETTE, ENTITIES=c.ENTITIES, edge=c.edge, rim=c.rim, posts=c.posts, TILES=TILES, X0=X0, Y0=Y0, Z0=Z0))
    sys.exit(bad)
