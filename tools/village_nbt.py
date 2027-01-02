"""Writes the villages' files as the game reads them (NBT)."""
import gzip
import struct

from village_trim import Long


class Flag(int):
    """Saved as a byte."""


class Bytes(bytes): pass


def tag(v): return 4 if isinstance(v, Long) else 1 if isinstance(v, (bool, Flag)) else 3 if isinstance(v, int) else 7 if isinstance(v, Bytes) else 8 if isinstance(v, str) else 9 if isinstance(v, list) else 10


def pay(v):
    t = tag(v)
    if t == 1: return struct.pack(">b", v)
    if t == 3: return struct.pack(">i", v)
    if t == 4: return struct.pack(">q", v)
    if t == 7: return struct.pack(">i", len(v)) + v
    if t == 8: s = v.encode(); return struct.pack(">H", len(s)) + s
    if t == 9: return struct.pack(">bi", tag(v[0]) if v else 0, len(v)) + b"".join(map(pay, v))
    return b"".join(struct.pack(">bH", tag(q), len(k)) + k.encode() + pay(q) for k, q in v.items()) + b"\0"


def pack(root): return gzip.compress(b"\x0a\0\0" + pay(root), mtime=0)


def state(s):
    name, _, rest = s.partition("[")
    out = {"id": name}
    if rest: out["properties"] = dict(p.split("=") for p in rest[:-1].split(","))
    return out


def filled(name, n):
    """What's in a mug or on a plate: an empty mug can't be seen (the owner found one on Santa's desk)."""
    mug = name.endswith("mug")
    good = ["xmas:hot_chocolate", "xmas:santa_hot_chocolate", "xmas:reindeer_hot_chocolate", "xmas:snowman_hot_chocolate"] if mug else ["minecraft:cookie", "xmas:gingerbread_man", "xmas:fruit_mince_pie", "xmas:candy_cane", "xmas:gingerbread_woman", "minecraft:cookie", "minecraft:carrot"]
    return {"id": "xmas:treats", "Items": [{"Slot": Flag(k), "id": good[(n + k * (1 + n % 3)) % len(good)], "count": 1} for k in range(1 if mug else 2 + n % 3)], "turn": n * 5 % 16}
