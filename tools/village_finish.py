"""Last touches to Santa's village, over everything that's been built: what the game would do by itself if a player had placed it.

Steps get their corner shapes, by the game's own rule, or roofs have holes where two slopes meet (owner, 2026-12-31). Railings get
the post in each corner that joins their two sides (owner, 2026-12-31). The checks look for what's left: chinks in the roofs and walls
that daylight gets through, and any way to climb the mountain from outside.
"""
from collections import deque

import numpy as np
from scipy import ndimage

STEP = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
LEFT = {"north": "west", "west": "south", "south": "east", "east": "north"}          # anticlockwise, from above
RIGHT = {b: a for a, b in LEFT.items()}
BACK = {"north": "south", "south": "north", "west": "east", "east": "west"}
QUARTERS = {"east": 0b1010, "west": 0b0101, "south": 0b1100, "north": 0b0011}           # as in StairSnowBlock


def props(name): return dict(p.split("=") for p in name[:-1].split("[")[1].split(",")) if "[" in name else {}


def corners(g):
    """StairBlock.getStairsShape, for every flight in the village. The owner's own come out as the game had already made them."""
    B, st = g["B"], g["st"]
    names = list(g["PALETTE"])
    kind = {i: props(n) for i, n in enumerate(names) if n.split("[")[0].endswith("_stairs")}
    where = np.argwhere(np.isin(B, list(kind)))
    was = {tuple(map(int, p)): kind[int(B[tuple(p)])] for p in where}
    side = lambda p, f: was.get((p[0] + STEP[f][0], p[1], p[2] + STEP[f][1]))
    changed = 0
    for p, q in was.items():
        f, half = q["facing"], q["half"]
        across = lambda o: o is not None and o["half"] == half and o["facing"] not in (f, BACK[f])
        free = lambda way: (lambda o: o is None or o["facing"] != f or o["half"] != half)(side(p, way))
        front, back = side(p, f), side(p, BACK[f])
        if across(front) and free(BACK[front["facing"]]): shape = "outer_left" if front["facing"] == LEFT[f] else "outer_right"
        elif across(back) and free(back["facing"]): shape = "inner_left" if back["facing"] == LEFT[f] else "inner_right"
        else: shape = "straight"
        if shape != q["shape"]:
            B[p] = st(names[B[p]].replace(f"shape={q['shape']}", f"shape={shape}")); changed += 1
    return changed


def rails(g):
    """A post in the corner between two lengths of railing that only touch by their edges, on whichever side has a floor to stand it on."""
    B, st = g["B"], g["st"]
    names = [n.split("[")[0] for n in g["PALETTE"]]
    bars = np.array([n == "xmas:candy_cane_bars" for n in names])[B]
    thin = np.array([n in ("minecraft:air", "xmas:lights", "minecraft:light") or n.endswith(("_bars", "_fence", "_stairs", "_carpet", "_sign", "_pane", "lantern", "chain")) for n in names])
    post, added = names.index("xmas:candy_cane_bars"), 0
    for x, y, z in np.argwhere(bars):
        for dx, dz in ((1, 1), (1, -1)):
            if not bars[x + dx, y, z + dz]: continue
            a, b = (x + dx, y, z), (x, y, z + dz)
            if B[a] and names[B[a]] != "xmas:lights" or B[b] and names[B[b]] != "xmas:lights": continue        # joined already, or by a wall
            for c in (a, b):
                if B[c] == 0 and not thin[B[c[0], y - 1, c[2]]]: B[c] = post; added += 1; break
    return added


def banisters(g):
    """A sloping rail down each open side of every flight of stairs indoors (owner: some had them, some didn't, and bars don't suit steps)."""
    B, put, X0, Y0, Z0 = (g[k] for k in ("B", "put", "X0", "Y0", "Z0"))
    names = list(g["PALETTE"]); short = [n.split("[")[0].split(":")[-1] for n in names]
    kind = {i: props(n) for i, n in enumerate(names) if short[i] in ("birch_stairs", "red_wool_stairs") and "half=bottom" in n}
    steps = {tuple(map(int, p)): kind[int(B[tuple(p)])]["facing"] for p in np.argwhere(np.isin(B, list(kind)))}
    bare = np.array([n in ("air", "lights", "light") or n.endswith(("_carpet", "_sign")) for n in short])
    flights, put_, full = 0, 0, []
    for (x, y, z), f in sorted(steps.items()):
        dx, dz = STEP[f]
        up, down = steps.get((x + dx, y + 1, z + dz)) == f, steps.get((x - dx, y - 1, z - dz)) == f
        if not (up or down): continue                           # a chair
        sides = []
        for side, way in (("left", LEFT[f]), ("right", RIGHT[f])):
            a, b = STEP[way]
            if steps.get((x + a, y, z + b)) == f or not bare[B[x + a, y + 1, z + b]]: continue
            if not bare[B[x + a, y, z + b]] and not bare[B[x + 2 * a, y, z + 2 * b]]: continue       # a floor level with the step; one block wide is only its edge
            sides.append(side)
        if not sides: continue
        flights += not down
        if B[x, y + 1, z] and short[B[x, y + 1, z]] != "lights": full.append((x + X0, y + Y0 + 1, z + Z0, short[B[x, y + 1, z]])); continue
        put(x + X0, y + Y0 + 1, z + Z0, f"xmas:candy_cane_banister[facing={f},side={'both' if len(sides) == 2 else sides[0]}]"); put_ += 1       # a garland along the wall there gives way
    print("banisters:", put_, "on", flights, "sides of stairs | something's in the way of:", len(full), full[:6])


def tidy(g):
    banisters(g)
    print("corner steps:", corners(g), "| corner posts in the railings:", rails(g))


def chinks(g):
    """Indoor places the sky reaches through the open part of a step, half a block at a time."""
    B, X0, Y0, Z0 = (g[k] for k in ("B", "X0", "Y0", "Z0"))
    x0, x1, z0, z1, y0, y1 = g.get("ROOMS", (-165, 166, -195, 150, 1, 76))
    part = B[x0 - X0:x1 - X0, y0 - Y0:y1 - Y0, z0 - Z0:z1 - Z0]
    full = list(g["PALETTE"]); names = [n.split("[")[0] for n in full]
    # Each block's eight corners: east is bit 1, south 2, up 4.
    eight = np.zeros((len(full), 8), bool)
    for i, n in enumerate(names):
        q = props(full[i])
        if n in ("minecraft:air", "xmas:lights", "minecraft:light", "minecraft:snow", "minecraft:ladder") or n.endswith(("_banister", "_sign", "_carpet", "_button", "_banner", "torch", "lantern", "chain")): continue
        if n.endswith("_stairs"):
            straight = QUARTERS[q["facing"]]; s = q["shape"]
            turn = QUARTERS[(LEFT if s.endswith("left") else RIGHT)[q["facing"]]]
            h = straight if s == "straight" else straight & turn if s.startswith("outer") else straight | turn
            for k in range(4):
                eight[i, k + (0 if q["half"] == "bottom" else 4)] = True; eight[i, k + (4 if q["half"] == "bottom" else 0)] = h >> k & 1
        elif n.endswith("_slab") and q.get("type") != "double": eight[i, 0 if q["type"] == "bottom" else 4:4 if q["type"] == "bottom" else 8] = True
        else: eight[i] = True
    a, b, c = part.shape
    fine = np.zeros((2 * a, 2 * b, 2 * c), bool)
    for k in range(8): fine[k & 1::2, k >> 2::2, k >> 1 & 1::2] = eight[:, k][part]
    whole = eight.any(1)[part]
    def sky(solid):
        lab, _ = ndimage.label(~solid); return lab == lab[0, -1, 0]
    indoors = ~whole & ~sky(whole)
    room = indoors.repeat(2, 0).repeat(2, 1).repeat(2, 2)
    bright = sky(fine | room)                                     # as far as the last half block before a room
    gap = np.zeros_like(room)
    for ax in range(3):
        lo, hi = [slice(None)] * 3, [slice(None)] * 3; lo[ax], hi[ax] = slice(None, -1), slice(1, None); lo, hi = tuple(lo), tuple(hi)
        gap[lo] |= bright[hi] & room[lo]; gap[hi] |= bright[lo] & room[hi]
    seen = np.logical_or.reduce([gap[k & 1::2, k >> 2::2, k >> 1 & 1::2] for k in range(8)])
    lab, _ = ndimage.label(seen, np.ones((3, 3, 3)))
    out = [(int((lab[box] == i).sum()), tuple(int(b.start + o) for b, o in zip(box, (x0, y0, z0))), tuple(int(b.stop - 1 + o) for b, o in zip(box, (x0, y0, z0)))) for i, box in enumerate(ndimage.find_objects(lab), 1)]
    return sorted(out, key=lambda q: -q[0])


def climb(g):
    """Every place somebody can get to from outside on foot: up a block at a time, corner to corner, down any drop, and across gaps of up to three."""
    B, X0, Y0, Z0, edge = (g[k] for k in ("B", "X0", "Y0", "Z0", "edge"))
    n = g["N"]
    names = [q.split("[")[0] for q in g["PALETTE"]]
    soft = np.array([q in ("minecraft:air", "xmas:lights", "minecraft:light", "minecraft:snow") or q.endswith(("_carpet", "_sign", "_button")) for q in names])
    solid = ~soft[B]; solid[np.broadcast_to((edge > 0)[:, None, :], solid.shape) & (np.arange(B.shape[1])[None, :, None] <= -Y0)] = True
    free = ~solid; tall = B.shape[1]
    stand = np.zeros_like(solid); stand[:, 1:-1] = solid[:, :-2] & free[:, 1:-1] & free[:, 2:]
    todo = deque((int(a), 1 - Y0, int(b)) for a, b in np.argwhere(edge == 1)); seen = set(todo); come = {}
    around = [(a, b) for a in (-1, 0, 1) for b in (-1, 0, 1) if a or b]
    while todo:
        x, y, z = q = todo.popleft()
        near = []
        for a, b in around:
            i, k = x + a, z + b
            if not (0 <= i < n and 0 <= k < n) or edge[i, k] > 2: continue
            if y + 2 < tall and free[x, y + 2, z] and stand[i, y + 1, k]: near.append((i, y + 1, k)); continue
            if not (free[i, y, k] and free[i, y + 1, k]): continue
            h = y
            while h > 1 and free[i, h - 1, k]: h -= 1
            near.append((i, h, k))
            if h < y and not (a and b):                         # a gap to jump
                for far in (2, 3, 4):
                    i, k = x + far * a, z + far * b
                    if not (0 <= i < n and 0 <= k < n) or edge[i, k] > 2: break
                    if far < 4 and stand[i, y + 1, k] and free[x, y + 2, z]: near.append((i, y + 1, k)); break
                    if stand[i, y, k]: near.append((i, y, k)); break
                    if not (free[i, y, k] and free[i, y + 1, k]): break
        for p in near:
            if p not in seen: seen.add(p); come[p] = q; todo.append(p)
    return seen, come


def check(g):
    X0, Y0, Z0 = (g[k] for k in ("X0", "Y0", "Z0"))
    out = chinks(g)
    print("chinks of daylight indoors:", len(out), out[:40])
    seen, come = climb(g)
    kept, gate = g["kept"], g["GATE"]
    village = (g["street"] > 0) & (g["street"] != 6) | g["house"] | g["built"]
    over = [p for p in seen if kept[p[0], p[2]]]
    into = [p for p in seen if village[p[0], p[2]] and p[2] + Z0 < gate - 2]
    show = lambda ps: [(x + X0, y + Y0, z + Z0) for x, y, z in ps[:6]]
    print("the mountain from outside: places you can climb to:", len(seen), "| past the band:", len(over), show(over), "| into the village:", len(into), show(into))
    g["CLIMB"] = seen, come
