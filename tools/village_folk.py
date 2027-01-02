"""Who lives in Santa's village (FROSTHEIM.md): Santa, Mrs Claus and the elves. Works out, from the finished blocks, where each one
sleeps, works, eats and spends the evening, and every way they walk between those places, so the game never has to find a way itself.
Written to data/xmas/village_folk.nbt, read by dev.xmas.village.Townsfolk.

A place is a spot to stand, facing something, and what to do there. A day is a list of (time of day, places): from then on they go
round those places, staying a while at each.
"""
import math
import random

import numpy as np
from scipy import sparse
from scipy.sparse import csgraph

import village_houses
import village_square
import village_trades
import village_workshop

SIDES = {"south": (0, 1), "west": (-1, 0), "north": (0, -1), "east": (1, 0)}
YAW = {"south": 0, "west": 90, "north": 180, "east": 270}
SIDES_CLOCKWISE = ("north", "east", "south", "west")
BACK = {"south": "north", "north": "south", "east": "west", "west": "east"}
PAVED, HUG, SNOW, ICE, UP, TABLE, DANCING = 1.0, .7, 1.4, 4.0, .4, 60.0, 8.0
ELVES = ("Pip", "Juniper", "Bramble", "Tansy", "Fizz", "Clove", "Marzipan", "Bertie", "Holly", "Nutmeg", "Rowan", "Toffee", "Wink", "Sorrel", "Dot", "Barnaby", "Saffron", "Tuppence", "Ginger", "Moss",
         "Pepper", "Thistle", "Buttons", "Wren", "Cricket", "Hazel", "Truffle", "Figgy", "Ivy", "Crumpet", "Bobbin", "Jingle", "Teasel", "Plum", "Maple", "Dash", "Sprocket", "Violet", "Nib", "Pudding",
         "Fern", "Twill", "Almond", "Quill", "Robin", "Treacle", "Minty", "Poppet", "Candle", "Birch", "Whistle", "Sage", "Tinker", "Honey", "Acorn", "Pippin", "Spruce", "Bluebell", "Mittens", "Rusty",
         "Clementine", "Snap", "Velvet", "Cobble", "Marigold", "Flint", "Twinkle", "Oswin", "Peaches", "Nettle", "Bauble", "Merry", "Tumble", "Lark", "Cinnamon", "Hopper", "Willow", "Scrap", "Posy", "Kit", "Bunting", "Damson", "Garnet", "Wisp",
         *(f"{a}{b}" for a, b in (("Snow", "drop"), ("Snow", "bell"), ("Star", "light"), ("Star", "ling"), ("Butter", "scotch"), ("Honey", "bun"), ("Honey", "comb"), ("Shoe", "string"), ("Butter", "cup"), ("Thimble", "weed"), ("Bell", "wether"), ("Mistle", "thrush"),
                                  ("Apple", "jack"), ("Corn", "flake"), ("Ginger", "snap"), ("Short", "bread"), ("Butter", "nut"), ("Pepper", "corn"), ("Tinder", "box"), ("Hedge", "row"), ("Goose", "berry"), ("Black", "berry"), ("Elder", "berry"), ("Cran", "berry"))),
         "Tibb", "Mopsy", "Noggin", "Waffle", "Biscuit", "Crinkle", "Doodle", "Fidget", "Giggle", "Humble", "Jigsaw", "Kettle", "Lollipop", "Mumble", "Noodle", "Oats", "Parsnip", "Quince", "Rhubarb", "Scamper", "Tulip", "Umber", "Vanilla", "Whisker", "Yarrow", "Zest",
         "Aster", "Briar", "Cocoa", "Daisy", "Elm", "Finch", "Gravy", "Hobnob", "Icicle", "Jasper", "Kipper", "Linnet", "Magpie", "Nougat", "Olive", "Pecan", "Quibble", "Raisin", "Syrup", "Trifle", "Udo", "Verbena", "Wicket", "Yule", "Ziggy",
         "Amber", "Bilberry", "Chestnut", "Dapple", "Eider", "Flurry", "Glimmer", "Hiccup", "Inkpot", "Jumble", "Knapsack", "Lantern", "Mulberry", "Nightcap", "Orchard", "Pumpkin", "Quiver", "Ruffle", "Sixpence", "Tassel", "Twig", "Velour", "Woolly", "Ribbons", "Slipper",
         "Anise", "Barley", "Caraway", "Dill", "Endive", "Filbert", "Gumdrop", "Hickory", "Junket", "Kale", "Lavender", "Macaroon", "Nib-Nib", "Oatcake", "Praline", "Radish", "Sherbet", "Tapioca", "Tuffet", "Wafer", "Pickle", "Puffin", "Pebble", "Pom-Pom", "Skittle", "Spindle", "Sprig", "Tumbler", "Trinket", "Wobble",
         "Applecore", "Bristle", "Clementina", "Dormouse", "Eggnog", "Foxglove", "Gooseberry-Jam", "Hopscotch", "Inglenook", "Jollity", "Knickknack", "Lacewing", "Marmalade", "Nutshell", "Oddment", "Popcorn", "Quicksilver", "Rosehip", "Snuffbox", "Teacake", "Underhill", "Vellum", "Wishbone", "Yoyo",
         "Acre", "Bracken", "Catkin", "Dewdrop", "Everett", "Fable", "Gable", "Hamper", "Ingot", "Jovial", "Kindle", "Lozenge", "Mosaic", "Nestle", "Otter", "Parcel", "Quartz", "Rascal", "Sorbet", "Thatch", "Upton", "Violin", "Wassail", "Yonder", "Zinnia",
         "Bodkin", "Larkspur", "Muffin", "Fennel", "Ribbon", "Sparrow", "Cedar", "Nimble", "Sugarplum", "Tack", "Primrose", "Ember", "Frost", "Dumpling", "Heather", "Pocket")


class Ways:
    """Everywhere someone two blocks high can stand, and how to get about."""

    def __init__(self, g):
        self.g = g
        B, self.o = g["B"], (g["X0"], g["Y0"], g["Z0"])
        self.names = [n.split(":", 1)[1] if ":" in n.split("[")[0] else n for n in g["PALETTE"]]
        base, soft, clear, _ = village_houses.kinds(g)
        self.base = np.array(base, object)
        soft = soft | np.array([n.endswith("_fence_gate") and "open=true" in full for n, full in zip(base, self.names)]) | np.array([n in ("rose_bush", "firefly_bush", "air") for n in base])
        stairs = np.array([n.endswith("_stairs") and "half=bottom" in f for n, f in zip(base, self.names)])
        slab = np.array([n.endswith("_slab") for n in base]); table = np.array([n == "spruce_slab" and "type=top" in f or n == "birch_slab" and "type=top" in f for n, f in zip(base, self.names)])
        floor = (~clear & ~soft | stairs | slab | np.array([n.endswith("glass") for n in base])) & ~table & ~np.array([n in ("witch_oven", "campfire", "barrel", "crafting_table", "loom", "smoker", "furnace", "bookshelf", "coal_block", "note_block", "jukebox", "target") for n in base])
        ice = np.array([n in ("packed_ice", "blue_ice") for n in base])
        S = soft[B]
        stand = np.zeros_like(S)
        stand[:, 1:-1] = S[:, 1:-1] & S[:, 2:] & floor[B[:, :-2]]
        # The leaves of the round-topped doors stand open here, at each side of the way through.
        for f, (dx, dz) in SIDES.items():
            leaf = np.array([n.startswith("arched_door") and f"facing={f}" in n or n.startswith("xmas:arched_door") and f"facing={f}" in n for n in self.names])[B]
            ax = 0 if dx == 0 else 2
            end = leaf & ~(np.roll(leaf, 1, ax) & np.roll(leaf, -1, ax))
            for d in range(3): stand &= ~np.roll(end, (-dx * d, -dz * d), (0, 2))
        self.soft, self.S, self.stand = soft, S, stand
        # Tops of furniture: little islands that no stairs lead to.
        from scipy import ndimage
        flat = np.zeros((3, 3, 3), bool); flat[:, 1, 1] = flat[1, 1, :] = True
        lab, n = ndimage.label(stand, flat)
        size = np.bincount(lab.ravel(), minlength=n + 1)
        under = np.zeros_like(B); under[:, 1:] = B[:, :-1]
        flight = np.zeros_like(stand)
        for f, (dx, dz) in SIDES.items():
            kind = stairs & np.array([f"facing={f}" in q for q in self.names]); K = kind[under] & stand
            above = np.zeros_like(K); above[:, :-1] = K[:, 1:]; above = np.roll(above, (-dx, -dz), (0, 2))
            below = np.zeros_like(K); below[:, 1:] = K[:, :-1]; below = np.roll(below, (dx, dz), (0, 2))
            flight |= K & (above | below)
        big = np.zeros(n + 1, bool); big[1:] = size[1:] >= 12
        joins = np.unique(lab[flight]); big[joins] = True
        street = np.zeros_like(stand); street[:, -g["Y0"]:4 - g["Y0"] + 30] = (g["street"] > 0)[:, None, :]
        roofed = np.zeros_like(stand); solid = ~S; acc = np.maximum.accumulate(solid[:, ::-1], 1)[:, ::-1]; roofed[:, :-3] = acc[:, 3:]
        cost = np.full(B.shape, PAVED, np.float32)
        hug = np.zeros_like(cost)
        for ax, by in ((0, 1), (0, -1), (2, 1), (2, -1)): hug += ~np.roll(stand, by, ax)
        cost += np.minimum(hug, 2) * HUG / 2
        cost += np.where(~street & ~roofed, SNOW, 0)
        cost[ice[under]] += ICE
        ground = np.zeros_like(stand); a, b = np.indices(g["H"].shape); ground[a, np.clip(g["H"] + 1 - g["Y0"], 0, B.shape[1] - 1), b] = True
        a, b = np.indices(g["H"].shape); ring = np.hypot(a + g["X0"] - village_square.MAYPOLE[0], b + g["Z0"] - village_square.MAYPOLE[1]) < village_square.RING + .8
        if "HEART" not in g: cost += ring[:, None, :] * DANCING                              # nobody walks through the dancers if they can go round
        cost[~big[lab] & ~ground] += TABLE                      # the ground itself may be in steps, up the cliffs
        self.cost, self.roofed, self.street = cost, roofed, street
        self.num = np.full(B.shape, -1, np.int32); self.at = np.argwhere(stand); self.num[stand] = np.arange(len(self.at))
        self.c = cost[stand]
        rows, cols, w = [], [], []

        def edge(a, b, far):
            ok = (a >= 0) & (b >= 0); a, b = a[ok], b[ok]; ok = np.maximum(self.c[a], self.c[b]) < TABLE; a, b = a[ok], b[ok]     # never over the furniture
            rows.append(a); cols.append(b); w.append(far * (self.c[a] + self.c[b]) / 2)
        N = self.num
        # Banisters: nobody climbs over one, and stairs are only taken from the front.
        rails = np.array([n.startswith("candy_cane_banister") for n in self.names]); self.railed = rails[B]
        across = {f: np.zeros_like(stand) for f in SIDES}         # can't go this way out of here, or into the next from here
        for f in SIDES:
            out = np.zeros_like(stand)
            for face in SIDES:
                right = SIDES_CLOCKWISE[(SIDES_CLOCKWISE.index(face) + 1) % 4]
                for side in ("left", "right"):
                    if f != (right if side == "right" else BACK[right]): continue
                    kinds = rails & np.array([f"facing={face}" in q and (f"side={side}" in q or "side=both" in q) for q in self.names]); out |= kinds[B]
            across[f] = out
        steps = {f: (stairs & np.array([f"facing={f}" in q for q in self.names]))[under] for f in SIDES}
        for f, (dx, dz) in SIDES.items():
            there = np.roll(N, (-dx, -dz), (0, 2)); shut = across[f] | np.roll(across[BACK[f]], (-dx, -dz), (0, 2))
            up = np.full_like(N, -1); up[:, :-1] = there[:, 1:]; up[:, :-2][~S[:, 2:]] = -1
            wrong = np.zeros_like(stand)
            for face, k in steps.items():
                if face != f: wrong[:, :-1] |= np.roll(k & stand, (-dx, -dz), (0, 2))[:, 1:]
            up[wrong] = -1
            there = np.where(shut, -1, there); edge(N, there, 1)
            edge(N, up, 1 + UP); edge(up, N, 1 + UP)
        for dx in (-1, 1):
            for dz in (-1, 1):
                there = np.roll(N, (-dx, -dz), (0, 2))
                there = np.where(self.railed | np.roll(self.railed, (-dx, -dz), (0, 2)) | np.roll(self.railed, -dx, 0) | np.roll(self.railed, -dz, 2), -1, there)
                there = np.where((np.roll(N, -dx, 0) >= 0) & (np.roll(N, -dz, 2) >= 0), there, -1); edge(N, there, math.sqrt(2))
        n = len(self.at)
        self.graph = sparse.csr_matrix((np.concatenate(w), (np.concatenate(rows), np.concatenate(cols))), (n, n))
        _, part = csgraph.connected_components(self.graph, directed=False)
        self.main = part == part[self.n(*g.get("HEART", (0, 1, -72)))]       # somewhere everybody can get to
        self.found = {}

    def n(self, x, y, z):
        q = x - self.o[0], y - self.o[1], z - self.o[2]
        return int(self.num[q]) if all(0 <= a < b for a, b in zip(q, self.num.shape)) else -1

    def ok(self, x, y, z):
        k = self.n(x, y, z)
        return k >= 0 and bool(self.main[k]) and self.c[k] < TABLE

    def name(self, x, y, z): return self.names[self.g["B"][x - self.o[0], y - self.o[1], z - self.o[2]]]

    def kind(self, x, y, z): return self.base[self.g["B"][x - self.o[0], y - self.o[1], z - self.o[2]]]

    def clear(self, x, y, z): return bool(self.S[x - self.o[0], y - self.o[1], z - self.o[2]])

    def look(self, pairs):
        """Finds the ways from every first place to its others, all at once."""
        want = {}
        for a, b in pairs:
            if a != b and (a, b) not in self.found: want.setdefault(min(a, b), set()).add(max(a, b))
        most = sorted(want)
        for i in range(0, len(most), 24):
            some = most[i:i + 24]
            far, prev = csgraph.dijkstra(self.graph, indices=[self.n(*q) for q in some], return_predecessors=True, limit=2500)
            for k, a in enumerate(some):
                for b in want[a]:
                    t = self.n(*b)
                    if not math.isfinite(far[k, t]): continue
                    way = [t]
                    while way[-1] != self.n(*a): way.append(int(prev[k, way[-1]]))
                    way.reverse()
                    points = self.straighten([tuple(int(v) for v in self.at[w] + self.o) for w in way])
                    self.found[a, b] = points; self.found[b, a] = points[::-1]

    def straighten(self, way):
        """Only the corners, cutting across open floor where there's room."""
        out, i = [way[0]], 0
        while i < len(way) - 1:
            j = i + 1
            step = tuple(b - a for a, b in zip(way[i], way[j]))
            while j + 1 < len(way) and tuple(b - a for a, b in zip(way[j], way[j + 1])) == step: j += 1
            if step[1] == 0:
                k = j
                while k + 1 < len(way) and k - i < 24 and way[k + 1][1] == way[i][1]:
                    k += 1
                    if self.open(way[i], way[k]): j = k
            out.append(way[j]); i = j
        return out

    def open(self, a, b):
        far = math.hypot(b[0] - a[0], b[2] - a[2]); most = self.cost[a[0] - self.o[0], a[1] - self.o[1], a[2] - self.o[2]] + HUG
        nx, nz = -(b[2] - a[2]) / far * .42, (b[0] - a[0]) / far * .42
        for t in range(int(far * 4) + 1):
            x, z = a[0] + (b[0] - a[0]) * t / (far * 4), a[2] + (b[2] - a[2]) * t / (far * 4)
            for s in (-1, 0, 1):
                q = round(x + nx * s), a[1], round(z + nz * s); k = self.n(*q)
                if k < 0 or self.c[k] > most or self.railed[q[0] - self.o[0], q[1] - self.o[1], q[2] - self.o[2]]: return False
        return True


def place(at, face, do, stay=None, **more):
    """stay: seconds, least and most."""
    return {"at": tuple(at), "yaw": YAW[face] if isinstance(face, str) else int(face) % 360, "do": do, "stay": stay or (20, 60), **more}


class Town:
    def __init__(self, g):
        self.g, self.rnd = g, random.Random(20261231)
        self.w = Ways(g); self.folk = []; self.chat = []
        self.used = {(village_square.MAYPOLE[0] + i, y, village_square.MAYPOLE[1] + k) for i, k in village_square.disc(village_square.RING + .8) for y in range(4)}
        self.names = list(ELVES); self.rnd.shuffle(self.names)
        self.beds = self.find_beds(); self.seats = self.find_seats()
        self.inside = np.zeros(g["B"].shape[::2], object); self.inside[:] = None      # whose house each place is in
        for h in g["HOUSES"]:
            (ax, az), (bx, bz) = h.p.at(0, 0), h.p.at(h.w - 1, h.d - 1)
            self.inside[min(ax, bx) - g["X0"]:max(ax, bx) + 1 - g["X0"], min(az, bz) - g["Z0"]:max(az, bz) + 1 - g["Z0"]] = h
        self.homes = [b for b in self.beds if (h := self.house(b["head"])) and h.kind == "home"]
        self.benches = [s for s in self.seats if self.public(s["at"])]
        import village_square as square
        self.rides = [s for s in self.benches if math.dist(s["at"], (square.CAROUSEL[0], 1, square.CAROUSEL[1])) < 7]; self.benches = [s for s in self.benches if s not in self.rides]
        print("beds in homes:", len(self.homes), "| seats anyone may use:", len(self.benches))

    def house(self, q): return self.inside[q[0] - self.w.o[0], q[2] - self.w.o[2]]

    def public(self, q):
        """The inn, the feast hall and the like, the workshop's canteen and lounge, and benches in the streets; never someone's home."""
        h = self.house(q)
        if h: return h.kind in ("inn", "feast", "guild") and q[1] < 6 or h.name and h.name[0] in ("The Melting", "The Cocoa") or False
        return q[1] < 28

    # ------------------------------------------------------------ finding places
    def blocks(self, test):
        """Where every block whose name passes is, on the plan."""
        ids = [i for i, n in enumerate(self.w.names) if test(n)]
        return [(tuple(int(v) for v in q + self.w.o), self.w.names[self.g["B"][tuple(q)]]) for q in np.argwhere(np.isin(self.g["B"], ids))]

    def beside(self, cells):
        return next(((c, f) for q in cells for f, (dx, dz) in SIDES.items() for c in [(q[0] + dx, q[1], q[2] + dz)] if self.w.ok(*c)), None)

    def find_beds(self):
        out = []
        for (x, y, z), n in self.blocks(lambda n: "_bed[" in n and "part=head" in n):
            dx, dz = SIDES[n.split("facing=")[1].split(",")[0].rstrip("]")]
            if not self.w.clear(x, y + 1, z) and "_slab[type=top" not in self.w.name(x, y + 1, z): continue      # the bottom bunk is fine, an elf fits; the top one has no floor beside it
            by = self.beside([(x, y, z), (x - dx, y, z - dz)])
            if by: out.append({"head": (x, y, z), "at": by[0]})
        return out

    def find_seats(self):
        out = []
        for (x, y, z), n in self.blocks(lambda n: "_stairs[" in n and "half=bottom" in n and "shape=straight" in n):
            f = n.split("facing=")[1].split(",")[0]; dx, dz = SIDES[f]
            if n.startswith(("birch_stairs", "stone", "cobble", "polished", "andesite", "xmas:", "red_roof", "gingerbread")) or not self.w.clear(x, y + 1, z): continue
            if self.w.name(x + dx, y + 1, z + dz).startswith(n.split("[")[0]) or self.w.name(x - dx, y - 1, z - dz).startswith(n.split("[")[0]): continue       # a step
            front = (x - dx, y, z - dz)
            side = next((q for q in [front, (x + dz, y, z + dx), (x - dz, y, z - dx)] if self.w.ok(*q)), None)
            if side: out.append(place(side, BACK[f], "sit", (60, 160), seat=(x, y, z)))
        return out

    def counters(self, box, y):
        """Places to stand in a room at something about as high as a table."""
        x0, z0, x1, z1 = box
        out = []
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if not self.w.ok(x, y, z) or self.w.kind(x, y - 1, z).endswith("_stairs"): continue
                for f, (dx, dz) in SIDES.items():
                    k = self.w.kind(x + dx, y, z + dz)
                    if self.w.clear(x + dx, y, z + dz) or k.endswith(("_stairs", "_bars", "_fence", "_wall", "_pane", "_tree", "tree_part", "_needles", "_leaves", "_door", "_bed", "lantern", "candy_cane")): continue
                    if self.w.clear(x + dx, y + 1, z + dz) or not self.w.kind(x + dx, y + 1, z + dz).endswith(("planks", "log", "terracotta", "sandstone", "bricks", "concrete", "_wood", "quartz", "_block", "stone", "andesite", "glass", "_pane", "copper", "calcite", "_tiles", "stairs")):
                        out.append(place((x, y, z), f, JOBS.get(k, "make")))
        self.rnd.shuffle(out)
        return out

    def take(self, places, n=1, near=None, apart=2):
        """The first few that nobody else has, or the nearest ones."""
        if near: places = sorted(places, key=lambda p: math.dist(p["at"], near) + self.rnd.random() * 3)
        got = []
        for p in places:
            if len(got) == n: break
            if p["at"] in self.used or any(math.dist(p["at"], q["at"]) < apart for q in got): continue
            got.append(p); self.used.add(p["at"])
        return got

    def seat(self, near, home=None):
        """Somewhere to sit out, or at home once those are gone, or a chat in the square."""
        got = self.take([s for s in self.benches if math.dist(s["at"], near) < 70], 1, near, 0)
        if not got and home: got = self.take([s for s in self.seats if (h := self.house(s["at"])) and h is self.house(home)], 1, near, 0)
        if not got:
            a, far = self.rnd.random() * math.tau, self.rnd.uniform(9, 26)
            x, z = round(near[0] * .3 + math.cos(a) * far), round(math.sin(a) * far - 14)
            one = self.spot(x, 1, z, "east", "talk", (60, 160)); got = [one]
            if self.chat and math.dist(self.chat[-1]["at"], one["at"]) > 0:         # two at a time, face to face
                other = self.chat.pop(); self.used.discard(one["at"]); q = other["at"]
                one = self.spot(q[0] + 2, q[1], q[2], "west", "talk", (60, 160)); got = [one]
                for a, b in ((one, other), (other, one)): a["yaw"] = round(math.degrees(math.atan2(-(b["at"][0] - a["at"][0]), b["at"][2] - a["at"][2]))) % 360
            else: self.chat.append(one)
        return got

    def bed(self, near, inside=None):
        b = min((b for b in (self.homes if inside is None else self.beds) if b["head"] not in self.used and (inside is None or inside(b["head"]))), key=lambda b: math.dist(b["head"], near) + 3 * abs(self.house(b["head"]).p.level - near[1]))
        self.used.add(b["head"])
        return place(b["at"], "south", "sleep", (600, 600), bed=b["head"])

    def spot(self, x, y, z, face, do, stay=None):
        """The nearest place anyone can stand."""
        for r in range(0, 6):
            c = [(x + a, y + h, z + b) for a in range(-r, r + 1) for b in range(-r, r + 1) if max(abs(a), abs(b)) == r for h in (0, 1, -1) if self.w.ok(x + a, y + h, z + b) and (x + a, y + h, z + b) not in self.used]
            if c:
                at = min(c, key=lambda q: math.dist(q, (x, y, z))); self.used.add(at)
                return place(at, face, do, stay)
        raise ValueError(f"nowhere to stand near {x}, {y}, {z}")

    # ------------------------------------------------------------ people
    def add(self, job, day, kind="elf", name=None, tool="", christmas=False):
        """A day as [(time, places)]; places can be used more than once."""
        places, plan = [], []
        for t, ps in day:
            assert ps, (job, t)
            for p in ps:
                if p not in places: places.append(p)
            plan.append((t % 24000, [places.index(p) for p in ps]))
        plan.sort(key=lambda q: q[0])
        self.folk.append({"kind": kind, "job": job, "name": name or self.names.pop(), "tool": tool, "places": places, "day": plan, "christmas": christmas})

    def worker(self, job, work, tool="", late=0, near=None, home=None, evening=None, afternoon=None):
        """Work, lunch, work, an evening out and bed. late: how much later their whole day is."""
        near = near or work[0]["at"]
        bed = home or self.bed(near)
        x, y, z = bed["bed"]
        morning = self.take([p for p in self.counters((x - 7, z - 7, x + 7, z + 7), y) if p["do"] != "sleep"], 1) or [bed]
        lunch = self.seat(near, bed["at"])
        night = evening or self.seat((self.rnd.uniform(-30, 45), 1, self.rnd.uniform(-20, 40)), bed["at"])
        self.add(job, [(t + late, p) for t, p in ((23200, morning), (800, work), (5600, lunch), (7000, afternoon or work), (11600, night), (13600, [bed]))], tool=tool)

    def build(self):
        w, rnd = self.w, self.rnd
        plots = {h.name[0]: h for h in self.g["HOUSES"] if h.name}

        def at(h, u, v, face, do, y=1, stay=None):
            x, z = h.p.at(u, v); turn = village_houses.ROUND; f = turn[(turn.index(face) + turn.index(h.p.face)) % 4]
            return self.spot(x, h.p.level + y, z, f, do, stay)

        def within(h):
            (ax, az), (bx, bz) = h.p.at(0, 0), h.p.at(h.w - 1, h.d - 1)
            return lambda q: min(ax, bx) <= q[0] <= max(ax, bx) and min(az, bz) <= q[2] <= max(az, bz)
        # ---- Santa and Mrs Claus, at home and at work
        h = plots["Santa's"]; inside = within(h)
        chairs = [s for s in self.seats if inside(s["at"]) and s["at"][1] < 4 and w.kind(*s["seat"]) == "crimson_stairs"]
        assert len(chairs) >= 2, chairs
        for c in chairs[:2]: self.used.add(c["at"])
        beds = [b for b in self.beds if inside(b["head"])]
        his = min(beds, key=lambda b: min(math.dist(b["head"], c["head"]) for c in beds if c is not b)); hers = min((b for b in beds if b is not his), key=lambda b: math.dist(b["head"], his["head"]))
        his, hers = (place(b["at"], "south", "sleep", (600, 600), bed=b["head"]) for b in (his, hers)); self.used |= {his["bed"], hers["bed"]}
        kitchen = self.take([p for p in self.counters((-60, -65, -45, -42), 1) if p["do"] in ("bake", "make", "stack")], 4)
        office = self.take([p for p in self.counters((-9, -92, 9, -78), 28) if p["do"] in ("read", "make")], 2, (-5, 28, -84))
        rounds = [self.spot(x, y, z, f, "look", (15, 40)) for x, y, z, f in ((0, 28, -107, "north"), (-20, 1, -120, "west"), (24, 1, -86, "south"), (-22, 10, -86, "south"), (0, 1, -168, "north"))]
        square = [self.spot(x, 1, z, f, "wave", (15, 30)) for x, z, f in ((6, -48, "south"), (-28, -40, "east"))]
        hung = self.seat((-50, 1, -55))
        self.add("santa", [(23000, [kitchen[0]]), (1000, office), (3500, rounds[:3]), (6000, hung), (7000, square + office[:1]), (9500, rounds[3:]), (11800, [chairs[0]]), (14000, [his])], "santa", "Santa")
        self.folk[-1]["trades"] = "santa"
        shops = [self.spot(*c, "look", (20, 50)) for c in ((26, 1, 40, "north"),)]
        sweet = self.take(self.counters((31, -124, 43, -110), 1), 2)
        self.add("mrs_claus", [(22800, kitchen[1:3]), (3000, sweet), (5600, kitchen[1:]), (7500, shops + [self.spot(-40, 1, -50, "east", "wave", (20, 40))]), (9000, kitchen[1:]), (11800, [chairs[1]]), (13800, [hers])], "mrs_claus", "Mrs Claus")
        self.folk[-1]["trades"] = "mrs_claus"
        # ---- shops: behind the counter, at the shelves, in the window and out at the front
        for h in self.g["HOUSES"]:
            if h.kind != "shop" and h.kind not in ("post", "feast", "inn", "guild"): continue
            job = SHOPS.get(h.name[0].split()[-1], SHOPS.get(h.name[0], "shopkeeper"))
            lv = h.p.level
            if h.kind == "shop":
                work = [at(h, h.w // 2 + 1, h.d - 3, "south", "serve", stay=(40, 90)), at(h, h.w - 4, h.d - 3, "north", "stack"), at(h, h.doors[0] + 1, -2, "south", "wave", stay=(15, 30))]
            else:
                (ax, az), (bx, bz) = h.p.at(1, 1), h.p.at(h.w - 2, h.d - 2)
                work = self.take(self.counters((min(ax, bx), min(az, bz), max(ax, bx), max(az, bz)), lv + 1), 4, apart=3)
            near = work[0]["at"]
            own = [b for b in self.beds if within(h)(b["head"]) and b["head"] not in self.used]
            home = self.bed(near, within(h)) if own else None
            if h.kind in ("inn", "feast"): self.worker(job, work[2:], home=self.bed(near)); work = work[:2]
            self.worker(job, work, home=home)
            for f in self.folk[-2 if h.kind in ("inn", "feast") else -1:]: f["trades"] = village_trades.slug(*h.name)
        # ---- the workshop: two or three to a room, and some of them at night
        for n, (room, job, tool, y, wide, deep, many) in enumerate(ROOMS):
            x, y0, z = village_workshop.ROOMS[room]
            found = self.counters((x - wide, z - deep, x + wide, z + deep), y0)
            if room == "sleigh barn":                          # Santa's reindeer, over the gates of their stalls (owner: wheat)
                stalls = [place((62 + 3 * k + 1, 1, FEEDING), "north", "feed", (15, 30)) for k in range(9)]; assert all(w.ok(*p["at"]) for p in stalls), stalls
                self.used |= {p["at"] for p in stalls}
            for i in range(many):
                work = self.take(found, 3, apart=3)
                if len(work) < 2: print("not enough to do in the", room); break
                for p in work:
                    if job in DOES and p["do"] == "make": p["do"] = DOES[job]
                if room == "sleigh barn": work = [work[0]] + stalls[i * 3:i * 3 + 2] + work[1:] + stalls[i * 3 + 2:i * 3 + 3]
                self.worker(job, work, tool, late=12000 if i == many - 1 and many > 1 and n % 2 == 0 else 0, near=(x * .5, 1, -60))
        # ---- out of doors
        for x, z in ((-20, -45), (20, 48), (-50, 20), (60, 0)):
            work = [self.spot(x + rnd.randint(-16, 16), 1, z + rnd.randint(-14, 14), rnd.choice(list(SIDES)), "sweep", (15, 30)) for _ in range(5)]
            self.worker("sweeper", [p for p in work if w.street[p["at"][0] - w.o[0], 1 - w.o[1], p["at"][2] - w.o[2]]] or work, "minecraft:wooden_shovel")
        homes = [h for h in self.g["HOUSES"] if h.kind == "home"]
        for part in (lambda h: h.p.x0 < 0, lambda h: h.p.x0 >= 0):
            round_ = sorted(rnd.sample([h for h in homes if part(h) and h.p.level == 0], 5), key=lambda h: math.atan2(h.p.z0 - 20, h.p.x0))
            work = [at(h, h.doors[0], -1, "north", "deliver", stay=(4, 8)) for h in round_]
            self.worker("postie", [self.spot(-20, 1, 26, "south", "look", (10, 20))] + work, "xmas:small_present")
        for s, late in ((-1, 0), (1, 0), (-1, 12000), (1, 12000)):
            self.worker("gatekeeper", [self.spot(4 + s * 6, 1, 88, "north", "look", (90, 200)), self.spot(4 + s * 4, 1, 82, "north", "wave", (30, 60))], late=late)
        flowers = [q for q, n in self.blocks(lambda n: n.split("[")[0] in ("red_tulip", "white_tulip", "poppy", "cornflower", "blue_orchid", "pink_tulip", "allium", "torchflower", "lily_of_the_valley", "azure_bluet", "fern")) if q[1] < 4]
        tend = [place((x + dx, 1, z + dz), BACK[f], "tend", (15, 40)) for x, y, z in flowers for f, (dx, dz) in ((f, (a * k, b * k)) for f, (a, b) in SIDES.items() for k in (1, 2)) if w.ok(x + dx, 1, z + dz) and w.street[x + dx - w.o[0], 1 - w.o[1], z + dz - w.o[2]]]
        for near in ((-40, 1, 0), (40, 1, 20)): self.worker("gardener", self.take(tend, 5, near, 4), "minecraft:bone_meal")
        found = self.counters((-34, -98, -14, -80), 1) + self.counters((14, -98, 34, -80), 1)
        # The skaters go round and round the pond in the afternoon.
        ice = [q for q in map(tuple, (w.at + w.o).tolist()) if q[1] == 0 and w.kind(q[0], -1, q[2]) == "packed_ice" and w.main[w.n(*q)] and abs(q[0]) < 35 and -8 < q[2] < 30]
        cx, cz = (sum(q[i] for q in ice) / len(ice) for i in (0, 2))
        def laps(i, n=6, own=True):
            """n places round the ice, always the same way about."""
            loop = []
            for k in range(n):
                a = math.tau * (k / 6 + i / 24) + (.12 if k >= 6 else 0)
                px, pz = cx + math.cos(a) * (6 + i % 5), cz + math.sin(a) * (5 + i % 5)
                q = min((q for q in ice if not (own and q in self.used) and all(q != p["at"] for p in loop)), key=lambda q: math.dist(q, (px, 0, pz)))
                if own: self.used.add(q)
                loop.append(place(q, math.degrees(math.atan2(math.sin(a) * -1, math.cos(a))) , "skate", (0, 2)))
            return loop
        self.laps = laps
        for i in range(4): self.worker("apprentice", self.take(found, 2, apart=3), near=(-10, 1, 30), afternoon=laps(i))
        # Eight dance round the maypole, on and off all day (owner).
        cx_, cz_ = village_square.MAYPOLE
        for i in range(8):
            a = math.tau * i / 8
            dance = {**place((cx_ + round(4.3 * math.cos(a)), 1, cz_ + round(4.3 * math.sin(a))), 45 * i, "dance", (300, 300)), "round": (cx_, 1, cz_)}; assert w.ok(*dance["at"]), dance
            bed = self.bed((0, 1, -20)); craft = self.take(found, 2, apart=3) or self.seat((0, 1, -20), bed["at"])
            self.add("dancer", [(23200, craft), (1200, [dance]), (4600, self.seat((-10, 1, -30), bed["at"])), (6000, [dance]), (9000, craft), (10200, [dance]), (13400, [bed])])
        # Carol singers by the pole in the evening; they make toys by day.
        for i in range(4):
            a = math.pi * (.2 + .2 * i)
            sing = self.spot(round(6.5 * math.cos(a)), 1, round(-6.5 * math.sin(a)) - 4, "north", "sing" if i else "lead", (300, 300))
            self.worker("singer", self.take(found, 2, apart=3), near=(-10, 1, -30), evening=[sing])

    def bustle(self):
        """The crowd (owner: more elves, with tasks, and shoppers): stallholders, porters, a band, decorators, and shoppers, many of them only in for the day."""
        w, rnd = self.w, self.rnd
        import village_square as square
        # ---- where there's something to look at or buy: the market, the shops and their windows, and the sights
        market, shops, sights = [], [], []
        for s in self.g["MARKET"]:
            for x, z, f in s["fronts"]:
                if (x, 1, z) not in self.used and w.ok(x, 1, z): market.append(place((x, 1, z), f, "shop", (8, 24)))
        for h in self.g["HOUSES"]:
            if h.kind != "shop" or h.p.level: continue
            turn = village_houses.ROUND; way = lambda f: turn[(turn.index(f) + turn.index(h.p.face)) % 4]
            for u, v, f in ((h.w // 2, h.d - 5, "north"), (h.w // 2 + 2, h.d - 5, "north"), (h.w // 2, h.d - 6, "north"), (2, h.d // 2, "west"), (h.doors[0] - 2, -2, "north"), (h.doors[0] + 3, -2, "north")):
                x, z = h.p.at(u, v)
                if (x, 1, z) not in self.used and w.ok(x, 1, z): shops.append(place((x, 1, z), way(f), "shop", (8, 24)))
        def round_(c, r, n, do="look", stay=(8, 20)):
            for k in range(n):
                a = math.tau * k / n; q = round(c[0] + r * math.cos(a)), 1, round(c[1] + r * math.sin(a))
                if w.ok(*q) and q not in self.used: sights.append(place(q, math.degrees(math.atan2(-(c[0] - q[0]), c[1] - q[2])), do, stay))
        round_(square.TREE, 10.5, 14); round_(square.POLE, 6.5, 10); round_(square.BAND, 8.5, 14, stay=(20, 50)); round_(square.GLOBE, 6.6, 10); round_(square.CAROUSEL, 7.4, 10); round_((-8, 9), 24, 16)
        for k in range(150):                                    # two at a time, passing the time of day, in the square and the streets round it
            x, z = (rnd.uniform(-34, 34), rnd.uniform(-58, 4)) if k % 3 == 0 else (rnd.uniform(-80, 80), rnd.uniform(-30, 80)); q = round(x), 1, round(z)
            if w.ok(*q) and w.ok(q[0] + 2, 1, q[2]) and q not in self.used and w.street[q[0] - w.o[0], 1 - w.o[1], q[2] - w.o[2]]: sights += [place(q, "east", "talk", (14, 36)), place((q[0] + 2, 1, q[2]), "west", "talk", (14, 36))]
        for p in market + shops + sights: self.used.add(p["at"])
        rides = self.rides
        print("places to shop:", len(market), "in the market,", len(shops), "in the shops | sights:", len(sights), "| rides:", len(rides))
        taken = {}

        def outing(n, near):
            """Somewhere to begin, then a few more places not far from each other: no place is on more than five people's rounds."""
            got, at = [], near
            for k in range(n):
                pool = (market, shops, sights, market, shops, sights + rides)[(k + len(taken)) % 6]
                some = sorted((p for p in pool if taken.get(p["at"], 0) < 5 and p not in got), key=lambda p: math.dist(p["at"], at) + 25 * rnd.random() + 25 * taken.get(p["at"], 0))
                if not some: continue
                got.append(some[0]); taken[some[0]["at"]] = taken.get(some[0]["at"], 0) + 1; at = some[0]["at"]
            return got
        parcels = ["xmas:small_present", "xmas:medium_present", "minecraft:red_bundle", "minecraft:green_bundle", "", "xmas:gingerbread_man", "xmas:candy_cane", "minecraft:white_bundle"]
        # ---- behind the counters
        for s in self.g["MARKET"]:
            work = []
            for x, z, f in s["keep"]:
                q = min(((x + a, 1, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1) if w.ok(x + a, 1, z + b) and (x + a, 1, z + b) not in self.used), key=lambda q: math.dist(q, (x, 1, z)) - .1 * len(work))
                self.used.add(q); work.append(place(q, f, "serve", (40, 90)))
            self.worker("stallholder", work, "xmas:small_present")
            self.folk[-1]["trades"] = "stall_" + village_trades.slug(s["name"])
        # ---- porters between the workshop, the barn and the market
        doors = [self.spot(x, 1, z, f, "stack", (4, 8)) for x, z, f in ((-3, -84, "north"), (3, -84, "north"), (0, -90, "north"), (73, -77, "west"), (66, -74, "north"), (84, -75, "east"))]
        for i in range(10):
            drop = [self.spot(x + rnd.randint(-2, 2), 1, z + rnd.randint(-2, 2), f, "stack", (4, 9)) for x, z, f in rnd.sample([(-9, -52, "west"), (9, -43, "east"), (-9, -34, "west"), (9, -52, "east"), (30, -43, "east"), (-31, -43, "west"), (12, -10, "east"), (-20, 26, "south"), (27, 5, "west")], 3)]
            self.worker("porter", [doors[i % 6], drop[0], doors[(i + 3) % 6], drop[1], doors[(i + 1) % 6], drop[2]], ("xmas:medium_present", "xmas:large_present", "xmas:small_present")[i % 3], late=i * 60)
        # ---- putting up more decorations, as if there weren't enough
        for c, r in ((square.TREE, 7.6), (square.TREE, 7.6), (square.POLE, 5.6), (square.BAND, 7.4)):
            work = [self.spot(round(c[0] + r * math.cos(a)), 1, round(c[1] + r * math.sin(a)), "north", "decorate", (20, 45)) for a in (rnd.random() * math.tau for _ in range(4))]
            for p in work: p["yaw"] = round(math.degrees(math.atan2(-(c[0] - p["at"][0]), c[1] - p["at"][2]))) % 360
            self.worker("decorator", work, "xmas:string_lights")
        # ---- the band, afternoons and evenings
        home = [p for p in self.counters((-34, -98, -14, -80), 1) + self.counters((14, -98, 34, -80), 1)]
        for i, (a, b) in enumerate(((-2, 0), (2, 0), (0, 2))):
            play = [self.spot(square.BAND[0] + a, 2, square.BAND[1] + b, "south", "play", (300, 300))]
            self.worker("musician", self.take(home, 2, apart=3), near=(-25, 1, -40), afternoon=play, evening=play)
        # ---- shoppers: those who live here, and those who come in at the gates for the day
        left = len([b for b in self.homes if b["head"] not in self.used])
        for i in range(min(left - 2, 28)):
            first = outing(5, (rnd.uniform(-60, 60), 1, rnd.uniform(-50, 70)))
            # Every fifth goes skating of an evening, and a visitor in seven in the afternoon (owner).
            self.worker("shopper", first, parcels[i % 8], late=rnd.randint(0, 1500), afternoon=outing(5, first[-1]["at"]), evening=self.laps(i, 12, False) if i % 5 == 0 else None)
        gate = [self.spot(4 + x, 1, z, "north", "away") for z in (113, 116) for x in (-3, 0, 3)]
        for i in range(45):
            t = rnd.randint(300, 4500); first = outing(5, (rnd.uniform(-10, 20), 1, rnd.uniform(-40, 70))); then = outing(5, first[-1]["at"]); out = gate[i % 6]
            skate = [(6000 + t // 5, self.laps(i, 12, False)), (8600 + t // 5, then)] if i % 7 == 0 else [(6000 + t // 5, then)]
            self.add("visitor", [(t, first), *skate, (rnd.randint(10800, 13600), [out])], tool=parcels[i % 8], christmas=i >= 30)

    # ------------------------------------------------------------ the ways between
    def routes(self):
        pairs = set()
        for f in self.folk:
            f["ways"] = set()
            for i, (_, now) in enumerate(f["day"]):
                then = f["day"][(i + 1) % len(f["day"])][1]
                for a, b in [(p, now[(k + 1) % len(now)]) for k, p in enumerate(now)] + [(p, then[0]) for p in now]:
                    if a != b: f["ways"].add((a, b)); pairs.add((f["places"][a]["at"], f["places"][b]["at"]))
        self.w.look(pairs)
        lost = [(f["name"], f["job"], f["places"][a], f["places"][b]) for f in self.folk for a, b in f["ways"] if (f["places"][a]["at"], f["places"][b]["at"]) not in self.w.found and f["places"][a]["at"] != f["places"][b]["at"]]
        return lost


JOBS = {**{k: "bake" for k in ("smoker", "furnace", "witch_oven", "water_cauldron", "blast_furnace", "chocolate_cake", "fruit_cake")}, **{k: "read" for k in ("lectern", "naughty_nice_list", "cartography_table", "bookshelf", "chiseled_bookshelf")},
        **{k: "stack" for k in ("barrel", "chest", "small_present", "medium_present", "large_present", "spruce_shelf")}, **{k: "hammer" for k in ("anvil", "crafting_table", "smithing_table", "grindstone")}, "loom": "sew"}
DOES = {"toymaker": "hammer", "painter": "paint", "wrapper": "wrap", "tailor": "sew", "cook": "bake", "miner": "stack", "clerk": "read", "librarian": "read", "musician": "hammer", "doctor": "sew", "packer": "stack", "tester": "look"}
SHOPS = {"Humbug": "confectioner", "Melting": "cocoa_maker", "Bauble": "glassblower", "Itchy": "knitter", "Tinsel": "knitter", "Lantern": "candlemaker", "Star": "star_maker", "Toy": "toymaker", "Crumb": "baker", "Mugs and": "potter", "Wreath": "florist", "Snow": "glassblower",
         "Clocks": "clockmaker", "Tick Tock": "clockmaker", "Bell": "bellfounder", "Odd": "knitter", "Puff": "balloonist", "Warm": "baker", "Pick": "confectioner", "Deck": "florist", "Cocoa": "cocoa_maker", "Cold": "armourer", "Jack in": "toymaker", "Post": "postie", "Feast": "cook", "Sleeping": "innkeeper", "Guildhall": "clerk", "Wick and": "candlemaker", "Mugs": "potter"}
SHOPS = {**SHOPS, **{f"The {k}": v for k, v in SHOPS.items()}}
# room, job, tool, (unused) y, how far each way, how many
ROOMS = [("toy hall", "toymaker", "", 1, 10, 8, 4), ("wrapping hall", "wrapper", "", 1, 10, 8, 3), ("painting room", "painter", "minecraft:brush", 10, 10, 8, 3), ("testing room", "tester", "", 10, 10, 8, 2), ("archive", "librarian", "", 19, 10, 7, 1),
         ("attic", "tailor", "", 28, 12, 6, 2), ("letter room", "clerk", "", 1, 5, 6, 2), ("craft room", "tailor", "", 10, 5, 6, 2), ("cocoa canteen", "cook", "", 1, 5, 6, 1), ("factory floor", "toymaker", "", 1, 14, 14, 4), ("train room", "toymaker", "", 1, 6, 7, 1),
         ("music room", "musician", "", 1, 6, 7, 1), ("toy hospital", "doctor", "", 1, 6, 7, 2), ("sweet kitchen", "cook", "", 1, 6, 7, 2), ("sack room", "packer", "", 1, 6, 7, 1), ("coal cellar", "miner", "", 1, 6, 7, 1), ("present store", "packer", "", 1, 14, 8, 2), ("sleigh barn", "groom", "", 1, 12, 9, 3)]
FEEDING = -85      # in front of the gates


def plan(g):
    t = Town(g)
    t.build(); t.bustle()
    lost = t.routes()
    ways = {k: v for k, v in t.w.found.items()}
    far = [sum(math.dist(a, b) for a, b in zip(v, v[1:])) for v in ways.values()]
    does = {}
    for f in t.folk:
        for p in f["places"]: does[p["do"]] = does.get(p["do"], 0) + 1
    sells = {f["trades"] for f in t.folk if "trades" in f}
    assert sells == village_trades.village(), sells ^ village_trades.village()      # somebody for every shop's stock, and stock for everybody
    print("villagers:", len(t.folk), "| places:", sum(len(f["places"]) for f in t.folk), "| ways:", len(ways) // 2, "| longest:", round(max(far)), "| can't get there:", lost[:4], len(lost))
    print("what they do:", dict(sorted(does.items(), key=lambda q: -q[1])))
    return t


def nbt(t):
    """As the game reads it: places as numbers, and each way as x, y, z of its corners."""
    from village_trim import Long
    out = []
    for f in t.folk:
        places = [{"x": p["at"][0], "y": p["at"][1], "z": p["at"][2], "yaw": p["yaw"], "do": p["do"], "least": p["stay"][0], "most": p["stay"][1], **({"on": [int(v) for v in p.get("seat") or p.get("bed")]} if "seat" in p or "bed" in p else {}), **({"round": list(p["round"])} if "round" in p else {})} for p in f["places"]]
        ways = [{"from": a, "to": b, "by": [int(v) for q in t.w.found.get((f["places"][a]["at"], f["places"][b]["at"]), [f["places"][b]["at"]]) for v in q]} for a, b in sorted(f["ways"])]
        out.append({"kind": f["kind"], "job": f["job"], "name": f["name"], "tool": f["tool"], "christmas": f["christmas"], **({"trades": f["trades"]} if "trades" in f else {}), "places": places, "day": [{"at": a, "places": [int(v) for v in ps]} for a, ps in f["day"]], "ways": ways})
    return {"folk": out}


def check(g, soft):
    """In another look nothing on the way may have become solid, or the other way about."""
    base, now, _, _ = village_houses.kinds(g)
    now = (now | np.array([n in ("rose_bush", "firefly_bush") or n.endswith("_fence_gate") and "open=true" in full for n, full in zip(base, g["PALETTE"])]))[g["B"]]
    print("villagers' ways blocked by this look:", int((now != soft).sum()))
