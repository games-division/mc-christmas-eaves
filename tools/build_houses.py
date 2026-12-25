"""Draw the witch's gingerbread houses (DESIGN 0.26.0) as structure templates: data/xmas/structure/witch_house/*.nbt.

Usage: python3 -I tools/build_houses.py        (prints a plan of each layer with --plan)

x runs along the front, z towards the front door's side (south), y up; y 0 is the floor. Icing is drawn in "roles" by dye:
white (the main line), red, lime, yellow and gray; WitchHousePiece turns them into the house's own colours, and turns
the icing round with the house.
"""
import gzip
import json
import os
import struct
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "src", "main", "resources", "data", "xmas", "structure", "witch_house")
DATA_VERSION = 5023
DOWN, UP, NORTH, SOUTH, WEST, EAST = range(6)
STEP = {DOWN: (0, -1, 0), UP: (0, 1, 0), NORTH: (0, 0, -1), SOUTH: (0, 0, 1), WEST: (-1, 0, 0), EAST: (1, 0, 0)}
NAMES = {"north": NORTH, "south": SOUTH, "west": WEST, "east": EAST}
OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}
CCW = {"north": "west", "west": "south", "south": "east", "east": "north"}
WHITE, YELLOW, LIME, GRAY, RED = 0, 4, 5, 7, 14
CELLAR = 4  # the cellar's floor is this far below the house's

GB, TILES = "xmas:gingerbread_block", "xmas:gingerbread_roof_tiles"
STAIRS, TILE_STAIRS = "xmas:gingerbread_stairs", "xmas:gingerbread_roof_tile_stairs"
SLAB, TILE_SLAB = "xmas:gingerbread_slab", "xmas:gingerbread_roof_tile_slab"
WALL, WINDOW, BARS = "xmas:gingerbread_wall", "xmas:gingerbread_window", "xmas:candy_cane_bars"
AIR = "minecraft:air"
FULL = {GB, TILES}


# ---------------------------------------------------------------- NBT

class Long(int):
    pass


def tag_type(v):
    if isinstance(v, Long):
        return 4
    return {bool: 1, int: 3, float: 6, str: 8, list: 9, dict: 10}[type(v)]


def payload(v):
    t = tag_type(v)
    if t == 1:
        return struct.pack(">b", v)
    if t == 3:
        return struct.pack(">i", v)
    if t == 4:
        return struct.pack(">q", v)
    if t == 6:
        return struct.pack(">d", v)
    if t == 8:
        s = v.encode()
        return struct.pack(">H", len(s)) + s
    if t == 9:
        return struct.pack(">bi", tag_type(v[0]) if v else 0, len(v)) + b"".join(map(payload, v))
    return b"".join(struct.pack(">bH", tag_type(x), len(k)) + k.encode() + payload(x) for k, x in v.items()) + b"\0"


# ---------------------------------------------------------------- the drawing board

class House:
    def __init__(self):
        self.blocks = {}  # (x, y, z) -> (name, properties, nbt); no properties of a kind that joins up: worked out in finish()
        self.icing = {}  # cell -> [low, high]

    def set(self, x, y, z, name, nbt=None, **props):
        self.blocks[x, y, z] = (name, {k: str(v).lower() for k, v in props.items()}, nbt)

    def name(self, *p):
        return self.blocks.get(p, (None,))[0]

    def fill(self, xs, ys, zs, name, **props):
        for x in xs:
            for y in ys:
                for z in zs:
                    self.set(x, y, z, name, **props)

    def ice(self, p, face, side, colour):
        """Pipe along one side of a block's face."""
        cell = tuple(p[i] + STEP[face][i] for i in range(3))
        host = face ^ 1
        axis = host & ~1
        assert side & ~1 != axis
        place = host * 4 + (side if side < axis else side - 2)
        longs = self.icing.setdefault(cell, [0, 0])
        shift = 5 * (place % 12)
        longs[place // 12] = longs[place // 12] & ~(31 << shift) | (colour + 1) << shift

    def frame(self, cells, face, colour):
        """Pipe round an opening in a wall, on the blocks beside it."""
        cells = set(cells)
        for p in cells:
            for side in range(6):
                if side >> 1 != face >> 1:
                    q = tuple(p[i] + STEP[side][i] for i in range(3))
                    if q not in cells and self.name(*q) in FULL:
                        self.ice(q, face, side ^ 1, colour)

    def door(self, x, y, z, facing="north", hinge="left"):
        for half, h in (("lower", 0), ("upper", 1)):
            self.set(x, y + h, z, "xmas:gingerbread_door", facing=facing, half=half, hinge=hinge, open=False, powered=False)

    def cane(self, x, y, z, facing, kind="candy_cane"):
        for i in range(3):
            self.set(x, y + i, z, f"xmas:giant_{kind}", part=i, facing=facing)

    def oven(self, x, y, z, facing="south"):
        self.set(x, y, z, "xmas:witch_oven", facing=facing, half="lower")
        self.set(x, y + 1, z, "xmas:witch_oven", facing=facing, half="upper")

    def furnace(self, x, y, z, facing="south"):
        item = lambda slot, name, n: {"Slot": False if slot == 0 else True, "id": name, "count": n}
        self.set(x, y, z, "minecraft:furnace", {"id": "minecraft:furnace", "Items": [item(0, "xmas:gingerbread_dough", 24), item(1, "minecraft:coal", 6)]},
                 facing=facing, lit=False)

    def chest(self, x, y, z, table, facing="south"):
        self.set(x, y, z, "minecraft:chest", {"id": "minecraft:chest", "LootTable": f"xmas:{table}"}, facing=facing, type="single")

    def bed(self, x, y, z, facing="north", colour="red"):
        dx, _, dz = STEP[NAMES[facing]]
        self.set(x, y, z, f"minecraft:{colour}_bed", facing=facing, part="foot")
        self.set(x + dx, y, z + dz, f"minecraft:{colour}_bed", facing=facing, part="head")

    def marker(self, x, y, z, what):
        """A structure block the piece reads (WitchHousePiece.handleDataMarker) and replaces."""
        self.set(x, y, z, "minecraft:structure_block", {"id": "minecraft:structure_block", "mode": "DATA", "metadata": what}, mode="data")

    def smoke(self, x, y, z):
        self.set(x, y, z, "minecraft:campfire", facing="north", lit=True, signal_fire=False)

    def cellar(self, x0, z0, w, d):
        """Under the floor, w by d inside: a cage in the far corner, the better chest, and a ladder up to a trapdoor under the rug."""
        for x in range(x0 - 1, x0 + w + 1):
            for z in range(z0 - 1, z0 + d + 1):
                edge = x in (x0 - 1, x0 + w) or z in (z0 - 1, z0 + d)
                for y in range(-CELLAR, 0):
                    self.set(x, y, z, GB if edge or y == -CELLAR else AIR)
        for y in range(1 - CELLAR, 0):
            self.fill([x0, x0 + 1, x0 + 2], [y], [z0 + 2], BARS)
            self.fill([x0 + 2], [y], [z0, z0 + 1], BARS)
            self.set(x0 + 3, y, z0 + 4, GB)  # a pillar for the ladder
            self.set(x0 + 3, y, z0 + 3, "minecraft:ladder", facing="north")
        self.marker(x0, 1 - CELLAR, z0, "kids")
        self.chest(x0 + w - 1, 1 - CELLAR, z0, "witch_cellar")
        self.set(x0 + 3, -1, z0, "minecraft:soul_lantern", hanging=True)
        self.set(x0 + w - 1, -1, z0 + d - 1, "minecraft:cobweb")
        self.set(x0, 1 - CELLAR, z0 + d - 1, "minecraft:barrel", {"id": "minecraft:barrel", "Items": [
            {"Slot": False, "id": "xmas:gingerbread_dough", "count": 7}, {"Slot": True, "id": "minecraft:sugar", "count": 12}]}, facing="up")
        self.set(x0 + 1, 1 - CELLAR, z0 + d - 1, "minecraft:bone_block", axis="x")
        tx, tz = x0 + 3, z0 + 3
        self.set(tx, 0, tz, "xmas:gingerbread_trapdoor", facing="north", half="top", open=False, powered=False)
        for x in range(tx - 1, tx + 2):
            for z in range(tz - 1, tz + 2):
                if self.name(x, 1, z) in (None, AIR):
                    self.set(x, 1, z, "minecraft:red_carpet" if (x, z) == (tx, tz) or (x + z - tx - tz) % 2 else "minecraft:white_carpet")

    # -------- joining up: what the game would work out, as the templates are placed exactly as drawn

    def sturdy(self, p, side):
        """Is this block's side (a direction's name) a full face?"""
        name, props, _ = self.blocks.get(p, (AIR, {}, None))
        if name in FULL or name in ("minecraft:furnace", "minecraft:bookshelf", "minecraft:bone_block", "minecraft:barrel", "minecraft:crafting_table"):
            return True
        if name in (STAIRS, TILE_STAIRS):
            return props.get("facing") == side
        return name in (SLAB, TILE_SLAB) and props.get("type") == "double"

    def join(self, p):
        name, props, nbt = self.blocks[p]
        near = {d: tuple(p[i] + STEP[f][i] for i in range(3)) for d, f in NAMES.items()}
        if name in (WINDOW, BARS) and not props:
            props = {d: str(self.sturdy(q, OPP[d]) or self.name(*q) in (WINDOW, BARS, WALL)).lower() for d, q in near.items()}
        elif name == WALL and not props:
            above = self.blocks.get((p[0], p[1] + 1, p[2]), (AIR, {}, None))
            covered = above[0] in FULL or above[0] in (STAIRS, TILE_STAIRS) or above[0] in (SLAB, TILE_SLAB)
            on = {d: self.sturdy(q, OPP[d]) or self.name(*q) in (WINDOW, BARS, WALL) for d, q in near.items()}
            tall = "tall" if covered else "low"
            straight = [on[d] for d in ("north", "south", "east", "west")] in ([True, True, False, False], [False, False, True, True])
            props = {d: tall if v else "none" for d, v in on.items()}
            props["up"] = str(not straight or above[0] not in (AIR, None) and not covered).lower()
        elif name in (STAIRS, TILE_STAIRS) and "shape" not in props:
            facing, half = props["facing"], props["half"]

            def stairs(d):
                n, q, _ = self.blocks.get(near[d], (AIR, {}, None))
                return q["facing"] if n in (STAIRS, TILE_STAIRS) and q["half"] == half else None

            def free(d):
                return stairs(d) != facing
            shape = "straight"
            behind, front = stairs(facing), stairs(OPP[facing])
            across = lambda f: f and (f in ("east", "west")) != (facing in ("east", "west"))
            if across(behind) and free(OPP[behind]):
                shape = "outer_left" if behind == CCW[facing] else "outer_right"
            elif across(front) and free(front):
                shape = "inner_left" if front == CCW[facing] else "inner_right"
            props = {**props, "shape": shape}
        return name, props, nbt

    def outside(self):
        """The empty cells you can get to from outside the house, above the ground."""
        lo = [min(p[i] for p in self.blocks) - 2 for i in range(3)]
        hi = [max(p[i] for p in self.blocks) + 2 for i in range(3)]
        lo[1] = 0
        seen, todo = {tuple(hi)}, [tuple(hi)]
        while todo:
            p = todo.pop()
            for d in STEP.values():
                q = tuple(p[i] + d[i] for i in range(3))
                if q not in seen and all(lo[i] <= q[i] <= hi[i] for i in range(3)) and self.name(*q) in (None, AIR):
                    seen.add(q)
                    todo.append(q)
        return seen

    def frost(self):
        """Frosting all over (owner, 2026-12-25: "more frosting on the outside"), wherever nothing's piped already: corners,
        a line round the bottom, icing dripping from under the eaves, and lines across the roof."""
        out = self.outside()
        step = lambda p, f: tuple(p[i] + STEP[f][i] for i in range(3))

        def pipe(p, face, side, colour):
            cell, host = step(p, face), face ^ 1
            if cell not in out:
                return
            place = host * 4 + (side if side < (host & ~1) else side - 2)
            if not self.icing.get(cell, [0, 0])[place // 12] >> 5 * (place % 12) & 31:
                self.ice(p, face, side, colour)
        sides = (NORTH, SOUTH, WEST, EAST)
        for p, (name, props, _) in sorted(self.blocks.items()):
            if p[1] < 0:
                continue
            above = self.name(*step(p, UP)) or AIR
            for face in sides:
                if step(p, face) not in out:
                    continue
                across = (WEST, EAST) if face in (NORTH, SOUTH) else (NORTH, SOUTH)
                along = p[0] if face in (NORTH, SOUTH) else p[2]
                if name == GB:
                    for side in across:
                        if step(p, side) in out:
                            pipe(p, face, side, WHITE)  # the corners
                    if p[1] == 0:
                        pipe(p, face, UP, WHITE)
                    # Under the eaves: a line, and drips of one block, two, or none.
                    top = above in (TILES, TILE_STAIRS, TILE_SLAB) or step(step(p, face), UP) not in out
                    drips = (2, 0, 1, 0)[along % 4]
                    if p[1] > 1 and top:
                        pipe(p, face, UP, WHITE)
                        q = p
                        for _i in range(drips):
                            if self.name(*q) == GB:
                                pipe(q, face, across[0], WHITE)
                            q = step(q, DOWN)
                elif name == TILE_STAIRS and props.get("half") == "bottom" and NAMES[OPP[props["facing"]]] == face:
                    pipe(p, face, UP, WHITE if p[1] % 2 else RED)
                elif name in (TILE_SLAB, TILES) and above in (AIR, "xmas:gumdrop"):
                    pipe(p, face, UP, WHITE)

    def finish(self):
        for cell, (low, high) in self.icing.items():
            if self.name(*cell) not in (None, AIR):
                continue  # something stands there
            self.set(*cell, "xmas:lights", {"id": "xmas:lights", "edges": Long(0), "icing_low": Long(low), "icing_high": Long(high)}, lit=False)
        self.blocks = {p: self.join(p) for p in list(self.blocks)}

    def save(self, name):
        self.frost()
        self.finish()
        lo = [min(p[i] for p in self.blocks) for i in range(3)]
        hi = [max(p[i] for p in self.blocks) for i in range(3)]
        assert lo[1] == -CELLAR
        palette, index, blocks = [], {}, []
        for p in sorted(self.blocks, key=lambda q: (q[1], q[2], q[0])):
            block, props, nbt = self.blocks[p]
            key = (block, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                palette.append({"id": block, **({"properties": dict(key[1])} if props else {})})
            blocks.append({"pos": [p[i] - lo[i] for i in range(3)], "state": index[key], **({"nbt": nbt} if nbt else {})})
        root = {"DataVersion": DATA_VERSION, "size": [hi[i] - lo[i] + 1 for i in range(3)], "palette": palette, "blocks": blocks, "entities": []}
        os.makedirs(OUT, exist_ok=True)
        data = gzip.compress(b"\x0a\0\0" + payload(root), mtime=0)
        with open(os.path.join(OUT, f"{name}.nbt"), "wb") as f:
            f.write(data)
        print(f"{name}: {root['size']} {len(blocks)} blocks, {len(data)} bytes")
        if "--plan" in sys.argv:
            self.plan(lo, hi)

    def plan(self, lo, hi):
        letters = {GB: "#", TILES: "T", WINDOW: "o", WALL: "I", AIR: " ", "xmas:lights": "~", "xmas:gingerbread_door": "D", TILE_STAIRS: "s", STAIRS: "s",
                   TILE_SLAB: "-", SLAB: "_", BARS: "|", "minecraft:ladder": "H"}
        for y in range(lo[1], hi[1] + 1):
            print("y", y)
            for z in range(lo[2], hi[2] + 1):
                print("  ", "".join(letters.get(self.name(x, y, z), "." if (x, y, z) not in self.blocks else "?") for x in range(lo[0], hi[0] + 1)))


# ---------------------------------------------------------------- the houses

def farm_house():
    """The owner's own, from Farm Dev (tools/houses/farm_house.json), with the witch moved in."""
    h = House()
    with open(os.path.join(HERE, "houses", "farm_house.json")) as f:
        drawn = json.load(f)
    h.fill(range(1, 9), range(1, 5), range(0, 9), AIR)
    for key, i in drawn["blocks"].items():
        state = drawn["palette"][i]
        name, _, rest = state.partition("[")
        props = dict(kv.split("=") for kv in rest.rstrip("]").split(",")) if rest else {}
        if name == "gingerbread_door":
            props = {"facing": "north", "half": "lower", "hinge": "left", "powered": "false", **props, "open": "false"}
        elif name.endswith("stairs"):
            props = {"facing": "north", "half": "bottom", "shape": "straight", **props}
        elif name.endswith("slab"):
            props = {"type": "bottom", **props}
        elif name.endswith("wall") and not props:
            props = {"up": "true"}
        elif name.endswith("window") and not props:
            props = {"north": "false"}
        h.blocks[tuple(map(int, key.split(",")))] = (f"xmas:{name}", props, None)
    h.icing = {tuple(map(int, k.split(","))): list(v) for k, v in drawn["icing"].items()}
    # The eaves are only finished on one side: the other is its mirror image. There's a window left over from trying things out, too.
    h.blocks = {p: v for p, v in h.blocks.items() if not (p[0] == 9 and p[1] in (1, 2))}
    for y in (3, 4):
        for z in range(9):
            if (0, y, z) in h.blocks and (9, y, z) not in h.blocks:
                name, props, nbt = h.blocks[0, y, z]
                h.blocks[9, y, z] = (name, {**props, **({"facing": OPP[props["facing"]]} if "facing" in props else {})}, nbt)
        if (0, y, 8) in h.icing:
            left = h.icing.pop((0, y, 8))
            h.icing[0, y, 8] = left
            for place in range(24):
                colour = (left[place // 12] >> 5 * (place % 12) & 31) - 1
                if colour >= 0:
                    host, side = place >> 2, place & 3
                    side = side if side < (host & ~1) else side + 2
                    if host == NORTH:
                        h.ice((9, y, 7), SOUTH, side ^ 1 if side >= WEST else side, colour)
    h.cellar(2, 1, 6, 6)
    h.oven(4, 1, 1)
    h.furnace(5, 1, 1)
    h.chest(7, 1, 1, "witch_house", "west")
    h.set(7, 1, 2, "minecraft:crafting_table")
    h.set(2, 1, 1, "minecraft:water_cauldron", level=2)
    h.bed(2, 1, 4)
    h.set(2, 1, 5, "minecraft:bookshelf")
    h.set(7, 1, 6, "xmas:gingerbread_house", facing="north")
    h.set(4, 4, 4, "minecraft:lantern", hanging=True)
    h.set(4, 5, 4, GB)
    h.marker(4, 1, 5, "witch")
    h.smoke(5, 8, 2)
    # Sweets out the front, on a step of its own.
    for x, facing in ((1, "east"), (8, "west")):
        h.set(x, 0, 8, GB)
        h.cane(x, 1, 8, facing)
    h.marker(4, 1, 9, "trail")
    return h


def cottage():
    """Tall and narrow, with a steep roof, a loft and a chimney that leans."""
    h = House()
    h.fill(range(1, 8), range(1, 14), range(1, 10), AIR)
    h.fill(range(1, 8), [0], range(1, 9), GB)
    h.fill(range(1, 8), range(1, 6), range(1, 9), GB)
    h.fill(range(2, 7), range(1, 6), range(2, 8), AIR)
    for i, ys in ((1, ()), (2, (6, 7)), (3, (8, 9)), (4, (10, 11))):  # the gables
        h.fill(range(i, 9 - i), ys, [1, 8], GB)
    for i in range(4):
        for x, facing in ((i, "east"), (8 - i, "west")):
            for z in range(0, 10):
                if i == 0:
                    h.set(x, 4, z, TILE_STAIRS, facing=facing, half="top")
                else:
                    h.set(x, 4 + 2 * i, z, TILES)
                h.set(x, 5 + 2 * i, z, TILE_STAIRS, facing=facing, half="bottom")
                if z in (0, 9):  # the bargeboards
                    face, up = (SOUTH if z else NORTH), (WEST if x < 4 else EAST)
                    h.ice((x, 5 + 2 * i, z), face, UP, WHITE)
                    if i:
                        h.ice((x, 4 + 2 * i, z), face, up, WHITE)
                    else:
                        h.ice((x, 4, z), face, DOWN, WHITE)
    for z in range(0, 10):
        h.set(4, 12, z, TILES)
        for x, side in ((0, WEST), (8, EAST)):
            h.ice((x, 5, z), side, DOWN, WHITE)
        if z % 2:
            h.set(4, 13, z, "xmas:gumdrop", colour=("red", "green", "yellow", "purple")[z // 2 % 4])
    for z, face in ((0, NORTH), (9, SOUTH)):
        h.ice((4, 12, z), face, UP, WHITE)
        for side in (WEST, EAST):
            h.ice((4, 12, z), face, side, WHITE)
    # Doors and windows.
    h.door(4, 1, 8)
    h.frame([(4, 1, 8), (4, 2, 8)], SOUTH, RED)
    for x in (2, 6):
        h.set(x, 2, 8, WINDOW)
        h.frame([(x, 2, 8)], SOUTH, LIME)
    for z, face in ((8, SOUTH), (1, NORTH)):
        h.fill([4], [6, 7], [z], WINDOW)
        h.frame([(4, 6, z), (4, 7, z)], face, RED)
        h.set(4, 9, z, WINDOW)
        h.frame([(4, 9, z)], face, YELLOW)
        for x in range(1, 8):
            h.ice((x, 4, z), face, UP, LIME)
            h.ice((x, 5, z), face, DOWN, RED)
        for x, side in ((1, WEST), (7, EAST)):
            for y in range(1, 4):
                h.ice((x, y, z), face, side, WHITE)
                h.ice((x, y, z), side, face, WHITE)
    for x, face, zs in ((1, WEST, ((3, 4), (6,))), (7, EAST, ((3,), (6,)))):
        for group in zs:
            cells = [(x, y, z) for y in (2, 3) for z in group]
            for c in cells:
                h.set(*c, WINDOW)
            h.frame(cells, face, YELLOW)
    # The chimney, up the side of the house and over to one side.
    h.fill([8], range(0, 8), [5], GB)
    h.fill([8, 9], [8], [5], GB)
    h.fill([9], range(9, 13), [5], GB)
    h.fill([8], [12, 13], [5], GB)
    h.smoke(8, 14, 5)
    for face in (NORTH, SOUTH):
        h.ice((8, 13, 5), face, UP, RED)
        h.ice((8, 8, 5), face, UP, RED)
        h.ice((9, 8, 5), face, DOWN, RED)
        h.ice((9, 12, 5), face, UP, RED)
    for face in (WEST, EAST):
        h.ice((8, 13, 5), face, UP, RED)
    h.ice((9, 12, 5), EAST, UP, RED)
    h.ice((9, 8, 5), EAST, DOWN, RED)
    # The porch: candy canes and steps.
    h.fill(range(2, 7), [0], [9], GB)
    h.fill(range(3, 6), [0], [10], STAIRS, facing="north", half="bottom")
    h.cane(2, 1, 9, "east")
    h.cane(6, 1, 9, "west", "sour_apple_candy_cane")
    # Inside: the kitchen,
    h.cellar(2, 2, 5, 6)
    h.oven(3, 1, 2)
    h.furnace(4, 1, 2)
    h.set(2, 1, 2, "minecraft:water_cauldron", level=3)
    h.chest(2, 1, 5, "witch_house", "east")
    h.set(2, 1, 6, "minecraft:crafting_table")
    h.set(6, 1, 7, "xmas:gingerbread_house", facing="west")
    h.marker(4, 1, 6, "witch")
    # and up a ladder, the bedroom.
    h.fill(range(2, 7), [5], range(2, 8), SLAB, type="top")
    h.set(3, 4, 5, "minecraft:lantern", hanging=True)
    for y in range(1, 6):
        h.set(6, y, 2, "minecraft:ladder", facing="west")
    h.fill([6], [6, 7], [2], AIR)
    h.bed(2, 6, 6)
    h.set(6, 6, 7, "minecraft:bookshelf")
    h.set(6, 6, 6, "minecraft:bookshelf")
    h.set(2, 6, 2, "minecraft:brewing_stand", {"id": "minecraft:brewing_stand", "Items": []})
    h.set(4, 11, 5, "minecraft:lantern", hanging=True)
    h.marker(4, 1, 11, "trail")
    return h


def tower():
    """A little round tower under a cone of tiles, and a hall beside it."""
    h = House()
    far = lambda x, z: ((x - 4) ** 2 + (z - 4) ** 2) ** 0.5
    cells = [(x, z) for x in range(0, 9) for z in range(0, 9)]
    h.fill(range(1, 14), range(1, 9), range(1, 10), AIR)
    # The hall.
    h.fill(range(7, 14), [0], range(2, 9), GB)
    h.fill(range(7, 14), range(1, 5), range(2, 9), GB)
    h.fill(range(8, 13), range(1, 5), range(3, 8), AIR)
    for y, xs in ((5, range(8, 13)), (6, range(9, 12)), (7, [10])):
        h.fill(xs, [y], [2, 8], GB)
    for i in range(4):
        for x, facing in ((6 + i, "east"), (14 - i, "west")):
            for z in range(1, 10):
                if far(x, z) > 3.5:
                    h.set(x, 4 + i, z, TILE_STAIRS, facing=facing, half="bottom")
                    if z == 9 or z == 1:
                        h.ice((x, 4 + i, z), SOUTH if z == 9 else NORTH, UP, WHITE)
                        h.ice((x, 4 + i, z), SOUTH if z == 9 else NORTH, DOWN, RED)
                    if i == 0:
                        h.ice((x, 4, z), WEST if x < 10 else EAST, DOWN, WHITE)
    for z in range(1, 10):
        h.set(10, 7, z, TILES)
        h.set(10, 8, z, TILE_SLAB, type="bottom")
    for z, face in ((1, NORTH), (9, SOUTH)):
        h.ice((10, 8, z), face, UP, WHITE)
        h.ice((10, 7, z), face, DOWN, RED)
    # The tower.
    for x, z in cells:
        d = far(x, z)
        if d <= 3.5:
            h.set(x, 0, z, GB)
            for y in range(1, 9):
                h.set(x, y, z, GB if d > 2.5 else SLAB if y == 5 else AIR, **({"type": "top"} if d <= 2.5 and y == 5 else {}))
    radii = [4.5, 3.7, 3.2, 2.9, 2.3, 2.0, 1.5, 1.0, 1.0, 0.5]
    for i, r in enumerate(radii):
        inner = r - 1.5
        for x, z in cells:
            if far(x, z) <= r:
                h.set(x, 9 + i, z, TILES if far(x, z) > inner or i >= 6 else AIR)
    # Icing round the eaves and up the cone, and a sweet on the tip.
    for i in (0, 2, 4, 6):
        for x, z in cells:
            if h.name(x, 9 + i, z) == TILES:
                for side in (NORTH, SOUTH, WEST, EAST):
                    q = (x + STEP[side][0], 9 + i, z + STEP[side][2])
                    if h.name(*q) in (None, AIR, "xmas:lights") and far(q[0], q[2]) > radii[i]:
                        h.ice((x, 9 + i, z), side, DOWN if i == 0 else UP, WHITE)
    h.set(4, 19, 4, WALL, up=True)
    h.set(4, 20, 4, "xmas:gumdrop", colour="red")
    # A way through, windows and the door.
    h.fill([7], [1, 2], [4], AIR)
    for (x, z), face in (((4, 1), NORTH), ((4, 7), SOUTH), ((1, 4), WEST)):
        for y in (2, 6):
            cs = [(x, y, z), (x, y + 1, z)]
            for c in cs:
                h.set(*c, WINDOW)
            h.frame(cs, face, LIME if y == 2 else RED)
        for off in (-1, 0, 1):
            p = (x + off, 5, z) if face != WEST else (x, 5, z + off)
            h.ice(p, face, UP, YELLOW)
    h.door(10, 1, 8)
    h.frame([(10, 1, 8), (10, 2, 8)], SOUTH, RED)
    for x in (8, 12):
        h.set(x, 2, 8, WINDOW)
        h.frame([(x, 2, 8)], SOUTH, LIME)
    h.set(10, 5, 8, WINDOW)
    h.frame([(10, 5, 8)], SOUTH, YELLOW)
    for z in (4, 6):
        h.fill([13], [2, 3], [z], WINDOW)
        h.frame([(13, 2, z), (13, 3, z)], EAST, YELLOW)
    for y in range(1, 4):
        h.ice((13, y, 8), SOUTH, EAST, WHITE)
        h.ice((13, y, 8), EAST, SOUTH, WHITE)
        h.ice((13, y, 2), EAST, NORTH, WHITE)
        h.ice((13, y, 2), NORTH, EAST, WHITE)
    # The chimney, at the back.
    h.fill([12], range(0, 9), [1], GB)
    h.smoke(12, 9, 1)
    for face in (NORTH, WEST, EAST):
        h.ice((12, 8, 1), face, UP, RED)
    # Out the front.
    h.fill(range(8, 13), [0], [9], GB)
    h.fill(range(9, 12), [0], [10], STAIRS, facing="north", half="bottom")
    h.cane(8, 1, 9, "east", "glow_candy_cane")
    h.cane(12, 1, 9, "west")
    # Inside.
    h.cellar(8, 3, 5, 5)
    h.oven(11, 1, 3)
    h.furnace(12, 1, 3)
    h.set(10, 1, 3, "minecraft:crafting_table")
    h.set(12, 1, 7, "xmas:gingerbread_house", facing="west")
    h.set(10, 6, 5, "minecraft:lantern", hanging=True)
    h.set(10, 7, 5, TILES)
    h.marker(9, 1, 6, "witch")
    h.set(4, 1, 2, "minecraft:bookshelf")
    h.set(3, 1, 2, "minecraft:bookshelf")
    h.set(4, 1, 6, "minecraft:water_cauldron", level=3)
    h.set(4, 4, 4, "minecraft:lantern", hanging=True)
    for y in range(1, 6):
        h.set(2, y, 3, "minecraft:ladder", facing="east")
    h.set(2, 6, 3, AIR)
    h.bed(4, 6, 3)
    h.set(5, 6, 2, "minecraft:bookshelf")
    h.chest(6, 6, 4, "witch_house", "west")
    h.set(4, 9, 4, "minecraft:lantern", hanging=True)
    h.set(4, 10, 4, TILES)
    h.marker(10, 1, 11, "trail")
    return h


if __name__ == "__main__":
    for name, draw in (("farm_house", farm_house), ("cottage", cottage), ("tower", tower)):
        draw().save(name)
