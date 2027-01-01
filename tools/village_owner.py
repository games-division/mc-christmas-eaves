"""What the owner has changed in Santa's village by building in the game, kept apart so build_village.py can be run again without undoing it.

    python3 -I tools/village_owner.py <saved folder>     [red|timber]     (the one /frostheim village save names)

compares a save with the village as the mod has it now, and adds what's different to village_owner.json. Run it before anything
else is changed, against the same village the owner was given. Left out: fallen snow, grass that died under something, how panes and
fences join up, how far leaves are from a log, doors of candy cane, which are saved open if they were left open, and anything holding a player's name.

Each one also remembers what stood there before. If build_village.py has since put something else there, the design has moved on
and the change is left out: what the owner did in the town becomes a rule in the generator instead, since buildings move about.
"""
import gzip
import json
import os
import struct
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
FILE, TILES = os.path.join(HERE, "village_owner.json"), os.path.join(HERE, "../src/main/resources/data/xmas/village")
AT = (-8, -20)                                               # where the middle tile's corner is on the plan
GATES = lambda x, z: z > 100 and -14 < x < 22
JOINS = ("_pane", "_fence", "_bars", "_wall")


def read(path):
    """A tile. Longs come back as {"long": n}, so they can be told apart in the JSON."""
    d, o = gzip.open(path).read(), [3]

    def u(f):
        v = struct.unpack_from(">" + f, d, o[0]); o[0] += struct.calcsize(">" + f); return v[0]

    def text(): n = u("H"); o[0] += n; return d[o[0] - n:o[0]].decode()

    def pay(t):
        if t == 4: return {"long": u("q")}
        if t in (1, 2, 3, 5, 6): return {"byte": u("b")} if t == 1 else u("bhiqfd"[t - 1])
        if t == 7: n = u("i"); o[0] += n; return d[o[0] - n:o[0]]
        if t in (11, 12): return [u("iq"[t - 11]) for _ in range(u("i"))]
        if t == 8: return text()
        if t == 9: k = u("b"); return [pay(k) for _ in range(u("i"))]
        if t == 10:
            out = {}
            while k := u("b"): name = text(); out[name] = pay(k)
            return out
        raise ValueError(f"tag {t}")
    return pay(10)


def name(state):
    p = state.get("properties") or {}
    return state["id"] + ("[" + ",".join(f"{k}={v}" for k, v in sorted(p.items())) + "]" if p else "")


def cells(folder, file):
    t, (i, j) = read(os.path.join(folder, file)), map(int, file[:-4].split("_"))
    names, x0, z0 = [name(p) for p in t["palette"]], i * 16 + AT[0], j * 16 + AT[1]
    blocks = {(x0 + n % 16, t["y"] + n // 256, z0 + n // 16 % 16): names[b] for n, b in enumerate(t["blocks"]) if not t["edge"][n % 256] and b}
    things = {(x0 + e["x"], t["y"] + e["y"], z0 + e["z"]): {k: v for k, v in e["nbt"].items() if k not in ("x", "y", "z", "components")} for e in t["entities"]}
    return blocks, things


def merge(folder, look=""):
    """look: red or timber, if that's the one the owner built in. What stands in the town is the same in all three."""
    kept = json.load(open(FILE)) if os.path.exists(FILE) else {}
    before = len(kept)
    changed = 0
    for file in sorted(os.listdir(TILES)):
        own = TILES + (look and "_" + look)                       # only the tiles that differ from the cream one's
        (mine, mine_), (new, new_) = cells(own if os.path.exists(os.path.join(own, file)) else TILES, file), cells(folder, file)
        for p in mine.keys() | new.keys():
            a, b = mine.get(p, "minecraft:air"), new.get(p, "minecraft:air")
            if GATES(p[0], p[2]) or b.startswith("minecraft:snow[") or b == "xmas:stair_snow": continue
            if any(k in a + b for k in ("xmas:arched_door", "xmas:grand_door")): continue    # left open
            if a.split("[")[0] == b.split("[")[0] and "_leaves[" in a: continue
            same = a == b or a.split("[")[0] == b.split("[")[0] and a.split("[")[0].endswith(JOINS) or a.startswith("minecraft:grass_block") and b == "minecraft:dirt"
            if any(k in new_.get(p, {}) for k in ("label", "owner")): print("left out, it may name a player:", p, b.split("[")[0]); continue
            if a.split("[")[0] == b.split("[")[0] and a.split("[")[0] in ("xmas:set_down_mug", "xmas:plate") and mine_.get(p, {}).get("Items") != new_[p].get("Items"): same = False
            # The mod's lights are all the owner can have altered without changing the block; other things only gain default values.
            if b.startswith("xmas:lights[lit=false") and p in new_ and (plain(new_[p].get("edges", 0)) or plain(new_[p].get("drapes", 0))):   # the village's own are always lit
                b = "xmas:lights[lit=true]"; new_[p]["always_lit"] = {"byte": 1}
            if same and not (b.startswith("xmas:lights") and any(plain(mine_[p].get(k, 0)) != plain(new_[p].get(k, 0)) for k in ("edges", "drapes", "garland_low", "garland_high", "icing_low", "icing_high"))): continue
            k = " ".join(map(str, p))
            kept[k] = [b, new_.get(p), kept[k][2] if k in kept else a]; changed += 1
    keys = sorted(kept, key=lambda k: [int(v) for v in k.split()][::-1])
    with open(FILE, "w") as f: f.write("{\n" + ",\n".join(f"{json.dumps(k)}: {json.dumps(kept[k])}" for k in keys) + "\n}\n")
    print(changed, "blocks the owner changed;", before, "kept before,", len(kept), "now")


def plain(v): return v["long"] if isinstance(v, dict) and "long" in v else v


def apply(g, long, flag):
    """Puts them back, over what the generator has made."""
    def nbt(v):
        if isinstance(v, dict): return long(v["long"]) if v.keys() == {"long"} else flag(v["byte"]) if v.keys() == {"byte"} else {k: nbt(w) for k, w in v.items()}
        return [nbt(w) for w in v] if isinstance(v, list) else v
    kept = json.load(open(FILE)) if os.path.exists(FILE) else {}
    names, done, gone = list(g["PALETTE"]), 0, []
    for k, (block, extra, was) in kept.items():
        x, y, z = map(int, k.split())
        now = names[g["B"][x - g["X0"], y - g["Y0"], z - g["Z0"]]].split("[")[0]
        if tone(now) != tone(was.split("[")[0]): gone.append((x, y, z, was, now)); continue
        g["put"](x, y, z, block, nbt(extra) if extra else None); done += 1
    print("the owner's own blocks:", done, "| the design has changed under:", len(gone), gone[:4])


def tone(name):
    """Walls and floors are mixed from nearly the same colours (village_workshop.mix): any of a mix counts as the same."""
    import village_workshop as w
    for n, mix in enumerate((w.CREAM, w.REDS, w.GREENS, w.BOARDS, w.WHITES, w.STONES)):
        if name.split(":")[-1] in {k.split("[")[0].split(":")[-1] for k, _ in mix}: return n
    return name


if __name__ == "__main__": merge(*sys.argv[1:])
