"""
Draw the "Christmas Eaves" title, in the same style as Sorting Pipes', Mob Breeder's and Lures' titles (their
tools/draw_title.py): chunky pixel letters made of textured blocks, a perspective extrusion towards a vanishing point
below, a dark outline, and a slight keystone tilt. "CHRISTMAS" in berry red with snow lying on the letters, "EAVES" in
pine green between two gold tree-top stars, with a string of coloured lights. Original glyphs and palettes.

Usage: uv run --with pillow python -I tools/draw_title.py <out_dir> [background_image]
Writes christmas-eaves-title.png (transparent) and, with a background, christmas-eaves-title-banner.png and .webp.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter

GLYPHS = {  # bold: two-block strokes
    "C": [".#####", "##....", "##....", "##....", "##....", "##....", ".#####"],
    "H": ["##..##", "##..##", "##..##", "######", "##..##", "##..##", "##..##"],
    "R": ["#####.", "##..##", "##..##", "#####.", "##.##.", "##..##", "##..##"],
    "I": ["####", ".##.", ".##.", ".##.", ".##.", ".##.", "####"],
    "S": [".#####", "##....", "##....", ".####.", "....##", "....##", "#####."],
    "T": ["######", "..##..", "..##..", "..##..", "..##..", "..##..", "..##.."],
    "M": ["##...##", "###.###", "#######", "##.#.##", "##...##", "##...##", "##...##"],
    "A": [".####.", "##..##", "##..##", "######", "##..##", "##..##", "##..##"],
    "E": ["######", "##....", "##....", "#####.", "##....", "##....", "######"],
    "V": ["##..##", "##..##", "##..##", "##..##", "##..##", ".####.", "..##.."],
    "*": ["...#...", "..###..", "#######", ".#####.", ".#####.", "##...##", "......."],  # tree-top star
}

# (light, mid, dark, deep) per material
BERRY = [(246, 92, 84), (212, 40, 44), (164, 24, 34), (112, 14, 24)]
PINE = [(112, 204, 96), (58, 158, 68), (36, 118, 54), (22, 78, 40)]
GOLD = [(255, 236, 130), (250, 204, 60), (222, 160, 34), (150, 98, 20)]
SNOW = [(255, 255, 255), (236, 244, 255), (206, 222, 246)]
BULBS = [(255, 72, 64), (255, 210, 64), (72, 168, 255), (255, 112, 214), (255, 255, 240)]
WIRE = (18, 44, 26, 255)
OUTLINE = (28, 18, 10, 255)

UNIT = 26  # px per glyph block
TEX = 2  # texels per block side
GAP = 1  # blocks between letters
DEPTH = 16  # extrusion steps (px at the centre)
SHRINK = 0.0011  # per step: how fast the extrusion closes in on the vanishing point
BORDER = 6  # outline thickness, px
KEYSTONE = 0.06  # top edge this much narrower than the bottom (seen from slightly below)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def draw_word(word, base, seed, snow):
    """Flat face of one word (RGBA), and the same shape in each letter's side colour."""
    rnd = random.Random(seed)
    cols = sum(len(GLYPHS[ch][0]) for ch in word) + GAP * (len(word) - 1)
    margin = UNIT
    w, h = cols * UNIT + margin * 2, 7 * UNIT + margin * 2
    face = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(face)
    side = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ds = ImageDraw.Draw(side)
    t = UNIT // TEX
    x0 = 0
    for ch in word:
        g = GLYPHS[ch]
        pal = GOLD if ch == "*" else base
        cells = {(c, r) for r, line in enumerate(g) for c, v in enumerate(line) if v == "#"}
        for (cx, cy) in sorted(cells):
            px, py = margin + (x0 + cx) * UNIT, margin + cy * UNIT
            ds.rectangle([px, py, px + UNIT - 1, py + UNIT - 1], fill=pal[3] + (255,))
            for ty in range(TEX):
                for tx in range(TEX):
                    level = (cy * TEX + ty) / (7 * TEX)
                    r = rnd.random() + level * 0.9
                    c = pal[0] if r < 0.35 else pal[1] if r < 0.95 else pal[2] if r < 1.45 else pal[3]
                    if ty == 0 and (cx, cy - 1) not in cells:
                        c = shade(pal[0], 1.06)
                    px = margin + (x0 + cx) * UNIT + tx * t
                    py = margin + cy * UNIT + ty * t
                    d.rectangle([px, py, px + t - 1, py + t - 1], fill=c + (255,))
        if snow:
            for (cx, cy) in sorted(cells):
                if (cx, cy - 1) in cells:
                    continue
                for tx in range(TEX):
                    px, py = margin + (x0 + cx) * UNIT + tx * t, margin + cy * UNIT
                    edge = (tx == 0 and (cx - 1, cy) not in cells) or (tx == TEX - 1 and (cx + 1, cy) not in cells)
                    if not edge:  # heaped above the letter, rounded off at its ends
                        d.rectangle([px, py - t // 2, px + t - 1, py - 1], fill=SNOW[0] + (255,))
                        ds.rectangle([px, py - t // 2, px + t - 1, py - 1], fill=pal[3] + (255,))
                    drip = rnd.choice([1, 1, 2])  # texels of snow hanging down the face
                    for k in range(drip):
                        c = SNOW[0] if k == 0 and drip == 2 else rnd.choice(SNOW[1:])
                        d.rectangle([px, py + k * t, px + t - 1, py + (k + 1) * t - 1], fill=c + (255,))
        x0 += len(g[0]) + GAP
    box = face.getbbox()
    return face.crop(box), side.crop(box)


def string_lights(size, x0, x1, y, spans):
    """A wire swagged between x0 and x1 with glowing bulbs, on the title's own pixel grid."""
    p = UNIT // 4
    wire = Image.new("RGBA", size, (0, 0, 0, 0))
    glow = Image.new("RGBA", size, (0, 0, 0, 0))
    bulbs = Image.new("RGBA", size, (0, 0, 0, 0))
    dw, dg, db = ImageDraw.Draw(wire), ImageDraw.Draw(glow), ImageDraw.Draw(bulbs)
    span = (x1 - x0) / spans
    sag = lambda x: math.sin(((x - x0) % span) / span * math.pi) * UNIT * 1.1

    def snap(v):
        return int(v // p) * p

    for x in range(snap(x0), snap(x1) + 1, p):
        yy = snap(y + sag(x))
        dw.rectangle([x, yy, x + p - 1, yy + p], fill=WIRE)
    n = spans * 4
    for i in range(n):
        x = x0 + (i + 0.5) * (x1 - x0) / n
        bx, by = snap(x), snap(y + sag(x)) + p
        c = BULBS[i % len(BULBS)]
        dg.ellipse([bx - 3 * p, by - 2 * p, bx + 5 * p, by + 6 * p], fill=c + (150,))
        db.rectangle([bx - 3, by - 1, bx + 2 * p + 2, by + 3 * p + 2], fill=OUTLINE)
        db.rectangle([bx, by, bx + 2 * p - 1, by + 3 * p - 1], fill=c + (255,))
        db.rectangle([bx, by, bx + p - 1, by + p - 1], fill=(255, 255, 255, 255))
    out = glow.filter(ImageFilter.GaussianBlur(9))
    out.alpha_composite(wire)
    out.alpha_composite(bulbs)
    return out


def solve(a, b):
    n = len(b)
    m = [row[:] + [b[i]] for i, row in enumerate(a)]
    for i in range(n):
        p = max(range(i, n), key=lambda r: abs(m[r][i]))
        m[i], m[p] = m[p], m[i]
        for r in range(n):
            if r != i:
                f = m[r][i] / m[i][i]
                m[r] = [x - f * y for x, y in zip(m[r], m[i])]
    return [m[i][n] / m[i][i] for i in range(n)]


def perspective(img, dst):
    """Warp img so its corners land on dst (TL, TR, BR, BL) in an image of the same size."""
    w, h = img.size
    src = [(0, 0), (w, 0), (w, h), (0, h)]
    a, b = [], []
    for (x, y), (u, v) in zip(dst, src):  # Pillow maps output -> input
        a.append([x, y, 1, 0, 0, 0, -u * x, -u * y]); b.append(u)
        a.append([0, 0, 0, x, y, 1, -v * x, -v * y]); b.append(v)
    return img.transform((w, h), Image.PERSPECTIVE, solve(a, b), Image.BICUBIC)


def build_title():
    words = [("CHRISTMAS", BERRY, 7, True), ("*EAVES*", PINE, 11, False)]
    faces = [draw_word(*w) for w in words]
    line_gap = UNIT // 2
    pad = BORDER + DEPTH + 40
    W = max(f.width for f, _ in faces) + pad * 2
    H = sum(f.height for f, _ in faces) + line_gap + pad * 2
    vp = (W / 2, H * 2.2)  # vanishing point well below: the sides show the letters' undersides and inner walls
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    y = pad
    for face, side in faces:
        x = (W - face.width) // 2
        alpha = face.split()[3]
        layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        for step in range(DEPTH, 0, -1):
            s = 1 - step * SHRINK
            sw, sh = max(1, round(face.width * s)), max(1, round(face.height * s))
            sx = vp[0] + (x - vp[0]) * s
            sy = vp[1] + (y - vp[1]) * s
            f = 0.55 + 0.35 * (1 - step / DEPTH)
            if step % 5 == 0:
                f *= 0.8  # block seams along the side
            part = side.resize((sw, sh), Image.NEAREST)
            m = part.split()[3]
            part = part.convert("RGB").point(lambda v: int(v * f))
            layer.paste(part, (round(sx), round(sy)), m)
        layer.paste(face, (x, y), alpha)
        mask = layer.split()[3].point(lambda a: 255 if a else 0)
        grown = mask.filter(ImageFilter.MaxFilter(BORDER * 2 + 1))
        out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        out.paste(Image.new("RGBA", (W, H), OUTLINE), (0, 0), grown)
        out.alpha_composite(layer)
        canvas.alpha_composite(out)
        last = (x, y, face.width)
        y += face.height + line_gap
    x, y, w = last
    inset = (len(GLYPHS["*"][0]) + GAP) * UNIT  # the lights hang on the letters, not on the stars
    canvas.alpha_composite(string_lights(canvas.size, x + inset, x + w - inset, y + UNIT * 0.5, 5))
    canvas = canvas.crop(canvas.getbbox())
    w, h = canvas.size
    k = w * KEYSTONE / 2
    canvas = perspective(canvas, [(k, 0), (w - k, 0), (w, h), (0, h)])
    return canvas.crop(canvas.getbbox())


def banner(title, bg_path):
    bg = Image.open(bg_path).convert("RGBA")
    W, H = bg.size
    grad = Image.new("L", (1, H))
    for yy in range(H):
        grad.putpixel((0, yy), int(90 * max(0.0, 1 - yy / (H * 0.85))))
    band = Image.new("RGBA", (W, H), (10, 8, 6, 255))
    band.putalpha(grad.resize((W, H)))
    out = bg.copy()
    out.alpha_composite(band)
    scale = min(W * 0.64 / title.width, H * 0.62 / title.height)
    t = title.resize((int(title.width * scale), int(title.height * scale)), Image.LANCZOS)
    tx, ty = (W - t.width) // 2, int(H * 0.05)
    pad = 40  # room for the blur, so the shadow has no cut edge
    alpha = Image.new("L", (t.width + pad * 2, t.height + pad * 2), 0)
    alpha.paste(t.split()[3].point(lambda a: a * 170 // 255), (pad, pad))
    sh = Image.new("RGBA", alpha.size, (0, 0, 0, 255))
    sh.putalpha(alpha)
    sh = sh.filter(ImageFilter.GaussianBlur(10))
    out.alpha_composite(sh, (tx + 8 - pad, ty + 14 - pad))
    out.alpha_composite(t, (tx, ty))
    return out.convert("RGB")


if __name__ == "__main__":
    out_dir = sys.argv[1]
    title = build_title()
    title.save(f"{out_dir}/christmas-eaves-title.png")
    print("title", title.size)
    if len(sys.argv) > 2:
        b = banner(title, sys.argv[2])
        b.save(f"{out_dir}/christmas-eaves-title-banner.png")
        b.save(f"{out_dir}/christmas-eaves-title-banner.webp", quality=88, method=6)  # small enough to upload
        print("banner", b.size)
