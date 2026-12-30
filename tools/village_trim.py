"""Christmas lights, garland and icing for the village's buildings, as the mod saves them (LightsBlockEntity).

Strung in the air beside blocks: collected first, then put down where there's still air, and only where something holds them.
Faces: 0 down, 1 up, 2 north, 3 south, 4 west, 5 east, as in Edges.java.
"""
DOWN, UP, NORTH, SOUTH, WEST, EAST = range(6)
STEP = ((0, -1, 0), (0, 1, 0), (0, 0, -1), (0, 0, 1), (-1, 0, 0), (1, 0, 0))
MULTI, WARM, ICICLE, STAR = 1, 2, 3, 4
GARLAND, GOLD, SILVER, RED, WHITE_BERRY, GOLD_BERRY = 6, 7, 8, 9, 26, 27


class Long(int):
    """Saved as a long."""


def signed(v): return Long(v - (1 << 64) if v >> 63 else v)


def edge(f1, f2):
    (a1, p1), (a2, p2) = sorted(({0: 1, 1: 2, 2: 0}[f // 2], f % 2) for f in (f1, f2))
    return (3 - a1 - a2) * 4 + p1 * 2 + p2


def place(host, side): return host * 4 + (side if side < (host & ~1) else side - 2)


class Trim:
    def __init__(self, g):
        self.B, self.X0, self.Y0, self.Z0, self.put, self.palette = g["B"], g["X0"], g["Y0"], g["Z0"], g["put"], g["PALETTE"]
        self.cells = {}

    def full(self, x, y, z): return self.B[x - self.X0, y - self.Y0, z - self.Z0] != 0

    def cell(self, p): return self.cells.setdefault(p, {"lights": {}, "trim": {}, "ice": {}, "drapes": {}})

    def run(self, x, y, z, host, side, light=0, trim=0):
        """Lights and garland along the edge where the block towards host meets the side."""
        e = edge(host, side)
        if light: self.cell((x, y, z))["lights"][e] = (light, host, side)
        if trim: self.cell((x, y, z))["trim"][e] = (trim, host, side)

    def ice(self, x, y, z, host, side, colour=0): self.cell((x, y, z))["ice"][place(host, side)] = (colour, host)

    def drape(self, x, y, z, face, kind): self.cell((x, y, z))["drapes"][face] = kind

    def around(self, footprint, y, side=UP, light=0, trim=0, ice=None):
        """All round the outside of a set of (x, z)."""
        for x, z in footprint:
            for f in (NORTH, SOUTH, WEST, EAST):
                q = x + STEP[f][0], z + STEP[f][2]
                if q in footprint: continue
                if light or trim: self.run(q[0], y, q[1], f ^ 1, side, light, trim)
                if ice is not None: self.ice(q[0], y, q[1], f ^ 1, side, ice)

    def room(self, x0, x1, z0, z1, y, light=MULTI, trim=GARLAND, skip=lambda x, z: False):
        """Round the inside of a room, along the top of its walls."""
        for x in range(x0, x1 + 1):
            for z, f in ((z0, NORTH), (z1, SOUTH)):
                if not skip(x, z): self.run(x, y, z, f, UP, light, trim)
        for z in range(z0, z1 + 1):
            for x, f in ((x0, WEST), (x1, EAST)):
                if not skip(x, z): self.run(x, y, z, f, UP, light, trim)

    def finish(self):
        count = 0
        for (x, y, z), c in sorted(self.cells.items()):
            if self.full(x, y, z): continue
            held = lambda f: self.full(x + STEP[f][0], y + STEP[f][1], z + STEP[f][2])
            lights = sum(k << 4 * e for e, (k, a, b) in c["lights"].items() if held(a) or held(b))
            trims = {e: k for e, (k, a, b) in c["trim"].items() if held(a) or held(b)}
            ice = {p: k for p, (k, h) in c["ice"].items() if held(h)}
            drapes = sum(k << 8 * (f - 2) for f, k in c["drapes"].items() if held(UP))
            if not (lights or trims or ice or drapes): continue
            nbt = {"id": "xmas:lights", "edges": signed(lights), "drapes": drapes - (1 << 32) if drapes >> 31 else drapes, "first_bulb": 0}
            if trims:
                nbt.update(garland_format=2, garland_low=signed(sum(k << 8 * e for e, k in trims.items() if e < 6)), garland_high=signed(sum(k << 8 * (e - 6) for e, k in trims.items() if e > 5)))
            if ice:
                nbt.update(icing_low=signed(sum((k + 1) << 5 * p for p, k in ice.items() if p < 12)), icing_high=signed(sum((k + 1) << 5 * (p - 12) for p, k in ice.items() if p > 11)))
            lit = bool(lights or drapes)
            if lit: nbt["always_lit"] = True
            self.put(x, y, z, f"xmas:lights[lit={str(lit).lower()}]", nbt)
            count += 1
        return count
