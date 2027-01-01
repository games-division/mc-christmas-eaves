"""Santa's village's five special buildings (FROSTHEIM.md), each its own design:

Santa's house   a wide manor: two gabled wings, a balcony between them over the front door, a chimney at each end
Post office     square and four floors tall, a steep-sided copper roof with a landing deck on top, and a giant letter on the front
Feast hall      one great steep roof in two tiers, tall windows, candy canes crossed over the gable
The inn         rambling, a round corner turret with a tall pointed roof, every floor another colour, balconies
Guildhall       three tall stepped gables side by side, each its own colour and height, with banners

Drawn like any House in village_houses.py: u along the front, v back from it, y up.
"""
import math

from village_houses import AIR, GLOW, CHAIN, DYES, GARLAND, GOLD_BERRY, HANG, House, JOIN, MULTI, POT, STAND, post, WARM, WHITE_BERRY, log, rnd, slab, stairs, trapdoor, x_

GLASS = "yellow_stained_glass"
CANE = "xmas:candy_cane_block[axis=y]"
BARS = "xmas:candy_cane_bars" + JOIN


class Grand(House):
    big, jet, gable = True, 0, True
    floors, themes = 3, ("sorting", "store")

    def build(self):
        self.outside = set()
        self.n, self.E = self.floors, 5 * self.floors - 1
        self.hearth = max(3, self.d // 2)
        for u in range(self.w):
            for v in range(self.d): self.fill(u, 1, v, u, 44, v, AIR)
        self.shape()

    # ------------------------------------------------------------ parts
    def walls(self, y0, y1, name, u0=0, v0=0, u1=None, v1=None, post=None):
        u1, v1 = self.w - 1 if u1 is None else u1, self.d - 1 if v1 is None else v1
        for u in range(u0, u1 + 1):
            for v in range(v0, v1 + 1):
                if u in (u0, u1) or v in (v0, v1): self.fill(u, y0, v, u, y1, v, post if post and (u in (u0, u1)) + (v in (v0, v1)) == 2 else name)

    def deck(self, y, rim=None):
        for u in range(self.w):
            for v in range(self.d):
                edge = u in (0, self.w - 1) or v in (0, self.d - 1)
                self.put(u, y, v, (rim or (log(self.look.post, "x") if v in (0, self.d - 1) else log(self.look.post, "z")) if "candy" not in self.look.post else rim or "smooth_quartz") if edge else self.floor(u, v, y))

    def windows(self, spots, y, v=0, high=2, box=True, shut=True):
        """Pairs or rows of tall windows along a wall that faces the front, with shutters and flower boxes."""
        for u0, u1 in spots:
            for u in range(u0, u1 + 1):
                for q in range(high): self.pane(u, y + q, v)
            if shut:
                for u in (u0 - 1, u1 + 1):
                    for q in range(high): self.put(u, y + q, v - 1, trapdoor(self.look.frame, "south")) if self.open_(u, v - 1, y + q) or v > 0 and self.air(u, y + q, v - 1) else None
            if box and (v > 0 or all(self.open_(u, v - 1, y - 1) and self.open_(u, v - 2, y - 1) for u in range(u0, u1 + 1))): self.flowers(u0, u1, y - 1, v - 1)

    def pitched(self, u0, u1, v0, v1, y, swap=False, steep=False, wall=None, over=1, light=MULTI, look=None):
        """A roof over the block, its ridge running back from the front (or along it, if swap), its ends walled up."""
        L = look or self.look; wall = wall or L.up
        a0, a1, b0, b1 = (v0, v1, u0, u1) if swap else (u0, u1, v0, v1)
        span = a1 - a0 + 1
        for a in range(a0, a1 + 1):
            r = a - a0; s = min(r, span - 1 - r); mid = span % 2 and r == span // 2
            face = (("north", "south") if swap else ("east", "west"))[r >= span / 2]
            low = y + (2 * s if steep else s); top = low + (1 if steep else 0)
            for b in range(b0 - (0 if swap else over), b1 + 1):
                u, v = (b, a) if swap else (a, b)
                if steep: self.put(u, low, v, L.roof)
                self.put(u, top, v, L.roof if mid else stairs(L.tile, face))
                if b in (b0, b1): self.fill(u, y, v, u, low - 1, v, wall) if low > y else None
            if not swap: self.trim(a, top, b0 - over - 1, "north", light, 0, 0)
        if swap:
            for u in range(u0, u1 + 1): self.trim(u, y, v0 - 1, "north", light, 0, 0)
        return y + (span - 1) // 2 * (2 if steep else 1) + (1 if steep else 0)

    def canopy(self, width=2):
        """A porch with candy cane pillars."""
        L, c0, c1 = self.look, min(self.doors), max(self.doors)
        a, b = c0 - width, c1 + width
        if not all(self.open_(u, -k, 1) for u in range(a, b + 1) for k in (1, 2, 3)): return
        for u in (a, b): self.fill(u, 1, -2, u, 4, -2, CANE)
        for u in range(a, b + 1):
            for v in (-1, -2): self.put(u, 5, v, L.roof)
            self.put(u, 5, -3, stairs(L.tile, "north")); self.trim(u, 5, -4, "north", MULTI, 0, 0)
            self.put(u, 6, -3, BARS)                            # right out to the edge, so there's room to stand (owner)
        for v in (-1, -2): self.put(a, 6, v, BARS); self.put(b, 6, v, BARS)
        for u in {(c0 + c1) // 2, (c0 + c1 + 1) // 2}: self.put(u, 4, -1, HANG)

    def ground(self, low=None):
        """The ground floor: walls, floor, doors and big windows."""
        L = self.look
        for u in range(self.w):
            for v in range(self.d): self.put(u, 0, v, "stone_bricks" if u in (0, self.w - 1) or v in (0, self.d - 1) else self.floor(u, v, 0))
        self.walls(1, 4, low or L.low, post=log(L.post))
        self.front_low(min(range(3, self.w - 3), key=lambda u: (not self.air_front(u), abs(u - (self.w - 1) / 2))))

    def band(self, y, kinds=GARLAND, light=0, v=0, u0=0, u1=None):
        for u in range(u0, (self.w - 1 if u1 is None else u1) + 1): self.trim(u, y, v - 1, "north", light, kinds)

    def around(self, y, trim=GARLAND, light=0, ice=None):
        for u in range(self.w): self.trim(u, y, -1, "north", light, trim, ice); self.trim(u, y, self.d, "south", light, trim, ice)
        for v in range(self.d): self.trim(-1, y, v, "east", light, trim, ice); self.trim(self.w, y, v, "west", light, trim, ice)

    # ------------------------------------------------------------ inside, the same for all of them
    def inside(self):
        self.keep = {(u, v) for u in self.doors for v in (1, 2, 3)} | {(2, v) for v in range(1, 8)}
        for s in range(1, self.n): self.flight(s)
        self.chimney()
        getattr(self, self.kind)()
        for s in range(1, self.n): self.upper(s)
        for s in range(self.n):
            y = 5 * s + 1
            for u in range(3, self.w - 1, 4):
                for v in range(2, self.d - 1, 4): self.hang(u, y, v)
        for u in range(1, self.w - 1):
            for v in range(1, self.d - 1): self.cornice(u, v, 4, MULTI)

    def upper(self, s): self.furnish(5 * s + 1, self.themes[s - 1], self.lane(s))


class Santa(Grand):
    floors, themes = 3, ("santa", "archive")

    def shape(self):
        w, d, L = self.w, self.d, self.look
        c0, c1 = 7, w - 8                                       # between the wings
        self.ground()
        for s in (1, 2):
            y = 5 * s; self.deck(y, "smooth_quartz"); self.walls(y + 1, y + 4, L.up, post=CANE)
        for u in range(c0, c1 + 1):                             # the middle stands back, behind a balcony
            for v in range(0, 3): self.fill(u, 6, v, u, 14, v, AIR); self.outside.add((u, v))
            for y0 in (6, 11): self.fill(u, y0, 3, u, y0 + 3, 3, L.up)
            self.put(u, 10, 3, "smooth_quartz"); self.put(u, 6, 0, BARS)
        for u in (c0 - 1, c1 + 1): self.fill(u, 6, 0, u, 14, 3, L.up); self.fill(u, 6, 0, u, 14, 0, CANE)
        self.fill(c0, 14, 3, c1, 14, 3, L.up)
        m = (c0 + c1) // 2
        for y, half in ((6, "lower"), (7, "upper")): self.put(m, y, 3, f"{L.door}_door[facing=north,half={half},hinge=left,open=false,powered=false]")
        for u in (c0 + 1, c1 - 1): self.put(u, 6, 1, "xmas:potted_radiata_sapling")
        self.windows([(c0 + 1, c0 + 2), (c1 - 2, c1 - 1)], 7, 3, box=False); self.windows([(c0 + 1, c0 + 2), (m, m + 1), (c1 - 2, c1 - 1)], 12, 3)
        for a in (0, w - 7): self.windows([(a + 2, a + 4)], 7); self.windows([(a + 2, a + 4)], 12)
        peak = self.pitched(0, w - 1, 3, d - 1, 15, swap=True)
        for a in (0, w - 7):                                    # each wing's own gable, running back into the main roof
            for u in range(a, a + 7):
                s = min(u - a, a + 6 - u)
                for v in range(-1, 5 + s):
                    if v < 3 or 15 + s > 15 + v - 3: self.put(u, 15 + s, v, L.roof if s == 3 else stairs(L.tile, "east" if u - a < 3 else "west"))
                    if v == 0 and s: self.fill(u, 15, 0, u, 14 + s, 0, L.up)
                    if 0 < v and s: self.fill(u, max(15, 15 + v - 3) if v > 2 else 15, v, u, 14 + s, v, AIR) if v < 3 + s else None
                self.trim(u, 15 + s, -2, "north", MULTI, 0, 0)
            self.put(a + 3, 16, 0, GLASS); self.put(a + 3, 17, 0, GLASS); self.put(a + 3, 19, -1, "gold_block")
        self.dormer_at(m, 15, 3)
        for u in (1, w - 2):                                    # a chimney at each end, striped like a cane
            for y in range(15, peak + 5): self.put(u, y, d - 4, "bricks" if y < peak + 1 else CANE)
            self.oven(u, 15, d - 4); self.put(u, peak + 5, d - 4, post("xmas:candy_cane"))
        self.around(5, GOLD_BERRY); self.around(10, GARLAND, WARM); self.canopy()
        self.sides_high()

    def dormer_at(self, c, y, v0):
        L = self.look
        for v in range(v0, v0 + 6):
            for a in range(-2, 3):
                top = y + 5 - abs(a)
                if y + v - v0 > top: continue
                if y + v - v0 == top: self.put(c + a, top, v, L.roof); continue
                if v > v0 and abs(a) < 2: self.fill(c + a, y + v - v0, v, c + a, top - 1, v, AIR)
                elif v == v0 or abs(a) == 2: self.fill(c + a, y + v - v0, v, c + a, top - 1, v, L.up)
                self.put(c + a, top, v, L.roof if a == 0 else stairs(L.tile, "east" if a < 0 else "west"))
                if v == v0: self.trim(c + a, top, v - 1, "north", MULTI, 0, 0)
        for q in (1, 2, 3): self.put(c, y + q, v0, GLASS)


class Post(Grand):
    floors, themes = 4, ("sorting", "sorting", "archive")

    def shape(self):
        w, d, L = self.w, self.d, self.look
        self.ground()
        for s in (1, 2): self.deck(5 * s); self.walls(5 * s + 1, 5 * s + 4, (L.up, L.low)[s - 1], post=log(L.post))
        self.deck(15)
        for i, y0, y1 in ((0, 16, 17), (1, 18, 20)):            # the roof's steep sides, with windows in them
            self.walls(y0, y1, L.roof, i, i, w - 1 - i, d - 1 - i)
        for u in range(w):
            for v in range(d):
                if u in (0, w - 1) or v in (0, d - 1): self.put(u, 18, v, stairs(L.tile, "north" if v == 0 else "south" if v == d - 1 else "east" if u == 0 else "west"))
                elif u in (1, w - 2) or v in (1, d - 2): self.put(u, 21, v, "gold_block" if (u in (1, w - 2)) and (v in (1, d - 2)) else BARS)
                else: self.put(u, 20, v, "smooth_quartz" if (u + v) % 2 else "red_concrete")
        for u in (3, 4, w - 5, w - 4): self.put(u, 17, 0, GLASS); self.put(u, 16, 0, GLASS)
        for v in (5, 6, d - 6, d - 5):
            for u in (0, w - 1): self.put(u, 17, v, GLASS); self.put(u, 16, v, GLASS)
        c = w // 2                                              # the landing deck: a striped pole and parcels waiting to go
        for y in range(21, 28): self.put(3, y, d - 4, CANE)
        self.put(3, 28, d - 4, "sea_lantern"); self.put(4, 27, d - 4, "red_wool"); self.put(5, 27, d - 4, "white_wool"); self.put(4, 26, d - 4, "white_wool"); self.put(5, 26, d - 4, "red_wool")
        for u, v, k in ((w - 5, d - 5, "large"), (w - 6, d - 5, "medium"), (w - 5, d - 6, "medium"), (w - 4, 4, "large"), (4, 4, "small")): self.put(u, 21, v, f"xmas:{k}_present")
        # A giant letter over the door: an envelope with a red seal.
        for i in range(-4, 4):
            for y in range(7, 14):
                k = i if i >= 0 else -i - 1                     # 0 in the middle, 3 at the edges
                if k == 3 or y in (7, 13): name = ("red_concrete", "white_concrete", "blue_concrete", "white_concrete")[(i + y) % 4]    # airmail stripes
                else: name = "red_terracotta" if k == 0 and y in (9, 10) else "light_gray_concrete" if y >= 10 + k else "white_concrete"
                if self.open_(c + i, -1, y): self.put(c + i, y, -1, name)
        for i in range(-4, 4): self.trim(c + i, 14, -1, "north", MULTI, 0)
        edge = [(1, 2), (w - 3, w - 2)]
        for y in (7, 12): self.windows(edge, y, high=2, shut=False)
        self.around(5, GARLAND, WARM); self.around(15, GOLD_BERRY, MULTI, 0)
        for u in range(w): self.trim(u, 18, -1, "north", 0, 0, 0)
        self.canopy(); self.sides_high(15)                      # the roof's steep sides have their own windows


class Feast(Grand):
    floors = 2

    def shape(self):
        w, d, L = self.w, self.d, self.look
        self.ground(); self.deck(5); self.walls(6, 8, L.up, post=log(L.post))
        for u in range(3):                                      # the lower roof, then a row of high windows, then the great roof
            for v in range(-1, d):
                for q, f in ((u, "east"), (w - 1 - u, "west")): self.put(q, 9 + u, v, stairs(L.tile, f))
            for q in (u, w - 1 - u):
                for v in (0, d - 1): self.fill(q, 9, v, q, 8 + u, v, L.up) if u else None
                self.trim(q, 9 + u, -2, "north", MULTI, 0, 0)
        for v in range(d):
            for u in (3, w - 4):
                self.fill(u, 9, v, u, 14, v, log(L.post) if v % 4 == 0 or v == d - 1 else L.up)
                if v % 4 in (2, 3) and 0 < v < d - 1: self.fill(u, 13, v, u, 14, v, GLASS)
        for v in (0, d - 1): self.fill(3, 9, v, w - 4, 14, v, L.up)
        for v in range(1, d - 1): self.put(3, 11, v, log(L.post, "z")); self.put(w - 4, 11, v, log(L.post, "z"))
        peak = self.pitched(2, w - 3, 0, d - 1, 15, steep=True)
        c = w // 2
        for u in (c - 3, c - 2, c - 1, c, c + 1, c + 2, c + 3):   # a great window in tall lights
            top = {0: 23, 1: 21, 2: 19, 3: 17}[abs(u - c)]
            self.fill(u, 10, 0, u, top, 0, log(L.post) if abs(u - c) % 2 else GLASS)
        for y in (14, 18): self.fill(c - 3, y, 0, c + 3, y, 0, log(L.post, "x"))
        for i in range(1, 6):                                   # crossed canes over the gable
            for s in (-1, 1): self.put(c + s * i, peak + i - 1, -1, "xmas:candy_cane_block[axis=y]"); self.put(c + s * i, peak + i, -1, "xmas:candy_cane_block[axis=y]")
        self.put(c, peak, -1, CANE); self.put(c, peak - 1, -1, CANE)
        for v in range(d - 1, 2, -6): self.put(c, peak + 1, v, "gold_block")
        self.windows([(2, 3), (w - 4, w - 3)], 7); self.around(5, GOLD_BERRY, MULTI); self.canopy(); self.sides_high()

    def upper(self, s):
        """The gallery is part of the hall: chandeliers over the table, and beams across."""
        w, d, c = self.w, self.d, self.w // 2
        for v in range(4, d - 2, 4):
            for u in range(4, w - 4): self.put(u, 14, v, log(self.look.post, "x"))
            for host in ("north", "south"):
                for u in range(4, w - 4): self.trim(u, 14, v + (-1 if host == "north" else 1), host, MULTI, GARLAND)
        for v in range(6, d - 4, 5):
            for y in range(11, next(q for q in range(12, 40) if not self.air(c, q, v))): self.put(c, y, v, CHAIN)
            for a in range(-2, 3):
                for b in range(-2, 3):
                    if max(abs(a), abs(b)) == 2 and abs(a) + abs(b) < 4 or (a == 0) != (b == 0): self.put(c + a, 10, v + b, log(self.look.post, "x" if b in (0,) else "z"))
            self.put(c, 10, v, CANE)
            for a, b in ((-2, -1), (-2, 1), (2, -1), (2, 1), (-1, -2), (1, -2), (-1, 2), (1, 2)): self.put(c + a, 9, v + b, HANG)
        self.furnish(6, "meeting", self.lane(1) | {(u, v) for u in range(4, w - 3) for v in range(4, d - 3)} | {(u, v) for u in range(w) for v in (3, d - 4)}, "none")


class Inn(Grand):
    floors, themes = 4, ("guests", "guests", "family")

    def shape(self):
        w, d, L = self.w, self.d, self.look
        coats = ("yellow_terracotta", "smooth_sandstone", "red_terracotta")
        self.hearth = d - 4
        self.ground()
        for s in (1, 2, 3):
            self.deck(5 * s); self.walls(5 * s + 1, 5 * s + 4, coats[s - 1], post=log(L.post))
            for u in range(3, w - 7, 4): self.fill(u, 5 * s + 1, 0, u, 5 * s + 4, 0, log(L.post))
        peak = self.pitched(0, w - 1, 0, d - 1, 20, swap=True, wall=coats[0])
        cu, cv, R = w - 4, 3, 3.7                               # the turret: round the front corner
        for u in range(w - 8, w):
            for v in range(0, 8):
                far = math.hypot(u - cu, v - cv); out = u > cu and v < cv
                if out and far > R: self.fill(u, 6, v, u, 24, v, AIR); self.put(u, 5, v, slab("dark_oak") if self.jet else log(L.post, "x")); self.outside.add((u, v))
                elif far > R - 1 and far <= R:
                    self.fill(u, 6, v, u, 19, v, coats[1]) if out or u > cu + 2 or v < 1 else None
                    self.fill(u, 20, v, u, 25, v, coats[1])
                elif far <= R: self.fill(u, 21, v, u, 40, v, AIR)
        for y in (10, 15, 20, 25):
            for u in range(w - 8, w):
                for v in range(0, 8):
                    if R - 1 < math.hypot(u - cu, v - cv) <= R and (y > 19 or u > cu and v < cv or v < 1): self.put(u, y, v, log(L.post, "x"))
        for y in (7, 12, 17, 22):                               # its windows
            for a in (-55, -20, 25) if y < 20 else range(0, 360, 60):
                u, v = round(cu + 3.2 * math.cos(math.radians(a))), round(cv + 3.2 * math.sin(math.radians(a if y > 19 else -abs(a) if a != 25 else -90)))
                for q in (0, 1): self.put(u, y + q, v, GLASS) if not self.air(u, y + q, v) else None
        for k in range(13):                                     # and its pointed roof
            r = 4.6 - k * .36
            for u in range(cu - 5, cu + 6):
                for v in range(cv - 5, cv + 6):
                    if math.hypot(u - cu, v - cv) <= r and (math.hypot(u - cu, v - cv) > r - 1.6 or r < 1.7): self.put(u, 26 + k, v, L.roof)
        self.put(cu, 39, cv, CANE); self.put(cu, 40, cv, CANE); self.put(cu, 41, cv, GLOW)
        for c in (3, 8): self.high_dormer(c, 20, coats[0])
        runs = [(1, 2), (5, 6), (8, 9)]
        for y in (7, 12, 17): self.windows(runs, y, box=y != 12, shut=y != 17)
        if all(self.open_(u, -1, 10) and self.open_(u, -2, 10) for u in range(0, 11)):  # a balcony along the third floor
            for u in range(0, 11):                              # two deep, as the owner made it
                for v in (-1, -2): self.put(u, 10, v, slab("dark_oak", "top"))
                self.put(u, 11, -2, BARS); self.trim(u, 10, -3, "north", MULTI, 0)
            for u in (0, 10): self.put(u, 11, -1, BARS)
            for v in (-1, -2): self.trim(-1, 10, v, "east", MULTI, 0); self.trim(11, 10, v, "west", MULTI, 0)
        self.around(5, GARLAND); self.band(15, GOLD_BERRY, WARM, u1=w - 7); self.canopy(); self.sides_high()

    def high_dormer(self, c, y, wall):
        L = self.look
        for v in range(0, 5):
            for a in (-1, 0, 1):
                top = y + 4 - abs(a)
                if y + v >= top: self.put(c + a, top, v, L.roof) if y + v == top else None; continue
                self.fill(c + a, y + v, v, c + a, top - 1, v, wall if v == 0 or abs(a) == 1 else AIR)
                self.put(c + a, top, v, L.roof if a == 0 else stairs(L.tile, "east" if a < 0 else "west"))
        for q in (1, 2): self.put(c, y + q, 0, GLASS)


class Guild(Grand):
    floors, themes = 3, ("meeting", "archive")

    def shape(self):
        w, d, L = self.w, self.d, self.look
        parts = [(0, 6, "red_terracotta", 0), (7, w - 8, "smooth_sandstone", 4), (w - 7, w - 1, "green_terracotta", 1)]
        self.ground()
        for s in (1, 2): self.deck(5 * s, "smooth_quartz"); self.walls(5 * s + 1, 5 * s + 4, L.up)
        for u in range(7, w - 7):                               # a top floor under the tallest roof
            for v in range(d): self.put(u, 15, v, "smooth_quartz" if u in (7, w - 8) or v in (0, d - 1) else self.floor(u, v, 15))
        for a, b, coat, more in parts:
            span, c = b - a + 1, (a + b) / 2
            for y in range(6, 15 + more):
                for u in range(a, b + 1): self.put(u, y, 0, "smooth_quartz" if u in (a, b) else coat) if y != 10 else None
            for u in range(a, b + 1):                           # steps up to the top, each two high with a white cap
                s = min(u - a, b - u)
                top = 15 + more + 2 * s + (1 if span > 7 else 0)
                self.fill(u, 15 + more, 0, u, top, 0, coat); self.put(u, top + 1, 0, slab("smooth_quartz")); self.trim(u, top, -1, "north", MULTI, 0)
            peak = 15 + more + 2 * ((span - 1) // 2) + (1 if span > 7 else 0)
            for u in {math.floor(c), math.ceil(c)}: self.put(u, peak + 1, 0, "gold_block")
            for u in range(a, b + 1):                           # the roof behind is as steep and as tall as its gable (owner: it was only a front)
                s = min(u - a, b - u); mid = span % 2 and s == span // 2
                low = 14 + more + 2 * s
                for v in range(1, d): self.put(u, low, v, L.roof); self.put(u, low + 1, v, L.roof if mid else stairs(L.tile, "east" if u < c else "west"))
                self.fill(u, 15, d - 1, u, low, d - 1, L.up)
                if u in (a, b) and more: self.fill(u, 15, 1, u, low, d - 2, L.up)
            for u in {math.floor(c), math.ceil(c)}: self.fill(u, 17 + more // 4, d - 1, u, 18 + more // 4, d - 1, GLASS)
            lights = [(math.floor(c) - 1, math.ceil(c) + 1)]
            self.windows(lights, 7); self.windows(lights, 12, box=False)
            for y in range(17 if more == 4 else 16 + more, 19 + more): [self.put(u, y, 0, GLASS) for u in {math.floor(c), math.ceil(c)}]
            for n, u in enumerate((a + 1, b - 1)):
                if self.open_(u, -1, 9): self.put(u, 13, -1, f"{('red', 'green', 'yellow', 'light_blue')[(a + n) % 4]}_wall_banner[facing=south]", {"id": "minecraft:banner", "patterns": [{"pattern": "minecraft:border", "color": "yellow"}, {"pattern": "minecraft:flower", "color": "white"}]})
        for v in range(d):                                      # lights along the eaves and up the back (owner)
            for u, f in ((-1, "east"), (w, "west")): self.trim(u, 14, v, f, MULTI, 0)
        for a, b, _, more in parts:
            for u in range(a, b + 1): self.trim(u, 14 + more + 2 * min(u - a, b - u), d, "south", MULTI, 0)
        m = w // 2                                              # the town clock's place: a golden sun over the middle
        for u in (m - 1, m): self.put(u, 24, 0, "gold_block")
        self.around(5, GOLD_BERRY, MULTI); self.band(10, GARLAND); self.canopy(); self.sides_high()

    def inside(self):
        """The top floor's stairs go up through the archive. The rest is furnished first, just as it was, so the houses after this one are too."""
        super().inside()
        w, d, u, v0 = self.w, self.d, 8, 4
        for v in range(v0 - 1, v0 + 6):
            for a in (u, u + 1):
                for y in range(11, 15): self.put(a, y, v, AIR)
        import village_rooms
        state = rnd.getstate(), village_rooms.rnd.getstate()
        self.flight(3, u, v0, True)
        keep = {(u + a, v) for a in (0, 1, 2) for v in range(v0 - 1, v0 + 7)}
        was = self.outside                                      # nothing out in the valleys between the roofs
        self.outside = was | {(a, v) for a in range(w) for v in range(d) if not 7 < a < w - 8}
        self.furnish(16, "study", keep)
        self.outside = was
        for a in range(10, w - 8, 3):
            for v in range(2, d - 1, 4): self.hang(a, 16, v)
        rnd.setstate(state[0]); village_rooms.rnd.setstate(state[1])
        self.E = 19                                             # so the checks look up there too


DESIGNS = {"santa": Santa, "post": Post, "feast": Feast, "inn": Inn, "guild": Guild}
