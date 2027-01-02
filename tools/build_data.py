"""Write the radiata wood set's JSON (and the tree pot, Christmas tree item and XMAS enchantment): blockstates, block/item models, item definitions, loot tables,
recipes, tags, worldgen and lang. Hand-written rules (no vanilla files are copied).

Usage: python3 -I tools/build_data.py
Re-run after changing this script; the output is committed.
"""
import json
import math
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
NS = "xmas"
W = "radiata"


def put(rel, obj):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def b(name):
    return f"{NS}:block/{name}"


def mc(name):
    return f"minecraft:{name}"


def x(name):
    return f"{NS}:{name}"


# Names
LOG, WOOD, SLOG, SWOOD = f"{W}_log", f"{W}_wood", f"stripped_{W}_log", f"stripped_{W}_wood"
ROOT_LOG = f"{W}_root_log"
PLANKS, NEEDLES, SAPLING, POTTED = f"{W}_planks", f"{W}_needles", f"{W}_sapling", f"potted_{W}_sapling"
STAIRS, SLAB, FENCE, GATE = f"{W}_stairs", f"{W}_slab", f"{W}_fence", f"{W}_fence_gate"
DOOR, TRAPDOOR, BUTTON, PLATE = f"{W}_door", f"{W}_trapdoor", f"{W}_button", f"{W}_pressure_plate"

SWOOD_SLAB, SWOOD_STAIRS = f"stripped_{W}_wood_slab", f"stripped_{W}_wood_stairs"
POT, TREE_ITEM, ENCH = "tree_pot", "christmas_tree", "xmas"
LIGHTS, CONTROLLER, LETTERBOX = "lights", "light_controller", "north_pole_letterbox"
TOWN_SWITCH = "town_light_switch"
LIGHT_ITEMS = ["string_lights", "warm_white_string_lights", "icicle_lights", "star_lights"]
# Tinsel (every dye colour: owner, 2026-12-29): name -> what goes with the string.
TINSELS = {"gold_tinsel": ["gold_nugget"] * 3, "silver_tinsel": ["iron_nugget"] * 3,
           **{f"{d}_tinsel": ["iron_nugget"] * 3 + [f"{d}_dye"] for d in (
               "red", "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "black")}}
# Pine garland with other berries: name -> (the berries, what colours them).
BERRY_GARLANDS = {"glow_berry_garland": ("glow_berries", None), "white_berry_garland": ("sweet_berries", "white_dye"),
                  "gold_berry_garland": ("sweet_berries", "gold_nugget"), "blue_berry_garland": ("sweet_berries", "blue_dye"),
                  "purple_berry_garland": ("sweet_berries", "purple_dye"), "pink_berry_garland": ("sweet_berries", "pink_dye")}
# Presents: name -> (half width, box height, bow height, ribbon half width), in pixels; see PresentSize.java.
PRESENTS = {"small_present": (4, 7, 2, 1), "medium_present": (5, 10, 2, 1), "large_present": (7, 13, 3, 1.5)}
STOCKING = "stocking"
# Default wrapping / stocking colour (PresentBlock.DEFAULT_COLOUR), as a signed ARGB int for item tints.
GIFT_RED = 0xB3202A - (1 << 32) + (0xFF << 24)

FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}  # rotation for models facing north
FACING_Y_E = {"east": 0, "south": 90, "west": 180, "north": 270}  # rotation for models facing east


def variant(model, xr=0, yr=0, uvlock=False):
    v = {"model": model}
    if xr:
        v["x"] = xr
    if yr % 360:
        v["y"] = yr % 360
    if uvlock:
        v["uvlock"] = True
    return v


def model(name, parent, textures):
    put(f"assets/{NS}/models/block/{name}.json", {"parent": parent, "textures": textures})


def item_def(name, model_ref):
    put(f"assets/{NS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": model_ref}})


# ---------------------------------------------------------------- blockstates + models

def euler(turn, tilt):
    """Turned about its own length first, then tipped towards north; the game does x, then y, then z, so work out those."""
    t, k = math.radians(turn), math.radians(-tilt)
    # Rx(k) * Ry(t), read back as Rz * Ry * Rx.
    m00, m10, m20 = math.cos(t), math.sin(k) * math.sin(t), -math.cos(k) * math.sin(t)
    m21, m22 = math.sin(k), math.cos(k) * math.cos(t)
    return {"x": round(math.degrees(math.atan2(m21, m22)), 4), "y": round(math.degrees(math.asin(-m20)), 4),
            "z": round(math.degrees(math.atan2(m10, m00)), 4)}


def octagon(at, half, tilt, v0, v1, wide=0.0, caps=(), glow=0):
    """A length of eight-sided candy, {half} each way along its axis from {at}, tipped {tilt} degrees towards north.
    The stripes run on round the sides: each is 3 pixels of the texture along from the last, and they repeat every 8."""
    side, r = 3.0, 1.5 + 1.5 * math.sqrt(2) + wide
    # Side number going round to the right as seen from outside, from the box's own face and whether it's turned an eighth.
    order = {("north", 0): 0, ("north", 45): 1, ("west", 0): 2, ("west", 45): 3, ("south", 0): 4, ("south", 45): 5, ("east", 0): 6, ("east", 45): 7}
    out = []
    for turn in (0, 45):
        for faces, hx, hz in ((("north", "south"), side / 2, r), (("west", "east"), r, side / 2)):
            fs = {}
            for f in faces:
                u = 3 * order[(f, turn)] % 8
                fs[f] = {"uv": [u, v0, u + 3, v1], "texture": "#cane"}
            for cap in caps:
                fs[cap] = {"uv": [0, 0, 3, 7] if hx < hz else [0, 0, 7, 3], "texture": "#cap"}
            e = {"from": [round(at[0] - hx, 4), round(at[1] - half, 4), round(at[2] - hz, 4)],
                 "to": [round(at[0] + hx, 4), round(at[1] + half, 4), round(at[2] + hz, 4)], "faces": fs}
            if turn or tilt:
                e["rotation"] = {"origin": [round(c, 4) for c in at], **euler(turn, tilt)}
            if glow:
                e["light_emission"] = glow
            out.append(e)
    return out


def cane_parts(glow):
    """The post for the two lower blocks, then the crook, each in its own block's pixels."""
    post = octagon((8, 8, 8), 8, 0, 0, 16, caps=("down",), glow=glow)
    radius, straight, tail, n = 6.0, 6.0, 3.0, 8
    step = 180 / n
    crook = octagon((8, straight / 2, 8), straight / 2, 0, 16 - straight, 16, glow=glow)
    v = 16 - straight  # up the texture as we go along
    arc = radius * math.radians(step)
    for i in range(n):
        a = math.radians((i + 0.5) * step)
        if v < arc:
            v += 8
        at = (8, straight + radius * math.sin(a), 8 - radius + radius * math.cos(a))
        # Long enough to meet the next one on the outside of the bend; every other one a hair wider, so their sides don't fight.
        half = (radius + 3.62) * math.tan(math.radians(step / 2))
        crook += octagon(at, half, (i + 0.5) * step, v - arc, v, wide=0.02 * (i % 2), glow=glow)
        v -= arc
    if v < tail:
        v += 8
    crook += octagon((8, straight - tail / 2, 8 - 2 * radius), tail / 2, 180, v - tail, v, caps=("up",), glow=glow)
    return post, crook


def giant_candy_cane(cane):
    name = f"giant_{cane}"
    post, crook = cane_parts(12 if cane == "glow_candy_cane" else 0)
    textures = {"cane": b(name), "cap": b("giant_cane_end"), "particle": b(name)}
    put(f"assets/{NS}/models/block/{name}_post.json", {"ambientocclusion": False, "textures": textures, "elements": post})
    put(f"assets/{NS}/models/block/{name}_crook.json", {"ambientocclusion": False, "textures": textures, "elements": crook})
    put(f"assets/{NS}/blockstates/{name}.json", {"variants": {
        f"facing={f},part={p}": variant(b(f"{name}_crook" if p == 2 else f"{name}_post"), 0, yr) for f, yr in FACING_Y.items() for p in range(3)}})

    def moved(elements, dy):
        out = json.loads(json.dumps(elements))
        for e in out:
            for k in ("from", "to"):
                e[k] = [e[k][0], round(e[k][1] + dy, 4), e[k][2] + 6]
            if "rotation" in e:
                o = e["rotation"]["origin"]
                e["rotation"]["origin"] = [o[0], round(o[1] + dy, 4), o[2] + 6]
        return out
    put(f"assets/{NS}/models/item/{name}.json", {"gui_light": "front", "textures": textures,
        "elements": moved(post, -16) + moved(post, 0) + moved(crook, 16), "display": {
            "gui": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.36, 0.36, 0.36]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
            "head": {"rotation": [0, 0, 0], "translation": [0, 14, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 4, 1], "scale": [0.35, 0.35, 0.35]},
            "firstperson_righthand": {"rotation": [0, 80, 0], "translation": [1, 3, 0], "scale": [0.22, 0.22, 0.22]}}})
    item_def(name, f"{NS}:item/{name}")


def pillar(name, side, end):
    model(name, mc("block/cube_column"), {"end": b(end), "side": b(side)})
    model(f"{name}_horizontal", mc("block/cube_column_horizontal"), {"end": b(end), "side": b(side)})
    put(f"assets/{NS}/blockstates/{name}.json", {"variants": {
        "axis=x": variant(b(f"{name}_horizontal"), 90, 90),
        "axis=y": variant(b(name)),
        "axis=z": variant(b(f"{name}_horizontal"), 90),
    }})
    item_def(name, b(name))


def bark_block(name, tex):
    model(name, mc("block/cube_column"), {"end": b(tex), "side": b(tex)})
    put(f"assets/{NS}/blockstates/{name}.json", {"variants": {
        "axis=x": variant(b(name), 90, 90),
        "axis=y": variant(b(name)),
        "axis=z": variant(b(name), 90),
    }})
    item_def(name, b(name))


def simple(name, parent, textures):
    model(name, parent, textures)
    put(f"assets/{NS}/blockstates/{name}.json", {"variants": {"": variant(b(name))}})


def stairs(name=None, tex=PLANKS, under=None):
    STAIRS_ = name or STAIRS
    t = {"bottom": b(under or tex), "side": b(tex), "top": b(tex)}
    model(STAIRS_, mc("block/stairs"), t)
    model(f"{STAIRS_}_inner", mc("block/inner_stairs"), t)
    model(f"{STAIRS_}_outer", mc("block/outer_stairs"), t)
    vs = {}
    for facing, fy in FACING_Y_E.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                m = b(STAIRS_) if shape == "straight" else b(f"{STAIRS_}_{shape.split('_')[0]}")
                yr = fy
                if half == "bottom" and shape in ("inner_left", "outer_left"):
                    yr -= 90
                if half == "top" and shape in ("inner_right", "outer_right"):
                    yr += 90
                xr = 180 if half == "top" else 0
                vs[f"facing={facing},half={half},shape={shape}"] = variant(m, xr, yr, uvlock=bool(xr or yr % 360))
    put(f"assets/{NS}/blockstates/{STAIRS_}.json", {"variants": vs})
    item_def(STAIRS_, b(STAIRS_))


def slab(name=None, tex=PLANKS, double=PLANKS, under=None):
    name = name or SLAB
    t = {"bottom": b(under or tex), "side": b(tex), "top": b(tex)}
    model(name, mc("block/slab"), t)
    model(f"{name}_top", mc("block/slab_top"), t)
    put(f"assets/{NS}/blockstates/{name}.json", {"variants": {
        "type=bottom": variant(b(name)),
        "type=double": variant(b(double)),
        "type=top": variant(b(f"{name}_top")),
    }})
    item_def(name, b(name))


def fence():
    t = {"texture": b(PLANKS)}
    model(f"{FENCE}_post", mc("block/fence_post"), t)
    model(f"{FENCE}_side", mc("block/fence_side"), t)
    model(f"{FENCE}_inventory", mc("block/fence_inventory"), t)
    parts = [{"apply": variant(b(f"{FENCE}_post"))}]
    for d, yr in FACING_Y.items():
        parts.append({"when": {d: "true"}, "apply": variant(b(f"{FENCE}_side"), 0, yr, uvlock=True)})
    put(f"assets/{NS}/blockstates/{FENCE}.json", {"multipart": parts})
    item_def(FENCE, b(f"{FENCE}_inventory"))


def fence_gate():
    t = {"texture": b(PLANKS)}
    names = {(False, False): GATE, (False, True): f"{GATE}_open",
             (True, False): f"{GATE}_wall", (True, True): f"{GATE}_wall_open"}
    parents = {GATE: "template_fence_gate", f"{GATE}_open": "template_fence_gate_open",
               f"{GATE}_wall": "template_fence_gate_wall", f"{GATE}_wall_open": "template_fence_gate_wall_open"}
    for n, p in parents.items():
        model(n, mc(f"block/{p}"), t)
    gate_y = {"south": 0, "west": 90, "north": 180, "east": 270}
    vs = {}
    for facing, yr in gate_y.items():
        for in_wall in (False, True):
            for opened in (False, True):
                key = f"facing={facing},in_wall={str(in_wall).lower()},open={str(opened).lower()}"
                vs[key] = variant(b(names[(in_wall, opened)]), 0, yr, uvlock=True)
    put(f"assets/{NS}/blockstates/{GATE}.json", {"variants": vs})
    item_def(GATE, b(GATE))


def door(DOOR=DOOR):
    t = {"bottom": b(f"{DOOR}_bottom"), "top": b(f"{DOOR}_top")}
    for half in ("bottom", "top"):
        for hinge in ("left", "right"):
            for o in ("", "_open"):
                model(f"{DOOR}_{half}_{hinge}{o}", mc(f"block/door_{half}_{hinge}{o}"), t)
    vs = {}
    for facing, fy in FACING_Y_E.items():
        for half in ("lower", "upper"):
            h = "bottom" if half == "lower" else "top"
            for hinge in ("left", "right"):
                for opened in (False, True):
                    yr = fy
                    if opened:
                        yr += 90 if hinge == "left" else 270
                    m = b(f"{DOOR}_{h}_{hinge}{'_open' if opened else ''}")
                    vs[f"facing={facing},half={half},hinge={hinge},open={str(opened).lower()}"] = variant(m, 0, yr)
    put(f"assets/{NS}/blockstates/{DOOR}.json", {"variants": vs})
    put(f"assets/{NS}/models/item/{DOOR}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{DOOR}"}})
    item_def(DOOR, f"{NS}:item/{DOOR}")


def trapdoor(TRAPDOOR=TRAPDOOR):
    t = {"texture": b(TRAPDOOR)}
    for s in ("bottom", "top", "open"):
        model(f"{TRAPDOOR}_{s}", mc(f"block/template_orientable_trapdoor_{s}"), t)
    vs = {}
    for facing, fy in FACING_Y.items():
        for half in ("bottom", "top"):
            for opened in (False, True):
                if opened:
                    m, xr, yr = b(f"{TRAPDOOR}_open"), (180 if half == "top" else 0), fy + (180 if half == "top" else 0)
                else:
                    m, xr, yr = b(f"{TRAPDOOR}_{half}"), 0, fy
                vs[f"facing={facing},half={half},open={str(opened).lower()}"] = variant(m, xr, yr)
    put(f"assets/{NS}/blockstates/{TRAPDOOR}.json", {"variants": vs})
    item_def(TRAPDOOR, b(f"{TRAPDOOR}_bottom"))


def button():
    t = {"texture": b(PLANKS)}
    model(BUTTON, mc("block/button"), t)
    model(f"{BUTTON}_pressed", mc("block/button_pressed"), t)
    model(f"{BUTTON}_inventory", mc("block/button_inventory"), t)
    vs = {}
    for face in ("ceiling", "floor", "wall"):
        for facing, fy in FACING_Y.items():
            for powered in (False, True):
                m = b(f"{BUTTON}_pressed" if powered else BUTTON)
                if face == "floor":
                    v = variant(m, 0, fy)
                elif face == "wall":
                    v = variant(m, 90, fy, uvlock=True)
                else:
                    v = variant(m, 180, fy + 180)
                vs[f"face={face},facing={facing},powered={str(powered).lower()}"] = v
    put(f"assets/{NS}/blockstates/{BUTTON}.json", {"variants": vs})
    item_def(BUTTON, b(f"{BUTTON}_inventory"))


def pressure_plate():
    t = {"texture": b(PLANKS)}
    model(PLATE, mc("block/pressure_plate_up"), t)
    model(f"{PLATE}_down", mc("block/pressure_plate_down"), t)
    put(f"assets/{NS}/blockstates/{PLATE}.json", {"variants": {
        "powered=false": variant(b(PLATE)),
        "powered=true": variant(b(f"{PLATE}_down")),
    }})
    item_def(PLATE, b(PLATE))


def tree_pot():
    """A tapered pot body (2..14, 0..12) under a wide rim (1..15, 12..16) whose top shows the soil."""
    side, top, bottom = b(f"{POT}_side"), b(f"{POT}_top"), b(f"{POT}_bottom")

    def faces(x0, y0, x1, y1, up, down):
        sides = {d: {"uv": [x0, 16 - y1, x1, 16 - y0], "texture": "#side"} for d in ("north", "south", "east", "west")}
        sides["up"] = {"uv": [x0, x0, x1, x1], "texture": up}
        sides["down"] = {"uv": [x0, x0, x1, x1], "texture": down, **({"cullface": "down"} if y0 == 0 else {})}
        return sides

    put(f"assets/{NS}/models/block/{POT}.json", {
        "parent": mc("block/block"),
        "textures": {"particle": side, "side": side, "top": top, "bottom": bottom},
        "elements": [
            {"from": [2, 0, 2], "to": [14, 12, 14], "faces": faces(2, 0, 14, 12, "#bottom", "#bottom")},
            {"from": [1, 12, 1], "to": [15, 16, 15], "faces": faces(1, 12, 15, 16, "#top", "#side")},
        ]})
    put(f"assets/{NS}/blockstates/{POT}.json", {"variants": {"": variant(b(POT))}})
    item_def(POT, b(POT))


def treats():
    """The set-down mug (drawn by TreatsRenderer; the model is only its particles) and the white plate, a round-ish dish with a rim."""
    clay = mc("block/white_concrete")
    for cane in CANDY_CANES:
        giant_candy_cane(cane)
    put(f"assets/{NS}/models/block/inflatable.json", {"textures": {"particle": mc("block/white_wool")}})
    put(f"assets/{NS}/blockstates/inflatable.json", {"variants": {"": {"model": b("inflatable")}}})
    put(f"assets/{NS}/models/item/inflatable.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/inflatable"}})
    # A shaped one is drawn by InflatableRenderer; this only says how it sits in the hand and the inventory.
    held = {"rotation": [0, 200, 0], "translation": [0, 3, 1], "scale": [0.45, 0.45, 0.45]}
    first = {"rotation": [0, 200, 0], "translation": [0, 4, 0], "scale": [0.3, 0.3, 0.3]}
    put(f"assets/{NS}/models/item/inflatable_shaped.json", {"gui_light": "side", "textures": {"particle": mc("block/white_wool")}, "display": {
        "gui": {"rotation": [15, 25, 0], "scale": [0.85, 0.85, 0.85]},
        "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 180, 0], "scale": [0.9, 0.9, 0.9]},
        "head": {"translation": [0, 14, 0]},
        "thirdperson_righthand": held, "thirdperson_lefthand": held,
        "firstperson_righthand": first, "firstperson_lefthand": first}})
    put(f"assets/{NS}/items/inflatable.json", {"model": {
        "type": "minecraft:condition", "property": "minecraft:has_component", "component": f"{NS}:inflatable",
        "on_false": {"type": "minecraft:model", "model": f"{NS}:item/inflatable"},
        "on_true": {"type": "minecraft:special", "base": f"{NS}:item/inflatable_shaped", "model": {"type": f"{NS}:inflatable"}}}})
    put(f"assets/{NS}/models/block/snowman.json", {"textures": {"particle": mc("block/snow")}})
    put(f"assets/{NS}/blockstates/snowman.json", {"variants": {"": {"model": b("snowman")}}})
    put(f"assets/{NS}/models/block/set_down_mug.json", {"textures": {"particle": clay}})
    put(f"assets/{NS}/blockstates/set_down_mug.json", {"variants": {"": {"model": b("set_down_mug")}}})

    def slab(x0, y0, z0, x1, y1, z1):
        return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {f: {"texture": "#plate"} for f in ("up", "down", "north", "south", "east", "west")}}
    put(f"assets/{NS}/models/block/plate.json", {
        "parent": mc("block/block"), "textures": {"plate": b("plate"), "particle": b("plate")},
        "elements": [slab(4, 0, 4, 12, 0.5, 12), slab(2, 0.5, 4, 14, 1, 12), slab(4, 0.5, 2, 12, 1, 14), slab(3, 0.5, 3, 13, 1, 13),
                     slab(4, 1, 2, 12, 1.5, 3), slab(4, 1, 13, 12, 1.5, 14), slab(2, 1, 4, 3, 1.5, 12), slab(13, 1, 4, 14, 1.5, 12),
                     slab(3, 1, 3, 4, 1.5, 4), slab(12, 1, 3, 13, 1.5, 4), slab(3, 1, 12, 4, 1.5, 13), slab(12, 1, 12, 13, 1.5, 13)]})
    put(f"assets/{NS}/blockstates/plate.json", {"variants": {"": {"model": b("plate")}}})
    put(f"assets/{NS}/models/item/plate.json", {"parent": b("plate"), "display": {
        "gui": {"rotation": [50, 0, 0], "translation": [0, 5.5, 0], "scale": [1.15, 1.15, 1.15]}}})
    item_def("plate", f"{NS}:item/plate")


# Christmas dinner (owner, 2026-12-29): name -> what it's called.
CAKES = {"chocolate_cake": "Chocolate Cake", "fruit_cake": "Fruit Cake", "pavlova": "Pavlova"}
ROASTS = {"ham": "Christmas Ham", "turkey": "Roast Turkey"}
MINCE_PIE = "fruit_mince_pie"
PIECES = {"ham_slice": "Slice of Ham", "turkey_leg": "Turkey Leg", "turkey_slice": "Slice of Turkey", "chocolate_cake_slice": "Slice of Chocolate Cake",
          "fruit_cake_slice": "Slice of Fruit Cake", "pavlova_slice": "Slice of Pavlova"}
# Plain colours for the small pieces, 4 x 4 pixels each in feast_bits.png (build_textures.py).
BITS = ["cream", "cherry", "leaf", "kiwi", "passionfruit", "blueberry", "bone", "chocolate"]


def bit(colour, x0, y0, z0, x1, y1, z1):
    """A small piece in one plain colour."""
    i = BITS.index(colour)
    u, v = i % 4 * 4, i // 4 * 4
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {
        f: {"texture": "#bits", "uv": [u, v, u + 4, v + 4]} for f in ("up", "down", "north", "south", "east", "west")}}


def cut(elements, at):
    """What's left once everything west of x = at has been cut away, showing the inside where the knife went."""
    left = []
    for e in elements:
        if e["to"][0] <= at:
            continue
        if e["from"][0] < at:
            if e["faces"]["up"]["texture"] == "#bits":
                continue  # nobody cuts a cherry in half
            whole, e = e, cuboid([at, *e["from"][1:]], e["to"], "#inside")
            for side in e["faces"]:
                e["faces"][side]["texture"] = "#inside" if side == "west" else whole["faces"][side]["texture"]
        left.append(e)
    return left


def feast():
    """Cakes to slice, a ham and a turkey to carve, and fruit mince pies."""
    def layer(frm, to, side, top):
        e = cuboid(frm, to, side)
        e["faces"]["up"]["texture"] = top
        e["faces"]["down"]["texture"] = "#inside"
        return e

    def write(name, elements, textures):
        put(f"assets/{NS}/models/block/{name}.json", {"parent": mc("block/block"), "textures": textures | {"bits": b("feast_bits")}, "elements": elements})

    around = [(3, 3), (7, 2), (11, 3), (12, 7), (11, 11), (7, 12), (3, 11), (2, 7)]
    cakes = {
        "chocolate_cake": [layer([1, 0, 1], [15, 8, 15], "#side", "#top")]
        + [bit("cream", x_, 8, z, x_ + 2, 8.75, z + 2) for x_, z in around] + [bit("cherry", x_ + 0.5, 8.75, z + 0.5, x_ + 1.5, 9.75, z + 1.5) for x_, z in around],
        "fruit_cake": [layer([1, 0, 1], [15, 7, 15], "#side", "#top"),
                       bit("leaf", 7, 7, 4, 9, 7.4, 7), bit("leaf", 9, 7, 8, 12, 7.4, 10), bit("leaf", 5, 7, 9, 7, 7.4, 12),
                       bit("cherry", 7, 7, 7, 8.5, 8.2, 8.5), bit("cherry", 8.5, 7, 6.5, 10, 8.2, 8), bit("cherry", 7.2, 7, 8.6, 8.7, 8.2, 10.1)],
        "pavlova": [layer([1, 0, 1], [15, 3, 15], "#side", "#side"), layer([2, 3, 2], [14, 4.5, 14], "#side", "#side"),
                    layer([3, 4.5, 3], [13, 5.5, 13], "#cream", "#cream")]
        + [bit(c, x_, 5.5, z, x_ + s, 5.5 + h, z + s) for c, x_, z, s, h in [
            ("cherry", 4, 4, 2, 1.5), ("kiwi", 7, 3.5, 2.5, 0.6), ("cherry", 10.5, 4.5, 2, 1.5), ("blueberry", 6.2, 6.4, 1.2, 1.2), ("passionfruit", 8, 7, 2, 0.5),
            ("kiwi", 3.5, 7.5, 2.5, 0.6), ("cherry", 6.6, 9, 2, 1.5), ("blueberry", 9.4, 9.4, 1.2, 1.2), ("kiwi", 10.4, 7.4, 2.2, 0.6), ("blueberry", 4.4, 11, 1.2, 1.2),
            ("passionfruit", 9.2, 11, 1.8, 0.5), ("cherry", 11, 10.6, 1.8, 1.4)]],
    }
    for name, elements in cakes.items():
        textures = {"side": b("pavlova_meringue"), "cream": b("pavlova_cream"), "inside": b("pavlova_inner"), "particle": b("pavlova_meringue")} if name == "pavlova" else {
            "side": b(f"{name}_side"), "top": b(f"{name}_top"), "inside": b(f"{name}_inner"), "particle": b(f"{name}_side")}
        for gone in range(7):
            write(f"{name}_{gone}", cut(elements, 1 + gone * 2), textures)
        put(f"assets/{NS}/blockstates/{name}.json", {"variants": {f"bites={gone}": variant(b(f"{name}_{gone}")) for gone in range(7)}})

    def dish(e):
        return {**e, "faces": {f: {**v, "texture": "#dish"} for f, v in e["faces"].items()}}
    platter = [dish(cuboid([2, 0, 3], [14, 0.5, 13], "#dish")), dish(cuboid([1, 0.5, 2], [15, 1, 14], "#dish"))]
    ham = [cuboid([3, 1, 5], [11, 9, 11], "#skin"), cuboid([3, 2, 4], [11, 8, 12], "#skin"), cuboid([11, 2, 5], [13, 7.5, 11], "#skin")]
    for e in ham[:2]:
        e["faces"]["west"]["texture"] = "#inside"
    shank = [bit("bone", 13, 4, 7.2, 14.8, 5.6, 8.8), bit("bone", 14.6, 3.6, 6.7, 15.6, 6, 9.3)]
    greens = [bit("leaf", 11.5, 1, 2.8, 14, 1.5, 4.5), bit("cherry", 12.2, 1.5, 3, 13.4, 2.5, 4.2), bit("leaf", 11.5, 1, 11.5, 14, 1.5, 13.2), bit("cherry", 12.2, 1.5, 11.8, 13.4, 2.5, 13)]
    bird = [cuboid([4, 1, 4.5], [13, 7.5, 11.5], "#skin"), cuboid([5, 2, 3.8], [12, 6.5, 12.2], "#skin"), cuboid([5, 7.5, 5.5], [11.5, 9, 10.5], "#skin")]

    def leg(z, mirrored):
        def at(z0, z1):
            return (16 - z1, 16 - z0) if mirrored else (z0, z1)
        (a, c), (d, e), (f, g), (h, i) = at(z, z + 2.8), at(z + 0.7, z + 2.1), at(z + 0.4, z + 2.4), at(z + 0.6, z + 1.8)
        return [cuboid([8.5, 2.5, a], [13, 5.5, c], "#skin"), bit("bone", 13, 3.3, d, 15.4, 4.7, e), bit("cream", 13.2, 3, f, 14.2, 5, g),
                cuboid([4.8, 4, h], [8, 6, i], "#skin")]
    near, far = leg(2, False), leg(2, True)
    veg = [bit("leaf", 1.6, 1, 6, 3.6, 1.5, 10), bit("cherry", 1.9, 1.5, 6.5, 3.1, 2.5, 7.7), bit("cherry", 2.1, 1.5, 8.3, 3.3, 2.5, 9.5)]
    stages = {
        "ham": [platter + cut(ham, 3 + 2 * gone) + shank + greens for gone in range(4)],
        "turkey": [platter + bird + near + far + veg, platter + bird + far + veg, platter + bird + veg, platter + cut(bird, 8) + veg]}
    for name, looks in stages.items():
        for gone, elements in enumerate(looks):
            write(f"{name}_{gone}", elements, {"dish": b("plate"), "skin": b(f"{name}_skin"), "inside": b(f"{name}_inner"), "particle": b(f"{name}_skin")})
        put(f"assets/{NS}/blockstates/{name}.json", {"variants": {
            f"carved={gone},facing={side}": variant(b(f"{name}_{gone}"), yr=yr) for gone in range(4) for side, yr in FACING_Y.items()}})
    for name in [*CAKES, *ROASTS, *PIECES, MINCE_PIE]:
        put(f"assets/{NS}/models/item/{name}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{name}"}})
        item_def(name, f"{NS}:item/{name}")


def letterbox():
    """A pillar box: dark base, red body with the slot on its north face, a striped cap with snow on top."""
    def box(a, y0, y1, tex, v=None, front=None):
        z = 16 - a
        uv = [a, *(v or (16 - y1, 16 - y0))]
        faces = {d: {"uv": [a, uv[1], z, uv[2]], "texture": tex} for d in ("north", "south", "east", "west")}
        if front:
            faces["north"]["texture"] = front
        end = {"uv": [a, 9, z, 15], "texture": tex} if tex == "#trim" else {"uv": [a, a, z, z], "texture": tex}
        faces["up"], faces["down"] = dict(end), dict(end)
        if y0 == 0:
            faces["down"]["cullface"] = "down"
        return {"from": [a, y0, a], "to": [z, y1, z], "faces": faces}

    t = lambda part: b(f"{LETTERBOX}_{part}")
    put(f"assets/{NS}/models/block/{LETTERBOX}.json", {
        "parent": mc("block/block"),
        "textures": {"particle": t("side"), "side": t("side"), "front": t("front"), "trim": t("trim"), "snow": t("snow")},
        "elements": [box(2, 0, 2, "#trim", (10, 12)), box(3, 2, 12, "#side", None, "#front"),
                     box(2, 12, 14, "#trim", (2, 4)), box(3, 14, 16, "#snow")]})
    put(f"assets/{NS}/blockstates/{LETTERBOX}.json", {"variants": {
        f"facing={d}": {"model": b(LETTERBOX), **({"y": y} if y else {})}
        for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    item_def(LETTERBOX, b(LETTERBOX))


def town_switch():
    """A candy-striped post on a metal foot, with a panel and a big red button on top."""
    def box(a, y0, y1, tex):
        z = 16 - a
        faces = {d: {"uv": [a, 16 - y1, z, 16 - y0], "texture": tex} for d in ("north", "south", "east", "west")}
        faces["up"] = {"uv": [a, a, z, z], "texture": tex}
        faces["down"] = {"uv": [a, a, z, z], "texture": tex, **({"cullface": "down"} if y0 == 0 else {})}
        return {"from": [a, y0, a], "to": [z, y1, z], "faces": faces}

    t = lambda part: b(f"{TOWN_SWITCH}_{part}")
    put(f"assets/{NS}/models/block/{TOWN_SWITCH}.json", {
        "parent": mc("block/block"),
        "textures": {"particle": t("post"), "post": t("post"), "panel": t("panel"), "button": t("button")},
        "elements": [box(2, 0, 2, "#panel"), box(4, 2, 11, "#post"), box(2, 11, 13, "#panel"), box(5, 13, 16, "#button")]})
    put(f"assets/{NS}/blockstates/{TOWN_SWITCH}.json", {"variants": {"": {"model": b(TOWN_SWITCH)}}})
    item_def(TOWN_SWITCH, b(TOWN_SWITCH))


def lights():
    # One custom model for both lit states: the wire and sockets come from the block entity (LightsModel).
    put(f"assets/{NS}/blockstates/{LIGHTS}.json", {"variants": {"": {"fabric:type": x(LIGHTS)}}})
    for name in LIGHT_ITEMS + ["pine_garland"] + list(BERRY_GARLANDS) + list(TINSELS):
        put(f"assets/{NS}/models/item/{name}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{name}"}})
        item_def(name, f"{NS}:item/{name}")
    for on in (False, True):
        top = b(f"{CONTROLLER}_top_on" if on else f"{CONTROLLER}_top")
        model(f"{CONTROLLER}_on" if on else CONTROLLER, mc("block/cube_bottom_top"),
              {"top": top, "bottom": b(PLANKS), "side": b(f"{CONTROLLER}_side")})
    put(f"assets/{NS}/blockstates/{CONTROLLER}.json", {"variants": {
        "powered=false": variant(b(CONTROLLER)), "powered=true": variant(b(f"{CONTROLLER}_on"))}})
    item_def(CONTROLLER, b(CONTROLLER))


def presents():
    """A square box (tint 0: the wrapping colour) with a gold ribbon both ways and a crossed bow on top."""
    for name, (h, H, B, r) in PRESENTS.items():
        lo, hi = 8 - h, 8 + h
        paper = {"texture": "#paper", "tintindex": 0}
        body = {"from": [lo, 0, lo], "to": [hi, H, hi], "faces": {
            "north": {**paper}, "south": {**paper}, "east": {**paper}, "west": {**paper},
            "up": {**paper}, "down": {**paper, "cullface": "down"}}}
        e = 0.05
        band_x = {"from": [lo - e, -0.0, 8 - r], "to": [hi + e, H + e, 8 + r], "faces": {
            "east": {"texture": "#ribbon"}, "west": {"texture": "#ribbon"}, "up": {"texture": "#ribbon"}}}
        band_z = {"from": [8 - r, 0, lo - e], "to": [8 + r, H + 2 * e, hi + e], "faces": {
            "north": {"texture": "#ribbon"}, "south": {"texture": "#ribbon"}, "up": {"texture": "#ribbon"}}}
        loop = round(h * 0.7, 2)

        def bow(angle):
            return {"from": [8 - loop, H, 8], "to": [8 + loop, H + B, 8],
                    "rotation": {"origin": [8, H, 8], "axis": "y", "angle": angle},
                    "faces": {"north": {"texture": "#ribbon"}, "south": {"texture": "#ribbon"}}}
        put(f"assets/{NS}/models/block/{name}.json", {
            "parent": mc("block/block"),
            "textures": {"particle": b("present_paper"), "paper": b("present_paper"), "ribbon": b("present_ribbon")},
            "elements": [body, band_x, band_z, bow(45), bow(-45)]})
        put(f"assets/{NS}/blockstates/{name}.json", {"variants": {"": variant(b(name))}})
        put(f"assets/{NS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": b(name),
                                                          "tints": [{"type": "minecraft:dye", "default": GIFT_RED}]}})


def stocking():
    """Hung on the wall behind it (south, for facing=north): a knitted leg and foot (tint 0) under a white cuff."""
    knit = {"texture": "#knit", "tintindex": 0}

    def box(frm, to, face):
        faces = {d: dict(face) for d in ("north", "east", "west", "up", "down")}
        faces["south"] = {**face, "cullface": "south"}
        return {"from": frm, "to": to, "faces": faces}
    put(f"assets/{NS}/models/block/{STOCKING}.json", {
        "parent": mc("block/block"),
        "textures": {"particle": b("stocking_knit"), "knit": b("stocking_knit"), "cuff": b("stocking_cuff"),
                     "ribbon": b("present_ribbon")},
        "elements": [
            box([6, 5, 14], [10, 12, 16], knit),
            box([3, 1, 14], [10, 5, 16], knit),
            box([5.5, 12, 13.5], [10.5, 15, 16], {"texture": "#cuff"}),
            box([9.5, 15, 15], [10.5, 16, 16], {"texture": "#ribbon"}),
        ]})
    # Full (owner, 2026-12-25): plumper, with a candy cane, a teddy and a parcel out of the top, whatever is really inside.
    # Every face takes its own corner of the texture, since these reach above the block.
    def toy(frm, to, texture, turn=0, at=(8, 14, 14.5)):
        w, h, d = (max(0.5, to[i] - frm[i]) for i in range(3))
        size = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
        e = {"from": frm, "to": to, "faces": {f: {"texture": texture, "uv": [4, 4, 4 + s[0], 4 + s[1]]} for f, s in size.items()}}
        if turn:
            e["rotation"] = {"origin": list(at), "axis": "z", "angle": turn}
        return e
    cane, gift, bear = (6.2, 14, 14.5), (9.6, 14, 14.5), (7.9, 14, 14.5)
    put(f"assets/{NS}/models/block/{STOCKING}_full.json", {
        "parent": mc("block/block"),
        "textures": {"particle": b("stocking_knit"), "knit": b("stocking_knit"), "cuff": b("stocking_cuff"),
                     "ribbon": b("present_ribbon"), "red": mc("block/red_concrete"), "white": mc("block/white_concrete"),
                     "fur": mc("block/brown_wool"), "snout": mc("block/white_terracotta"), "dark": mc("block/black_concrete"),
                     "paper": mc("block/lime_concrete")},
        "elements": [
            box([5.6, 5, 13.3], [10.4, 12, 16], knit),
            box([2.7, 0.8, 13.3], [10.4, 5.3, 16], knit),
            box([5.2, 12, 12.9], [10.8, 15, 16], {"texture": "#cuff"}),
            box([9.5, 15, 15], [10.5, 16, 16], {"texture": "#ribbon"}),
            # The candy cane: striped, its crook out over the side.
            *[toy([5.7, 14 + i, 14.3], [6.7, 15 + i, 15.3], "#red" if i % 2 else "#white", 12, cane) for i in range(5)],
            toy([4.7, 18, 14.3], [5.7, 19, 15.3], "#red", 12, cane),
            toy([5.7, 19, 14.3], [6.7, 19.6, 15.3], "#red", 12, cane),
            toy([4.7, 19, 14.3], [5.7, 19.6, 15.3], "#white", 12, cane),
            toy([3.7, 17.6, 14.3], [4.7, 19.2, 15.3], "#white", 12, cane),
            # The teddy.
            toy([6.8, 14.5, 13.2], [9, 16.9, 15], "#fur", 0, bear),
            toy([6.6, 16.6, 13.8], [7.4, 17.5, 14.5], "#fur", 0, bear), toy([8.4, 16.6, 13.8], [9.2, 17.5, 14.5], "#fur", 0, bear),
            toy([7.45, 15.2, 12.8], [8.35, 15.9, 13.2], "#snout", 0, bear), toy([7.7, 15.6, 12.7], [8.1, 15.95, 12.8], "#dark", 0, bear),
            toy([7.1, 16, 13.1], [7.45, 16.4, 13.2], "#dark", 0, bear), toy([8.35, 16, 13.1], [8.7, 16.4, 13.2], "#dark", 0, bear),
            # The parcel, with its ribbon.
            toy([8.9, 14, 13.9], [10.7, 17.4, 15.7], "#paper", -14, gift),
            toy([9.55, 14, 13.8], [10.05, 17.5, 15.8], "#ribbon", -14, gift),
            toy([9.2, 17.4, 14.5], [10.4, 18, 15.1], "#ribbon", -14, gift),
        ]})
    put(f"assets/{NS}/blockstates/{STOCKING}.json", {"variants": {
        f"facing={f}": {"fabric:type": x(STOCKING), **variant(b(STOCKING), 0, y), "full": b(f"{STOCKING}_full")} for f, y in FACING_Y.items()}})
    put(f"assets/{NS}/models/item/{STOCKING}.json", {"parent": mc("item/generated"), "textures": {
        "layer0": f"{NS}:item/{STOCKING}", "layer1": f"{NS}:item/{STOCKING}_cuff"}})
    put(f"assets/{NS}/items/{STOCKING}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{STOCKING}",
                                                          "tints": [{"type": "minecraft:dye", "default": GIFT_RED}]}})


# Christmas jumpers (proposed designs): the colour each is knitted in, its name, and what goes in the neck of the recipe.
JUMPERS = {
    "tree": ("red", 0xB02E26, "Christmas Tree Jumper", SAPLING),
    "reindeer": ("white", 0xF9FFFE, "Reindeer Jumper", "minecraft:carrot"),
    "snowflake": ("blue", 0x3C44AA, "Snowflake Jumper", "minecraft:snowball"),
    "candy_cane": ("green", 0x2E6D32, "Candy Cane Jumper", "candy_cane"),
    "snowman": ("light_blue", 0x3AB3DA, "Snowman Jumper", "minecraft:snow_block"),
    "santa": ("gray", 0x474F52, "Santa Jumper", "minecraft:red_dye"),
    "gingerbread": ("purple", 0x8932B8, "Gingerbread Jumper", "gingerbread_man"),
    "holly": ("light_gray", 0x9D9D97, "Holly Jumper", "minecraft:sweet_berries"),
    "star": ("black", 0x1D1D21, "Star Jumper", "minecraft:glowstone_dust"),
    "penguin": ("cyan", 0x169C9C, "Penguin Jumper", "minecraft:feather"),
    "pudding": ("orange", 0xF9801D, "Christmas Pudding Jumper", "minecraft:cocoa_beans"),
    "present": ("lime", 0x80C71F, "Present Jumper", "minecraft:gold_nugget"),
}
HAT = "santa_hat"


def argb(rgb):
    return rgb - (1 << 24)


def wearables():
    """The Santa hat is a flat icon except on a head, where it's this 3D model. The jumpers are drawn as armour is."""
    felt = {"texture": "#felt", "tintindex": 0}
    fur = {"texture": "#fur"}

    def box(frm, to, face):
        w, h, d = (min(16, abs(to[i] - frm[i])) for i in range(3))
        size = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
        return {"from": frm, "to": to, "faces": {f: {**face, "uv": [0, 0, *s]} for f, s in size.items()}}
    # On a head, 1.6 pixels here are one of the skin's: the head is 1.6 to 14.4 and a skin's own hat 0.8 to 15.2.
    put(f"assets/{NS}/models/item/{HAT}_worn.json", {
        "textures": {"particle": b(HAT), "felt": b(HAT), "fur": b("stocking_cuff")},
        "elements": [
            box([0.2, 11.4, 0.2], [15.8, 15.2, 15.8], fur),
            # Up in steps, leaning over to one side, then the tip folds down to its pompom.
            box([1, 15.2, 1], [15, 17.6, 15], felt),
            box([2.2, 17.6, 2], [14.6, 19.8, 14], felt),
            box([3.8, 19.8, 3.2], [14.6, 21.8, 12.8], felt),
            box([5.8, 21.8, 4.4], [15, 23.6, 11.6], felt),
            box([8.4, 23.6, 5.4], [15.6, 25, 10.6], felt),
            box([14.6, 20.4, 5.2], [17, 24.2, 10.8], felt),
            box([15, 17, 5.8], [18, 20.4, 10.2], felt),
            box([14.8, 12.4, 6], [18.8, 17.4, 10], fur),
            box([14.2, 13, 6], [19.4, 16.8, 10], fur),
            box([14.8, 13, 5.4], [18.8, 16.8, 10.6], fur),
        ]})
    put(f"assets/{NS}/models/item/{HAT}.json", {"parent": mc("item/generated"), "textures": {
        "layer0": f"{NS}:item/{HAT}", "layer1": f"{NS}:item/{HAT}_trim"}})
    tint = [{"type": "minecraft:dye", "default": argb(0xB02E26)}]
    put(f"assets/{NS}/items/{HAT}.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": "head", "model": {"type": "minecraft:model", "model": f"{NS}:item/{HAT}_worn", "tints": tint}}],
        "fallback": {"type": "minecraft:model", "model": f"{NS}:item/{HAT}", "tints": tint}}})
    for design, (_wool, colour, _name, _motif) in JUMPERS.items():
        name = f"{design}_jumper"
        put(f"assets/{NS}/models/item/{name}.json", {"parent": mc("item/generated"), "textures": {
            "layer0": f"{NS}:item/jumper", "layer1": f"{NS}:item/{name}"}})
        put(f"assets/{NS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}",
                                                          "tints": [{"type": "minecraft:dye", "default": argb(colour)}]}})
        knit = {"texture": x("jumper"), "dyeable": {"color_when_undyed": argb(colour)}}
        put(f"assets/{NS}/equipment/{name}.json", {"layers": {
            "humanoid": [knit, {"texture": x(name)}], "humanoid_baby": [knit]}})


GB = "gingerbread"
GB_BLOCK, GB_STAIRS, GB_SLAB, GB_WALL, GB_WINDOW, GB_DOOR, GB_TRAPDOOR, GB_HOUSE = (
    f"{GB}_{n}" for n in ("block", "stairs", "slab", "wall", "window", "door", "trapdoor", "house"))
GB_TILES, GB_TILE_STAIRS, GB_TILE_SLAB = f"{GB}_roof_tiles", f"{GB}_roof_tile_stairs", f"{GB}_roof_tile_slab"
GB_FOOD = {"gingerbread_dough": "Gingerbread Dough", "gingerbread": "Gingerbread", "gingerbread_man": "Gingerbread Man", "gingerbread_woman": "Gingerbread Woman"}
GB_NAMES = {GB_BLOCK: "Gingerbread Block", GB_STAIRS: "Gingerbread Stairs", GB_SLAB: "Gingerbread Slab", GB_WALL: "Gingerbread Wall",
            GB_TILES: "Gingerbread Roof Tiles", GB_TILE_STAIRS: "Gingerbread Roof Tile Stairs", GB_TILE_SLAB: "Gingerbread Roof Tile Slab",
            GB_WINDOW: "Gingerbread Window", GB_DOOR: "Gingerbread Door", GB_TRAPDOOR: "Gingerbread Trapdoor", GB_HOUSE: "Small Gingerbread House"}


def wall(name, tex):
    t = {"wall": b(tex)}
    model(f"{name}_post", mc("block/template_wall_post"), t)
    model(f"{name}_side", mc("block/template_wall_side"), t)
    model(f"{name}_side_tall", mc("block/template_wall_side_tall"), t)
    model(f"{name}_inventory", mc("block/wall_inventory"), t)
    put(f"assets/{NS}/blockstates/{name}.json", {"multipart": [{"when": {"up": "true"}, "apply": variant(b(f"{name}_post"))}] + [
        {"when": {d: size}, "apply": variant(b(f"{name}_side{tall}"), 0, yr, uvlock=True)}
        for size, tall in (("low", ""), ("tall", "_tall")) for d, yr in FACING_Y.items()]})
    item_def(name, b(f"{name}_inventory"))


def gingerbread():
    """Building blocks, the food and icing icons, and the small house."""
    simple(GB_BLOCK, mc("block/cube_all"), {"all": b(GB)})
    item_def(GB_BLOCK, b(GB_BLOCK))
    simple(GB_TILES, mc("block/cube_all"), {"all": b(GB_TILES)})
    item_def(GB_TILES, b(GB_TILES))
    stairs(GB_STAIRS, GB)
    slab(GB_SLAB, GB, GB_BLOCK)
    stairs(GB_TILE_STAIRS, GB_TILES, GB)
    slab(GB_TILE_SLAB, GB_TILES, GB_TILES, GB)
    door(GB_DOOR)
    trapdoor(GB_TRAPDOOR)
    wall(GB_WALL, GB)
    glass = {"force_translucent": True, "sprite": b(GB_WINDOW)}
    for part in ("post", "side", "side_alt", "noside", "noside_alt"):
        model(f"{GB_WINDOW}_{part}", mc(f"block/template_glass_pane_{part}"), {"pane": glass, **({"edge": b(GB)} if "no" not in part else {})})
    w = lambda part: b(f"{GB_WINDOW}_{part}")
    put(f"assets/{NS}/blockstates/{GB_WINDOW}.json", {"multipart": [{"apply": variant(w("post"))}] + [
        {"when": {d: "true"}, "apply": variant(w(part), 0, y)} for d, part, y in (("north", "side", 0), ("east", "side", 90), ("south", "side_alt", 0), ("west", "side_alt", 90))] + [
        {"when": {d: "false"}, "apply": variant(w(part), 0, y)} for d, part, y in (("north", "noside", 0), ("east", "noside_alt", 0), ("south", "noside_alt", 90), ("west", "noside", 270))]})
    put(f"assets/{NS}/models/item/{GB_WINDOW}.json", {"parent": mc("item/generated"), "textures": {"layer0": b(GB_WINDOW)}})
    item_def(GB_WINDOW, f"{NS}:item/{GB_WINDOW}")
    for name in list(GB_FOOD) + [f"{c}_icing" for c in BAUBLE_COLOURS]:
        put(f"assets/{NS}/models/item/{name}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{name}"}})
        item_def(name, f"{NS}:item/{name}")

    def box(frm, to, texture, turn=None, glow=False):
        w, h, d = (min(16, to[i] - frm[i]) for i in range(3))
        size = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
        e = {"from": frm, "to": to, "faces": {f: {"texture": texture, "uv": [0, 0, *s]} for f, s in size.items()}}
        if turn:
            e["rotation"] = {"origin": turn[1], "axis": "z", "angle": turn[0]}
        if glow:
            e["light_emission"] = 14
        return e
    ridge = [8, 12, 8]
    parts = [box([0.5, 0, 0.5], [15.5, 1, 15.5], "#icing"), box([3, 1, 3], [13, 7, 13], "#wall"),
             box([4.47, 3.47, 3.01], [11.53, 10.53, 12.99], "#wall", (45, [8, 7, 8]))]  # the gables: a block on its corner
    for angle, near, far in ((-45, 8, 16), (45, 0, 8)):
        eave = (15.4, 16.4) if near == 8 else (-0.4, 0.6)
        parts += [box([near, 12, 1.5], [far, 13, 14.5], "#tiles", (angle, ridge)),
                  box([near, 11.8, 1.1], [far, 13.3, 1.7], "#icing", (angle, ridge)), box([near, 11.8, 14.3], [far, 13.3, 14.9], "#icing", (angle, ridge)),
                  box([eave[0], 11.7, 1.3], [eave[1], 13.4, 14.7], "#icing", (angle, ridge))]
    parts += [box([7.2, 12.3, 1.2], [8.8, 13.9, 14.8], "#icing"),
              box([10, 9, 9.5], [12, 14, 11.5], "#wall"), box([9.7, 14, 9.2], [12.3, 15, 11.8], "#icing"),  # the chimney
              box([6.2, 1, 2.7], [9.8, 5.8, 3], "#icing"), box([6.7, 1, 2.5], [9.3, 5.3, 2.8], "#tiles"), box([8.5, 3, 2.3], [8.9, 3.4, 2.5], "#yellow"),
              box([6.9, 7.4, 2.7], [9.1, 9.6, 3], "#icing"), box([7.3, 7.8, 2.6], [8.7, 9.2, 2.8], "#light", None, True)]
    for x0 in (3.7, 10.7):  # sweets either side of the door
        parts += [box([x0, 2, 2.6], [x0 + 1.6, 3.6, 3], "#green"), box([x0, 4.6, 2.6], [x0 + 1.6, 6.2, 3], "#red")]
    for i in range(4):  # candy cane posts at the front
        for x0 in (4.6, 10.6):
            parts.append(box([x0, 1 + i, 1.2], [x0 + 0.8, 2 + i, 2], "#red" if i % 2 else "#icing"))
    for z in (4.6, 8.6):  # a pair of windows down each side
        for x0, x1, g0, g1 in ((2.7, 3, 2.6, 2.8), (13, 13.3, 13.2, 13.4)):
            parts += [box([x0, 2.4, z], [x1, 5.6, z + 2.8], "#icing"), box([g0, 2.9, z + 0.5], [g1, 5.1, z + 2.3], "#light", None, True)]
    parts += [box([5.2, 2.4, 13], [10.8, 5.6, 13.3], "#icing"), box([5.7, 2.9, 13.2], [10.3, 5.1, 13.4], "#light", None, True)]
    for i, (x0, z0) in enumerate(((1.2, 5), (1.2, 10), (14, 5), (14, 10), (4, 14.2), (11, 14.2))):  # gumdrops round the path
        parts.append(box([x0, 1, z0], [x0 + 0.9, 1.9, z0 + 0.9], ("#red", "#green", "#yellow")[i % 3]))
    put(f"assets/{NS}/models/block/{GB_HOUSE}.json", {"parent": mc("block/block"), "ambientocclusion": False, "textures": {
        "particle": b(GB), "wall": b(GB), "tiles": b(GB_TILES), "icing": b("icing"), "light": mc("block/yellow_concrete"),
        "red": mc("block/red_concrete"), "green": mc("block/lime_concrete"), "yellow": mc("block/yellow_concrete")}, "elements": parts})
    put(f"assets/{NS}/blockstates/{GB_HOUSE}.json", {"variants": {f"facing={f}": variant(b(GB_HOUSE), 0, y) for f, y in FACING_Y.items()}})
    item_def(GB_HOUSE, b(GB_HOUSE))


def assets():
    gingerbread()
    wearables()
    presents()
    stocking()
    letterbox()
    town_switch()
    treats()
    lights()
    pillar(LOG, LOG, f"{LOG}_top")
    pillar(SLOG, SLOG, f"{SLOG}_top")
    bark_block(WOOD, LOG)
    bark_block(SWOOD, SLOG)
    # The root log looks exactly like an upright log and has one state.
    put(f"assets/{NS}/blockstates/{ROOT_LOG}.json", {"variants": {"": variant(b(LOG))}})
    simple(PLANKS, mc("block/cube_all"), {"all": b(PLANKS)})
    item_def(PLANKS, b(PLANKS))
    simple(NEEDLES, mc("block/cube_all"), {"all": b(NEEDLES)})
    item_def(NEEDLES, b(NEEDLES))
    simple(SAPLING, mc("block/cross"), {"cross": b(SAPLING)})
    put(f"assets/{NS}/models/item/{SAPLING}.json", {"parent": mc("item/generated"), "textures": {"layer0": b(SAPLING)}})
    item_def(SAPLING, f"{NS}:item/{SAPLING}")
    simple(POTTED, mc("block/flower_pot_cross"), {"plant": b(SAPLING)})
    tree_pot()
    # The potted fir is drawn by its renderer: its blocks only need a model for break particles.
    put(f"assets/{NS}/models/block/christmas_tree.json", {"textures": {"particle": b(NEEDLES)}})
    for name in ("christmas_tree", "christmas_tree_part"):
        put(f"assets/{NS}/blockstates/{name}.json", {"variants": {"": variant(f"{NS}:block/christmas_tree")}})
    put(f"assets/{NS}/models/item/{TREE_ITEM}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{TREE_ITEM}"}})
    item_def(TREE_ITEM, f"{NS}:item/{TREE_ITEM}")
    for cane in CANDY_CANES:
        put(f"assets/{NS}/models/item/{cane}.json", {"parent": mc("item/handheld"), "textures": {"layer0": f"{NS}:item/{cane}"}})
        item_def(cane, f"{NS}:item/{cane}")
    for treat in ["top_hat", "bonnet", "marshmallow"] + MUGS + [m.replace("mug", "hot_chocolate") for m in MUGS]:
        put(f"assets/{NS}/models/item/{treat}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{treat}"}})
        item_def(treat, f"{NS}:item/{treat}")
    feast()
    baubles()
    stars()
    put(f"assets/{NS}/models/item/christmas_list.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/christmas_list"}})
    item_def("christmas_list", f"{NS}:item/christmas_list")
    put(f"assets/{NS}/models/item/holly_wreath.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/holly_wreath"}})
    item_def("holly_wreath", f"{NS}:item/holly_wreath")
    stairs()
    slab()
    # The pale bark side on every face; the double slab is the stripped wood block itself.
    slab(SWOOD_SLAB, SLOG, SWOOD)
    stairs(SWOOD_STAIRS, SLOG)
    fence()
    fence_gate()
    door()
    trapdoor()
    button()
    pressure_plate()


# ---------------------------------------------------------------- loot tables

SURVIVES = {"type": "minecraft:survives_explosion"}


def loot(name, pools):
    put(f"data/{NS}/loot_table/blocks/{name}.json",
        {"type": "minecraft:block", "pools": pools, "random_sequence": f"{NS}:blocks/{name}"})


def drop_self(name, item=None):
    loot(name, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(item or name)}]}])


def loot_tables():
    for n in (LOG, WOOD, SLOG, SWOOD, PLANKS, STAIRS, SWOOD_STAIRS, FENCE, GATE, TRAPDOOR, BUTTON, PLATE, SAPLING):
        drop_self(n)
    drop_self(ROOT_LOG, LOG)
    drop_self(POT)
    drop_self(CONTROLLER)
    drop_self(LETTERBOX)
    drop_self(TOWN_SWITCH)
    drop_self("plate")
    # Uncut, it can be picked up again (the game's cake can't).
    for state, names in (("bites", CAKES), ("carved", ROASTS)):
        for n in names:
            loot(n, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(n),
                "condition": {"type": "minecraft:match_block", "blocks": x(n), "state": {state: "0"}}}]}])
    for cane in CANDY_CANES:
        n = f"giant_{cane}"
        loot(n, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(n),
            "condition": {"type": "minecraft:match_block", "blocks": x(n), "state": {"part": "0"}}}]}])
    # Breaking the potted tree gives back the same Christmas tree item (the tree comes from the base's block entity).
    loot("christmas_tree", [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": x(TREE_ITEM), "modifier": {
        "type": "minecraft:copy_components", "source": "block_entity", "include": [x(TREE_ITEM)]}}]}])
    # Presents and stockings drop whole, shulker-box style (no explosion condition: they can't be blown up).
    for name in list(PRESENTS) + [STOCKING]:
        loot(name, [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": x(name), "modifier": {
            "type": "minecraft:copy_components", "source": "block_entity",
            "include": [mc("custom_name"), mc("container"), mc("dyed_color"), x("gift_label")]}}]}])
    for n in (GB_BLOCK, GB_STAIRS, GB_WALL, GB_TILES, GB_TILE_STAIRS, GB_WINDOW, GB_TRAPDOOR, GB_HOUSE):
        drop_self(n)
    for sl in (SLAB, SWOOD_SLAB, GB_SLAB, GB_TILE_SLAB, "ice_brick_slab", "red_roof_tile_slab"):
        loot(sl, [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": x(sl), "modifier": [
            {"type": "minecraft:set_count", "count": 2,
             "condition": {"type": "minecraft:match_block", "blocks": x(sl), "state": {"type": "double"}}},
            {"type": "minecraft:explosion_decay"}]}]}])
    for DOOR_ in (DOOR, GB_DOOR):
        loot(DOOR_, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(DOOR_),
            "condition": {"type": "minecraft:match_block", "blocks": x(DOOR_), "state": {"half": "lower"}}}]}])
    loot(POTTED, [
        {"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": mc("flower_pot")}]},
        {"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(SAPLING)}]}])
    shears_or_silk = {"type": "minecraft:any_of", "terms": ["minecraft:tool/can_shear", "minecraft:tool/can_silk_touch"]}
    loot(NEEDLES, [
        {"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": x(NEEDLES), "condition": shears_or_silk},
            {"type": "minecraft:item", "name": x(SAPLING), "condition": {"type": "minecraft:all_of", "terms": [
                SURVIVES,
                {"type": "minecraft:table_bonus", "enchantment": "minecraft:fortune",
                 "chances": [0.05, 0.0625, 0.083333336, 0.1]}]}}]}]},
        {"rolls": 1, "condition": {"type": "minecraft:inverted", "term": shears_or_silk},
         "entries": [{"type": "minecraft:item", "name": mc("stick"),
                      "condition": {"type": "minecraft:table_bonus", "enchantment": "minecraft:fortune",
                                    "chances": [0.02, 0.022222223, 0.025, 0.033333335, 0.1]},
                      "modifier": [{"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
                                   {"type": "minecraft:explosion_decay"}]}]}])


def item(name, weight, lo=1, hi=None, extra=None):
    e = {"type": "minecraft:item", "name": mc(name), "weight": weight}
    mods = []
    if hi is not None and hi != lo or lo != 1:
        mods.append({"type": "minecraft:set_count",
                     "count": lo if hi is None or hi == lo else {"type": "minecraft:uniform", "min": lo, "max": hi}})
    if extra:
        mods.append(extra)
    if mods:
        e["modifier"] = mods if len(mods) > 1 else mods[0]
    return e


# The enchantments an enchanted book from a Christmas list can have: the vanilla enchanting-table set, written out so it
# leaves out the XMAS enchantment (not from loot, per the owner), curses and Mending.
SANTA_ENCHANTMENTS = (
    "protection", "fire_protection", "feather_falling", "blast_protection", "projectile_protection", "respiration",
    "aqua_affinity", "thorns", "depth_strider", "sharpness", "smite", "bane_of_arthropods", "knockback",
    "fire_aspect", "looting", "sweeping_edge", "efficiency", "silk_touch", "unbreaking", "fortune", "power", "punch",
    "flame", "infinity", "luck_of_the_sea", "lure", "loyalty", "impaling", "riptide", "channeling", "multishot",
    "quick_charge", "piercing", "density", "breach", "lunge")
SHULKER_COLOURS = ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray",
                   "cyan", "purple", "blue", "brown", "green", "red", "black")
RARE_TRIMS = ("silence", "ward", "eye", "vex", "spire", "rib", "snout", "tide", "wayfinder", "host", "raiser",
              "shaper", "flow", "bolt")


def gear(name, weight, *enchantments):
    """Enchanted gear. Each enchantment is "name" at level 3 or 4, or "name:level" where the most it goes to is lower."""
    levels = {}
    for e in enchantments:
        n, _, level = e.partition(":")
        levels[mc(n)] = int(level) if level else {"type": "minecraft:uniform", "min": 3, "max": 4}
    return item(name, weight, extra={"type": "minecraft:set_enchantments", "enchantments": levels, "add": False})


# Santa's three presents (owner, 2026-12-23). Large: a high-level item with several level 3-4 enchantments.
# Netherite is a bit rarer than diamond. Each kind of gear comes in two or so sets of enchantments.
GEAR = [
    ("helmet", 3, ["protection", "respiration:3", "aqua_affinity:1", "unbreaking:3"], ["projectile_protection", "respiration:3", "thorns:3"]),
    ("chestplate", 3, ["protection", "thorns:3", "unbreaking:3"], ["blast_protection", "unbreaking:3", "thorns:3"]),
    ("leggings", 3, ["protection", "swift_sneak:3", "unbreaking:3"], ["fire_protection", "swift_sneak:3", "thorns:3"]),
    ("boots", 3, ["protection", "feather_falling", "depth_strider:3", "unbreaking:3"], ["feather_falling", "soul_speed:3", "unbreaking:3"]),
    ("sword", 4, ["sharpness", "looting:3", "sweeping_edge:3", "unbreaking:3"], ["smite", "fire_aspect:2", "looting:3"]),
    ("pickaxe", 4, ["efficiency", "fortune:3", "unbreaking:3"], ["efficiency", "silk_touch:1", "unbreaking:3"]),
    ("axe", 2, ["efficiency", "sharpness", "unbreaking:3"], ["efficiency", "fortune:3", "unbreaking:3"]),
    ("shovel", 2, ["efficiency", "fortune:3", "unbreaking:3"], ["efficiency", "silk_touch:1", "unbreaking:3"]),
    ("spear", 2, ["sharpness", "lunge:3", "looting:3", "unbreaking:3"], ["smite", "lunge:3", "unbreaking:3"]),
]
SANTA_LARGE = [
    *[gear(f"{m}_{piece}", w * times, *es) for m, times in (("diamond", 3), ("netherite", 2)) for piece, w, *sets in GEAR for es in sets],
    gear("bow", 12, "power", "punch:2", "flame:1", "unbreaking:3"),
    gear("bow", 8, "power", "infinity:1", "unbreaking:3"),
    gear("crossbow", 6, "piercing", "quick_charge:3", "unbreaking:3"),
    gear("crossbow", 6, "multishot:1", "quick_charge:3", "unbreaking:3"),
    gear("trident", 8, "impaling", "loyalty:3", "channeling:1", "unbreaking:3"),
    gear("trident", 6, "impaling", "riptide:3", "unbreaking:3"),
    gear("mace", 5, "density", "wind_burst:3", "unbreaking:3"),
    gear("mace", 5, "breach", "fire_aspect:2", "unbreaking:3"),
    gear("fishing_rod", 8, "luck_of_the_sea:3", "lure:3", "unbreaking:3"),
]
# Medium: the unusual things (from the owner's 2026-12-03 list, without the gear and coal). Weights add up to 100.
SANTA_MEDIUM = [
    item("totem_of_undying", 14),
    *[item(f"{t}_armor_trim_smithing_template", 2) for t in RARE_TRIMS],
    item("netherite_upgrade_smithing_template", 9),
    item("shulker_box", 1),
    *[item(f"{c}_shulker_box", 1) for c in SHULKER_COLOURS],
    item("enchanted_golden_apple", 8),
    item("netherite_ingot", 5),
    item("elytra", 4),
    item("heart_of_the_sea", 4),
    item("sniffer_egg", 3),
    item("music_disc_pigstep", 3),
    item("music_disc_otherside", 3),
    item("wither_skeleton_skull", 2),
]


def potions(weight, *kinds):
    """A few potions together: two or three of them, each any of these kinds."""
    return {"type": "minecraft:loot_table", "weight": weight, "value": {"type": "minecraft:chest", "pools": [
        {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 3},
         "entries": [{"type": "minecraft:item", "name": mc("potion"), "modifier": {"type": "minecraft:set_potion", "id": mc(k)}} for k in kinds]}]}}


# Small: a few potions, a block of something precious, a handful of something useful, and now and then a lump of coal.
SANTA_SMALL = [
    potions(24, "strong_healing", "long_fire_resistance", "long_night_vision", "long_swiftness", "strong_regeneration",
            "long_water_breathing", "long_invisibility", "strong_leaping", "long_slow_falling", "strong_strength"),
    item("diamond_block", 12),
    item("emerald_block", 9, 1, 2),
    item("gold_block", 9, 1, 3),
    item("golden_apple", 10, 2, 4),
    item("ender_pearl", 9, 6, 12),
    item("experience_bottle", 10, 12, 24),
    item("golden_carrot", 9, 12, 24),
    item("coal", 8),
]

# A stocking: 2-3 small treats, and a 1 in 10 chance of a lump of coal on top. Proposed (DESIGN §9).
STOCKING_TREATS = [
    item("cookie", 18, 2, 6),
    item("sweet_berries", 12, 4, 8),
    item("glow_berries", 8, 2, 6),
    item("pumpkin_pie", 8, 1, 2),
    item("honey_bottle", 6),
    item("apple", 10, 1, 3),
    item("gold_nugget", 8, 3, 8),
    item("firework_rocket", 8, 3, 6),
    item("snowball", 8, 4, 8),
    item("candle", 3),
    item("emerald", 3),
]


def gameplay_loot():
    for size, entries in (("large", SANTA_LARGE), ("medium", SANTA_MEDIUM), ("small", SANTA_SMALL)):
        put(f"data/{NS}/loot_table/santa_{size}.json", {"type": "minecraft:chest", "random_sequence": x(f"santa_{size}"),
            "pools": [{"rolls": 1, "entries": entries}]})
    put(f"data/{NS}/loot_table/stocking.json", {"type": "minecraft:chest", "random_sequence": x("stocking"),
        "pools": [{"rolls": {"type": "minecraft:uniform", "min": 2, "max": 3}, "entries": STOCKING_TREATS},
                  {"rolls": 1, "condition": {"type": "minecraft:random_chance", "chance": 0.1},
                   "entries": [item("coal", 1)]}]})


# ---------------------------------------------------------------- recipes

# Candy canes (owner, 2026-12-07): fruit -> name. Vanilla fruits only.
# One head all round, or a different one on each side: clockwise from the front.
ICE_FIGURES = ("santa", "mrs_claus", "reindeer", "elf")
RED_TILES, RED_TILE_STAIRS, RED_TILE_SLAB = "red_roof_tiles", "red_roof_tile_stairs", "red_roof_tile_slab"
ICE_CARVINGS = tuple(f"{n}_ice_carving" for n in ICE_FIGURES) + ("ice_carving",)
ICE_VARIATIONS = ("cracked_ice_bricks", "snowy_ice_bricks", "chiseled_ice_bricks", "polished_ice")
CANDY_CANES = {
    "candy_cane": ("sweet_berries", "Candy Cane"),
    "glow_candy_cane": ("glow_berries", "Glow Berry Candy Cane"),
    "chorus_candy_cane": ("chorus_fruit", "Chorus Candy Cane"),
    "watermelon_candy_cane": ("melon_slice", "Watermelon Candy Cane"),
    "sour_apple_candy_cane": ("apple", "Sour Apple Candy Cane"),
}

# Glass baubles (owner, 2026-12-23): one per stained glass colour, lit by the torch inside.
BAUBLE_COLOURS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
                  "purple", "blue", "brown", "green", "red", "black"]


# The game's own dye colours (DyeColor.getTextureDiffuseColor), as SugarPattern.tint uses.
SUGAR_TINTS = {"white": 0xF9FFFE, "orange": 0xF9801D, "magenta": 0xC74EBD, "light_blue": 0x3AB3DA, "yellow": 0xFED83D, "lime": 0x80C71F, "pink": 0xF38BAA,
               "gray": 0x474F52, "light_gray": 0x9D9D97, "cyan": 0x169C9C, "purple": 0x8932B8, "blue": 0x3C44AA, "brown": 0x835432, "green": 0x5E7C16,
               "red": 0xB02E26, "black": 0x1D1D21}


# Stars for the top of the tree (owner, 2026-12-24): material -> (item at the five points, name). See ModItems.STARS.
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "pale_oak", "mangrove", "cherry", "bamboo", "poplar", "crimson", "warped"]
STARS = {
    "iron": ("iron_ingot", "Iron Star"), "copper": ("copper_ingot", "Copper Star"), "gold": ("gold_ingot", "Gold Star"),
    "lapis": ("lapis_lazuli", "Lapis Lazuli Star"), "redstone": ("redstone", "Redstone Star"), "quartz": ("quartz", "Quartz Star"),
    "amethyst": ("amethyst_shard", "Amethyst Star"), "prismarine": ("prismarine_shard", "Prismarine Star"), "ice": ("ice", "Ice Star"),
    "emerald": ("emerald", "Emerald Star"), "diamond": ("diamond", "Diamond Star"), "netherite": ("netherite_ingot", "Netherite Star"),
    "radiant": ("gold_ingot", "Radiant Star"), "glass": ("glass", "Glass Star"),
}
STARS.update({f"{c}_glass": (f"{c}_stained_glass", c.replace("_", " ").title() + " Glass Star") for c in BAUBLE_COLOURS})
STARS["radiata"] = (f"{NS}:{PLANKS}", "Radiata Star")
STARS.update({w: (f"{w}_planks", w.replace("_", " ").title() + " Star") for w in WOODS})
SPECKLES = ["iron", "copper", "gold", "redstone", "lapis", "emerald", "diamond", "amethyst"]


def stars():
    """A flat star, with its speckles (if any) laid over it as a second model."""
    for s in SPECKLES:
        put(f"assets/{NS}/models/item/star_speckle_{s}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/star_speckle_{s}"}})
    speckle = {"type": "minecraft:select", "property": "minecraft:component", "component": f"{NS}:speckle",
               "cases": [{"when": s, "model": {"type": "minecraft:model", "model": f"{NS}:item/star_speckle_{s}"}} for s in SPECKLES],
               "fallback": {"type": "minecraft:empty"}}
    for m in STARS:
        n = f"{m}_star"
        put(f"assets/{NS}/models/item/{n}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{n}"}})
        put(f"assets/{NS}/items/{n}.json", {"model": {"type": "minecraft:composite", "models": [
            {"type": "minecraft:model", "model": f"{NS}:item/{n}"}, speckle]}})


def recipe(name, obj):
    put(f"data/{NS}/recipe/{name}.json", obj)
    unlock(name, obj)


def unlock(name, r):
    """The recipe book only shows recipes a player has unlocked: having any one ingredient unlocks ours (for dyeing, the item to dye)."""
    if r["type"] in (f"{NS}:speckled_star", f"{NS}:sugar"):
        return  # a recipe worked out in code, which the book can't show
    wanted = [r["target"]] if "target" in r else r.get("ingredients") or list(r.get("key", {}).values()) or [r["ingredient"]]
    wanted = list(dict.fromkeys(wanted))
    criteria = {"has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipes": x(name)}}}
    for w in wanted:
        criteria["has_" + w.split(":")[1]] = {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": w}]}}
    put(f"data/{NS}/advancement/recipes/{name}.json", {"parent": "minecraft:recipes/root", "criteria": criteria,
        "requirements": [list(criteria)], "rewards": {"recipes": [x(name)]}})


def shaped(name, category, group, pattern, key, count=1):
    r = {"type": "minecraft:crafting_shaped"}
    if category:
        r["category"] = category
    if group:
        r["group"] = group
    r.update({"key": key, "pattern": pattern, "result": {"count": count, "id": x(name)}})
    recipe(name, r)


def baubles():
    """A flat icon in the inventory; a small round 3D ball with a gold cap everywhere else (hung, held, dropped)."""
    # Overlapping boxes that together make a round ball of radius 4 (in sixteenths), centred at (8, 11, 8); the cap touches the thread at y 16.
    halves = [(4, 1.5, 1.5), (1.5, 4, 1.5), (1.5, 1.5, 4), (3.5, 2.7, 1.5), (3.5, 1.5, 2.7), (2.7, 3.5, 1.5), (1.5, 3.5, 2.7),
              (2.7, 1.5, 3.5), (1.5, 2.7, 3.5), (2.7, 2.7, 2.7)]

    def uv(a, b):  # the ball texture covers the ball's 8 x 8 outline
        return [round(8 - 2 * a, 2), round(8 - 2 * b, 2), round(8 + 2 * a, 2), round(8 + 2 * b, 2)]

    elements = []
    for hx, hy, hz in halves:
        sizes = {"north": (hx, hy), "south": (hx, hy), "east": (hz, hy), "west": (hz, hy), "up": (hx, hz), "down": (hx, hz)}
        elements.append({"from": [8 - hx, round(11 - hy, 2), 8 - hz], "to": [8 + hx, round(11 + hy, 2), 8 + hz], "light_emission": 15,
                         "shade_direction_override": "up",  # evenly bright, as if lit from inside
                         "faces": {f: {"uv": uv(*s), "texture": "#ball"} for f, s in sizes.items()}})
    elements.append({"from": [7, 14.8, 7], "to": [9, 16, 9],
                     "faces": {f: {"uv": [0, 0, 4, 4], "texture": "#cap"} for f in ("north", "south", "east", "west", "up")}})
    hand = {"rotation": [0, 0, 0], "translation": [0, 0, 1], "scale": [0.4, 0.4, 0.4]}
    first = {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.35, 0.35, 0.35]}
    put(f"assets/{NS}/models/item/bauble_ball.json", {
        "textures": {"cap": f"{NS}:item/bauble_cap", "particle": "#ball"},
        "elements": elements,
        "display": {
            "thirdperson_righthand": hand, "thirdperson_lefthand": hand,
            "firstperson_righthand": first, "firstperson_lefthand": first,
            "ground": {"translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "head": {"translation": [0, 10, 0]},
        },
    })
    for c in BAUBLE_COLOURS:
        n = f"{c}_bauble"
        put(f"assets/{NS}/models/item/{n}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{n}"}})
        put(f"assets/{NS}/models/item/{n}_ball.json", {"parent": f"{NS}:item/bauble_ball", "textures": {"ball": f"{NS}:item/{n}_ball"}})
        put(f"assets/{NS}/items/{n}.json", {"model": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"{NS}:item/{n}"}}],
            "fallback": {"type": "minecraft:model", "model": f"{NS}:item/{n}_ball"}}})


# Christmas designs, and what paints each on a plain mug. The ceramic mugs take their dye with the clay.
MUG_PAINT = {
    "santa_mug": [mc("red_dye"), mc("white_dye")],
    "reindeer_mug": [mc("brown_dye"), mc("red_dye")],
    "snowman_mug": [mc("snowball"), mc("carrot")],
    "tree_mug": [mc("blue_dye"), mc("green_dye")],
    "candy_cane_mug": [x("candy_cane")],
}
MUGS = ["mug", *MUG_PAINT] + [c + "_mug" for c in ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray",
                                                   "cyan", "purple", "blue", "brown", "green", "red", "black")]


def mug_name(mug):
    return "Clay Mug" if mug == "mug" else "Christmas Tree Mug" if mug == "tree_mug" else mug.replace("_", " ").title()


def recipes():
    recipe(PLANKS, {"type": "minecraft:crafting_shapeless", "category": "building", "group": "planks",
                    "ingredients": [f"#{NS}:{W}_logs"], "result": {"count": 4, "id": x(PLANKS)}})
    p = x(PLANKS)
    shaped(WOOD, "building", "bark", ["##", "##"], {"#": x(LOG)}, 3)
    shaped(SWOOD, "building", "bark", ["##", "##"], {"#": x(SLOG)}, 3)
    shaped(SLAB, "building", "wooden_slab", ["###"], {"#": p}, 6)
    shaped(SWOOD_SLAB, "building", "wooden_slab", ["###"], {"#": x(SWOOD)}, 6)
    shaped(SWOOD_STAIRS, "building", "wooden_stairs", ["#  ", "## ", "###"], {"#": x(SWOOD)}, 4)
    shaped(STAIRS, "building", "wooden_stairs", ["#  ", "## ", "###"], {"#": p}, 4)
    shaped(FENCE, "misc", "wooden_fence", ["W#W", "W#W"], {"#": mc("stick"), "W": p}, 3)
    shaped(GATE, "redstone", "wooden_fence_gate", ["#W#", "#W#"], {"#": mc("stick"), "W": p})
    shaped(DOOR, "redstone", "wooden_door", ["##", "##", "##"], {"#": p}, 3)
    shaped(TRAPDOOR, "redstone", "wooden_trapdoor", ["###", "###"], {"#": p}, 2)
    shaped(PLATE, "redstone", "wooden_pressure_plate", ["##"], {"#": p})
    # Proposed: two bricks for the rim, dirt in the middle, three terracotta for the body.
    shaped(POT, "misc", None, ["B B", "TDT", " T "],
           {"B": mc("brick"), "D": mc("dirt"), "T": mc("terracotta")})
    # Lights (proposed): string + glowstone dust + a glass pane, coloured with dyes (or gold for stars). Four per craft.
    def lights_recipe(name, extra):
        recipe(name, {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "xmas_lights",
                      "ingredients": [mc("string"), mc("glowstone_dust"), mc("glass_pane")] + [mc(i) for i in extra],
                      "result": {"count": 4, "id": x(name)}})
    lights_recipe("string_lights", ["red_dye", "lime_dye", "blue_dye"])
    lights_recipe("warm_white_string_lights", ["white_dye", "yellow_dye"])
    lights_recipe("icicle_lights", ["white_dye", "light_blue_dye"])
    lights_recipe("star_lights", ["gold_nugget", "gold_nugget"])
    recipe("power_cable", {"type": "minecraft:crafting_shapeless", "category": "redstone", "group": "xmas_lights",
                           "ingredients": [mc("string"), mc("redstone"), mc("copper_ingot")], "result": {"count": 8, "id": x("power_cable")}})
    # Garland and tinsel (proposed): needles threaded on string with a few berries; string and shiny nuggets.
    shaped("pine_garland", "misc", "xmas_garland", ["NNN", "SBS"], {"N": x(NEEDLES), "S": mc("string"), "B": mc("sweet_berries")}, 6)
    for name, (berries, colour) in BERRY_GARLANDS.items():
        key = {"N": x(NEEDLES), "S": mc("string"), "B": mc(berries)}
        if colour:
            key["C"] = mc(colour)
        shaped(name, "misc", "xmas_garland", ["NNN", "SBS"] + ([" C "] if colour else []), key, 6)
    for name, extra in TINSELS.items():
        recipe(name, {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "xmas_garland",
                      "ingredients": [mc("string")] + [mc(i) for i in extra], "result": {"count": 4, "id": x(name)}})
    # The controller (proposed): a comparator between two redstone, on radiata planks.
    shaped(CONTROLLER, "redstone", None, ["RCR", "PPP"],
           {"R": mc("redstone"), "C": mc("comparator"), "P": p})
    # Presents (proposed): paper wrapped round with string, a gold nugget for the bow; the large one has a chest inside.
    shaped("small_present", "misc", "xmas_present", ["PSP", "PGP"],
           {"P": mc("paper"), "S": mc("string"), "G": mc("gold_nugget")})
    shaped("medium_present", "misc", "xmas_present", ["PSP", "PGP", "PPP"],
           {"P": mc("paper"), "S": mc("string"), "G": mc("gold_nugget")})
    shaped("large_present", "misc", "xmas_present", ["PSP", "PCP", "PGP"],
           {"P": mc("paper"), "S": mc("string"), "G": mc("gold_nugget"), "C": mc("chest")})
    # Stocking (proposed): a white wool cuff on a sock of any wool.
    shaped(STOCKING, "misc", None, [" C", " W", "WW"], {"C": mc("white_wool"), "W": "#minecraft:wool"})
    # Any colour: the vanilla dye recipe (keeps the items and label inside).
    for name in list(PRESENTS) + [STOCKING]:
        recipe(f"{name}_dyed", {"type": "minecraft:crafting_dye", "dye": "#minecraft:dyes",
                                "group": f"dyed_{name}", "result": {"id": x(name)}, "target": x(name)})
    # Candy canes (owner, 2026-12-07): sugar and a fruit (which picks the colour) laid out in the cane's shape, four per craft.
    for cane, (fruit, _name) in CANDY_CANES.items():
        shaped(cane, "misc", "xmas_candy_cane", ["SF", "FS", "S "], {"S": mc("sugar"), "F": mc(fruit)}, 4)
        shaped(f"giant_{cane}", "building", "giant_candy_cane", ["CC", "C ", "C "], {"C": x(cane)})
    # Inflatables (proposed): wool, a slimeball for the bounce, glowstone for the glow. It takes a mob's shape in the world, so only
    # Santa, his reindeer and his sleigh need recipes of their own; those also turn any other inflatable into them.
    shaped("inflatable", "misc", None, ["WWW", "WSW", "WGW"], {"W": mc("white_wool"), "S": mc("slime_ball"), "G": mc("glowstone_dust")}, 2)
    for shape, extra in {"santa": [mc("red_wool"), mc("white_wool")], "reindeer": [mc("brown_wool"), mc("carrot")],
                         "sleigh": [mc("red_wool"), mc("chest")]}.items():
        recipe(f"inflatable_{shape}", {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "inflatables",
                                       "ingredients": [x("inflatable"), *extra],
                                       "result": {"id": x("inflatable"), "components": {f"{NS}:inflatable": {"shape": x(shape)}}}})
    # The snowmen's hats (proposed): a black wool top hat with a red band, a pink wool bonnet with a poppy.
    shaped("top_hat", "misc", None, [" W ", " R ", "WWW"], {"W": mc("black_wool"), "R": mc("red_dye")})
    shaped("bonnet", "misc", None, [" F ", "WWW"], {"W": mc("pink_wool"), "F": mc("poppy")})
    # Santa hat and Christmas jumpers (proposed): red wool over white wool; a jumper is a chestplate of wool round its motif.
    shaped(HAT, "equipment", None, [" W ", "RRR", "WWW"], {"W": mc("white_wool"), "R": mc("red_wool")})
    for design, (wool, _colour, _name, motif) in JUMPERS.items():
        shaped(f"{design}_jumper", "equipment", "christmas_jumper", ["WMW", "WWW", "WWW"],
               {"W": mc(f"{wool}_wool"), "M": motif if ":" in motif else x(motif)})
    for name in [HAT] + [f"{d}_jumper" for d in JUMPERS]:
        recipe(f"{name}_dyed", {"type": "minecraft:crafting_dye", "dye": "#minecraft:dyes",
                                "group": f"dyed_{name}", "result": {"id": x(name)}, "target": x(name)})
    # Gingerbread (owner, 2026-12-25; the recipes are proposed): dough, baked three ways, then men and women, or building blocks.
    recipe("gingerbread_dough", {"type": "minecraft:crafting_shapeless", "category": "misc",
                                 "ingredients": [mc("wheat")] * 3 + [mc("sugar"), mc("cocoa_beans"), "#minecraft:eggs"], "result": {"count": 4, "id": x("gingerbread_dough")}})
    for kind, time, suffix in (("smelting", 200, ""), ("smoking", 100, "_from_smoking"), ("campfire_cooking", 600, "_from_campfire_cooking")):
        recipe(GB + suffix, {"type": f"minecraft:{kind}", "category": "food", "cookingtime": time, "experience": 0.1,
                             "ingredient": x("gingerbread_dough"), "result": {"id": x(GB)}})
    for who, ice in (("man", "white_icing"), ("woman", "pink_icing")):
        recipe(f"{GB}_{who}", {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "gingerbread_people",
                               "ingredients": [x(GB), x(ice)], "result": {"count": 2, "id": x(f"{GB}_{who}")}})
    shaped(GB_BLOCK, "building", None, ["##", "##"], {"#": x(GB)}, 4)
    shaped(GB_TILES, "building", None, ["##", "##"], {"#": x(GB_BLOCK)}, 4)
    for base, st, sl in ((GB_BLOCK, GB_STAIRS, GB_SLAB), (GB_TILES, GB_TILE_STAIRS, GB_TILE_SLAB)):
        shaped(st, "building", "gingerbread_stairs", ["#  ", "## ", "###"], {"#": x(base)}, 4)
        shaped(sl, "building", "gingerbread_slab", ["###"], {"#": x(base)}, 6)
    shaped(GB_WALL, "building", None, ["###", "###"], {"#": x(GB_BLOCK)}, 6)
    shaped(GB_DOOR, "redstone", None, ["##", "##", "##"], {"#": x(GB)}, 3)
    shaped(GB_TRAPDOOR, "redstone", None, ["###", "###"], {"#": x(GB)}, 2)
    shaped(GB_WINDOW, "building", None, ["###", "GGG", "###"], {"#": x(GB), "G": mc("glass")}, 16)
    shaped(GB_HOUSE, "misc", None, [" I ", "###", "#T#"], {"I": x("white_icing"), "#": x(GB), "T": mc("torch")})
    recipe("white_icing", {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "icing",
                           "ingredients": [mc("sugar"), mc("sugar"), "#minecraft:eggs"], "result": {"count": 8, "id": x("white_icing")}})
    for c in BAUBLE_COLOURS:
        if c != "white":
            shaped(f"{c}_icing", "misc", "icing", ["III", "IDI", "III"], {"I": x("white_icing"), "D": mc(f"{c}_dye")}, 8)
    # Marshmallows (proposed): sugar and bone meal, for the gelatine. Hot chocolate (owner, 2026-12-24: made with marshmallows): a row
    # of them on top of milk and cocoa,
    recipe("marshmallow", {"type": "minecraft:crafting_shapeless", "category": "misc",
                           "ingredients": [mc("sugar"), mc("sugar"), mc("bone_meal")], "result": {"count": 3, "id": x("marshmallow")}})
    # in three mugs of a kind; or one at a time, so a family's different mugs can be filled.
    # Mugs (owner, 2026-12-24): clay, and a dye for a ceramic one in that colour. The designs are painted on the plain mug.
    for mug in MUGS:
        full = mug.replace("mug", "hot_chocolate")
        if mug == "mug":
            shaped(mug, "misc", "mug", ["C C", "CCC"], {"C": mc("clay_ball")}, 3)
        elif mug in MUG_PAINT:
            recipe(mug, {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "mug",
                         "ingredients": [x("mug")] + MUG_PAINT[mug], "result": {"id": x(mug)}})
        else:
            shaped(mug, "misc", "mug", ["CDC", "CCC"], {"C": mc("clay_ball"), "D": mc(mug.replace("_mug", "_dye"))}, 3)
        shaped(full, "misc", "hot_chocolate", ["MMM", "CLC", "BBB"],
               {"M": x("marshmallow"), "C": mc("cocoa_beans"), "L": mc("milk_bucket"), "B": x(mug)}, 3)
        recipe(full + "_single", {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "hot_chocolate",
                                  "ingredients": [x("marshmallow"), mc("cocoa_beans"), mc("milk_bucket"), x(mug)], "result": {"id": x(full)}})
    # A plate for Santa's cookies and carrots (owner, 2026-12-24; the recipe is proposed).
    shaped("plate", "misc", None, ["CCC"], {"C": mc("clay_ball")}, 2)
    # Christmas dinner (owner, 2026-12-29; the recipes are proposed). The cakes start from the game's cake.
    egg, berries, milk = "#minecraft:eggs", mc("sweet_berries"), mc("milk_bucket")
    shaped("ham", "misc", None, [" H ", "PPP", " B "], {"H": mc("honey_bottle"), "P": mc("cooked_porkchop"), "B": mc("bone")})
    shaped("turkey", "misc", None, [" S ", "CCC", " B "], {"S": berries, "C": mc("cooked_chicken"), "B": mc("bread")})
    shaped("chocolate_cake", "misc", None, ["CMC", "SES", "WWW"], {"C": mc("cocoa_beans"), "M": milk, "S": mc("sugar"), "E": egg, "W": mc("wheat")})
    shaped("fruit_cake", "misc", None, ["BAB", "SES", "WWW"], {"B": berries, "A": mc("apple"), "S": mc("sugar"), "E": egg, "W": mc("wheat")})
    shaped("pavlova", "misc", None, ["BMG", "SSS", "EEE"], {"B": berries, "M": milk, "G": mc("glow_berries"), "S": mc("sugar"), "E": egg})
    recipe(MINCE_PIE, {"type": "minecraft:crafting_shapeless", "category": "misc",
                       "ingredients": [mc("wheat"), mc("wheat"), mc("sugar"), mc("apple"), berries], "result": {"count": 4, "id": x(MINCE_PIE)}})
    # Baubles (owner, 2026-12-23): four stained glass round a torch make four of that colour.
    for c in BAUBLE_COLOURS:
        shaped(f"{c}_bauble", "misc", "xmas_bauble", [" G ", "GTG", " G "], {"G": mc(f"{c}_stained_glass"), "T": mc("torch")}, 4)
    # Stars (owner, 2026-12-24): one layout for all, five of the material round glowstone dust (a Nether star for the radiant one).
    for m, (point, _name) in STARS.items():
        shaped(f"{m}_star", "misc", "xmas_star", [" M ", "MGM", "M M"],
               {"M": point if ":" in point else mc(point), "G": mc("nether_star" if m == "radiant" else "glowstone_dust")})
    recipe("speckled_star", {"type": f"{NS}:speckled_star"})
    # A holly wreath (proposed): a ring of any leaves and sweet berries (the holly), with red dye for the bow.
    shaped("holly_wreath", "misc", None, ["LBL", "B B", "LRL"], {"L": "#minecraft:leaves", "B": mc("sweet_berries"), "R": mc("red_dye")})
    # The town light switch (proposed): a button on a light controller, on an iron foot.
    shaped(TOWN_SWITCH, "redstone", None, [" B ", "DCD", "III"],
           {"B": mc("stone_button"), "D": mc("red_dye"), "C": x(CONTROLLER), "I": mc("iron_ingot")})
    # The North Pole letterbox (proposed): iron painted red, with snow on top.
    shaped(LETTERBOX, "misc", None, ["ISI", "IRI", " I "], {"I": mc("iron_ingot"), "S": mc("snowball"), "R": mc("red_dye")})
    # A Christmas list: paper and red dye (proposed).
    recipe("christmas_list", {"type": "minecraft:crafting_shapeless", "category": "misc",
                              "ingredients": [mc("paper"), mc("red_dye")], "result": {"count": 1, "id": x("christmas_list")}})
    recipe(BUTTON, {"type": "minecraft:crafting_shapeless", "category": "redstone", "group": "wooden_button",
                    "ingredients": [p], "result": {"count": 1, "id": x(BUTTON)}})


# ---------------------------------------------------------------- tags

def tag(kind, ns, name, values):
    put(f"data/{ns}/tags/{kind}/{name}.json", {"values": values})


def tags():
    tag("entity_type", NS, "not_inflatable", [mc("ender_dragon")])  # its renderer needs its flight history
    for t_ in ("can_equip_saddle", "powder_snow_walkable_mobs", "freeze_immune_entity_types"):
        tag("entity_type", "minecraft", t_, [x("reindeer")] + [x("frost_giant")] * (t_ != "can_equip_saddle") + [x(n) for n in {
            "powder_snow_walkable_mobs": ("winter_piglin", "freeze", "penguin", "snow_leopard", "snow_tiger", "yeti"), "freeze_immune_entity_types": ("freeze", "winter_piglin", "winter_zombie_piglin", "ice_skeleton", "penguin", "seal", "sea_lion", "walrus", "snow_leopard", "snow_tiger", "yeti")}.get(t_, ())])
    for t_, who in {"zombies": "winter_zombie_piglin", "skeletons": "ice_skeleton", "burn_in_daylight": "ice_skeleton", "fall_damage_immune": "freeze", "freeze_hurts_extra_types": None}.items():
        if who: tag("entity_type", "minecraft", t_, [x(who)])
    tag("block", NS, "guarded_by_winter_piglins", [mc(n) for n in ("diamond_ore", "deepslate_diamond_ore", "diamond_block")])
    icy = [mc(n) for n in ("ice", "packed_ice", "blue_ice", "frosted_ice", "snow_block", "powder_snow")]
    for t_ in ("bow", "durability"): tag("item", "minecraft", f"enchantable/{t_}", [x("crystal_bow")])
    tag("item", "c", "tools/bow", [x("crystal_bow")])
    tag("entity_type", NS, "never_frozen_solid", ["#minecraft:freeze_immune_entity_types", mc("ender_dragon"), mc("warden"), mc("elder_guardian")])
    tag("item", NS, "snow_cat_food", [mc(n) for n in ("rabbit", "chicken", "mutton", "beef", "porkchop")])
    tag("block", NS, "sea_animals_rest_on", icy + [mc("gravel"), mc("sand"), mc("grass_block")])
    tag("block", NS, "penguins_slide_on", icy + [mc("snow")])
    tag("block", NS, "wakes_gingerbread_men", [x(f"{c}_block") for c in CANDY_CANES] + [x("gingerbread_block"), x(GUMDROP)])
    tag("item", NS, "reindeer_food", ["#minecraft:horse_food", mc("sweet_berries"), mc("moss_block"), mc("moss_carpet"), mc("glow_lichen")])
    snowy = [mc(n) for n in ("snow", "snow_block", "powder_snow", "ice", "packed_ice", "blue_ice")] + [x("polished_ice"), x("ice_bricks")]
    tag("block", NS, "reindeer_quick_on", snowy)
    tag("block", NS, "giants_dont_mind", [mc(n) for n in ("snow", "snow_block", "dirt", "coarse_dirt", "gravel", "stone", "packed_mud")])
    tag("block", NS, "reindeer_spawnable_on", [mc(n) for n in ("grass_block", "snow_block", "snow", "dirt", "coarse_dirt", "podzol", "moss_block")])
    for colour, foods in NOSES.items():
        tag("item", NS, f"rudolph_nose/{colour}", foods)
    warm = [x(HAT)] + [x(f"{d}_jumper") for d in JUMPERS]
    tag("item", "minecraft", "freeze_immune_wearables", warm)  # as leather: no freezing in powder snow
    tag("item", "minecraft", "cauldron_can_remove_dye", warm)
    tag("item", NS, "santa_treats", [mc("cookie"), x("gingerbread_man"), x("gingerbread_woman"), mc("carrot")] + [x(n) for n in [*CAKES, *ROASTS]])  # always goes on a plate, as does anything edible (ModItems.goesOnPlate)
    tag("item", "c", "foods/cooked_meat", [x(n) for n in ("ham_slice", "turkey_leg", "turkey_slice")])
    tag("item", "c", "foods/pie", [x(MINCE_PIE)])
    # What a Christmas list can't bring: things survival players can't get (or can't pick up), and things that need more detail.
    tag("item", NS, "not_from_santa", [mc(n) for n in (
        "bedrock barrier command_block chain_command_block repeating_command_block command_block_minecart structure_block "
        "structure_void jigsaw light debug_stick knowledge_book test_block test_instance_block end_portal_frame spawner "
        "trial_spawner vault reinforced_deepslate budding_amethyst farmland chorus_plant petrified_oak_slab infested_stone "
        "infested_cobblestone infested_stone_bricks infested_mossy_stone_bricks infested_cracked_stone_bricks "
        "infested_chiseled_stone_bricks infested_deepslate suspicious_sand suspicious_gravel player_head potion splash_potion "
        "lingering_potion tipped_arrow filled_map written_book suspicious_stew").split()] + [x(TREE_ITEM)])
    tag("enchantment", NS, "santa_enchantments",
        [{"id": mc(e), "required": False} for e in SANTA_ENCHANTMENTS])
    logs_items = [x(LOG), x(WOOD), x(SLOG), x(SWOOD)]
    tag("block", NS, f"{W}_logs", logs_items + [x(ROOT_LOG)])
    tag("item", NS, f"{W}_logs", logs_items)
    for kind in ("block", "item"):
        tag(kind, "minecraft", "logs_that_burn", [f"#{NS}:{W}_logs"])
        tag(kind, "minecraft", "planks", [x(PLANKS)])
        tag(kind, "minecraft", "leaves", [x(NEEDLES)])
        tag(kind, "minecraft", "saplings", [x(SAPLING)])
        tag(kind, "minecraft", "wooden_slabs", [x(SLAB), x(SWOOD_SLAB)])
        tag(kind, "minecraft", "wooden_stairs", [x(STAIRS), x(SWOOD_STAIRS)])
        tag(kind, "minecraft", "wooden_fences", [x(FENCE)])
        tag(kind, "minecraft", "fence_gates", [x(GATE)])
        tag(kind, "minecraft", "wooden_doors", [x(DOOR)])
        tag(kind, "minecraft", "wooden_trapdoors", [x(TRAPDOOR)])
        tag(kind, "minecraft", "wooden_buttons", [x(BUTTON)])
        tag(kind, "minecraft", "wooden_pressure_plates", [x(PLATE)])
        tag(kind, "c", "stripped_logs", [x(SLOG)])
        tag(kind, "c", "stripped_woods", [x(SWOOD)])
    for kind in ("block", "item"):
        tag(kind, "minecraft", "stairs", [x(GB_STAIRS), x(GB_TILE_STAIRS), x("ice_brick_stairs"), x(RED_TILE_STAIRS)])
        tag(kind, "minecraft", "slabs", [x(GB_SLAB), x(GB_TILE_SLAB), x("ice_brick_slab"), x(RED_TILE_SLAB)])
        tag(kind, "minecraft", "walls", [x(GB_WALL), x("ice_brick_wall"), x("candy_cane_wall")])
        tag(kind, "minecraft", "doors", [x(GB_DOOR)])
        tag(kind, "minecraft", "trapdoors", [x(GB_TRAPDOOR)])
    tag("block", "minecraft", "overworld_natural_logs", [x(LOG), x(ROOT_LOG)])
    tag("block", "minecraft", "flower_pots", [x(POTTED)])
    # Blocks items can be hung on (owner, 2026-12-07: any radiata needles).
    tag("block", NS, "ornament_hosts", [x(NEEDLES)])
    tag("block", "minecraft", "mineable/pickaxe", [x(RED_TILES), x(RED_TILE_STAIRS), x(RED_TILE_SLAB), x("ice_bricks"), *(x(n) for n in ICE_VARIATIONS + ICE_CARVINGS), x("ice_brick_stairs"), x("ice_brick_slab"), x(POT), x(LETTERBOX), x(TOWN_SWITCH), x(BARS)])
    tag("block", "minecraft", "mineable/axe", [x("grand_door"), x("arched_door"), x("maypole"), x(CONTROLLER), x(NIBBLED), x(OVEN), x(YULE_LOG)] + [x(n) for n in GB_NAMES])
    tag("block", "minecraft", "bars", [x(BARS)])
    # What stops rain and snow (and counts as the top of the ground) is a list, not a matter of shape. Our other solid
    # blocks get there through the wood tags, stairs, slabs, walls, doors and so on.
    tag("block", "minecraft", "blocks_motion_no_leaves", [x(n) for n in list(GB_NAMES) + list(PRESENTS) + [f"giant_{c}" for c in CANDY_CANES] + [
        RED_TILES, "ice_bricks", *ICE_VARIATIONS, *ICE_CARVINGS, "sugar_block", POT, CONTROLLER, LETTERBOX, TOWN_SWITCH, "snowman", OVEN, GUMDROP, NIBBLED, YULE_LOG] + [f"{c}_block" for c in CANDY_CANES]])
    # Presents and stockings: no wither or dragon breaking them either.
    gifts = [x(n) for n in list(PRESENTS) + [STOCKING]]
    tag("block", "minecraft", "wither_immune", gifts)
    tag("block", "minecraft", "dragon_immune", gifts)
    # XMAS: the enchanting table and librarian trades only. Not #non_treasure, which would also put it in
    # random loot, traded equipment and mob equipment.
    tag("enchantment", "minecraft", "in_enchanting_table", [x(ENCH)])
    tag("enchantment", "minecraft", "tradeable", [x(ENCH)])
    tag("enchantment", NS, "takes_whole_tree", [x(ENCH)])
    # Worldgen: where wild radiatas grow. Common among the other trees, or the odd one.
    tag("worldgen/biome", NS, "has_radiata_pine", [
        mc("taiga"), mc("old_growth_pine_taiga"), mc("windswept_forest"), mc("grove")])
    tag("worldgen/biome", NS, "has_sparse_radiata_pine", [
        mc("snowy_taiga"), mc("forest"), mc("windswept_hills"), mc("meadow")])


# ---------------------------------------------------------------- worldgen

def worldgen():
    put(f"data/{NS}/worldgen/feature/{W}_pine.json", {"type": f"{NS}:{W}_pine", "min_height": 4, "max_height": 20})

    def placed(name, chance):
        put(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": f"{NS}:{W}_pine", "placement": [
            {"type": "minecraft:rarity_filter", "chance": chance},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
            {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
            {"type": "minecraft:block_predicate_filter",
             "predicate": {"type": "minecraft:would_survive", "state": x(SAPLING)}},
            {"type": "minecraft:biome"},
        ]})

    # One try every 2 chunks in the common biomes; one every 12 chunks in the sparse ones.
    placed("trees_radiata", 2)
    placed("trees_radiata_sparse", 12)


# ---------------------------------------------------------------- enchantment

def enchantment():
    # Field names and layout follow the 26.3 format (checked against the vanilla files' fields, not copied).
    # No effects: the code checks #xmas:takes_whole_tree when a radiata log is broken.
    put(f"data/{NS}/enchantment/{ENCH}.json", {
        "anvil_cost": 4,
        "description": {"translate": f"enchantment.{NS}.{ENCH}"},
        "max_cost": {"base": 65, "per_level_above_first": 0},
        "max_level": 1,
        "min_cost": {"base": 15, "per_level_above_first": 0},
        "slots": ["mainhand"],
        "supported_items": "#minecraft:axes",
        "weight": 2,
    })


# ---------------------------------------------------------------- lang

def lang():
    names = {
        LOG: "Radiata Log", WOOD: "Radiata Wood", SLOG: "Stripped Radiata Log", SWOOD: "Stripped Radiata Wood",
        ROOT_LOG: "Radiata Log", PLANKS: "Radiata Planks", NEEDLES: "Radiata Needles", SAPLING: "Radiata Sapling",
        POTTED: "Potted Radiata Sapling", STAIRS: "Radiata Stairs", SLAB: "Radiata Slab", FENCE: "Radiata Fence",
        GATE: "Radiata Fence Gate", DOOR: "Radiata Door", TRAPDOOR: "Radiata Trapdoor", BUTTON: "Radiata Button",
        PLATE: "Radiata Pressure Plate", POT: "Tree Pot", SWOOD_SLAB: "Stripped Radiata Wood Slab",
        SWOOD_STAIRS: "Stripped Radiata Wood Stairs",
    }
    out = {"itemGroup.xmas": "Christmas Eaves", "itemGroup.xmas.inflatables": "Christmas Eaves: Inflatables", f"tag.item.{NS}.{W}_logs": "Radiata Logs"}
    for k, v in names.items():
        out[f"block.{NS}.{k}"] = v
    out[f"item.{NS}.{TREE_ITEM}"] = "Christmas Tree"
    out[f"block.{NS}.christmas_tree"] = "Christmas Tree"
    out[f"block.{NS}.christmas_tree_part"] = "Christmas Tree"
    for cane, (_fruit, name) in CANDY_CANES.items():
        out[f"item.{NS}.{cane}"] = name
        out[f"block.{NS}.giant_{cane}"] = "Giant " + name
    for c in BAUBLE_COLOURS:
        out[f"item.{NS}.{c}_bauble"] = c.replace("_", " ").title() + " Bauble"
    for m, (_point, name) in STARS.items():
        out[f"item.{NS}.{m}_star"] = name
    out[f"item.{NS}.speckled_star"] = "%s-Speckled %s"
    for s in SPECKLES:
        out[f"{NS}.speckle.{s}"] = s.title()
    out[f"{NS}.star.power"] = "On top of a tree: %s within %s blocks"
    out[f"{NS}.star.strikes"] = "Strikes hostile mobs within %s blocks"
    out[f"block.{NS}.{YULE_LOG}"] = "Enchanted Yule Log"
    for n, name in {RED_TILES: "Red Roof Tiles", RED_TILE_STAIRS: "Red Roof Tile Stairs", RED_TILE_SLAB: "Red Roof Tile Slab", "ice_bricks": "Ice Bricks", "ice_brick_stairs": "Ice Brick Stairs", "ice_brick_slab": "Ice Brick Slab", "ice_brick_wall": "Ice Brick Wall",
                    "cracked_ice_bricks": "Cracked Ice Bricks", "snowy_ice_bricks": "Snowy Ice Bricks", "chiseled_ice_bricks": "Chiseled Ice Bricks", "polished_ice": "Polished Ice",
                    "santa_ice_carving": "Santa Ice Carving", "mrs_claus_ice_carving": "Mrs Claus Ice Carving", "elf_ice_carving": "Elf Ice Carving",
                    "reindeer_ice_carving": "Reindeer Ice Carving", "ice_carving": "Four-Sided Ice Carving"}.items():
        out[f"block.{NS}.{n}"] = name
    out[f"block.{NS}.sugar_block"] = "Sugar Block"
    out[f"block.{NS}.stair_snow"] = "Snow"
    for c in BAUBLE_COLOURS:
        out[f"item.{NS}.{c}_sugar"] = c.replace("_", " ").title() + " Sugar"
        out[f"item.{NS}.{c}_rope"] = c.replace("_", " ").title() + " Rope"
    out.update({f"item.{NS}.rope": "Rope", f"block.{NS}.maypole": "Maypole", f"block.{NS}.naughty_nice_list": "Naughty and Nice Lists"})
    for k, v in {"naughty": "Naughty List", "nice": "Nice List", "nobody": "Nobody", "name": "A player's name", "add_naughty": "Naughty!", "add_nice": "Nice", "left": "Comes off in %s days. Click to cross it off now", "left.one": "Comes off within a day. Click to cross it off now",
                 "elsewhere": "Santa's lists only mean something in his village", "full": "There's no more room on that list", "caught": "Santa caught you at his lists! You're on the Naughty List, and he's after you!",
                 "now_nice": "Somebody's put you on Santa's Nice List!", "now_naughty": "Somebody's put you on Santa's Naughty List!", "seen": "You're on the Naughty List, and the elves know it!"}.items(): out[f"{NS}.lists.{k}"] = v
    for i, v in enumerate(("You're on the Nice List! This is for you.", "Here! Santa said I could give you this.", "For you! No peeking. Oh, go on then."), 1): out[f"{NS}.folk.gift.{i}"] = v
    out[f"block.{NS}.grand_door"] = "Grand Door"
    out[f"block.{NS}.arched_door"] = "Arched Door"
    out[f"block.{NS}.candy_cane_wall"] = "Candy Cane Wall"
    out[f"message.{NS}.grand_door.no_room"] = "%s: needs a space %s wide and %s high"
    out[f"block.{NS}.fireplace_portal"] = "Fireplace to Frostheim"
    out[f"block.{NS}.chimney_portal"] = "Chimney Home"
    out[f"item.{NS}.north_pole_compass"] = "North Pole Compass"
    out[f"{NS}.village.protected"] = "Nothing in Santa's village can be changed"
    out[f"commands.{NS}.frostheim.yeti.none"] = "There's no yeti's cave near here"
    out[f"commands.{NS}.frostheim.village.small.none"] = "There's no such village near here"
    for n, v in enumerate(("Santa's village? It's %1$s of here, %2$s.", "You'll be after Santa. Head %1$s. It's %2$s.", "See the lights at night? They all lead there: %1$s, and it's %2$s.", "My cousin makes toys for Santa! That's %1$s, %2$s."), 1): out[f"{NS}.folk.way.{n}"] = v
    for n, v in enumerate(("east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east")): out[f"{NS}.folk.compass.{n}"] = v
    for k, v in {"near": "not far at all", "some": "a fair walk", "long": "a long way", "very_long": "a very long way"}.items(): out[f"{NS}.folk.far.{k}"] = v
    out[f"commands.{NS}.frostheim.go"] = "Players sent to Frostheim: %s"
    out[f"commands.{NS}.frostheim.go.already"] = "Already in Frostheim"
    out[f"commands.{NS}.frostheim.home"] = "Players sent home from Frostheim: %s"
    out[f"commands.{NS}.frostheim.home.already"] = "Not in Frostheim"
    out[f"commands.{NS}.frostheim.snow.on"] = "It's starting to snow in Frostheim"
    out[f"commands.{NS}.frostheim.snow.off"] = "The snow is stopping in Frostheim"
    out[f"commands.{NS}.frostheim.snow.snowing"] = "It's snowing in Frostheim, for about %s more min"
    out[f"commands.{NS}.frostheim.snow.clear"] = "It's clear in Frostheim, for about %s more min"
    out[f"commands.{NS}.frostheim.village"] = "The middle of Santa's village is at %s, %s, %s in Frostheim. The workshop: %s"
    for look, words in (("cream", "cream walls and a red roof"), ("red", "red walls and a white roof"), ("timber", "timber walls and a red roof")):
        out[f"commands.{NS}.frostheim.village.look.{look}"] = words
    out[f"commands.{NS}.frostheim.village.save"] = "Santa's village saved as %s files in %s"
    out[f"commands.{NS}.frostheim.village.save.failed"] = "Santa's village couldn't be saved: %s"
    out[f"commands.{NS}.frostheim.none"] = "This server has no Frostheim: its data pack may be turned off"
    out[f"dimension.{NS}.frostheim"] = "Frostheim"  # other mods' maps and menus look for this
    out[f"message.{NS}.yule_log.no_hearth"] = "Yule logs need a brick hearth: at least 2 wide and 3 high inside"
    out[f"message.{NS}.yule_log.more"] = "The logs have to reach right across the hearth: %s more"
    out[f"message.{NS}.yule_log.wrong_world"] = "Santa's fireplaces don't work here"
    for cane, (_fruit, name) in CANDY_CANES.items():
        out[f"block.{NS}.{cane}_block"] = name + " Block"
    for biome in POLE_BIOMES:
        out[f"biome.{NS}.{biome}"] = biome.replace("_", " ").title()
    out[f"message.{NS}.star_taken"] = "This tree already has its star"
    out[f"block.{NS}.inflatable"] = "Blank Inflatable"
    out[f"item.{NS}.inflatable.shaped"] = "Inflatable %s"
    for shape in ("santa", "reindeer", "sleigh"):
        out[f"inflatable.{NS}.{shape}"] = shape.title()
    for i, size in enumerate(("Mini", "Small", "Medium", "Large")):
        out[f"inflatable.{NS}.size.{i}"] = "Size: " + size
    out[f"message.{NS}.inflatable_blank"] = "Point at a mob or a player to copy their shape"
    out[f"message.{NS}.inflatable_full"] = "No room for another inflatable here"
    out[f"item.{NS}.power_cable"] = "Power Cable"
    out[f"item.{NS}.pine_garland"] = "Pine Garland"
    for t in [*BERRY_GARLANDS, *TINSELS]:
        out[f"item.{NS}.{t}"] = t.replace("_", " ").title()
    out[f"item.{NS}.top_hat"] = "Snowman's Top Hat"
    out[f"item.{NS}.bonnet"] = "Snow Woman's Bonnet"
    out[f"block.{NS}.snowman"] = "Snowman"
    out[f"entity.{NS}.snowman"] = "Snowman"
    out[f"entity.{NS}.snow_woman"] = "Snow Woman"
    out[f"message.{NS}.snowman_ready"] = "Ready! Put a hat on to bring it to life"
    out[f"message.{NS}.snowman_needs"] = "Before the hat, it still needs: %s"
    out[f"message.{NS}.snowman_no_room"] = "Not enough room to take its hat off here"
    for n, name in GB_NAMES.items():
        out[f"block.{NS}.{n}"] = name
    for n, name in GB_FOOD.items():
        out[f"item.{NS}.{n}"] = name
    for c in BAUBLE_COLOURS:
        out[f"item.{NS}.{c}_icing"] = c.replace("_", " ").title() + " Icing"
    out[f"item.{NS}.marshmallow"] = "Marshmallow"
    out[f"item.{NS}.{MINCE_PIE}"] = "Fruit Mince Pie"
    for n, name in PIECES.items():
        out[f"item.{NS}.{n}"] = name
    for n, name in {**CAKES, **ROASTS}.items():
        out[f"block.{NS}.{n}"] = name
    for mug in MUGS:
        out[f"item.{NS}.{mug}"] = mug_name(mug)
        out[f"item.{NS}.{mug.replace('mug', 'hot_chocolate')}"] = f"Hot Chocolate in a {mug_name(mug)}".replace(" a Orange", " an Orange")
    out[f"item.{NS}.christmas_list"] = "Christmas List"
    out[f"item.{NS}.holly_wreath"] = "Holly Wreath"
    out[f"entity.{NS}.wreath"] = "Holly Wreath"
    out[f"{NS}.list.heading"] = "Dear Santa, I would like..."
    out[f"{NS}.list.heading_of"] = "%s's Christmas List"
    out[f"{NS}.list.line"] = "Line %s"
    out[f"{NS}.list.note.empty"] = "One item on each line"
    out[f"{NS}.list.note.good"] = "Santa knows that one!"
    out[f"{NS}.list.note.unknown"] = "No item has that name yet"
    out[f"{NS}.list.note.cannot"] = "Santa can't bring that one"
    out[f"block.{NS}.plate"] = "Plate"
    out[f"block.{NS}.set_down_mug"] = "Mug"
    out[f"message.{NS}.treats_both"] = "He finished the hot chocolate and the food. Thank you!"
    out[f"message.{NS}.treats_drink"] = "He finished the hot chocolate. Thank you!"
    out[f"message.{NS}.treats_food"] = "He finished the food. Thank you!"
    out[f"message.{NS}.treats_carrots"] = "The reindeer loved the carrots."
    out[f"message.{NS}.list_written"] = "Now post it in a North Pole letterbox"
    out[f"message.{NS}.list_empty"] = "Write something Santa can bring on your list first"
    out[f"message.{NS}.list_posted"] = "Posted! Wishes on their way to Santa: %s"
    out[f"message.{NS}.letterbox_none"] = "Santa hasn't had a list from you. Post one here!"
    out[f"message.{NS}.letterbox_has"] = "Santa has your list. Wishes: %s"
    out[f"entity.{NS}.hung_item"] = "Hung Item"
    out[f"message.{NS}.no_room_to_hang"] = "No room to hang it there"
    out[f"message.{NS}.hook_taken"] = "Something is already hanging there"
    out[f"item.{NS}.{TREE_ITEM}.height"] = "Cut from a %s-block pine"
    out[f"enchantment.{NS}.{ENCH}"] = "XMAS"
    out[f"message.{NS}.no_room"] = "Not enough room for this tree"
    out[f"block.{NS}.{LIGHTS}"] = "Christmas Lights"
    out[f"block.{NS}.{CONTROLLER}"] = "Light Controller"
    out[f"block.{NS}.{TOWN_SWITCH}"] = "Town Light Switch"
    out[f"message.{NS}.town_joined"] = "Joined the town lights. Controllers: %s"
    out[f"message.{NS}.town_left"] = "Left the town lights. Controllers: %s"
    out[f"message.{NS}.town_past"] = "That time has already passed"
    out[f"message.{NS}.town_set"] = "%s set the town lights to switch on: %s"
    out[f"message.{NS}.town_cancelled"] = "%s cancelled the town light switch-on"
    out[f"message.{NS}.town_soon.3600"] = "The town lights switch on in 1 hour!"
    out[f"message.{NS}.town_soon.600"] = "The town lights switch on in 10 minutes!"
    out[f"message.{NS}.town_soon.60"] = "The town lights switch on in 1 minute!"
    out[f"message.{NS}.town_countdown"] = "Town light switch-on"
    out[f"message.{NS}.town_on"] = "The lights are on!"
    out[f"message.{NS}.town_merry"] = "Merry Christmas"
    out[f"commands.{NS}.lights.on"] = "The town lights are on. Controllers: %s"
    out[f"commands.{NS}.lights.off"] = "The town lights are off. Controllers: %s"
    out[f"commands.{NS}.lights.at"] = "They switch on: %s"
    out[f"{NS}.town.none"] = "Use glowstone dust on a controller to join it"
    out[f"{NS}.town.joined"] = "Light controllers joined: %s"
    out[f"{NS}.town.clock"] = "Server clock: %s"
    out[f"{NS}.town.day"] = "Day: %s"
    out[f"{NS}.town.hour"] = "Hour: %s"
    out[f"{NS}.town.minute"] = "Minute: %s"
    out[f"{NS}.town.set"] = "Set this time"
    out[f"{NS}.town.change"] = "Change the time"
    out[f"{NS}.town.cancel"] = "Don't switch on"
    out[f"{NS}.town.now"] = "Switch on now"
    out[f"{NS}.town.off"] = "Switch off"
    out[f"block.{NS}.{LETTERBOX}"] = "North Pole Letterbox"
    out[f"item.{NS}.string_lights"] = "Multicoloured String Lights"
    out[f"item.{NS}.warm_white_string_lights"] = "Warm White String Lights"
    out[f"item.{NS}.icicle_lights"] = "Icicle Lights"
    out[f"item.{NS}.star_lights"] = "Hanging Star Lights"
    for k, v in {"steady": "Steady", "twinkle": "Twinkle", "rainbow": "Rainbow", "fade": "Fade in/out", "chase": "Chase"}.items():
        out[f"pattern.{NS}.{k}"] = v
    out[f"message.{NS}.pattern"] = "Pattern: %s"
    out[f"message.{NS}.two_controllers"] = "Those lights already have a controller"
    out[f"message.{NS}.same_kind"] = "Use the same kind of lights to make it longer"
    out[f"message.{NS}.too_long"] = "These lights can't hang any lower"
    for k, v in {"small_present": "Small Present", "medium_present": "Present", "large_present": "Large Present",
                 STOCKING: "Christmas Stocking"}.items():
        out[f"block.{NS}.{k}"] = v
    out[f"{NS}.gift.to"] = "To: %s"
    out[f"{NS}.gift.from"] = "From: %s"
    out[f"{NS}.gift.santa"] = "Santa"
    out[f"{NS}.gift.opened"] = "Opened"
    out[f"{NS}.gift.opens"] = "Opens %s"
    out[f"{NS}.gift.filled"] = "Something's inside..."
    out[f"{NS}.stocking.owner"] = "%s's stocking"
    out[f"message.{NS}.rename_tag"] = "Rename the name tag to a player's name in an anvil first"
    out[f"message.{NS}.not_a_name"] = "\"%s\" isn't a player's name"
    out[f"message.{NS}.labelled"] = "Labelled for %s: they can open it on Christmas Day"
    out[f"message.{NS}.labelled_now"] = "Labelled for %s: they can open it now"
    out[f"message.{NS}.labelled_date"] = "Labelled for %s: they can open it from %s"
    out[f"message.{NS}.not_a_date"] = "\"%s\": write a name and a day to come, like Alex 14 March"
    out[f"message.{NS}.named"] = "This is now %s's stocking"
    out[f"message.{NS}.unlabelled"] = "Label taken off"
    out[f"message.{NS}.no_peeking"] = "This present is for %s \u2014 no peeking!"
    out[f"message.{NS}.not_yet"] = "Not until Christmas!"
    out[f"message.{NS}.not_yet_date"] = "Not until %s!"
    out[f"message.{NS}.their_present"] = "This present belongs to %s"
    out[f"message.{NS}.their_stocking"] = "This is %s's stocking"
    out[f"message.{NS}.cant_break"] = "You can't take it."
    out[f"commands.{NS}.date.real"] = "XMAS date: %s (the server clock)"
    out[f"commands.{NS}.date.pretend"] = "XMAS date: pretending it is %s (/xmas date real to stop)"
    out[f"message.{NS}.santa_tree"] = "Santa left you presents under the Christmas tree!"
    out[f"message.{NS}.santa_inventory"] = "Santa left you presents!"
    out[f"commands.{NS}.santa.status"] = ("Christmas %s (today %s): %s seen in the window (%s); %s gifts wrapped, "
                                          "%s waiting, %s claimed; %s stockings filled. All years: %s waiting; "
                                          "%s players known")
    out[f"commands.{NS}.santa.run"] = "Santa wrapped %s new present(s) for Christmas %s and left %s under trees"
    out[f"commands.{NS}.santa.presents"] = "Left presents for %s: %s under the tree, %s in their inventory. Their real gifts aren't used up"
    out[f"commands.{NS}.santa.test"] = "Test visit for %s: %s present(s) under the tree, %s in their inventory, %s stocking(s) filled. Their real gifts aren't used up"
    out[f"commands.{NS}.pine"] = "Decorated the wild pine at %s"
    out[f"commands.{NS}.pine.none"] = "No pine near you that is 9 to 14 blocks high and not decorated already"
    out[f"commands.{NS}.santa.fly"] = "Santa is flying over (%s player(s) in the Overworld)"
    out[f"commands.{NS}.santa.fly.nobody"] = "Nobody is in the Overworld to see Santa"
    out[f"subtitles.{NS}.santa.sleigh_bells"] = "Sleigh bells jingle"
    out[f"commands.{NS}.santa.reset"] = "Forgot Christmas %s's gifts and stockings"
    out[f"commands.{NS}.date.bad"] = "Not a date: %s (use MM-DD, e.g. 12-25, YYYY-MM-DD, or real)"
    out[f"item.{NS}.{HAT}"] = "Santa Hat"
    for design, (_wool, _colour, name, _motif) in JUMPERS.items():
        out[f"item.{NS}.{design}_jumper"] = name
    out.update({f"entity.{NS}.elf": "Elf", f"entity.{NS}.santa": "Santa", f"entity.{NS}.mrs_claus": "Mrs Claus", f"item.{NS}.{ELF_EGG}": "Elf Spawn Egg",
                f"entity.{NS}.reindeer": "Reindeer", f"item.{NS}.{REINDEER_EGG}": "Reindeer Spawn Egg",
                f"{NS}.folk.says": "%s: %s", f"{NS}.folk.asleep": "Zzz…", f"{NS}.folk.busy": "One at a time! You're next.",
                **__import__("village_trades").lang(), f"{NS}.folk.ouch": "Oi! That's no way to get on the Nice List.",
                f"{NS}.folk.snow.santa": "Ho ho ho! Right in the beard!", f"{NS}.folk.snow.mrs_claus": "I heard that, dear. Hold still.",
                f"entity.{NS}.frost_giant": "Frost Giant", f"entity.{NS}.ice_boulder": "Ice Boulder", f"item.{NS}.{GIANT_EGG}": "Frost Giant Spawn Egg",
                **{f"entity.{NS}.{k}": v for k, v in COLD_ONES.items()}, **{f"item.{NS}.{k}_spawn_egg": v + " Spawn Egg" for k, v in COLD_ONES.items()}, f"entity.{NS}.frost_bolt": "Frost Bolt", f"entity.{NS}.ice_shard": "Ice Shard",
                f"item.{NS}.freeze_rod": "Freeze Rod", f"item.{NS}.crystal_bow": "Crystal Bow", f"item.{NS}.frost_powder": "Frost Powder", f"item.{NS}.frost_charge": "Frost Charge",
                f"effect.{NS}.frozen": "Frozen", f"{NS}.frozen": "You're frozen solid! Keep tapping jump to break out",
                **{f"subtitles.{NS}.{k}": v for k, v in {"penguin.calls": "Penguin calls", "seal.calls": "Seal calls", "sea_lion.barks": "Sea Lion barks", "walrus.bellows": "Walrus bellows", "snow_leopard.calls": "Snow Leopard calls", "snow_leopard.growls": "Snow Leopard growls", "snow_tiger.growls": "Snow Tiger growls", "snow_tiger.roars": "Snow Tiger roars", "yeti.growls": "Yeti growls", "yeti.roars": "Yeti roars", "yeti.snores": "Yeti snores"}.items()},
                **{f"subtitles.{NS}.gingerbread_man.{k}": f"Gingerbread Man {v}" for k, v in {"ambient": "snaps", "wake": "wakes", "hurt": "cracks", "crumble": "crumbles"}.items()},
                **{f"subtitles.{NS}.freeze.{k}": f"Freeze {v}" for k, v in {"ambient": "creaks", "gather": "gathers its ice", "shoot": "throws frost", "hurt": "cracks", "death": "shatters"}.items()},
                f"{NS}.giant.turned": "The Frost Giants have seen what you did!",
                **{f"{NS}.giant.says.{i + 1}": t for i, t in enumerate(("Hmph. Small one. Mind you don't get stood on.", "Hands off what isn't yours, and we'll get along.", "Too warm today.", "That's my mug. Look, don't touch.",
                                                                        "No fires but ours, little one.", "My cousin sneezed once. That's how we got the mountains.", "You smell of elves. And biscuits."))},
                **{f"subtitles.{NS}.giant.{k}": f"Frost Giant {v}" for k, v in {"grunt": "grunts", "roar": "roars", "hurt": "hurts", "death": "falls"}.items()},
                f"{NS}.folk.turned": "The whole village has turned on you!", f"{NS}.folk.angry.1": "Naughty List. For good.", f"{NS}.folk.angry.2": "You'll get worse than coal.", f"{NS}.folk.angry.3": "Get out of our village!"})
    for job, lines in FOLK_LINES.items():
        for n, line in enumerate(lines): out[f"{NS}.folk.{job}.{n + 1}"] = line
    out.update({f"block.{NS}.{BARS}": "Candy Cane Bars", f"block.{NS}.{BANISTER}": "Candy Cane Banister", f"block.{NS}.{OVEN}": "Witch's Oven", f"block.{NS}.{CRUMBS}": "Gingerbread Crumbs",
                f"block.{NS}.{GUMDROP}": "Gumdrop", f"block.{NS}.{NIBBLED}": "Nibbled Gingerbread", f"item.{NS}.{WITCH_HAT}": "Witch's Hat",
                f"item.{NS}.{GB_MAP}": "Gingerbread Map", f"item.{NS}.{WITCH_EGG}": "Gingerbread Witch Spawn Egg",
                f"entity.{NS}.gingerbread_witch": "Gingerbread Witch", f"entity.{NS}.icing_blob": "Icing",
                f"{NS}.hansel": "Hansel", f"{NS}.gretel": "Gretel",
                f"{NS}.captive.help": "%s: Let us out, before she comes back!", f"{NS}.captive.thanks": "%s: Thank you! We found these in the witch's things",
                f"{NS}.witch.nibble": "\u201cNibble, nibble, little mouse! Who is nibbling at my house?\u201d",
                f"{NS}.witch.aside": "“Out of my way, dearie! Something smells delicious…”",
                f"{NS}.witch.baked": "Into the oven she goes!"})
    hints = {
        "witch_oven": [
            "Always lit. Use gingerbread dough on it: it bakes, one at a time",
            "A Gingerbread Witch nearby can't help looking in...",
        ],
        "gingerbread_block": [
            "Hungry? Sneak + right-click it with empty hands: take a bite",
            "Four bites and it's gone. Mind who is listening",
        ],
        "present": [
            "Right-click: open it and put presents inside",
            "Label it: put it in an anvil with a name tag and type their username",
            "Or use a renamed name tag on it once it is placed",
            "For a birthday, add the date after the name: Alex 14 March",
            "Labelled: only they can open it, but not in the 4 weeks before Christmas",
            "Sneak + right-click (empty hands): take your label off",
            "Breaking it keeps everything inside. Craft with dye to recolour",
        ],
        "stocking": [
            "Hang it on a wall. Right-click: open it",
            "Name it: put it in an anvil with a name tag and type their username",
            "Or use a renamed name tag on it once it is hung",
            "Named: Santa fills it, and only they can open it or take it down",
            "Sneak + right-click the sock (empty hands): tilt it",
            "Sneak + right-click the white cuff: take the name off",
            "Craft with dye to recolour",
        ],
        "shift": ["Hold Shift for controls"],
        "string_lights": [
            "Use on a block face near an edge: lights along that edge",
            "Use on lights: carry the run on into the next space",
            "Needs a Light Controller touching the lights, and redstone",
        ],
        "hanging_lights": [
            "Use under a block, or low on its side: hang into the space below",
            "Use on top of a block, or high on its side: hang down the face",
            "Use on the lights again: hang one block lower",
            "Needs a Light Controller touching the lights, and redstone",
        ],
        "christmas_tree": [
            "Use on any floor: a small tree, 3 blocks high",
            "Use on a Tree Pot: the same tree, 4 blocks high with the pot",
            "Right-click a branch tip with any item: hang it there",
            "Sneak + use on soil: plant it full-size, and it keeps growing",
        ],
        "needles": [
            "Right-click needles with any item: hang one on that face's hook",
            "One hook on each side and one underneath, each needs open space",
            "Hit a hung item to take it down. Sneak to place blocks as normal",
        ],
        "candy_cane": [
            "Eat it for its power, even when full. Another one restarts the time",
            "Hang it on a tree: it hooks over the branch by its crook",
        ],
        "glow_candy_cane": [
            "Eat it for its power, even when full. Another one restarts the time",
            "Hang it on a tree: it hooks over the branch by its crook",
            "Lights up the tree where it hangs",
        ],
        "inflatable": [
            "Blank: use it on a mob or a player, up to 24 blocks away, to copy them",
            "Or name a blank after a player on an anvil, and use it",
            "In the air: change the size. Several can share a block",
            "Placed, empty hand: change the size. Sneaking: glow on or off",
            "It bounces and wobbles, and an arrow pops it",
        ],
        "santa_hat": [
            "Right-click to put it on. It keeps you warm in powder snow",
            "Craft with dye to recolour",
            "Fits armour stands and zombies too",
        ],
        "jumper": [
            "Right-click to put it on. It keeps you warm in powder snow",
            "Craft with dye to recolour. The pattern stays the same",
        ],
        "snow_hat": [
            "Stack two snow blocks, clear of other snow",
            "Right-click them with coal, a carrot and two sticks",
            "Sticks not working? Use dead bushes, or sticks in your off hand",
            "Put this hat on: it comes to life and guards the place",
            "Snowballs heal it. Sneak + empty hand: take the hat off",
        ],
        "gingerbread_dough": [
            "Bake it in a furnace, a smoker or on a campfire",
        ],
        "gingerbread": [
            "Eat it, or build with it: four make four blocks",
            "Craft with white icing: gingerbread men. Pink: women",
        ],
        "gingerbread_man": [
            "Eat it, or hang it on a tree",
            "Leave some on a plate near your tree for Santa",
        ],
        "icing": [
            "Use on a block near an edge: icing along that edge",
            "It follows stairs and slabs: ice the end of a stair roof for a zigzag",
            "Use on the same colour: the line carries on from the end you're nearest",
            "Another colour: ice over it, and get the old icing back",
            "Lights and garland can go on top",
        ],
        "marshmallow": [
            "A quick sweet, even when full",
            "One goes in each mug of hot chocolate",
        ],
        "hot_chocolate": [
            "Drink it, even when full. Another one restarts the time",
            "Thaws you out at once if you're freezing",
            "You keep the mug",
            "Sneak + right-click to set it down. Leave one near your tree for Santa",
        ],
        "mug": [
            "Craft with a marshmallow, cocoa beans and a milk bucket",
            "for one hot chocolate, or fill three matching mugs at once",
            "Right-click to set it down, empty hand to pick it up",
        ],
        "feast": [
            "Set it down on a table and right-click it: cut a piece to eat",
            "Uncut, you can break it to pick it up again",
        ],
        "grand_door": [
            "Click the ground where the hinge goes: it needs 7 wide and 11 high, and 7 behind it to swing",
            "Click the left side of the block and it runs to the right, or the other way round",
            "Redstone at the hinge side opens it, away from you, if there's room to swing",
            "Two on the same redstone open together",
        ],
        "arched_door": [
            "Click the ground where the hinge goes: it needs 3 wide and 6 high, and 3 behind it to swing",
            "Two facing each other make a round-topped pair, touching or with one block between them",
            "Use it to open or shut both, or give it redstone at the hinge side",
        ],
        "sugar_block": [
            "Craft nine sugar, any colours: the block keeps the pattern",
            "The front faces you. The back is its mirror image, and the edges are striped",
        ],
        "coloured_sugar": [
            "One dye colours up to eight sugar",
            "Nine in any pattern make a Sugar Block",
        ],
        "plate": [
            "Right-click it with any food: up to four",
            "Empty hand takes one back",
            "Within 2 chunks of your tree, they're for Santa and his reindeer",
        ],
        "bauble": [
            "Hang it on a tree: it lights up the branches round it",
            "Or under any block, the way a lantern hangs",
        ],
        "star": [
            "Right-click a Christmas tree: put it on top",
            "Hit it: take it down",
            "Craft with a nugget, gem or redstone in the empty bottom square: speckles",
        ],
        "christmas_list": [
            "Right-click: write what you'd like, one item on each line",
            "Black: Santa knows it. Red: check the spelling",
            "Post it in a North Pole Letterbox",
            "Santa picks one at random and brings it with your presents",
        ],
        "holly_wreath": [
            "Right-click a door or the side of any block: hang it there",
            "On a door it swings with it. Sneak to hang it on a chest",
            "Hit it: take it down",
        ],
        "town_light_switch": [
            "Right-click: set when the town's lights come on",
            "Join controllers with glowstone dust, anywhere on the server",
            "They all light up together after a countdown",
        ],
        "maypole": [
            "Stack them as high as you like",
            "Right-click with coloured rope: tie on a ribbon, up to 8. One more replaces the oldest",
            "Sneak + right-click (empty hand): take the newest off",
            "In Santa's village, the elves dance round theirs with whatever ribbons it has",
        ],
        "rope": [
            "Use on a maypole: tie it on as a ribbon",
        ],
        "north_pole_letterbox": [
            "Right-click with a Christmas List: post it to Santa",
            "Empty hand: check whether he has your list",
            "Post a new list to replace the old one",
        ],
        "garland": [
            "Use on a block face near an edge: it runs along that edge, in swags along a top edge",
            "Use on it again: carry on into the next space",
            "Use string lights on it, or it on string lights: the lights weave through",
            "Use on a small Christmas tree: it winds round. A tree takes any two",
            "Sneak + right-click the tree (empty hands): take it off",
        ],
        "power_cable": [
            "Carries a Light Controller's link to lights further away (no bulbs, no light)",
            "Use on a block face near an edge: cable along that edge",
            "Use on lights or cable: carry the run on, round the block's corners",
            "Redstone dust touching the lights or cable carries the link too",
        ],
        "light_controller": [
            "Place touching lights: it drives every light joined to them (up to 256), also through power cable and redstone dust",
            "Redstone signal: lights on",
            "Right-click: next pattern. Sneak + right-click: back",
            "Right-click with glowstone dust: join the town lights",
        ],
    }
    out[f"{NS}.hint.shift"] = hints.pop("shift")[0]
    for k, lines in hints.items():
        for i, line in enumerate(lines, 1):
            out[f"{NS}.hint.{k}.{i}"] = line
    put(f"assets/{NS}/lang/en_us.json", out)


def maypole():
    """The maypole, its ropes, and Santa's lists (owner, 2027-01-01)."""
    stripes = {f: {"uv": [o, 0, o + 6, 16], "texture": "#pole"} for f, o in (("north", 0), ("west", 6), ("south", 4), ("east", 2))}    # so that they run on round the corners
    pole = lambda top: {"from": [5, 0, 5], "to": [11, top, 11], "faces": {**{f: {**v, "uv": [v["uv"][0], 16 - top, v["uv"][2], 16]} for f, v in stripes.items()}, "down": {"uv": [5, 5, 11, 11], "texture": "#pole", "cullface": "down"}, "up": {"uv": [5, 5, 11, 11], "texture": "#pole"}}}
    tex = {"particle": b("maypole"), "pole": b("maypole"), "crown": b("maypole_crown"), "gold": mc("block/gold_block")}
    put(f"assets/{NS}/models/block/maypole.json", {"parent": mc("block/block"), "textures": tex, "elements": [pole(16)]})
    put(f"assets/{NS}/models/block/maypole_top.json", {"parent": mc("block/block"), "textures": tex, "elements": [pole(13), cuboid([6, 13, 6], [10, 16, 10], "#gold")] + [
        cuboid(p, q, "#crown") for p, q in (([2, 9, 2], [14, 13, 5]), ([2, 9, 11], [14, 13, 14]), ([2, 9, 5], [5, 13, 11]), ([11, 9, 5], [14, 13, 11]))]})
    put(f"assets/{NS}/blockstates/maypole.json", {"variants": {"up=true": {"model": b("maypole_top")}, "up=false": {"model": b("maypole")}}})
    item_def("maypole", b("maypole_top"))
    drop_self("maypole")
    shaped("maypole", "misc", None, ["RLW"], {"R": mc("red_dye"), "L": "#minecraft:logs", "W": mc("white_dye")}, 3)
    for n in ("rope", "coloured_rope"):
        put(f"assets/{NS}/models/item/{n}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{n}"}})
    item_def("rope", f"{NS}:item/rope")
    shaped("rope", "misc", None, ["S", "S", "S"], {"S": mc("string")})
    for c, rgb in SUGAR_TINTS.items():
        put(f"assets/{NS}/items/{c}_rope.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/coloured_rope", "tints": [{"type": "minecraft:constant", "value": rgb}]}})
        recipe(f"{c}_rope", {"type": "minecraft:crafting_shapeless", "category": "misc", "group": "coloured_rope", "ingredients": [x("rope"), mc(f"{c}_dye")], "result": {"id": x(f"{c}_rope")}})
    wood = lambda t, uv=(0, 0, 16, 16): {"uv": list(uv), "texture": t}
    sides = ("north", "south", "east", "west")
    put(f"assets/{NS}/models/block/naughty_nice_list.json", {"parent": mc("block/block"), "textures": {
        "particle": mc("block/dark_oak_planks"), "base": mc("block/dark_oak_planks"), "post": mc("block/mangrove_planks"), "gold": mc("block/gold_block"), "top": b("naughty_nice_list")}, "elements": [
        {"from": [0, 0, 0], "to": [16, 2, 16], "faces": {**{f: wood("#base", (0, 6, 16, 8)) for f in sides}, "up": wood("#base"), "down": {**wood("#base"), "cullface": "down"}}},
        cuboid([4, 2, 4], [12, 13, 12], "#post", " ".join(sides)), cuboid([3.5, 2, 3.5], [12.5, 3, 12.5], "#gold", "north south east west up"),
        {"from": [0.0125, 12, 3], "to": [15.9875, 15, 16], "rotation": {"angle": -22.5, "axis": "x", "origin": [8, 8, 8]}, "faces": {**{f: wood("#base", (0, 0, 16, 3)) for f in sides}, "down": wood("#base", (0, 0, 16, 13)), "up": {**wood("#top", (0, 0, 16, 13)), "rotation": 180}}}]})
    put(f"assets/{NS}/blockstates/naughty_nice_list.json", {"variants": {f"facing={d}": {"model": b("naughty_nice_list"), **({"y": y} if y else {})} for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    item_def("naughty_nice_list", b("naughty_nice_list"))
    put(f"data/{NS}/loot_table/nice_gift.json", {"type": "minecraft:gift", "random_sequence": x("nice_gift"), "pools": [
        {"rolls": 2, "entries": [ours("candy_cane", 4, 2, 5), ours("gingerbread_man", 3, 1, 3), ours("fruit_mince_pie", 3, 1, 3), item("cookie", 3, 3, 8), ours("marshmallow", 2, 2, 4)]},
        {"rolls": 1, "entries": [*(ours(f"{c}_bauble", 1, 1, 3) for c in ("red", "green", "yellow", "white")), *(ours(f"{c}_rope", 1, 1, 2) for c in ("red", "green", "yellow", "white")), item("snowball", 3, 4, 16)]},
        {"rolls": 1, "entries": [item("emerald", 5, 1, 3), item("gold_ingot", 4, 1, 3), item("iron_ingot", 4, 2, 5), item("experience_bottle", 3, 1, 4), item("diamond", 1)]}]})


# ---------------------------------------------------------------- the witch's house (0.26.0; the houses themselves: build_houses.py)

BANISTER = "candy_cane_banister"
BARS, OVEN, CRUMBS, GUMDROP, NIBBLED = "candy_cane_bars", "witch_oven", "gingerbread_crumbs", "gumdrop", "nibbled_gingerbread"
COLD_ONES = {"freeze": "Freeze", "winter_piglin": "Winter Piglin", "winter_zombie_piglin": "Winter Zombie Piglin", "ice_skeleton": "Ice Skeleton", "gingerbread_man": "Gingerbread Man", "penguin": "Penguin", "seal": "Seal", "sea_lion": "Sea Lion", "walrus": "Walrus", "snow_leopard": "Snow Leopard", "snow_tiger": "Snow Tiger", "yeti": "Yeti"}
ELF_EGG, REINDEER_EGG, GIANT_EGG = "elf_spawn_egg", "reindeer_spawn_egg", "frost_giant_spawn_egg"
# What each food does to Rudolph's nose (owner: different foods and flowers, different colours). Any other gets a colour of its own (Nose.java).
NOSES = {
    "red": [mc("apple"), mc("beetroot"), mc("beetroot_soup"), mc("sweet_berries"), mc("poppy"), mc("red_tulip"), mc("rose_bush")],
    "orange": [mc("carrot"), mc("pumpkin_pie"), x("ham_slice"), mc("orange_tulip")],
    "yellow": [mc("potato"), mc("baked_potato"), mc("bread"), mc("wheat"), mc("hay_block"), mc("glow_berries"), x("glow_candy_cane"), mc("dandelion"), mc("sunflower"), mc("wildflowers")],
    "gold": [mc("golden_carrot"), mc("golden_apple"), mc("enchanted_golden_apple"), mc("golden_dandelion")],
    "green": [mc("dried_kelp"), mc("poisonous_potato"), mc("rotten_flesh"), mc("moss_block"), mc("moss_carpet"), mc("glow_lichen"), x("sour_apple_candy_cane")],
    "blue": [mc("cod"), mc("cooked_cod"), mc("tropical_fish"), mc("cornflower")],
    "purple": [mc("chorus_fruit"), mc("spider_eye"), x("chorus_candy_cane"), x("fruit_mince_pie"), mc("chorus_flower")],
    "pink": [mc("melon_slice"), mc("salmon"), mc("cooked_salmon"), x("watermelon_candy_cane"), mc("pink_tulip"), mc("peony"), mc("pink_petals"), mc("cherry_leaves"), mc("spore_blossom"), mc("cactus_flower")],
    "white": [mc("sugar"), mc("mushroom_stew"), x("marshmallow"), x("pavlova_slice"), mc("white_tulip"), mc("lily_of_the_valley")],
    "brown": [mc("cookie"), x("gingerbread_man"), x("gingerbread_woman"), x("chocolate_cake_slice"), x("turkey_leg"), x("turkey_slice")],
    "candy": [x("candy_cane")],
    "rainbow": [mc("suspicious_stew"), mc("cake"), x("fruit_cake_slice")],
    # Only flowers do these.
    "sky": [mc("blue_orchid")],
    "magenta": [mc("allium"), mc("lilac"), mc("flowering_azalea"), mc("flowering_azalea_leaves")],
    "cyan": [mc("pitcher_plant")],
    "lime": [mc("mangrove_propagule")],
    "silver": [mc("azure_bluet"), mc("oxeye_daisy"), mc("closed_eyeblossom")],
    "black": [mc("wither_rose")],
    "ember": [mc("torchflower"), mc("open_eyeblossom")],
}
# What the people of Santa's village say when you talk to them, by job: two each, and six anyone might say.
FOLK_LINES = {
    "any": ["Merry Christmas! Yes, we say it all year.", "Mind the ice by the pond. I didn't, once.", "Have you tried the cocoa? Have you tried a second cocoa?", "The carol singers are out by the pond at sunset.", "Lost? Everything ends up at the square sooner or later.", "Wear a jumper out there. The cold bites, and so do some of the locals."],
    "santa": ["Ho ho ho! You've come a long way. Warm your boots by the fire.", "I've checked the list twice. You're on the good side of it. Just."],
    "mrs_claus": ["You look half frozen, dear. There's something in the oven.", "He says he's only tasting them. Eleven, so far."],
    "toymaker": ["Two hundred trains today. One of them goes sideways.", "If it squeaks it's finished. If it rattles, it isn't."],
    "wrapper": ["The trick is to hold the ribbon with your third hand.", "Never ask me to wrap a bicycle."],
    "painter": ["Red, then green, then red. I dream in red and green.", "Wet paint! No, that one too."],
    "tester": ["Somebody has to play with them. I don't make the rules.", "Bounced it four hundred times. Still bounces."],
    "librarian": ["Every letter ever sent is up here somewhere. Shh.", "Overdue books come back in stockings, mostly."],
    "tailor": ["Teddy bears, mostly. It's all in the ears.", "Stand still a moment, you've a thread loose."],
    "clerk": ["Another one asking for a horse. There's always one asking for a horse.", "We answer every letter, you know. My hand is killing me."],
    "cook": ["Taste this. Too much nutmeg? No such thing.", "Forty for lunch, and they all want seconds."],
    "stallholder": ["Roll up! Well, walk up. No running, it's icy.", "Two for the price of three. Wait. Other way round."],
    "porter": ["Mind your backs! Mind your fronts!", "This one's ticking. I'm told that's normal."],
    "decorator": ["It needs more lights. It always needs more lights.", "Left a bit. No, the tree. Move the tree."],
    "shopper": ["Only popped out for one thing. That was this morning.", "Don't look in the bag. It might be for you."],
    "visitor": ["We come in every week. Every day, in December.", "Have you seen the size of that tree?"],
    "musician": ["Drums are the worst to tune. Nobody can tell when you've done it.", "Listen. That's a proper jingle, that is."],
    "doctor": ["This bear will make a full recovery.", "One arm, two buttons and a bit of a cuddle. Good as new."],
    "packer": ["Heavy ones at the bottom. You'd think it was obvious.", "They all fit in one sack. Don't ask me how."],
    "miner": ["Coal's for the naughty ones. And the boiler.", "Fewer lumps every year. I like to think it's my speeches."],
    "groom": ["Rudolph will eat anything, even the flowers. You can tell what he had by his nose.", "Polished the runners this morning. Have a look at that shine."],
    "sweeper": ["It snows, I shovel. It snows. I shovel.", "You'd be amazed what falls off a sleigh."],
    "postie": ["Parcel for next door. It's always for next door.", "Neither snow nor more snow."],
    "gatekeeper": ["Evening. Nice or naughty? Only joking. We know already.", "Nothing nasty gets past these walls."],
    "gardener": ["Tulips, in the snow! The trick is to sing to them.", "Red leaves, yellow leaves. I like a bit of colour."],
    "apprentice": ["Watch this! No, wait. Watch this!", "I'm only falling over on purpose."],
    "dancer": ["Over, under, over, under. Don't talk to me, I'll lose count.", "The ribbons plait themselves. We just run round after them."],
    "singer": ["Mi mi mi. Can't talk, saving my voice.", "Fa la la la la. It's harder than it sounds."],
    "confectioner": ["Every stripe is pulled by hand.", "One for the jar, one for me."],
    "cocoa_maker": ["Marshmallow on top? That wasn't really a question.", "Stir it clockwise. Anticlockwise makes it sulk."],
    "glassblower": ["Look, don't touch. All right, touch one.", "It's all puff and patience."],
    "knitter": ["Knit one, purl one, drop one, say a word I shan't repeat.", "The itchier it is, the more it was made with love."],
    "candlemaker": ["Mind the wicks.", "Light one of these in your window and somebody will find you."],
    "star_maker": ["This one's for the top of a tree. They all are.", "Gold's easy. It's the twinkle that takes all day."],
    "baker": ["Fresh out! Mind, they're hot.", "The gingerbread men keep trying to leave."],
    "potter": ["Every mug holds exactly one more marshmallow than it should.", "Plate for the cookies, mug for the cocoa. Santa's particular."],
    "florist": ["Holly, ivy, and a bow the size of your head.", "Hang it on the door and the door cheers up."],
    "clockmaker": ["It's nearly Christmas. It's always nearly Christmas.", "Tick, tock. In that order."],
    "bellfounder": ["Give it a ring. Go on.", "Every sleigh bell in the world started here."],
    "balloonist": ["Stand back, it's nearly full.", "If it hisses, run."],
    "armourer": ["Not everything out there is made of snow and sugar.", "We don't put these ones in stockings."],
    "shopkeeper": ["Everything on the shelf was made on this street.", "Take your time. Have a rummage."],
    "innkeeper": ["There's a bed made up and a fire lit.", "Homesick? Walk into our fire. It only goes one way, mind."],
    "storekeeper": ["Two shelves and a barrel. That's the whole shop.", "If we haven't got it, you don't need it. Or it's out the back."],
    "pathfinder": ["I make compasses that only know one place. It's the only place worth knowing.", "Lost? Lovely. Lost is how you find things."],
    "woodcutter": ["Chop it, stack it, burn it, chop some more.", "Mind your toes."],
}
WITCH_HAT, GB_MAP, WITCH_EGG = "witch_hat", "gingerbread_map", "gingerbread_witch_spawn_egg"
GUMDROP_COLOURS = ("red", "green", "yellow", "purple")


def cuboid(frm, to, texture, faces="north south east west up down", glow=0, **more):
    """A box textured by where it is in the block, so patterns run on from box to box."""
    x0, y0, z0, x1, y1, z1 = *frm, *to
    uv = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0],
          "west": [z0, 16 - y1, z1, 16 - y0], "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    e = {"from": frm, "to": to, "faces": {f: {"texture": texture, "uv": [min(16, max(0, v)) for v in uv[f]]} for f in faces.split()}, **more}
    if glow:
        e["light_emission"] = glow
    return e


def witch_house_assets():
    # The bars: striped canes, drawn as a pane with gaps.
    for part in ("post", "side", "side_alt", "noside", "noside_alt"):
        model(f"{BARS}_{part}", mc(f"block/template_glass_pane_{part}"), {"pane": b(BARS), **({"edge": b("giant_candy_cane")} if "no" not in part else {})})
    w = lambda part: b(f"{BARS}_{part}")
    put(f"assets/{NS}/blockstates/{BARS}.json", {"multipart": [{"apply": variant(w("post"))}] + [
        {"when": {d: "true"}, "apply": variant(w(part), 0, y)} for d, part, y in (("north", "side", 0), ("east", "side", 90), ("south", "side_alt", 0), ("west", "side_alt", 90))]})
    put(f"assets/{NS}/models/item/{BARS}.json", {"parent": mc("item/generated"), "textures": {"layer0": b(BARS)}})
    item_def(BARS, f"{NS}:item/{BARS}")
    # The banister, going up to the north: two balusters and a rail on the slope, on the left or the right (BanisterBlock).
    cane = b("giant_candy_cane")
    for side, x0 in (("left", .5), ("right", 13)):
        part = lambda frm, to, uv, **more: {"from": frm, "to": to, "faces": {f: {"texture": "#cane", "uv": uv.get(f, uv["all"])} for f in ("north", "south", "east", "west", "up", "down") if f not in more.pop("skip", ())}, **more}
        rail = part([x0, 4.4, -3.31], [x0 + 2.5, 6.9, 19.31], {"all": [0, 0, 16, 2.5], "up": [0, 0, 2.5, 16], "down": [0, 0, 2.5, 16], "north": [0, 0, 2.5, 2.5], "south": [0, 0, 2.5, 2.5]},
                    rotation={"origin": [8, 5.65, 8], "axis": "x", "angle": 45})
        posts = [part([x0 + .5, y0, z - .75], [x0 + 2, y1, z + .75], {"all": [n * 4, 16 - (y1 - y0), n * 4 + 1.5, 16], "up": [0, 0, 1.5, 1.5], "down": [0, 0, 1.5, 1.5]}) for n, (z, y0, y1) in enumerate(((12, -8, 1.65), (4, 0, 9.65)))]
        put(f"assets/{NS}/models/block/{BANISTER}_{side}.json", {"parent": mc("block/block"), "ambientocclusion": False, "textures": {"cane": cane, "particle": cane}, "elements": [rail, *posts]})
    put(f"assets/{NS}/blockstates/{BANISTER}.json", {"multipart": [{"when": {"facing": f, "side": f"{side}|both"}, "apply": variant(b(f"{BANISTER}_{side}"), 0, y)} for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)) for side in ("left", "right")]})
    put(f"assets/{NS}/models/item/{BANISTER}.json", {"parent": b(f"{BANISTER}_left"), "display": {"gui": {"rotation": [0, 90, 0], "translation": [0, 2.4, 0], "scale": [.85, .85, .85]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [.3, .3, .3]}, "fixed": {"rotation": [0, 90, 0], "translation": [0, 1, 0], "scale": [.6, .6, .6]}}})
    item_def(BANISTER, f"{NS}:item/{BANISTER}")
    # The oven, drawn facing south: a mouth with a fire in it below, and a domed hood above. The boxes match WitchOvenBlock's shape.
    t = {"particle": b(OVEN), "brick": b(OVEN), "icing": b("icing"), "embers": mc("block/magma"), "fire": mc("block/campfire_fire"), "red": mc("block/red_concrete"),
         "black": mc("block/coal_block")}
    lower = [cuboid([0, 0, 0], [16, 16, 8], "#brick"), cuboid([0, 0, 8], [16, 3, 16], "#brick"), cuboid([0, 3, 8], [3, 16, 16], "#brick"),
             cuboid([13, 3, 8], [16, 16, 16], "#brick"), cuboid([3, 3, 8.01], [13, 16, 8.05], "#black", "south"),
             cuboid([3, 3, 8.2], [13, 4, 14], "#embers", "north south east west up", 15),
             cuboid([3, 13, 14], [5, 16, 16], "#brick"), cuboid([11, 13, 14], [13, 16, 16], "#brick"),
             # icing round the mouth
             cuboid([2.4, 2.6, 15.6], [3.6, 13.4, 16.6], "#icing"), cuboid([12.4, 2.6, 15.6], [13.6, 13.4, 16.6], "#icing"),
             cuboid([2.4, 2.2, 15.6], [13.6, 3.4, 16.6], "#icing"), cuboid([3.4, 12.6, 15.6], [5.6, 13.8, 16.6], "#icing"),
             cuboid([10.4, 12.6, 15.6], [12.6, 13.8, 16.6], "#icing")]
    for z in (9.6, 12):
        lower.append({"from": [3.2, 4, z], "to": [12.8, 13.6, z], "shade": False, "light_emission": 15,
                      "faces": {f: {"texture": "#fire", "uv": [0, 0, 16, 16]} for f in ("north", "south")}})
    upper = [cuboid([0, 0, 0], [16, 9, 16], "#brick"), cuboid([1.5, 9, 0], [14.5, 13, 14.5], "#brick"), cuboid([4, 13, 0], [12, 16, 12], "#brick"),
             cuboid([4.4, -0.4, 15.6], [11.6, 0.8, 16.6], "#icing"),
             cuboid([-0.4, 8.2, -0.01], [16.4, 9.4, 16.5], "#icing"), cuboid([1.1, 12.2, -0.02], [14.9, 13.4, 14.9], "#icing"),
             cuboid([4.5, 3.5, 15.8], [6.5, 5.5, 16.8], "#red"), cuboid([9.5, 3.5, 15.8], [11.5, 5.5, 16.8], "#red"), cuboid([7, 5, 15.8], [9, 7, 16.8], "#icing")]
    put(f"assets/{NS}/models/block/{OVEN}.json", {"parent": mc("block/block"), "textures": t, "elements": lower})
    put(f"assets/{NS}/models/block/{OVEN}_top.json", {"parent": mc("block/block"), "textures": t, "elements": upper})
    put(f"assets/{NS}/blockstates/{OVEN}.json", {"variants": {f"facing={f},half={h}": variant(b(OVEN + ("_top" if h == "upper" else "")), 0, y + 180)
                                                               for f, y in FACING_Y.items() for h in ("lower", "upper")}})
    small = []
    for e, dy in [(e, 0) for e in lower] + [(e, 16) for e in upper]:
        e = json.loads(json.dumps(e))
        for k in ("from", "to"):
            e[k] = [round(4 + e[k][0] / 2, 3), round((e[k][1] + dy) / 2, 3), round(4 + e[k][2] / 2, 3)]
        small.append(e)
    put(f"assets/{NS}/models/item/{OVEN}.json", {"parent": mc("block/block"), "textures": t, "elements": small, "display": {
        "gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]}}})
    item_def(OVEN, f"{NS}:item/{OVEN}")
    # Crumbs: a flat scatter and a few bits standing up. Turned four ways so a trail doesn't repeat.
    bits = [cuboid([bx, 0, bz], [bx + n, n * 0.7, bz + n], "#bit") for bx, bz, n in ((3, 4, 1.4), (9, 3, 1.1), (11, 9, 1.6), (5, 11, 1.2), (7.5, 7, 1.5), (13, 13, 0.9))]
    put(f"assets/{NS}/models/block/{CRUMBS}.json", {"ambientocclusion": False, "textures": {"particle": b(GB), "bit": b(GB), "flat": b(CRUMBS)}, "elements": [
        {"from": [0, 0.2, 0], "to": [16, 0.2, 16], "faces": {f: {"texture": "#flat", "uv": [0, 0, 16, 16]} for f in ("up", "down")}}, *bits]})
    put(f"assets/{NS}/blockstates/{CRUMBS}.json", {"variants": {"": [variant(b(CRUMBS), 0, y) for y in (0, 90, 180, 270)]}})
    put(f"assets/{NS}/models/item/{CRUMBS}.json", {"parent": mc("item/generated"), "textures": {"layer0": b(CRUMBS)}})
    item_def(CRUMBS, f"{NS}:item/{CRUMBS}")
    for c in GUMDROP_COLOURS:
        put(f"assets/{NS}/models/block/{GUMDROP}_{c}.json", {"parent": mc("block/block"), "ambientocclusion": False, "textures": {"particle": "#sweet", "sweet": b(f"{GUMDROP}_{c}")}, "elements": [
            cuboid([4, 0, 4], [12, 4, 12], "#sweet"), cuboid([4.6, 4, 4.6], [11.4, 6, 11.4], "#sweet"), cuboid([5.6, 6, 5.6], [10.4, 7.4, 10.4], "#sweet"), cuboid([6.6, 7.4, 6.6], [9.4, 8, 9.4], "#sweet")]})
    put(f"assets/{NS}/blockstates/{GUMDROP}.json", {"variants": {f"colour={c}": variant(b(f"{GUMDROP}_{c}")) for c in GUMDROP_COLOURS}})
    put(f"assets/{NS}/models/item/{GUMDROP}.json", {"parent": b(f"{GUMDROP}_red"), "display": {
        "gui": {"rotation": [30, 225, 0], "translation": [0, 3.5, 0], "scale": [1.1, 1.1, 1.1]}}})
    item_def(GUMDROP, f"{NS}:item/{GUMDROP}")
    # Bites out of a block. The boxes match NibbledBlock.
    for i, boxes in enumerate(([[0, 0, 0, 16, 10, 16], [0, 10, 0, 16, 16, 6], [0, 10, 6, 7, 16, 16]], [[0, 0, 0, 16, 5, 16], [0, 5, 0, 16, 10, 8], [0, 10, 0, 7, 14, 6]],
                               [[1, 0, 1, 14, 3, 14], [2, 3, 2, 8, 6, 8]]), 1):
        put(f"assets/{NS}/models/block/{NIBBLED}_{i}.json", {"parent": mc("block/block"), "textures": {"particle": b(GB), "all": b(GB)}, "elements": [cuboid(q[:3], q[3:], "#all") for q in boxes]})
    put(f"assets/{NS}/blockstates/{NIBBLED}.json", {"variants": {f"bites={i}": variant(b(f"{NIBBLED}_{i}")) for i in (1, 2, 3)}})
    # The hat: gingerbread felt with an iced brim and a red band. Sized like the Santa hat (see wearables).
    hat = [cuboid([-3.5, 14.2, -3.5], [19.5, 15.4, 19.5], "#felt"), cuboid([0.6, 15.4, 0.6], [15.4, 18.6, 15.4], "#band"), cuboid([1.2, 18.6, 1.2], [14.8, 22.4, 14.8], "#felt"),
           cuboid([3.4, 22.4, 3], [14.2, 26, 13.4], "#felt"), cuboid([6.4, 26, 5], [13.8, 29, 11.6], "#felt"), cuboid([9.4, 28.4, 6.4], [15.4, 30.6, 10.4], "#felt"),
           cuboid([14.4, 27.2, 7], [17, 30, 9.8], "#felt"), cuboid([6, 15, 0.1], [10, 19, 0.7], "#buckle")]
    for a0, a1 in ((-3.9, -2.7), (18.7, 19.9)):
        hat += [cuboid([-3.9, 14, a0], [19.9, 15.8, a1], "#icing"), cuboid([a0, 14, -2.7], [a1, 15.8, 18.7], "#icing")]
    for i in range(6):  # drips
        hat += [cuboid([-3 + 4 * i, 12.6 + i % 2 * 0.8, -3.95], [-1.4 + 4 * i, 14, -2.65], "#icing"), cuboid([-3 + 4 * i, 12.6 + (i + 1) % 2 * 0.8, 18.65], [-1.4 + 4 * i, 14, 19.95], "#icing")]
    put(f"assets/{NS}/models/item/{WITCH_HAT}_worn.json", {"textures": {"particle": b(GB), "felt": b(GB), "icing": b("icing"), "band": b("giant_candy_cane"), "buckle": mc("block/yellow_concrete")}, "elements": hat})
    for name in (WITCH_HAT, GB_MAP, WITCH_EGG, ELF_EGG, REINDEER_EGG, GIANT_EGG, *(k + "_spawn_egg" for k in COLD_ONES), "freeze_rod", "frost_powder", "frost_charge"):
        put(f"assets/{NS}/models/item/{name}.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/{name}"}})
        item_def(name, f"{NS}:item/{name}")
    put(f"assets/{NS}/models/item/ice_shard.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/ice_shard"}})
    put(f"assets/{NS}/items/ice_shard.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/ice_shard"}})
    for n in ("", "_pulling_0", "_pulling_1", "_pulling_2"):
        put(f"assets/{NS}/models/item/crystal_bow{n}.json", {"parent": mc("item/bow"), "textures": {"layer0": f"{NS}:item/crystal_bow{n}"}})
    bow = lambda n: {"type": "minecraft:model", "model": f"{NS}:item/crystal_bow{n}"}
    put(f"assets/{NS}/items/crystal_bow.json", {"model": {"type": "minecraft:condition", "property": "minecraft:using_item", "on_false": bow(""), "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
        "entries": [{"threshold": 0.65, "model": bow("_pulling_1")}, {"threshold": 0.9, "model": bow("_pulling_2")}], "fallback": bow("_pulling_0")}}})
    put(f"assets/{NS}/items/{WITCH_HAT}.json", {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": "head", "model": {"type": "minecraft:model", "model": f"{NS}:item/{WITCH_HAT}_worn"}}],
        "fallback": {"type": "minecraft:model", "model": f"{NS}:item/{WITCH_HAT}"}}})


def ours(name, weight, lo=1, hi=None, extra=None):
    return {**item("", weight, lo, hi, extra), "name": x(name)}


def map_entry(weight=1):
    """As in WitchHouses.mapPool. Nothing at all if there's no house to be found."""
    return ours(GB_MAP, weight, extra={"type": "minecraft:exploration_map", "decoration": x("witch_house"), "destination": f"#{NS}:on_gingerbread_maps", "search_radius": 12})


WITCH_TRIES = 96


def witch_house_data():
    nothing = lambda weight: {"type": "minecraft:empty", "weight": weight}
    few = lambda lo, hi: {"type": "minecraft:uniform", "min": lo, "max": hi}

    def table(name, pools, kind="chest"):
        put(f"data/{NS}/loot_table/{name}.json", {"type": f"minecraft:{kind}", "random_sequence": x(name), "pools": pools})
    icings = [ours(f"{c}_icing", w, 4, 12) for c, w in (("white", 6), ("red", 3), ("green", 3), ("pink", 3), ("yellow", 2), ("light_blue", 2))]
    canes = [ours(c, 3 if i == 0 else 2, 1, 4) for i, c in enumerate(CANDY_CANES)]
    baubles_ = [ours(f"{c}_bauble", 1, 2, 4) for c in ("red", "green", "yellow", "white", "blue", "purple")]
    jumpers = [ours(f"{d}_jumper", 1) for d in JUMPERS]
    table("witch_house", [
        {"rolls": few(3, 5), "entries": [ours(GB, 10, 2, 8), ours("gingerbread_man", 5, 1, 4), ours("gingerbread_woman", 5, 1, 4), ours("gingerbread_dough", 4, 2, 6), ours("marshmallow", 5, 2, 6)]},
        {"rolls": few(2, 4), "entries": icings}, {"rolls": few(1, 3), "entries": canes}, {"rolls": few(1, 2), "entries": baubles_},
        {"rolls": 1, "entries": [nothing(24)] + jumpers + [ours("santa_hat", 2), ours("gold_star", 2), ours("holly_wreath", 4)]},
        {"rolls": 1, "entries": [nothing(4), item("emerald", 4, 1, 4), item("gold_ingot", 3, 1, 4), item("iron_ingot", 4, 2, 5)]}])
    table("witch_cellar", [
        {"rolls": few(2, 3), "entries": [item("diamond", 4, 1, 3), item("emerald", 6, 3, 8), item("gold_ingot", 6, 3, 8), item("experience_bottle", 4, 3, 8),
                                         item("golden_apple", 3), item("ender_pearl", 3, 1, 4), item("golden_carrot", 4, 3, 8)]},
        {"rolls": 1, "entries": jumpers + [ours("radiant_star", 3), ours("diamond_star", 1), ours("emerald_star", 2), ours("amethyst_star", 3), ours("top_hat", 1), ours("bonnet", 1)]},
        {"rolls": few(1, 2), "entries": canes},
        {"rolls": 1, "condition": {"type": "minecraft:random_chance", "chance": 0.35}, "entries": [map_entry()]},
        {"rolls": 1, "entries": [nothing(9), {"type": "minecraft:item", "name": mc("book"), "weight": 1, "modifier": {"type": "minecraft:set_enchantments", "enchantments": {x(ENCH): 1}}}]}])
    table(GB_MAP, [{"rolls": 1, "entries": [map_entry()]}])
    table("hansel_and_gretel", [
        {"rolls": 1, "entries": [item("emerald", 6, 4, 9), item("gold_nugget", 4, 9, 27), item("diamond", 2, 1, 2), item("golden_apple", 2)]},
        {"rolls": 1, "entries": [ours("gingerbread_man", 1, 2, 4), ours("gingerbread_woman", 1, 2, 4)]}], "gift")
    table("witch_baked", [
        {"rolls": 1, "entries": [ours(WITCH_HAT, 1)]},
        {"rolls": 1, "entries": [ours("gingerbread_woman", 1, 4, 8)]},
        {"rolls": 1, "entries": [nothing(1), ours("gingerbread_jumper", 1)]},
        {"rolls": 2, "entries": [item("emerald", 3, 2, 6), item("diamond", 1, 1, 2), item("experience_bottle", 2, 3, 6)]}], "gift")
    more = {"type": "minecraft:enchanted_count_increase", "count": few(0, 1), "enchantment": "minecraft:looting"}
    table("entities/frost_giant", [
        {"rolls": 1, "entries": [item("packed_ice", 2, 2, 5, more), item("blue_ice", 1, 1, 2, more)]}, {"rolls": 1, "entries": [item("leather", 1, 2, 5, more)]},
        {"rolls": 1, "entries": [item("bone", 1, 1, 4, more)]}, {"rolls": 1, "entries": [nothing(3), item("diamond", 1)]}], "entity")
    beaten = {"type": "minecraft:killed_by_player"}
    now_and_then = lambda chance, each: [beaten, {"type": "minecraft:random_chance_with_enchanted_bonus", "enchanted_chance": {"type": "minecraft:linear", "base": chance + each, "per_level_above_first": each}, "enchantment": "minecraft:looting", "unenchanted_chance": chance}]
    rare = lambda chance, each, entry: {"condition": {"type": "minecraft:all_of", "terms": now_and_then(chance, each)}, "rolls": 1, "entries": [entry]}
    table("entities/freeze", [{"condition": beaten, "rolls": 1, "entries": [ours("freeze_rod", 1, 0, 1, more)]}, {"rolls": 1, "entries": [item("snowball", 1, 0, 3, more)]}], "entity")
    table("entities/winter_piglin", [{"rolls": 1, "entries": [item("leather", 2, 0, 1, more), item("porkchop", 2, 0, 2, more), item("arrow", 1, 0, 3, more)]}, rare(.05, .02, item("diamond", 1))], "entity")
    table("entities/winter_zombie_piglin", [{"rolls": 1, "entries": [item("rotten_flesh", 1, 0, 1, more)]}, {"rolls": 1, "entries": [item("iron_nugget", 2, 0, 3, more), item("ice", 1, 0, 1, more)]}, rare(.025, .01, item("diamond", 1))], "entity")
    table("entities/penguin", [{"rolls": 1, "entries": [item("feather", 1, 0, 2, more)]}, {"rolls": 1, "entries": [item("cod", 1, 0, 1, more)]}], "entity")
    for who, hide in (("seal", 1), ("sea_lion", 2), ("walrus", 4)):
        table(f"entities/{who}", [{"rolls": 1, "entries": [item("leather", 1, 0, hide, more)]}, {"rolls": 1, "entries": [item("cod", 2, 0, 2, more), item("salmon", 1, 0, 2, more)]}] + ([{"rolls": 1, "entries": [item("bone", 1, 0, 2, more)]}] if who == "walrus" else []), "entity")
    table("entities/snow_leopard", [{"rolls": 1, "entries": [item("rabbit_hide", 1, 0, 2, more)]}], "entity")
    table("entities/snow_tiger", [{"rolls": 1, "entries": [item("leather", 1, 1, 3, more)]}, {"rolls": 1, "entries": [item("bone", 1, 0, 2, more)]}], "entity")
    table("entities/yeti", [{"rolls": 1, "entries": [item("leather", 1, 3, 6, more)]}, {"rolls": 1, "entries": [item("bone", 1, 2, 5, more)]}, {"rolls": 1, "entries": [item("diamond", 1, 2, 4, more)]}], "entity")
    table("entities/gingerbread_man", [{"rolls": 1, "entries": [ours("gingerbread", 1, 0, 2, more)]}, {"rolls": 1, "entries": [ours(GUMDROP, 1, 0, 2, more)]},
        {"rolls": 1, "entries": [nothing(2), *(ours(c + "_icing", 1) for c in ("white", "red", "green", "pink"))]}], "entity")
    slow = ours("", 1, 0, 1, more); slow["name"] = mc("tipped_arrow"); slow["modifier"] = (slow["modifier"] if isinstance(slow.get("modifier"), list) else [slow["modifier"]]) + [{"type": "minecraft:set_potion", "id": "minecraft:slowness"}]
    table("entities/ice_skeleton", [{"rolls": 1, "entries": [item("arrow", 1, 0, 2, more)]}, {"rolls": 1, "entries": [item("bone", 1, 0, 2, more)]}, {"condition": beaten, "rolls": 1, "entries": [slow]}], "entity")
    # What a winter piglin gives for a diamond (proposed): one thing, and never another diamond.
    table("gameplay/winter_piglin_swaps", [{"rolls": 1, "entries": [
        item("emerald", 10, 2, 5), item("gold_ingot", 10, 4, 9), item("iron_ingot", 12, 6, 14), item("blue_ice", 12, 4, 12), item("ender_pearl", 9, 2, 5), item("experience_bottle", 9, 4, 9), item("golden_carrot", 8, 4, 10),
        item("amethyst_shard", 8, 6, 16), item("spectral_arrow", 8, 8, 20), item("leather", 8, 4, 10), ours("frost_charge", 12, 6, 16), ours("freeze_rod", 5, 1, 2), ours("hot_chocolate", 6),
        item("golden_apple", 4, 1, 2), item("name_tag", 4), item("echo_shard", 2, 1, 2), item("totem_of_undying", 1)]}], "barter")
    # A giant's small change (proposed): worth climbing for.
    table("chests/giants_hall", [
        {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 5}, "entries": [item("gold_ingot", 5, 4, 12), item("iron_ingot", 6, 6, 16), item("emerald", 5, 3, 10), item("diamond", 3, 1, 4), item("amethyst_shard", 2, 4, 10)]},
        {"rolls": 2, "entries": [item("iron_block", 2, 1, 2), item("gold_block", 2), item("golden_apple", 3, 1, 2), item("saddle", 2), item("experience_bottle", 4, 4, 12), item("diamond_horse_armor", 1), item("blue_ice", 3, 4, 10)]},
        {"rolls": 1, "entries": [nothing(4), item("enchanted_golden_apple", 1), item("diamond_block", 1)]}])
    table("chests/giants_larder", [
        {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 5}, "entries": [item("cooked_salmon", 4, 4, 12), item("cod", 3, 6, 16), item("cooked_mutton", 3, 4, 10), item("sweet_berries", 4, 8, 20), item("honey_bottle", 2, 2, 5), ours("hot_chocolate", 2)]},
        {"rolls": 1, "entries": [item("leather", 3, 4, 12), item("string", 2, 4, 10), item("bone", 2, 4, 12), item("charcoal", 2, 6, 16)]}])
    # The frozen castles (proposed): what the garrison lives on, what's kept in the hall, and the one good chest at the top of the keep.
    span = lambda lo, hi: {"type": "minecraft:uniform", "min": lo, "max": hi}
    table("chests/castle_stores", [
        {"rolls": span(3, 6), "entries": [item("cooked_porkchop", 5, 2, 6), item("baked_potato", 4, 3, 8), item("sweet_berries", 3, 4, 12), item("arrow", 5, 6, 20), item("leather", 3, 2, 6), item("iron_ingot", 4, 2, 7), item("coal", 3, 4, 12), ours("frost_charge", 4, 3, 8), item("packed_ice", 3, 4, 12), ours("frost_powder", 2, 1, 3)]},
        {"rolls": 1, "entries": [nothing(5), item("crossbow", 2), item("iron_axe", 2), item("iron_sword", 2), item("shield", 2), item("iron_chestplate", 1), item("spectral_arrow", 2, 4, 12)]}])
    table("chests/castle_hall", [
        {"rolls": span(3, 5), "entries": [item("diamond", 5, 1, 3), item("emerald", 5, 3, 8), item("iron_ingot", 5, 5, 12), item("gold_ingot", 4, 3, 9), item("blue_ice", 3, 4, 10), ours("freeze_rod", 3, 1, 2), item("golden_carrot", 3, 4, 10)]},
        {"rolls": 1, "entries": [nothing(2), item("golden_apple", 3, 1, 2), item("experience_bottle", 3, 5, 14), item("name_tag", 2), item("ender_pearl", 2, 2, 6)]}])
    spells = lambda lo, hi: {"type": "minecraft:enchant_with_levels", "levels": span(lo, hi), "options": "#minecraft:on_random_loot"}
    table("chests/castle_treasury", [
        {"rolls": 1, "entries": [item(n, w, extra=spells(25, 36)) for n, w in (("diamond_sword", 3), ("diamond_axe", 2), ("diamond_chestplate", 2), ("diamond_helmet", 2), ("diamond_boots", 2), ("diamond_leggings", 2), ("diamond_pickaxe", 3), ("crossbow", 2), ("book", 4))]},
        {"rolls": span(4, 6), "entries": [item("diamond", 6, 3, 7), item("emerald", 4, 6, 16), item("gold_block", 2, 1, 3), item("iron_block", 3, 1, 4), ours("freeze_rod", 5, 2, 4), item("experience_bottle", 4, 8, 20), item("echo_shard", 2, 1, 3)]},
        {"rolls": 1, "entries": [nothing(3), item("enchanted_golden_apple", 2), item("totem_of_undying", 2), item("diamond_block", 2), item("heart_of_the_sea", 1)]}])
    # The yeti's hoard (proposed), three chests of it: whatever shines, and whatever it's carried off.
    table("chests/yeti_hoard", [
        {"rolls": span(4, 7), "entries": [item("gold_ingot", 5, 3, 10), item("iron_ingot", 5, 4, 12), item("emerald", 5, 3, 9), item("diamond", 4, 1, 4), item("gold_nugget", 3, 8, 24), item("amethyst_shard", 3, 4, 12), ours("freeze_rod", 2, 1, 2), item("leather", 3, 3, 8), item("bone", 3, 3, 9)]},
        {"rolls": span(1, 3), "entries": [item("spyglass", 2), item("clock", 2), item("compass", 2), item("saddle", 2), item("lead", 2, 1, 3), item("name_tag", 3), item("goat_horn", 2), item("experience_bottle", 3, 5, 14), item("golden_apple", 3, 1, 2)]},
        {"rolls": 1, "entries": [nothing(4), item("book", 3, extra=spells(25, 36)), item("diamond_axe", 2, extra=spells(25, 36)), item("totem_of_undying", 1), item("diamond_block", 1), item("enchanted_golden_apple", 1)]}])
    table("entities/reindeer", [{"rolls": 1, "entries": [item("leather", 1, 0, 2, more)]}], "entity")
    table("entities/gingerbread_witch", [
        {"rolls": 1, "entries": [ours(GB, 1, 1, 3, more)]}, {"rolls": 1, "entries": [ours("white_icing", 1, 0, 4, more), ours("pink_icing", 1, 0, 4, more), ours("red_icing", 1, 0, 4, more)]},
        {"rolls": 1, "entries": [nothing(1), item("sugar", 1, 1, 3, more), item("glowstone_dust", 1, 1, 2, more)]}], "entity")
    for n in (BARS, GUMDROP, CRUMBS):
        drop_self(n)
    loot(BANISTER, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(BANISTER), "modifier": {"type": "minecraft:set_count", "count": 2,
        "condition": {"type": "minecraft:match_block", "blocks": x(BANISTER), "state": {"side": "both"}}}}]}])
    loot(OVEN, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(OVEN),
        "condition": {"type": "minecraft:match_block", "blocks": x(OVEN), "state": {"half": "lower"}}}]}])
    loot(NIBBLED, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(CRUMBS)}]}])
    # Proposed recipes. The hat and the oven's owner have to be found.
    shaped(BARS, "building", None, ["CCC", "CCC"], {"C": x("candy_cane")}, 16)
    shaped(BANISTER, "building", None, ["  C", " CB", "CBB"], {"C": x("candy_cane"), "B": x(BARS)}, 8)
    shaped(OVEN, "misc", None, ["III", "GFG", "GGG"], {"I": x("white_icing"), "G": x(GB_BLOCK), "F": mc("furnace")})
    recipe(CRUMBS, {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [x(GB)], "result": {"count": 4, "id": x(CRUMBS)}})
    recipe(GUMDROP, {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [mc("sugar"), mc("sugar"), mc("sweet_berries")], "result": {"count": 4, "id": x(GUMDROP)}})
    # Where it is, and what leads there.
    tag("worldgen/biome", NS, "has_structure/witch_house", [mc("snowy_plains"), mc("snowy_taiga")])
    tag("worldgen/structure", NS, "on_gingerbread_maps", [x("witch_house")])
    put(f"data/{NS}/worldgen/structure/witch_house.json", {"type": x("witch_house"), "biomes": f"#{NS}:has_structure/witch_house", "spawn_overrides": {}, "step": "surface_structures"})
    # Always 16 to 24 chunks from a village: NearVillagePlacement. Each village has WITCH_TRIES places to look for level, dry ground out of
    # sight, and gets two houses at most. The trail from the village is in two sections, as a structure can't build further than 8 chunks out.
    sets = [f"witch_houses{f'_{turn + 1}' if turn else ''}" for turn in range(WITCH_TRIES)]
    for turn, name in enumerate(sets):
        put(f"data/{NS}/worldgen/structure_set/{name}.json", {
            "placement": {"type": x("near_village"), "salt": 25122026, "villages": "minecraft:villages", "nearest": 16, "furthest": 24, "turn": turn},
            "structures": [{"structure": x("witch_house"), "weight": 1}]})
    put(f"data/{NS}/worldgen/structure/yeti_cave.json", {"type": x("yeti_cave"), "biomes": x("ice_mountains"), "spawn_overrides": {}, "step": "top_layer_modification"})
    put(f"data/{NS}/worldgen/structure_set/yeti_caves.json", {"placement": {"type": "minecraft:random_spread", "salt": 7150931, "spacing": 16, "separation": 7}, "structures": [{"structure": x("yeti_cave"), "weight": 1}]})
    put(f"data/{NS}/worldgen/structure/witch_trail.json", {"type": x("witch_trail"), "biomes": "#minecraft:is_overworld", "spawn_overrides": {}, "step": "surface_structures"})
    put(f"data/{NS}/worldgen/structure_set/witch_trails.json", {"placement": {"type": x("witch_trail"), "houses": [x(s) for s in sets]},
                                                               "structures": [{"structure": x("witch_trail"), "weight": 1}]})
    for t_ in ("clonable_maps", "extendable_maps"):
        tag("item", "minecraft", t_, [x(GB_MAP)])
    trade = "cartographer/3/emerald_and_compass_gingerbread_map"
    put(f"data/{NS}/villager_trade/{trade}.json", {
        "additional_wants": {"id": mc("compass")}, "wants": {"id": mc("emerald"), "count": 12}, "gives": {"id": x(GB_MAP)},
        "given_item_modifier": [map_entry()["modifier"], {"type": "minecraft:filtered", "item_filter": {"predicates": {"minecraft:map_id": {}}}, "on_fail": {"type": "minecraft:discard"}}],
        "max_uses": 12, "reputation_discount": 0.2, "xp": 10,
        "merchant_predicate": {"type": "minecraft:entity_properties", "entity": "this", "predicate": {"minecraft:predicates": {"minecraft:villager/variant": [mc("snow"), mc("taiga")]}}}})
    tag("villager_trade", "minecraft", "cartographer/level_3", [x(trade)])


# ---------------------------------------------------------------- Frostheim (FROSTHEIM.md)

YULE_LOG = "yule_log"

ORES = [mc(n) for n in ("ore_dirt ore_gravel ore_granite_upper ore_granite_lower ore_diorite_upper ore_diorite_lower ore_andesite_upper "
                        "ore_andesite_lower ore_tuff ore_coal_upper ore_coal_lower ore_iron_upper ore_iron_middle ore_iron_small ore_gold ore_gold_lower "
                        "ore_redstone ore_redstone_lower ore_diamond ore_diamond_medium ore_diamond_large ore_diamond_buried ore_lapis ore_lapis_buried "
                        "ore_copper underwater_magma disk_clay disk_gravel").split()]

# name -> its own features by step (4: what stands on the surface, 9: plants), the animals, its sky and water, and anything else.
# Every biome lists shared features in the same order: the game refuses to load a world where two disagree.
POLE_BIOMES = {
    "ice_fields": {"surface": [x("pole_pond"), x("pole_arch"), x("pole_ridge"), x("pole_dune"), mc("ice_spike"), mc("ice_patch")], "plants": [x("pole_ice_boulder"), x("pole_snow_drift"), mc("patch_berry_rare"), x("trees_pole_spruce")],
                   "animals": [(x("reindeer"), 2, 2, 4), (x("penguin"), 4, 3, 6), (x("seal"), 3, 2, 4), ("polar_bear", 6, 1, 2), ("rabbit", 6, 2, 3), ("fox", 5, 1, 3)], "herds": 0.15},
    "tundra": {"surface": [x("pole_open_pond"), x("pole_crag_small")],
               "plants": [x("pole_boulder"), x("trees_dwarf_spruce"), x("pole_fallen_spruce"), mc("patch_red_shrub"), mc("patch_grass_taiga_2"), x("pole_lichen"),
                          x("pole_heath"), x("pole_poppies"), mc("patch_berry_common")], "snow": False,
               "animals": [(x("reindeer"), 20, 3, 6), (x("snow_tiger"), 1, 1, 1), ("fox", 6, 2, 4), ("rabbit", 8, 2, 3), ("polar_bear", 1, 1, 2)], "herds": 0.14, "grass": "#9a8f55"},
    "candy_forest": {"surface": [], "plants": [x("trees_candy_cane"), x("trees_gingerbread"), x("pole_gumdrops")], "animals": [("rabbit", 6, 2, 3)],
                     "sky": "#f2b8d8", "fog": "#ffe3f0", "water": "#6b3a1e"},
    "snowy_pine_forest": {"surface": [], "plants": [x("trees_pole_radiata"), mc("trees_taiga"), mc("patch_berry_common")],
                          "animals": [(x("reindeer"), 9, 2, 4), (x("snow_leopard"), 2, 1, 2), (x("snow_tiger"), 1, 1, 2), ("fox", 8, 2, 4), ("rabbit", 6, 2, 3)], "herds": 0.08},
    "frozen_sea": {"icebergs": [mc("iceberg_packed"), mc("iceberg_blue")], "surface": [mc("blue_ice")], "plants": [], "modifier": "frozen",
                   "animals": [("polar_bear", 2, 1, 2), (x("penguin"), 8, 3, 6), (x("seal"), 8, 2, 5), (x("sea_lion"), 5, 2, 4), (x("walrus"), 3, 2, 3)], "herds": 0.2, "water": "#3938c9"},
    "ice_mountains": {"surface": [x("pole_crag"), x("pole_serac"), x("pole_fall"), x("pole_dune")], "plants": [x("trees_dwarf_spruce_rare")], "animals": [("goat", 5, 1, 3), (x("snow_leopard"), 2, 1, 2)]},
}


# Who else is about in the open: winter piglins out hunting after dark, and their dead at any hour (proposed).
COLD_COMPANY = {"ice_fields": [(x("winter_piglin"), 18, 2, 3), (x("winter_zombie_piglin"), 12, 2, 4)], "ice_mountains": [(x("winter_piglin"), 24, 2, 3), (x("winter_zombie_piglin"), 10, 2, 3)],
                "tundra": [(x("winter_zombie_piglin"), 12, 2, 4)], "candy_forest": [(x("gingerbread_man"), 200, 1, 3)]}


def pole_biome(name, b_):
    def spawns(kinds):
        return [{"type": kind if ":" in kind else mc(kind), "weight": w, "count": lo if lo == hi else {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}}
                for kind, w, lo, hi in kinds]
    # No creepers or endermen (proposed). The ice skeleton has the stray's place.
    mobs = {"creature": spawns(b_["animals"]), "monster": spawns(COLD_COMPANY.get(name, []) + [(x("ice_skeleton"), 80, 2, 4), ("skeleton", 30, 1, 3), ("zombie", 30, 1, 3), ("spider", 30, 1, 3)]),
            "ambient": spawns([("bat", 10, 8, 8)]), "underground_water_creature": spawns([("glow_squid", 10, 4, 6)])}
    if name == "frozen_sea":
        mobs["water_creature"] = spawns([("squid", 1, 1, 4)])
        mobs["water_ambient"] = spawns([("salmon", 15, 1, 5), ("cod", 10, 2, 5)])
    attributes = {mc("gameplay/natural_mob_spawns"): {"argument": {"spawn_costs": {}, "spawns_by_category": mobs}, "modifier": "overlay"},
                  mc("gameplay/creature_world_gen_spawn_probability"): b_.get("herds", 0.07), mc("visual/sky_color"): b_.get("sky", "#8fb4ff")}
    if "fog" in b_:
        attributes[mc("visual/fog_color")] = b_["fog"]
    effects = {"water_color": b_.get("water", "#3d57d6")}
    if "grass" in b_:
        effects["grass_color"] = b_["grass"]
    out = {"attributes": attributes, "carvers": [mc("cave"), mc("cave_extra_underground"), mc("canyon")], "downfall": 0.4, "effects": effects,
           "has_precipitation": b_.get("rain", True), "temperature": 0.0,
           "features": [[], [mc("lake_lava_underground")], b_.get("icebergs", []) + [mc("amethyst_geode")], [mc("monster_room"), mc("monster_room_deep")],
                        b_["surface"], [], ORES, [], [mc("spring_water"), mc("spring_lava")], [mc("glow_lichen")] + b_["plants"],
                        [mc("freeze_top_layer")] if b_.get("snow", True) else []]}
    if "modifier" in b_:
        out["temperature_modifier"] = b_["modifier"]
    put(f"data/{NS}/worldgen/biome/{name}.json", out)


POLE_COAST = -0.455  # continentalness where the sea stops; the Overworld's is about -0.19


def pole_terrain():
    """The Overworld's terrain with its shallow seas raised into low, rolling land, so only the deep ocean is left as sea (2026-12-30).
    Heights here are the game's: a surface at 128 * (1 + offset), so sea level (63) is about -0.51."""
    over, ours_ = lambda n: mc("overworld/" + n), lambda n: x("frostheim/" + n)
    op = lambda t: lambda a, b_: {"type": mc(t), "left": a, "right": b_}
    add, mul, sub, div, low, high = (op(t) for t in ("add", "mul", "sub", "div", "min", "max"))
    noise = lambda n, xz, y: {"type": mc("noise"), "noise": mc(n), "xz_scale": xz, "y_scale": y}
    clamp = lambda v, lo, hi: {"type": mc("clamp"), "input": v, "min": lo, "max": hi}
    lerp = lambda alpha, a, b_: {"type": mc("lerp"), "alpha": alpha, "first": a, "second": b_}
    slope = lambda y0, v0, y1, v1: {"type": mc("gradient"), "axis": "y", "from_coordinate": y0, "from_value": v0, "to_coordinate": y1, "to_value": v1}
    pick = lambda v, top, inside, outside: {"type": mc("range_choice"), "input": v, "min_inclusive": -1000000.0, "max_exclusive": top,
                                            "when_in_range": inside, "when_out_of_range": outside}
    ends = lambda v: lerp(slope(-64, 0.0, -40, 1.0), 0.1171875, lerp(slope(240, 1.0, 256, 0.0), -0.078125, v))  # solid at the bottom, air at the top
    fn = lambda n, f: put(f"data/{NS}/worldgen/density_function/frostheim/{n}.json", f)
    point = lambda at, v: {"location": at, "value": v, "derivative": 0.0}
    plain = {"type": mc("spline"), "spline": {"coordinate": over("continents"), "points": [
        point(-0.51, -0.75), point(-0.42, -0.468), point(-0.2, -0.455), point(0.0, -0.47), point(0.12, -0.75)]}}
    # The game's own ridges give it low hills, and winding frozen rivers where they dip.
    fn("offset", {"type": mc("cache"), "input": high(over("offset"), add(plain, mul(over("ridges_folded"), 0.05)))})
    fn("depth", add(slope(-64, 1.5, 320, -1.5), ours_("offset")))
    jagged = {"type": mc("cache"), "input": mul(over("jaggedness"), {"type": mc("half_negative"), "input": noise("jagged", 1500.0, 0.0)})}
    fn("sloped_cheese", {"type": mc("cache"), "input": add(mul({"type": mc("quarter_negative"), "input": mul(add(ours_("depth"), jagged), over("factor"))}, 4.0),
                                                           over("base_3d_noise"))})
    cheese, cave = ours_("sloped_cheese"), lambda n: over("caves/" + n)
    rooms = add(mul({"type": mc("square"), "input": noise("cave_layer", 1.0, 8.0)}, 4.0),
                add(clamp(add(noise("cave_cheese", 1.0, 2 / 3), 0.27), -1.0, 1.0), clamp(add(mul(cheese, -0.64), 1.5), 0.0, 0.5)))
    underground = high(low(low(rooms, cave("entrances")), add(cave("spaghetti_2d"), cave("spaghetti_roughness_function"))),
                       pick(cave("pillars"), 0.03, -1000000.0, cave("pillars")))
    solid = {"type": mc("blend_density"), "input": ends(pick(cheese, 1.5625, low(cheese, mul(cave("entrances"), 5.0)), underground))}
    fn("final_density", add(low({"type": mc("squeeze"), "input": {"type": mc("interpolated"), "cell_size_xz": 4, "cell_size_y": 8, "input": mul(solid, 0.64)}},
                                cave("noodle")), {"type": mc("beardifier")}))
    rough = mul({"type": mc("quarter_negative"), "input": mul(ours_("depth"), over("factor"))}, 4.0)
    fn("preliminary_surface_level", {"type": mc("find_top_surface"), "cell_height": 8, "lower_bound": -64,
        "density": add(ends(clamp(add(rough, -0.703125), -64.0, 64.0)), -0.390625),
        "upper_bound": clamp(add(mul(sub(div(0.2734375, over("factor")), ours_("offset")), -128.0), 128.0), -40.0, 320.0)})
    fn("chunk_surface_level", {"type": mc("interpolated"), "cell_size_xz": 16, "cell_size_y": 1, "input": ours_("preliminary_surface_level")})


def pole_climate():
    """Where each biome goes. Sea and mountains follow the terrain (see pole_terrain); the rest go by our own two maps."""
    every = [-2.0, 2.0]
    land = [[[POLE_COAST, 0.03], every], [[0.03, 2.0], [-0.22, 2.0]]]
    places = [("frozen_sea", every, every, [-2.0, POLE_COAST], every), ("ice_mountains", every, every, [0.03, 2.0], [-2.0, -0.22])]
    for name, warm, wet in (("ice_fields", [-2.0, -0.05], every), ("snowy_pine_forest", [-0.05, 2.0], [0.08, 2.0]), ("tundra", [-0.05, 0.16], [-2.0, 0.08]),
                            ("tundra", [0.16, 2.0], [-0.06, 0.08]), ("candy_forest", [0.16, 2.0], [-2.0, -0.06])):
        places += [(name, warm, wet, far, flat) for far, flat in land]
    return [{"biome": x(n), "parameters": {"temperature": t, "humidity": h, "continentalness": c, "erosion": e, "depth": 0.0, "weirdness": every, "offset": 0.0}}
            for n, t, h, c, e in places]


def pole_ground():
    """What the top block of each biome is; everything else is as in the Overworld."""
    def when(cond, then):
        return {"type": "minecraft:condition", "if_true": cond, "then_run": then}

    def block(name):
        return {"type": "minecraft:block", "result_state": mc(name)}

    def noise(lo, hi, name="surface"):
        return {"type": "minecraft:noise_threshold", "noise": mc(name), "min_threshold": lo, "max_threshold": hi}

    def seq(*rules):
        return {"type": "minecraft:sequence", "sequence": list(rules)}

    def biome(name, rule):
        return when({"type": "minecraft:biome", "biome_is": x(name)}, rule)
    # A narrow band of a noise draws rings round its hills: for patches, leave the top end open.
    top = seq(biome("ice_fields", seq(when(noise(0.0, 0.05, "packed_ice"), block("packed_ice")),
                                      when(noise(-0.25, 0.25), block("grass_block")), block("snow_block"))),
              biome("candy_forest", block("snow_block")),
              biome("ice_mountains", mc("overworld/biome_surface/frozen_peaks")),
              biome("tundra", seq(when(noise(-0.12, 0.0), block("snow_block")), when(noise(0.35, 9.0, "patch"), block("coarse_dirt")),
                                  when(noise(0.45, 0.6), block("moss_block")), when(noise(-0.6, -0.45), block("snow_block")), block("grass_block"))))
    put(f"data/{NS}/worldgen/material_rule/frostheim.json", seq(
        mc("bedrock_floor"), mc("overworld/copper_ore_vein"), mc("overworld/iron_ore_vein"),
        when({"type": "minecraft:above_preliminary_surface"}, seq(when(mc("on_floor"), when(mc("not_underwater"), top)),
                                                              # No brown edges where snowy land steps down.
                                                              when(mc("under_floor"), when(mc("not_underwater"), seq(biome("ice_fields", block("snow_block")), biome("ice_mountains", block("stone"))))),
                                                              mc("overworld/surface"))),
        mc("overworld/underground")))


def frostheim():
    # The world.
    put(f"data/{NS}/dimension_type/frostheim.json", {
        "ambient_light": 0.0, "coordinate_scale": 16.0, "default_clock": mc("overworld"), "has_ceiling": False, "has_ender_dragon_fight": False,
        "has_skylight": True, "height": 384, "min_y": -64, "logical_height": 384, "infiniburn": "#minecraft:infiniburn_overworld",
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": {"type": "minecraft:uniform", "min_inclusive": 0, "max_inclusive": 7},
        "timelines": "#minecraft:in_overworld", "attributes": {
            mc("audio/ambient_sounds"): {"mood": {"block_search_extent": 8, "offset": 2.0, "sound": mc("ambient.cave"), "tick_delay": 6000}},
            mc("audio/background_music"): {"default": {"min_delay": 12000, "max_delay": 24000, "sound": mc("music.game")}},
            mc("gameplay/bed_rule"): {"can_set_spawn": "always", "can_sleep": "when_dark", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            mc("gameplay/respawn_anchor_works"): False, mc("visual/ambient_light_color"): "#0a0a0a", mc("visual/cloud_color"): "#ccffffff",
            mc("visual/cloud_height"): 192.33, mc("visual/fog_color"): "#dcebff", mc("visual/sky_color"): "#8fb4ff"}})
    put(f"data/{NS}/dimension/frostheim.json", {"type": x("frostheim"), "generator": {
        "type": "minecraft:noise", "settings": x("frostheim"), "biome_source": {"type": "minecraft:multi_noise", "biomes": pole_climate()}}})
    for ours_, theirs in (("temperature", "temperature"), ("vegetation", "vegetation")):  # finer than the Overworld's 0.25, so biomes are about 60% as wide
        put(f"data/{NS}/worldgen/density_function/frostheim/{ours_}.json", {
            "type": "minecraft:noise", "noise": mc(theirs), "shift_x": mc("shift_x"), "shift_z": mc("shift_z"), "xz_scale": 0.4, "y_scale": 0.0})
    pole_terrain()
    over = lambda n: mc("overworld/" + n)
    noise = lambda n, y: {"type": "minecraft:noise", "noise": mc(n), "xz_scale": 1.0, "y_scale": y}
    sub = lambda a, c: {"type": "minecraft:sub", "left": a, "right": c}
    put(f"data/{NS}/worldgen/noise_settings/frostheim.json", {
        "default_block": mc("stone"), "default_fluid": mc("water"), "disable_mob_generation": False, "legacy_random_source": False, "sea_level": 63,
        "material_rule": x("frostheim"), "noise": {"min_y": -64, "height": 384}, "spawn_target": [], "debug_functions": [],
        "noise_router": {**{k: over(k) for k in ("continents", "erosion", "ridges")},
                         **{k: x("frostheim/" + k) for k in ("chunk_surface_level", "depth", "final_density")},
                         "temperature": x("frostheim/temperature"), "vegetation": x("frostheim/vegetation")},
        "aquifers": {"barrier": noise("aquifer_barrier", 0.5), "fluid_level_floodedness": noise("aquifer_fluid_level_floodedness", 0.67),
                     "fluid_level_spread": noise("aquifer_fluid_level_spread", 0.7142857142857143), "lava": noise("aquifer_lava", 1.0),
                     "surface_level": x("frostheim/preliminary_surface_level"),
                     "exclusion": {"type": "minecraft:min", "left": sub(-0.225, over("erosion")),
                                   "right": {"type": "minecraft:max", "left": sub(x("frostheim/depth"), 0.9), "right": 0.0}}}})
    pole_ground()
    for name, b_ in POLE_BIOMES.items():
        pole_biome(name, b_)

    # What grows there.
    def placed(name, feature, *how):
        put(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": feature, "placement": [
            *how, {"type": "minecraft:in_square"}, {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
            {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"}, {"type": "minecraft:biome"}]})
    count = lambda n: {"type": "minecraft:count", "count": n}
    for tree in ("candy_cane", "gingerbread"):
        put(f"data/{NS}/worldgen/feature/{tree}_tree.json", {"type": x(f"{tree}_tree")})
    placed("trees_candy_cane", x("candy_cane_tree"), count(4))
    placed("trees_gingerbread", x("gingerbread_tree"), count(3))
    placed("trees_pole_radiata", x(f"{W}_pine"), count(3))
    placed("trees_pole_spruce", mc("trees_snowy"), {"type": "minecraft:rarity_filter", "chance": 2})
    on_snow = {"type": "minecraft:matching_blocks", "blocks": [mc("snow_block"), mc("grass_block")]}
    for heap, of, how in (("ice_boulder", "packed_ice", {"type": "minecraft:rarity_filter", "chance": 5}), ("snow_drift", "snow_block", {"type": "minecraft:rarity_filter", "chance": 2})):
        put(f"data/{NS}/worldgen/feature/pole_{heap}.json", {"type": "minecraft:block_blob", "can_place_on": on_snow, "state": mc(of)})
        placed(f"pole_{heap}", x(f"pole_{heap}"), how)
    # The shapes in Scenery.java.
    rare = lambda n: {"type": "minecraft:rarity_filter", "chance": n}
    state = lambda n: {"id": mc(n)}
    crag = lambda rock, streak, lo, hi: {"rock": state(rock), "streak": state(streak), "low": lo, "high": hi}
    for name, kind, how, more in (
            ("pole_pond", "frozen_pond", rare(14), {"open": 0.0}), ("pole_open_pond", "frozen_pond", rare(12), {"open": 0.7}),
            ("pole_arch", "ice_arch", rare(150), {}), ("pole_ridge", "ice_ridge", rare(7), {}), ("pole_dune", "snow_dune", rare(2), {}),
            ("pole_crag", "crag", rare(3), crag("stone", "andesite", 4, 11)), ("pole_crag_small", "crag", rare(9), crag("andesite", "mossy_cobblestone", 2, 5)),
            ("pole_serac", "crag", rare(5), crag("packed_ice", "blue_ice", 4, 12)), ("pole_fall", "frozen_fall", count(3), {}),
            ("trees_dwarf_spruce", "dwarf_spruce", count(2), {}), ("trees_dwarf_spruce_rare", "dwarf_spruce", rare(2), {})):
        put(f"data/{NS}/worldgen/feature/{name}.json", {"type": x(kind), **more})
        placed(name, x(name), how)
    placed("pole_fallen_spruce", mc("fallen_spruce_tree"), rare(14))

    def patch(name, blocks, tries, *how):
        """Low plants scattered round a spot, as the game's own patches are."""
        put(f"data/{NS}/worldgen/feature/{name}.json", {"type": "minecraft:simple_block", "to_place": blocks})
        near = lambda n: {"type": "minecraft:trapezoid", "min": -n, "max": n, "plateau": 0}
        put(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": x(name), "placement": [
            *how, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}, count(tries),
            {"type": "minecraft:offset", "x": near(6), "y": near(2), "z": near(6)},
            {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
                {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"},
                {"type": "minecraft:matching_blocks", "offset": [0, -1, 0], "blocks": [mc("grass_block"), mc("coarse_dirt"), mc("moss_block")]}]}}]})
    some = lambda *kinds: {"type": "minecraft:weighted", "entries": [{"data": s_, "weight": w} for s_, w in kinds]}
    patch("pole_lichen", some((state("pale_moss_carpet"), 3), (state("moss_carpet"), 1)), 40)
    patch("pole_heath", some((state("fern"), 3), (state("bush"), 3), (state("short_dry_grass"), 2)), 24)
    patch("pole_poppies", some((state("poppy"), 3), (state("oxeye_daisy"), 1)), 14, rare(4))
    placed("pole_boulder", mc("forest_rock"), {"type": "minecraft:rarity_filter", "chance": 6})
    put(f"data/{NS}/worldgen/feature/pole_gumdrops.json", {"type": "minecraft:simple_block", "to_place": {"type": "minecraft:weighted", "entries": [
        {"data": {"id": x("gumdrop"), "properties": {"colour": c}}, "weight": 1} for c in ("red", "green", "yellow", "purple")]}})
    placed("pole_gumdrops", x("pole_gumdrops"), count(3))

    # The game's own buildings that belong here.
    tag("worldgen/biome", "minecraft", "has_structure/igloo", [x("ice_fields"), x("snowy_pine_forest")])
    tag("worldgen/biome", "minecraft", "has_structure/shipwreck", [x("frozen_sea")])

    # Tags.
    tag("block", NS, "fireplace_frame", [mc("bricks")])
    tag("block", NS, "chimney_bricks", ["#minecraft:stone_bricks"] + [mc(k) for k in (
        "bricks mud_bricks nether_bricks cracked_nether_bricks chiseled_nether_bricks red_nether_bricks cinnabar_bricks sulfur_bricks end_stone_bricks quartz_bricks prismarine_bricks resin_bricks chiseled_resin_bricks "
        "deepslate_bricks cracked_deepslate_bricks deepslate_tiles cracked_deepslate_tiles chiseled_deepslate cobbled_deepslate polished_deepslate polished_blackstone_bricks cracked_polished_blackstone_bricks "
        "chiseled_polished_blackstone polished_blackstone blackstone tuff_bricks chiseled_tuff_bricks polished_tuff cobblestone mossy_cobblestone granite polished_granite diorite polished_diorite andesite "
        "polished_andesite sandstone cut_sandstone smooth_sandstone chiseled_sandstone red_sandstone cut_red_sandstone smooth_red_sandstone chiseled_red_sandstone").split()]
        + [x(k) for k in ("gingerbread_block", "candy_cane_block", "ice_bricks", *ICE_VARIATIONS, RED_TILES)])
    # Kept clear of snow in Santa's village: what tools/build_village.py paves and builds with.
    tag("block", NS, "village_paving", [mc("packed_mud"), mc("coarse_dirt")] + [x(n) for n in ("ice_bricks", *ICE_VARIATIONS, *ICE_CARVINGS)] + [mc(n) for n in (
        "stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks", "stone_brick_slab", "cobblestone", "andesite", "polished_andesite", "gravel", "spruce_planks", "bricks", "quartz_bricks", "quartz_block")])
    tag("block", "minecraft", "portals", [x("fireplace_portal"), x("chimney_portal")])
    # All that players can use in Santa's village, where nothing can be changed (VillageGuard).
    tag("block", NS, "village_usable", ["#minecraft:doors", "#minecraft:fence_gates", "#minecraft:buttons", "#minecraft:beds", x("grand_door"), x("arched_door"), x("north_pole_letterbox"), x("naughty_nice_list")]
        + [mc(k) for k in ("crafting_table", "stonecutter", "loom", "cartography_table", "smithing_table", "grindstone", "enchanting_table", "ender_chest", "bell")])
    tag("block", "minecraft", "polar_bears_spawnable_on_alternate", [mc("snow_block")])
    tag("worldgen/biome", "minecraft", "polar_bears_spawn_on_alternate_blocks", [x("ice_fields"), x("frozen_sea")])
    for t_ in ("spawns_snow_foxes", "spawns_white_rabbits", "spawns_cold_variant_farm_animals", "spawns_cold_variant_frogs"):
        tag("worldgen/biome", "minecraft", t_, [x(n) for n in POLE_BIOMES])

    # Blocks.
    for cane in CANDY_CANES:
        n = f"{cane}_block"
        model(n, mc("block/cube_column"), {"end": b("giant_cane_end"), "side": b(f"giant_{cane}")})
        put(f"assets/{NS}/blockstates/{n}.json", {"variants": {"axis=x": variant(b(n), 90, 90), "axis=y": variant(b(n)), "axis=z": variant(b(n), 90)}})
        item_def(n, b(n))
        drop_self(n)
        shaped(n, "building", "candy_cane_block", ["CC", "CC"], {"C": x(cane)})
    face = lambda uv, tex: {"uv": uv, "texture": tex}
    put(f"assets/{NS}/models/block/{YULE_LOG}.json", {
        "parent": mc("block/block"), "textures": {"side": b(YULE_LOG), "end": b(f"{W}_log_top"), "particle": b(f"{W}_log")}, "elements": [
            {"from": [0, 0, 4], "to": [16, 8, 12], "faces": {
                **{f: face([0, 8, 16, 16], "#side") for f in ("north", "south", "down")}, "up": face([0, 0, 16, 8], "#side"),
                "east": face([0, 0, 16, 16], "#end"), "west": face([0, 0, 16, 16], "#end")}}]})
    flame = lambda angle: {"from": [0.8, 7, 8], "to": [15.2, 23, 8], "shade": False, "rotation": {"origin": [8, 7, 8], "axis": "y", "angle": angle, "rescale": True},
                           "faces": {f: face([0, 0, 16, 16], "#fire") for f in ("north", "south")}}
    with open(os.path.join(ROOT, f"assets/{NS}/models/block/{YULE_LOG}.json")) as f:
        lit = json.load(f)
    lit["textures"]["fire"] = mc("block/campfire_fire")
    lit["elements"] += [flame(45), flame(-45)]
    put(f"assets/{NS}/models/block/{YULE_LOG}_lit.json", lit)
    put(f"assets/{NS}/blockstates/{YULE_LOG}.json", {"variants": {f"axis={a},lit={str(on).lower()}": variant(b(YULE_LOG + ("_lit" if on else "")), 0, 90 if a == "z" else 0)
                                                                  for a in "xz" for on in (False, True)}})
    item_def(YULE_LOG, b(YULE_LOG))
    drop_self(YULE_LOG)
    # Coloured sugar and patterned sugar blocks (owner, 2026-12-30). SugarModel draws the block, placed and held.
    # Snow on stairs (StairSnowModel): no item, and a shovel gets a snowball from it, as from the game's.
    put(f"assets/{NS}/blockstates/stair_snow.json", {"variants": {"": {"fabric:type": f"{NS}:stair_snow"}}})
    tag("block", "minecraft", "mineable/shovel", [x("stair_snow")])
    loot("stair_snow", [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:snowball"}]}])
    put(f"assets/{NS}/blockstates/sugar_block.json", {"variants": {"": {"fabric:type": f"{NS}:sugar"}}})
    put(f"assets/{NS}/models/item/sugar_block.json", {"parent": mc("block/block"), "textures": {"particle": b("sugar")}})
    put(f"assets/{NS}/items/sugar_block.json", {"model": {"type": "minecraft:special", "base": f"{NS}:item/sugar_block", "model": {"type": f"{NS}:sugar"}}})
    loot("sugar_block", [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x("sugar_block"), "modifier": {
        "type": "minecraft:copy_components", "source": "block_entity", "include": [x("sugar_pattern")]}}]}])
    maypole()
    recipe("sugar", {"type": f"{NS}:sugar"})  # any dyeing and any pattern; the rest are for the recipe book
    put(f"assets/{NS}/models/item/coloured_sugar.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/coloured_sugar"}})
    for c, rgb in SUGAR_TINTS.items():
        put(f"assets/{NS}/items/{c}_sugar.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/coloured_sugar",
                                                             "tints": [{"type": "minecraft:constant", "value": rgb}]}})
        shaped(f"{c}_sugar", "misc", "coloured_sugar", ["SSS", "SDS", "SSS"], {"S": mc("sugar"), "D": mc(f"{c}_dye")}, 8)
    for name, rows in {"sugar_block": ["SSS", "SSS", "SSS"], "sugar_block_wide_stripe": ["SSS", "SSR", "SRR"],
                       "sugar_block_wide_stripe_swapped": ["RRR", "RRS", "RSS"], "sugar_block_thin_stripe": ["SSR", "SRS", "RSS"]}.items():
        key = {"S": mc("sugar"), "R": x("red_sugar")}
        recipe(name, {"type": "minecraft:crafting_shaped", "category": "building", "group": "sugar_block", "pattern": rows,
                      "key": {k: v for k, v in key.items() if k in "".join(rows)},
                      "result": {"count": 1, "id": x("sugar_block"), "components": {x("sugar_pattern"): [{"S": "sugar", "R": "red"}[k] for k in "".join(rows)]}}})
    # For the tops of striped chimneys (owner, 2026-12-31).
    wall("candy_cane_wall", "giant_candy_cane")
    drop_self("candy_cane_wall")
    shaped("candy_cane_wall", "building", None, ["###", "###"], {"#": x("candy_cane_block")}, 6)
    recipe("candy_cane_wall_from_stonecutting", {"type": "minecraft:stonecutting", "ingredient": x("candy_cane_block"), "result": {"count": 1, "id": x("candy_cane_wall")}})
    # Red roof tiles (owner, 2026-12-30).
    simple(RED_TILES, mc("block/cube_all"), {"all": b(RED_TILES)})
    item_def(RED_TILES, b(RED_TILES))
    stairs(RED_TILE_STAIRS, RED_TILES)
    slab(RED_TILE_SLAB, RED_TILES, RED_TILES)
    drop_self(RED_TILES)
    drop_self(RED_TILE_STAIRS)
    shaped(RED_TILES, "building", None, ["##", "##"], {"#": mc("red_terracotta")}, 4)
    shaped(RED_TILE_STAIRS, "building", None, ["#  ", "## ", "###"], {"#": x(RED_TILES)}, 4)
    shaped(RED_TILE_SLAB, "building", None, ["###"], {"#": x(RED_TILES)}, 6)
    for n, count in ((RED_TILE_STAIRS, 1), (RED_TILE_SLAB, 2)):
        recipe(f"{n}_from_stonecutting", {"type": "minecraft:stonecutting", "ingredient": x(RED_TILES), "result": {"count": count, "id": x(n)}})
    # Ice bricks (owner, 2026-12-30).
    simple("ice_bricks", mc("block/cube_all"), {"all": b("ice_bricks")})
    item_def("ice_bricks", b("ice_bricks"))
    stairs("ice_brick_stairs", "ice_bricks")
    slab("ice_brick_slab", "ice_bricks", "ice_bricks")
    wall("ice_brick_wall", "ice_bricks")
    for n in ("ice_bricks", "ice_brick_stairs", "ice_brick_wall"):
        drop_self(n)
    shaped("ice_bricks", "building", None, ["##", "##"], {"#": mc("packed_ice")}, 4)
    shaped("ice_brick_stairs", "building", None, ["#  ", "## ", "###"], {"#": x("ice_bricks")}, 4)
    shaped("ice_brick_slab", "building", None, ["###"], {"#": x("ice_bricks")}, 6)
    shaped("ice_brick_wall", "building", None, ["###", "###"], {"#": x("ice_bricks")}, 6)
    for n, count in (("ice_brick_stairs", 1), ("ice_brick_slab", 2), ("ice_brick_wall", 1)):
        recipe(f"{n}_from_stonecutting", {"type": "minecraft:stonecutting", "ingredient": x("ice_bricks"), "result": {"count": count, "id": x(n)}})
    # Variations, so a big wall isn't all one texture (owner, 2026-12-30).
    for n in ICE_VARIATIONS:
        simple(n, mc("block/cube_all"), {"all": b(n)})
        item_def(n, b(n))
        drop_self(n)
        if n != "snowy_ice_bricks":
            recipe(f"{n}_from_stonecutting", {"type": "minecraft:stonecutting", "ingredient": x("ice_bricks"), "result": {"count": 1, "id": x(n)}})
    shaped("chiseled_ice_bricks", "building", None, ["#", "#"], {"#": x("ice_brick_slab")})
    shaped("snowy_ice_bricks", "building", None, ["S", "#"], {"S": mc("snowball"), "#": x("ice_bricks")})
    shaped("polished_ice", "building", None, ["##", "##"], {"#": x("ice_bricks")}, 4)
    # Heads carved in ice (owner, 2026-12-30).
    for n in ICE_CARVINGS:
        if n == "ice_carving":
            sides = dict(zip(("north", "east", "south", "west"), (b(f"{f}_ice_carving") for f in ICE_FIGURES)))
            model(n, mc("block/cube"), {**sides, "up": b("polished_ice"), "down": b("polished_ice"), "particle": b("polished_ice")})
            put(f"assets/{NS}/blockstates/{n}.json", {"variants": {f"facing={f}": variant(b(n), 0, 90 * k) for k, f in enumerate(("north", "east", "south", "west"))}})
        else:
            simple(n, mc("block/cube_column"), {"end": b("polished_ice"), "side": b(n)})
        item_def(n, b(n))
        drop_self(n)
        recipe(f"{n}_from_stonecutting", {"type": "minecraft:stonecutting", "ingredient": x("ice_bricks"), "result": {"count": 1, "id": x(n)}})
    # The grand door is drawn by GrandDoorRenderer; its blocks only need something for their crumbs.
    put(f"assets/{NS}/models/block/grand_door.json", {"textures": {"particle": mc("block/spruce_planks")}})
    put(f"assets/{NS}/blockstates/grand_door.json", {"variants": {"": {"model": b("grand_door")}}})
    put(f"assets/{NS}/models/item/grand_door.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/grand_door"}})
    item_def("grand_door", f"{NS}:item/grand_door")
    drop_self("grand_door")
    shaped("grand_door", "redstone", None, ["PIP", "PGP", "PIP"], {"P": "#minecraft:planks", "I": mc("iron_ingot"), "G": mc("gold_ingot")})
    put(f"assets/{NS}/models/block/arched_door.json", {"textures": {"particle": mc("block/dark_oak_planks")}})
    put(f"assets/{NS}/blockstates/arched_door.json", {"variants": {"": {"model": b("arched_door")}}})
    put(f"assets/{NS}/models/item/arched_door.json", {"parent": mc("item/generated"), "textures": {"layer0": f"{NS}:item/arched_door"}})
    item_def("arched_door", f"{NS}:item/arched_door")
    drop_self("arched_door")
    shaped("arched_door", "redstone", None, ["PG", "PP", "PP"], {"P": "#minecraft:planks", "G": mc("gold_ingot")})
    shaped(YULE_LOG, "misc", None, [" B ", "LLL", " P "], {"B": mc("sweet_berries"), "L": f"#{NS}:{W}_logs", "P": mc("blaze_powder")})
    recipe("frost_powder", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [x("freeze_rod")], "result": {"count": 2, "id": x("frost_powder")}})
    recipe("frost_charge", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [mc("gunpowder"), x("frost_powder"), mc("snowball")], "result": {"count": 3, "id": x("frost_charge")}})
    portal = "fireplace_portal"
    put(f"assets/{NS}/models/block/{portal}.json", {"textures": {"particle": b(portal), "portal": b(portal)}, "elements": [
        {"from": [0, 0, 6], "to": [16, 16, 10], "faces": {f: face([0, 0, 16, 16], "#portal") for f in ("north", "south")}}]})
    put(f"assets/{NS}/models/block/chimney_portal.json", {"textures": {"particle": b(portal), "portal": b(portal)}, "elements": [
        {"from": [0, 0, 0], "to": [16, 8, 16], "faces": {"up": face([0, 0, 16, 16], "#portal")}}]})
    put(f"assets/{NS}/blockstates/chimney_portal.json", {"variants": {"": variant(b("chimney_portal"))}})
    # As the game's own compass: 32 pictures, one for each way the needle can point.
    compass = lambda n: f"{NS}:item/north_pole_compass_{n:02}"
    for n in range(32): put(f"assets/{NS}/models/item/north_pole_compass_{n:02}.json", {"parent": mc("item/generated"), "textures": {"layer0": compass(n)}})
    entries = [{"model": {"type": "minecraft:model", "model": compass(n % 32)}, "threshold": n - 0.5 if n else 0.0} for n in range(33)]
    put(f"assets/{NS}/items/north_pole_compass.json", {"model": {"type": "minecraft:range_dispatch", "property": "minecraft:compass", "target": "lodestone", "scale": 32.0, "entries": entries}})
    put(f"assets/{NS}/blockstates/{portal}.json", {"variants": {"axis=x": variant(b(portal)), "axis=z": variant(b(portal), 0, 90)}})


if __name__ == "__main__":
    assets()
    witch_house_assets()
    witch_house_data()
    frostheim()
    import sys
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import village_trades
    village_trades.write(put)
    loot_tables()
    gameplay_loot()
    recipes()
    tags()
    worldgen()
    enchantment()
    lang()
    put(f"assets/{NS}/sounds.json", {"santa.sleigh_bells": {"subtitle": f"subtitles.{NS}.santa.sleigh_bells",
                                                             "sounds": [{"name": f"{NS}:santa/sleigh_bells", "stream": True}]},
        **{f"giant.{k}": {"subtitle": f"subtitles.{NS}.giant.{k}", "sounds": [{"name": f"minecraft:entity.ravager.{v}", "type": "event", "pitch": 0.62}]} for k, v in {"grunt": "ambient", "roar": "roar", "hurt": "hurt", "death": "death"}.items()},
        **{k: {"subtitle": f"subtitles.{NS}.{k}", "sounds": [{"name": mc(v), "type": "event", "pitch": pitch, "volume": volume}]} for k, (v, pitch, volume) in {
            "penguin.calls": ("entity.donkey.ambient", 1.7, 0.5), "seal.calls": ("entity.dolphin.ambient", 0.6, 0.8), "sea_lion.barks": ("entity.hoglin.retreat", 1.4, 0.6), "walrus.bellows": ("entity.hoglin.ambient", 0.6, 1.0),
            "snow_leopard.calls": ("entity.ocelot.ambient", 0.6, 0.7), "snow_leopard.growls": ("entity.panda.aggressive_ambient", 1.3, 0.8), "snow_tiger.growls": ("entity.ravager.ambient", 1.5, 0.7), "snow_tiger.roars": ("entity.ravager.roar", 1.5, 0.7),
            "yeti.growls": ("entity.ravager.ambient", 0.75, 1.0), "yeti.roars": ("entity.ravager.roar", 0.7, 1.0), "yeti.snores": ("entity.fox.sleep", 0.35, 1.0)}.items()},
        **{f"gingerbread_man.{k}": {"subtitle": f"subtitles.{NS}.gingerbread_man.{k}", "sounds": [{"name": mc(v), "type": "event", "pitch": pitch, "volume": volume}]} for k, (v, pitch, volume) in {
            "ambient": ("block.packed_mud.step", 0.7, 0.8), "wake": ("block.decorated_pot.insert_fail", 0.7, 1.0), "hurt": ("block.packed_mud.break", 1.2, 1.0), "crumble": ("block.decorated_pot.shatter", 0.7, 0.9)}.items()},
        **{f"freeze.{k}": {"subtitle": f"subtitles.{NS}.freeze.{k}", "sounds": [{"name": mc(v), "type": "event", "pitch": pitch, "volume": volume}]} for k, (v, pitch, volume) in {
            "ambient": ("block.amethyst_block.resonate", 0.7, 0.9), "gather": ("block.beacon.power_select", 1.5, 0.5), "shoot": ("entity.snow_golem.shoot", 1.2, 1.0), "hurt": ("entity.player.hurt_freeze", 0.8, 1.0), "death": ("block.glass.break", 0.6, 1.0)}.items()}})
    print("data written under", os.path.normpath(ROOT))
