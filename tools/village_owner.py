"""What the owner has changed in Santa's village by building in the game, kept apart so build_village.py can be run again without undoing it.

    python3 -I tools/village_owner.py <saved folder>     (the one /frostheim village save names)

compares a save with the village as the mod has it now, and adds what's different to village_owner.json. Run it before anything
else is changed, against the same village the owner was given. Left out: fallen snow, how panes and fences join up, and the gates,
which are saved open if they were left open.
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


def merge(folder):
    kept = json.load(open(FILE)) if os.path.exists(FILE) else {}
    before = len(kept)
    changed = 0
    for file in sorted(os.listdir(TILES)):
        (mine, mine_), (new, new_) = cells(TILES, file), cells(folder, file)
        for p in mine.keys() | new.keys():
            a, b = mine.get(p, "minecraft:air"), new.get(p, "minecraft:air")
            if GATES(p[0], p[2]) or b.startswith("minecraft:snow["): continue
            same = a == b or a.split("[")[0] == b.split("[")[0] and a.split("[")[0].endswith(JOINS)
            # The mod's lights are all the owner can have altered without changing the block; other things only gain default values.
            if same and not (b.startswith("xmas:lights") and any(plain(mine_[p].get(k, 0)) != plain(new_[p].get(k, 0)) for k in ("edges", "drapes", "garland_low", "garland_high", "icing_low", "icing_high"))): continue
            kept[" ".join(map(str, p))] = [b, new_[p]] if p in new_ else [b]; changed += 1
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
    for k, v in kept.items(): g["put"](*map(int, k.split()), v[0], nbt(v[1]) if len(v) > 1 else None)
    print("the owner's own blocks:", len(kept))


if __name__ == "__main__": merge(sys.argv[1])
