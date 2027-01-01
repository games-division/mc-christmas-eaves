"""What's in the upstairs rooms of Santa's village (FROSTHEIM.md): furniture against the walls, something in the middle, beams overhead.

Each piece of furniture is drawn once, against a wall behind it: i along the wall, k out into the room, facing OUT into the room, IN to
the wall, L and R along it. House in village_houses.py finds the walls and turns the pieces to suit.
"""
import random
import re

from village_trim import GARLAND, GOLD_BERRY, MULTI, UP, WHITE_BERRY

rnd = random.Random(77)
WAY = {"north": (0, 1), "south": (0, -1), "east": (1, 0), "west": (-1, 0)}      # as (u, v): north goes back from the street
LEFT = {"south": "east", "north": "west", "east": "north", "west": "south"}
BACK = {"south": "north", "north": "south", "east": "west", "west": "east"}
WOODS = ("spruce", "dark_oak", "birch", "cherry", "mangrove", "oak")
COLOURS = ("red", "green", "white", "light_blue", "yellow", "pink", "lime", "orange", "purple")
CANDLE = "red_candle[candles=3,lit=true,waterlogged=false]"
LAMP = "lantern[hanging=false,waterlogged=false]"
FULL = "chiseled_bookshelf[facing=OUT," + ",".join(f"slot_{k}_occupied={'false' if k == 2 else 'true'}" for k in range(6)) + "]"


def st(k, facing, half="bottom"): return f"{k}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def sl(k, half="top"): return f"{k}_slab[type={half},waterlogged=false]"


def door(k, facing): return f"{k}_trapdoor[facing={facing},half=bottom,open=true,powered=false,waterlogged=false]"


def small(): return rnd.choice(["potted_red_tulip", "potted_fern", "potted_poppy", "potted_blue_orchid", "potted_white_tulip", "potted_cornflower", CANDLE, LAMP, "xmas:set_down_mug", "xmas:plate"])


# ---------------------------------------------------------------- pieces: (length, depth, tall?, how)
def bed(p, h):
    c = rnd.choice(COLOURS)
    p(0, 0, 0, f"{c}_bed[facing=IN,occupied=false,part=head]"); p(0, 1, 0, f"{c}_bed[facing=IN,occupied=false,part=foot]")
    p(1, 0, 0, "barrel[facing=up,open=false]"); p(1, 0, 1, rnd.choice([CANDLE, LAMP, "potted_poppy"]))


def four_poster(p, h):
    c, w = rnd.choice(COLOURS), rnd.choice(WOODS)
    for i in (1, 2): p(i, 0, 0, f"{c}_bed[facing=IN,occupied=false,part=head]"); p(i, 1, 0, f"{c}_bed[facing=IN,occupied=false,part=foot]")
    for i in (0, 3):
        for k in (0, 1):
            for y in (0, 1): p(i, k, y, f"{w}_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
    for i in range(4):
        for k in (0, 1): p(i, k, 2, sl(w, "bottom"))


def bunk(p, h):
    a, b = rnd.sample(COLOURS, 2)
    for y, c in ((0, a), (2, b)): p(0, 0, y, f"{c}_bed[facing=IN,occupied=false,part=head]"); p(0, 1, y, f"{c}_bed[facing=IN,occupied=false,part=foot]")
    for k in (0, 1): p(0, k, 1, sl("spruce"))
    for y in (0, 1): p(1, 0, y, "bookshelf"); p(1, 1, y, "ladder[facing=OUT,waterlogged=false]")
    p(1, 0, 2, "xmas:small_present")


def wardrobe(p, h):
    w = rnd.choice(WOODS)
    for i in (0, 1):
        for y in (0, 1): p(i, 0, y, f"{w}_planks"); p(i, 1, y, door(w, "OUT"))
    p(0, 0, 2, rnd.choice(["xmas:medium_present", "red_wool", "barrel[facing=OUT,open=false]"])); p(1, 0, 2, "xmas:small_present")


def bookcase(p, h):
    for i in (0, 1):
        for y in (0, 1): p(i, 0, y, "bookshelf" if (i + y) % 2 else FULL)
    p(rnd.randrange(2), 0, 2, small())


def desk(p, h):
    w = rnd.choice(WOODS)
    p(0, 0, 0, st(w, "R", "top")); p(1, 0, 0, sl(w)); p(2, 0, 0, st(w, "L", "top"))
    p(0, 0, 1, LAMP); p(2, 0, 1, small()); p(1, 1, 0, st(rnd.choice(WOODS), "OUT"))
    h.shelf_at(p, 1, 2)


def dresser(p, h):
    for i in (0, 1): p(i, 0, 0, "barrel[facing=OUT,open=false]"); p(i, 0, 1, small())
    p.banner(0, 2) if rnd.random() < .5 else h.shelf_at(p, 1, 2)


def sofa(p, h):
    w = rnd.choice(("crimson", "warped", "cherry", "mangrove"))
    p(0, 0, 0, st(w, "IN")); p(1, 0, 0, st(w, "IN")); p(2, 0, 0, st(w, "IN"))
    p(1, 1, 0, None); p.banner(1, 2)


def toys(p, h):
    p(0, 0, 0, "chest[facing=OUT,type=single,waterlogged=false]"); p(1, 0, 0, "note_block[instrument=harp,note=0,powered=false]"); p(1, 0, 1, "xmas:small_present")
    p(2, 0, 0, f"{rnd.choice(COLOURS)}_wool"); p(2, 0, 1, f"{rnd.choice(COLOURS)}_wool" if rnd.random() < .5 else "xmas:gumdrop[colour=red]")
    h.shelf_at(p, 0, 2, ["xmas:gingerbread_man", "slime_ball", "minecart"])


def bath(p, h):
    p(0, 0, 0, "water_cauldron[level=3]"); p(1, 0, 0, "water_cauldron[level=3]"); p(2, 0, 0, "smooth_quartz"); p(2, 0, 1, "potted_fern")
    for i in (0, 1): p(i, 1, 0, "white_carpet")
    p(0, 0, 2, f"{rnd.choice(COLOURS)}_wall_banner[facing=OUT]")


def sewing(p, h):
    a, b, c = rnd.sample(COLOURS, 3)
    p(0, 0, 0, "loom[facing=OUT]"); p(1, 0, 0, f"{a}_wool"); p(1, 0, 1, f"{b}_wool"); p(2, 0, 0, f"{c}_wool"); p(0, 1, 0, st("spruce", "OUT"))
    h.shelf_at(p, 2, 2, ["string", "shears", "xmas:holly_jumper"])


def music(p, h):
    for i in (0, 1, 2): p(i, 0, 0, st("dark_oak", "IN", "top")); p(i, 0, 1, ("white_carpet", "black_carpet")[i % 2])
    p(1, 1, 0, st("spruce", "OUT")); p(3, 0, 0, "jukebox[has_record=false]"); p(3, 0, 1, CANDLE)


def study(p, h):
    p(0, 0, 0, "lectern[facing=OUT,has_book=false,powered=false]"); p(1, 0, 0, "cartography_table"); p(1, 0, 1, LAMP)
    for y in (0, 1, 2): p(2, 0, y, "bookshelf")


def stove(p, h):
    p(0, 0, 0, "furnace[facing=OUT,lit=true]"); p(0, 0, 1, "xmas:set_down_mug"); p(1, 0, 0, sl("spruce")); p(1, 0, 1, small())
    h.shelf_at(p, 1, 2, ["xmas:mug", "bread", "cookie"])


def crates(p, h):
    p(0, 0, 0, "barrel[facing=up,open=false]"); p(0, 0, 1, "barrel[facing=OUT,open=false]"); p(1, 0, 0, "barrel[facing=OUT,open=false]")
    if rnd.random() < .5: p(0, 0, 2, h.prop()); p(1, 0, 1, "xmas:small_present")
    else: p(1, 0, 1, h.prop())
    p(1, 1, 0, rnd.choice(["xmas:medium_present", "chest[facing=OUT,type=single,waterlogged=false]", None]))


def stock(p, h):
    for i in range(3): p(i, 0, 0, h.prop(i)); h.shelf_at(p, i, 1); h.shelf_at(p, i, 2)


def bench(p, h):
    p(0, 0, 0, "crafting_table"); p(1, 0, 0, sl("spruce")); p(2, 0, 0, rnd.choice(["smithing_table", "fletching_table", "loom[facing=OUT]"]))
    p(1, 0, 1, h.prop(1)); p(2, 0, 1, LAMP); p(1, 1, 0, st("spruce", "OUT")); h.shelf_at(p, 0, 2); h.shelf_at(p, 1, 2)


def odd(p, h):
    a = rnd.randrange(6)
    if a == 0: p(0, 0, 0, "barrel[facing=up,open=false]"); p(0, 0, 1, small())
    elif a == 1: p(0, 0, 0, "decorated_pot[cracked=false,facing=OUT,waterlogged=false]")
    elif a == 2: p(0, 0, 0, f"xmas:{rnd.choice(('large', 'medium'))}_present")
    elif a == 3: p(0, 0, 0, "bookshelf"); p(0, 0, 1, small())
    elif a == 4: p(0, 0, 0, "chest[facing=OUT,type=single,waterlogged=false]")
    else: p(0, 0, 0, "potted_azalea_bush")


PIECES = {bed: (2, 2, 0), four_poster: (4, 2, 1), bunk: (2, 2, 1), wardrobe: (2, 2, 1), bookcase: (2, 1, 1), desk: (3, 2, 1), dresser: (2, 1, 1), sofa: (3, 1, 1), toys: (3, 1, 1), bath: (3, 2, 1),
          sewing: (3, 2, 1), music: (4, 2, 0), study: (3, 1, 1), stove: (2, 1, 1), crates: (2, 2, 0), stock: (3, 1, 1), bench: (3, 2, 1), odd: (1, 1, 0)}
THEMES = {"bedroom": [four_poster, wardrobe, dresser, bath, bookcase, sofa, odd], "nursery": [bunk, toys, bunk, desk, bookcase, toys, wardrobe], "study": [desk, bookcase, study, sofa, bookcase, bed, dresser],
          "sewing": [sewing, bed, wardrobe, sewing, dresser, bookcase], "music": [music, sofa, bookcase, bed, dresser, study], "family": [bunk, four_poster, toys, wardrobe, dresser, bath],
          "store": [stock, crates, bench, crates, stock, crates], "flat": [four_poster, stove, wardrobe, desk, sofa, bookcase, bath], "workroom": [bench, stock, crates, bench, stove, stock],
          "santa": [four_poster, wardrobe, bath, dresser, sofa, bookcase, bookcase], "archive": [bookcase, study, desk, bookcase, study, bookcase], "toys": [toys, stock, toys, bookcase, bench, toys],
          "sorting": [stock, crates, desk, stock, crates, study], "guests": [bed, wardrobe, bed, dresser, bed, desk, four_poster, bath], "meeting": [bookcase, sofa, study, bookcase, dresser, sofa]}


class Piece:
    """Puts blocks down for one piece of furniture."""
    def __init__(self, h, cells, y, out): self.h, self.cells, self.y, self.out = h, cells, y, out

    def turn(self, name):
        way = {"OUT": self.out, "IN": BACK[self.out], "L": LEFT[self.out], "R": BACK[LEFT[self.out]]}
        return re.sub(r"facing=(OUT|IN|L|R)\b", lambda m: "facing=" + way[m[1]], name)

    def __call__(self, i, k, dy, name, nbt=None):
        if name is None: return
        u, v = self.cells[i][k]
        if self.h.air(u, self.y + dy, v): self.h.put(u, self.y + dy, v, self.turn(name), nbt)

    def banner(self, i, dy):
        a, b = rnd.sample(COLOURS, 2)
        self(i, 0, dy, f"{a}_wall_banner[facing=OUT]", {"id": "minecraft:banner", "patterns": [{"pattern": f"minecraft:{rnd.choice(('rhombus', 'cross', 'border', 'stripe_center', 'flower', 'triangles_bottom'))}", "color": b}, {"pattern": "minecraft:curly_border", "color": rnd.choice(("white", "yellow"))}]})


class Rooms:
    """Mixed into House."""
    def prop(self, n=None):
        good = [q for q in self.props if "water" not in q and "campfire" not in q] or ["xmas:small_present", "bookshelf", "red_wool"]
        return re.sub(r"facing=(south|north|east|west)", "facing=OUT", good[(rnd.randrange(9) if n is None else n) % len(good)])

    def shelf_at(self, p, i, dy, goods=None):
        u, v = p.cells[i][0]
        if not self.air(u, p.y + dy, v) or not self.wall(u, p.y + dy, v, BACK[p.out]): return
        old = self.goods
        self.goods = goods or old or ["book", "xmas:mug", "clock"]
        self.shelf(u, p.y + dy, v, p.out, rnd.randrange(5)); self.goods = old

    def wall(self, u, y, v, way):
        """Is there something to stand against that way?"""
        a, b = WAY[way]
        return not self.air(u + a, y, v + b) and "glass" not in self.at(u + a, y, v + b)

    def furnish(self, y, theme, keep, middle=None):
        """Fills one floor: round the walls, then the middle."""
        w, d = self.w, self.d
        free = {(u, v) for u in range(1, w - 1) for v in range(1 - self.jet, d - 1) if (u, v) not in self.outside and self.air(u, y, v) and self.air(u, y + 1, v) and not self.air(u, y - 1, v)}
        used, order = set(keep), list(THEMES[theme])
        start = rnd.randrange(len(order)); order = order[start:] + order[:start]
        for out in ("south", "west", "north", "east"):
            a, b = WAY[BACK[out]]; c, e = WAY[LEFT[out]]
            row = [q for q in free if (q[0] + a, q[1] + b) not in free and not self.air(q[0] + a, y, q[1] + b)]
            row.sort(key=lambda q: (q[0] * a + q[1] * b, -(q[0] * c + q[1] * e)))
            n = 0
            while n < len(row):
                u, v = row[n]
                tries = order + [odd]
                for piece in tries:
                    size, deep, tall = PIECES[piece]
                    cells = [[(u - c * i - a * k, v - e * i - b * k) for k in range(deep)] for i in range(size)]
                    flat = [q for s in cells for q in s]
                    if any(q not in free or q in used for q in flat): continue
                    if any(self.air(s[0][0] + a, y, s[0][1] + b) for s in cells): continue
                    if tall and any(not self.wall(s[0][0], y + 1, s[0][1], BACK[out]) or not self.air(s[0][0], y + 2, s[0][1]) for s in cells): continue
                    piece(Piece(self, cells, y, out), self)
                    used |= set(flat)
                    if piece is not odd: order.remove(piece); order.append(piece)
                    n += size - 1; break
                n += 1
        left = free - used
        for n in range(4 if self.big else 1):                   # a large room has several things going on in it
            spot = self.middle(y, left, (middle or theme) if n == 0 else rnd.choice(("table", "store", "family", "tree", "table")))
            if not spot or middle == "none": break
            u, v, a, b = spot; left -= {(i, k) for i in range(u - 1, u + a + 1) for k in range(v - 1, v + b + 1)}

    def middle(self, y, free, theme):
        """The largest clear patch gets a rug with a border, and something on it."""
        best = None
        for (u, v) in free:
            for a in range(7, 2, -1):
                for b in range(7, 2, -1):
                    if best and a * b <= best[0]: continue
                    if all((u + i, v + k) in free for i in range(a) for k in range(b)): best = (a * b, u, v, a, b)
        if not best or theme == "none": return
        _, u0, v0, a, b = best
        if a > 3 and b > 3: u0, v0, a, b = u0 + (a > 4), v0 + (b > 4), a - (a > 4), b - (b > 4)
        c1, c2 = rnd.sample(COLOURS, 2)
        cu, cv = u0 + a // 2, v0 + b // 2
        things = {}
        kind = {"nursery": "train", "toys": "train", "family": rnd.choice(("train", "table")), "store": "packing", "workroom": "packing", "sorting": "packing"}.get(theme, "tree" if theme == "tree" else rnd.choice(("table", "table", "tree", "tea")))
        if kind == "train" and a >= 3 and b >= 3 and self.air(cu, y + 2, cv):
            ring = {(-1, 1): "south_east", (0, 1): "east_west", (1, 1): "south_west", (1, 0): "north_south", (1, -1): "north_west", (0, -1): "east_west", (-1, -1): "north_east", (-1, 0): "north_south"}
            for q, shape in ring.items(): things[cu + q[0], cv + q[1]] = f"rail[shape={shape},waterlogged=false]"
            things[cu, cv] = rnd.choice(["xmas:gingerbread_house[facing=south]", "xmas:large_present", "xmas:gumdrop[colour=green]"])
        elif kind == "packing":
            things[cu, cv], things[cu - 1, cv] = "spruce_planks", "spruce_planks"
            self.put(cu, y + 1, cv, "xmas:medium_present"); self.put(cu - 1, y + 1, cv, rnd.choice([LAMP, "xmas:small_present", CANDLE]))
        elif kind == "tree": self.tree(cu, y, cv); things[cu, cv] = None
        else:
            w = rnd.choice(WOODS)
            things[cu, cv] = sl(w); self.put(cu, y + 1, cv, small())
            things[cu - 1, cv] = st(rnd.choice(WOODS), "west"); things[cu + 1, cv] = st(rnd.choice(WOODS), "east")
        for i in range(a):
            for k in range(b):
                q = u0 + i, v0 + k
                name = things.get(q, f"{c1 if i in (0, a - 1) or k in (0, b - 1) else c2 if (i + k) % 2 else c1}_carpet")
                if name and self.air(q[0], y, q[1]): self.put(q[0], y, q[1], name)
        return u0, v0, a, b

    def beams(self):
        """Across the open roof space, with garland, and lanterns under them."""
        w, d, E = self.w, self.d, self.E
        kind = (GARLAND, GOLD_BERRY, WHITE_BERRY)[self.p.x0 % 3]
        log = "stripped_dark_oak_log[axis=%s]" if "dark" in self.look.post or "candy" in self.look.post else "stripped_spruce_log[axis=%s]"
        for n in (range(2 - self.jet, d - 1, 4) if self.gable else range(3, w - 1, 4)):
            line = [(u, n) for u in range(1, w - 1)] if self.gable else [(n, v) for v in range(1 - self.jet, d - 1)]
            if n == self.hearth and self.gable: continue
            for q in line:
                if self.air(q[0], E, q[1]): self.put(q[0], E, q[1], log % ("x" if self.gable else "z"))
            if (n // 4) % 2: continue                           # garland on every other one, so you can still see across
            for q in line:
                for host, (a, b) in WAY.items():
                    if (a if self.gable else b): continue
                    x, z = self.p.at(q[0] - a, q[1] - b)
                    if (q[0] - a, q[1] - b) not in line: self.deco.run(x, E + self.p.level, z, self.face(host), UP, 0, kind)
