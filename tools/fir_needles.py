"""The small Christmas tree's needle texture: a lighter copy of the pine's (which stays as it is).
Run: python3 tools/fir_needles.py  (standard library only)"""
import struct, zlib, pathlib
T = pathlib.Path(__file__).parent.parent / "src/main/resources/assets/xmas/textures"

def read(path):
    d = path.read_bytes(); i = 8; idat = b""; plte = trns = b""
    while i < len(d):
        n, k = struct.unpack(">I4s", d[i:i+8]); c = d[i+8:i+8+n]; i += 12 + n
        if k == b"IHDR": w, h, depth, ct = struct.unpack(">IIBB", c[:10])
        elif k == b"PLTE": plte = c
        elif k == b"tRNS": trns = c
        elif k == b"IDAT": idat += c
    ch = {2: 3, 3: 1, 6: 4}[ct]; bits = ch * depth; bpp = max(1, bits // 8); row = (w * bits + 7) // 8
    raw = zlib.decompress(idat); prev = bytearray(row); out = []
    for y in range(h):
        f = raw[y * (row + 1)]; r = bytearray(raw[y * (row + 1) + 1:(y + 1) * (row + 1)])
        for x in range(row):
            a = r[x-bpp] if x >= bpp else 0; b = prev[x]; c = prev[x-bpp] if x >= bpp else 0
            p = a + b - c; pa, pb, pc = abs(p-a), abs(p-b), abs(p-c)
            r[x] = (r[x] + [0, a, b, (a+b)//2, a if pa <= pb and pa <= pc else b if pb <= pc else c][f]) & 255
        prev = r
        for x in range(w):
            if ct == 3:
                v = r[x * depth // 8] >> (8 - depth - x * depth % 8) & ((1 << depth) - 1)
                out.append((*plte[v*3:v*3+3], trns[v] if v < len(trns) else 255))
            else:
                q = r[x*ch:x*ch+ch]; out.append((*q[:3], q[3] if ch == 4 else 255))
    return w, h, out

w, h, px = read(T / "block/radiata_needles.png")
solid = [p for p in px if p[3] > 127]
mean = [sum(p[i] for p in solid) / len(solid) for i in range(3)]
print("pine mean", [round(m) for m in mean], len(px) - len(solid), "clear")
GOAL = (98, 164, 80)  # a fresh fir green; each pixel keeps its lightness relative to the mean
raw = b""
for y in range(h):
    raw += b"\0"
    for r, g, b, a in px[y*w:(y+1)*w]:
        k = (r + g + b) / sum(mean) if a > 127 else 0.6
        k = 0.45 + 0.55 * k
        raw += bytes(min(255, round(v * k)) for v in GOAL) + bytes([255 if a > 127 else 0])
def chunk(k, c): return struct.pack(">I", len(c)) + k + c + struct.pack(">I", zlib.crc32(k + c))
(T / "entity/fir_needles.png").write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
