"""Write the radiata wood set's JSON: blockstates, block/item models, item definitions, loot tables,
recipes, tags, worldgen and lang. Hand-written rules (no vanilla files are copied).

Usage: python3 -I tools/build_data.py
Re-run after changing this script; the output is committed.
"""
import json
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


def stairs():
    t = {"bottom": b(PLANKS), "side": b(PLANKS), "top": b(PLANKS)}
    model(STAIRS, mc("block/stairs"), t)
    model(f"{STAIRS}_inner", mc("block/inner_stairs"), t)
    model(f"{STAIRS}_outer", mc("block/outer_stairs"), t)
    vs = {}
    for facing, fy in FACING_Y_E.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                m = b(STAIRS) if shape == "straight" else b(f"{STAIRS}_{shape.split('_')[0]}")
                yr = fy
                if half == "bottom" and shape in ("inner_left", "outer_left"):
                    yr -= 90
                if half == "top" and shape in ("inner_right", "outer_right"):
                    yr += 90
                xr = 180 if half == "top" else 0
                vs[f"facing={facing},half={half},shape={shape}"] = variant(m, xr, yr, uvlock=bool(xr or yr % 360))
    put(f"assets/{NS}/blockstates/{STAIRS}.json", {"variants": vs})
    item_def(STAIRS, b(STAIRS))


def slab():
    t = {"bottom": b(PLANKS), "side": b(PLANKS), "top": b(PLANKS)}
    model(SLAB, mc("block/slab"), t)
    model(f"{SLAB}_top", mc("block/slab_top"), t)
    put(f"assets/{NS}/blockstates/{SLAB}.json", {"variants": {
        "type=bottom": variant(b(SLAB)),
        "type=double": variant(b(PLANKS)),
        "type=top": variant(b(f"{SLAB}_top")),
    }})
    item_def(SLAB, b(SLAB))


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


def door():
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


def trapdoor():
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


def assets():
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
    stairs()
    slab()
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
    for n in (LOG, WOOD, SLOG, SWOOD, PLANKS, STAIRS, FENCE, GATE, TRAPDOOR, BUTTON, PLATE, SAPLING):
        drop_self(n)
    drop_self(ROOT_LOG, LOG)
    loot(SLAB, [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": x(SLAB), "modifier": [
        {"type": "minecraft:set_count", "count": 2,
         "condition": {"type": "minecraft:match_block", "blocks": x(SLAB), "state": {"type": "double"}}},
        {"type": "minecraft:explosion_decay"}]}]}])
    loot(DOOR, [{"rolls": 1, "condition": SURVIVES, "entries": [{"type": "minecraft:item", "name": x(DOOR),
        "condition": {"type": "minecraft:match_block", "blocks": x(DOOR), "state": {"half": "lower"}}}]}])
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


# ---------------------------------------------------------------- recipes

def recipe(name, obj):
    put(f"data/{NS}/recipe/{name}.json", obj)


def shaped(name, category, group, pattern, key, count=1):
    r = {"type": "minecraft:crafting_shaped"}
    if category:
        r["category"] = category
    r.update({"group": group, "key": key, "pattern": pattern, "result": {"count": count, "id": x(name)}})
    recipe(name, r)


def recipes():
    recipe(PLANKS, {"type": "minecraft:crafting_shapeless", "category": "building", "group": "planks",
                    "ingredients": [f"#{NS}:{W}_logs"], "result": {"count": 4, "id": x(PLANKS)}})
    p = x(PLANKS)
    shaped(WOOD, "building", "bark", ["##", "##"], {"#": x(LOG)}, 3)
    shaped(SWOOD, "building", "bark", ["##", "##"], {"#": x(SLOG)}, 3)
    shaped(SLAB, "building", "wooden_slab", ["###"], {"#": p}, 6)
    shaped(STAIRS, "building", "wooden_stairs", ["#  ", "## ", "###"], {"#": p}, 4)
    shaped(FENCE, "misc", "wooden_fence", ["W#W", "W#W"], {"#": mc("stick"), "W": p}, 3)
    shaped(GATE, "redstone", "wooden_fence_gate", ["#W#", "#W#"], {"#": mc("stick"), "W": p})
    shaped(DOOR, "redstone", "wooden_door", ["##", "##", "##"], {"#": p}, 3)
    shaped(TRAPDOOR, "redstone", "wooden_trapdoor", ["###", "###"], {"#": p}, 2)
    shaped(PLATE, "redstone", "wooden_pressure_plate", ["##"], {"#": p})
    recipe(BUTTON, {"type": "minecraft:crafting_shapeless", "category": "redstone", "group": "wooden_button",
                    "ingredients": [p], "result": {"count": 1, "id": x(BUTTON)}})


# ---------------------------------------------------------------- tags

def tag(kind, ns, name, values):
    put(f"data/{ns}/tags/{kind}/{name}.json", {"values": values})


def tags():
    logs_items = [x(LOG), x(WOOD), x(SLOG), x(SWOOD)]
    tag("block", NS, f"{W}_logs", logs_items + [x(ROOT_LOG)])
    tag("item", NS, f"{W}_logs", logs_items)
    for kind in ("block", "item"):
        tag(kind, "minecraft", "logs_that_burn", [f"#{NS}:{W}_logs"])
        tag(kind, "minecraft", "planks", [x(PLANKS)])
        tag(kind, "minecraft", "leaves", [x(NEEDLES)])
        tag(kind, "minecraft", "saplings", [x(SAPLING)])
        tag(kind, "minecraft", "wooden_slabs", [x(SLAB)])
        tag(kind, "minecraft", "wooden_stairs", [x(STAIRS)])
        tag(kind, "minecraft", "wooden_fences", [x(FENCE)])
        tag(kind, "minecraft", "fence_gates", [x(GATE)])
        tag(kind, "minecraft", "wooden_doors", [x(DOOR)])
        tag(kind, "minecraft", "wooden_trapdoors", [x(TRAPDOOR)])
        tag(kind, "minecraft", "wooden_buttons", [x(BUTTON)])
        tag(kind, "minecraft", "wooden_pressure_plates", [x(PLATE)])
        tag(kind, "c", "stripped_logs", [x(SLOG)])
        tag(kind, "c", "stripped_woods", [x(SWOOD)])
    tag("block", "minecraft", "overworld_natural_logs", [x(LOG), x(ROOT_LOG)])
    tag("block", "minecraft", "flower_pots", [x(POTTED)])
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


# ---------------------------------------------------------------- lang

def lang():
    names = {
        LOG: "Radiata Log", WOOD: "Radiata Wood", SLOG: "Stripped Radiata Log", SWOOD: "Stripped Radiata Wood",
        ROOT_LOG: "Radiata Log", PLANKS: "Radiata Planks", NEEDLES: "Radiata Needles", SAPLING: "Radiata Sapling",
        POTTED: "Potted Radiata Sapling", STAIRS: "Radiata Stairs", SLAB: "Radiata Slab", FENCE: "Radiata Fence",
        GATE: "Radiata Fence Gate", DOOR: "Radiata Door", TRAPDOOR: "Radiata Trapdoor", BUTTON: "Radiata Button",
        PLATE: "Radiata Pressure Plate",
    }
    out = {"itemGroup.xmas": "XMAS", f"tag.item.{NS}.{W}_logs": "Radiata Logs"}
    for k, v in names.items():
        out[f"block.{NS}.{k}"] = v
    put(f"assets/{NS}/lang/en_us.json", out)


if __name__ == "__main__":
    assets()
    loot_tables()
    recipes()
    tags()
    worldgen()
    lang()
    print("data written under", os.path.normpath(ROOT))
