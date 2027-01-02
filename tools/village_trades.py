"""What the people of Santa's village buy and sell (owner, 2027-01-01: normal villager trades, with emeralds). Used by build_data.py for the
game's own trade files, and by village_folk.py for who has which stock.

Five levels to each, one string a level. "wheat*20" is what they'll give an emerald for; "cookie*18=3" is what you get for three. @ is the mod's own.
The wares, prices and levels are proposals; prices follow ordinary villagers' where they sell the same thing."""
import os
import re
import shutil

SHOPS = {
    # ---- the shops, by what's over the door
    "the_humbug_jar": ["sugar*24 @candy_cane*6=1", "honey_bottle*3 @sour_apple_candy_cane*4=1", "@watermelon_candy_cane*4=2", "glow_berries*20 @glow_candy_cane*4=2", "@chorus_candy_cane*4=3 @giant_candy_cane=6"],
    "the_melting_mug": ["cocoa_beans*20 @hot_chocolate=1", "@marshmallow*6=1 @santa_hot_chocolate=2", "milk_bucket @reindeer_hot_chocolate=2", "@snowman_hot_chocolate=2 @tree_hot_chocolate=2", "@candy_cane_hot_chocolate=2 @chocolate_cake=3"],
    "the_bauble_blower": ["sand*32 @red_bauble*4=1 @green_bauble*4=1", "@white_bauble*4=1 @yellow_bauble*4=1", "glass_pane*22 @blue_bauble*4=1 @light_blue_bauble*4=1", "@pink_bauble*4=1 @purple_bauble*4=1 @orange_bauble*4=1", "@glass_star=6"],
    "the_itchy_jumper": ["white_wool*18 @santa_hat=3", "@holly_jumper=6 @snowflake_jumper=6", "leather*6 @reindeer_jumper=7 @penguin_jumper=7", "@pudding_jumper=7 @snowman_jumper=7", "@santa_jumper=8 @star_jumper=8"],
    "tinsel_and_twine": ["string*20 @gold_tinsel*8=1 @silver_tinsel*8=1", "@red_tinsel*8=1 @green_tinsel*8=1", "@pine_garland*6=1 @rope*4=1", "gold_nugget*32 @gold_berry_garland*4=1", "@red_rope*3=1 @white_rope*3=1 @glow_berry_garland*4=2"],
    "wick_and_lantern": ["honeycomb*6 red_candle*3=1 white_candle*3=1", "coal*15 @string_lights*6=2", "lantern=1 @warm_white_string_lights*6=2", "@icicle_lights*6=3", "@star_lights*6=3 @power_cable*8=2"],
    "the_star_maker": ["iron_ingot*4 @copper_star=3", "@iron_star=5 @redstone_star=5", "gold_ingot*3 @gold_star=8 @lapis_star=8", "diamond @amethyst_star=10 @ice_star=10", "@emerald_star=20 @diamond_star=24"],
    "the_toy_mender": ["stick*32 slime_ball*2=1", "@small_present=1 bundle=4", "iron_ingot*4 minecart=5", "redstone*16 note_block=3", "music_disc_cat=16"],
    "crumb_and_sons": ["wheat*20 @gingerbread*6=1", "@gingerbread_man*4=1 @gingerbread_woman*4=1", "egg*16 @fruit_cake=2", "@chocolate_cake=3", "@gingerbread_house=6 @gingerbread_roof_tiles*12=2"],
    "mugs_and_plates": ["clay_ball*10 @mug*2=1 @plate*2=1", "@santa_mug=1 @reindeer_mug=1", "bone_meal*24 @snowman_mug=1 @tree_mug=1", "@candy_cane_mug=1 flower_pot*4=1", "decorated_pot*2=3"],
    "the_wreath_room": ["sweet_berries*10 @holly_wreath=1", "@pine_garland*6=1 @white_berry_garland*4=1", "moss_block*16 @radiata_sapling=2", "poppy*6=1 @blue_berry_garland*4=1", "spore_blossom=6 flowering_azalea*2=2"],
    "the_snow_globe": ["snowball*16 snow_block*8=1", "glass*6=1 @ice_bricks*12=1", "packed_ice*8 @polished_ice*12=1", "@top_hat=5 @chiseled_ice_bricks*6=1", "powder_snow_bucket=5 @ice_carving*2=2"],
    "tick_tock_clocks": ["copper_ingot*12 clock=5", "compass=4", "redstone*16 spyglass=5", "gold_ingot*3 repeater*2=1 comparator=1", "recovery_compass=32"],
    "the_bell_foundry": ["iron_ingot*4 iron_nugget*12=2", "iron_chain*4=1 lead=2", "gold_ingot*3 bell=36", "goat_horn=8", "saddle=6 iron_horse_armor=8"],
    "the_odd_sock": ["red_wool*18 @stocking=2", "rabbit_hide*9 @candy_cane*6=1", "rabbit_foot*2 white_carpet*8=2", "@small_present=1 @red_bauble*4=1", "leather_boots=4 @medium_present=2"],
    "puff_and_blow": ["leather*6 feather*8=1", "@top_hat=5 @bonnet=5", "phantom_membrane*2 firework_rocket*8=2", "@inflatable=10", "wind_charge*8=5"],
    "the_warm_loaf": ["wheat*20 bread*6=1", "pumpkin*6 cookie*18=3", "pumpkin_pie*4=1", "egg*16 @fruit_mince_pie*4=2", "cake=1 golden_carrot*3=3"],
    "pick_and_mix": ["sugar*24 @red_sugar*8=1 @green_sugar*8=1", "@white_sugar*8=1 @pink_sugar*8=1", "@marshmallow*6=1 @yellow_sugar*8=1", "honey_bottle*3 @gumdrop*4=1", "@sugar_block*4=3 @light_blue_sugar*8=1"],
    "deck_the_halls": ["@radiata_needles*32 @red_bauble*4=1", "@gold_tinsel*8=1 @holly_wreath=1", "string*20 @string_lights*6=2 @stocking=2", "@gold_star=8", "@large_present=3 @inflatable=10"],
    "the_cocoa_pot": ["cocoa_beans*20 @hot_chocolate=1", "cookie*18=3", "milk_bucket @chocolate_cake_slice*3=1", "@brown_hot_chocolate=2 @white_hot_chocolate=2", "@chocolate_cake=3 @red_hot_chocolate=2"],
    "the_cold_edge": ["iron_ingot*4 arrow*16=1 iron_axe=3", "flint*24 shield=5 bow=2", "crossbow=3 spectral_arrow*8=3", "diamond !winters_bite=26", "!long_night=22 !thaw=30 !frosted_boots=24"],
    "jack_in_the_box": ["paper*24 @small_present=1", "slime_ball*2=1 firework_rocket*8=2", "gunpowder*8 bundle=4", "tnt=3 minecart=5", "music_disc_cat=16 wind_charge*8=5"],
    # ---- the big buildings
    "post_office": ["paper*24 @christmas_list=1", "ink_sac*5 @small_present=1", "string*20 @medium_present=2", "@large_present=3 map=7", "@north_pole_letterbox=12"],
    "feast_hall": ["potato*26 @ham_slice*3=1 @turkey_slice*4=1", "carrot*22 @turkey_leg*3=1", "chicken*14 @fruit_cake=2", "@ham=4 @pavlova=3", "@turkey=5 rabbit_stew=1"],
    "the_sleeping_reindeer": ["beef*10 baked_potato*6=1", "white_wool*18 red_bed=3", "coal*15 mushroom_stew=1 @hot_chocolate=1", "lantern=1 campfire=2", "golden_carrot*3=3 name_tag=20"],
    "guildhall": ["paper*24 book*3=1", "item_frame=1 red_banner=3", "ink_sac*5 bookshelf=9", "@town_light_switch=10", "@maypole*3=4 experience_bottle=3"],
    # ---- the market
    "stall_gingerbread": ["wheat*20 @gingerbread*6=1", "@gingerbread_man*4=1", "@gingerbread_block*8=2", "@gingerbread_window*4=1", "@gingerbread_house=6"],
    "stall_candy_canes": ["sugar*24 @candy_cane*6=1", "@sour_apple_candy_cane*4=1", "@candy_cane_block*8=2", "@watermelon_candy_cane*4=2", "@giant_candy_cane=6"],
    "stall_toys": ["stick*32 slime_ball*2=1", "@small_present=1", "firework_rocket*8=2", "minecart=5", "music_disc_cat=16"],
    "stall_hot_chocolate": ["cocoa_beans*20 @hot_chocolate=1", "@marshmallow*6=1", "@snowman_hot_chocolate=2", "@red_hot_chocolate=2 @green_hot_chocolate=2", "@santa_hot_chocolate=2"],
    "stall_cakes": ["egg*16 @chocolate_cake_slice*3=1", "@fruit_cake_slice*3=1", "@pavlova_slice*3=1", "@chocolate_cake=3", "@pavlova=3"],
    "stall_candles": ["honeycomb*6 red_candle*3=1", "green_candle*3=1", "white_candle*3=1", "yellow_candle*3=1", "light_blue_candle*3=1"],
    "stall_flowers": ["bone_meal*24 poppy*6=1", "red_tulip*6=1", "blue_orchid*6=1", "lily_of_the_valley*6=1", "flowering_azalea*2=2"],
    "stall_mince_pies": ["sweet_berries*10 @fruit_mince_pie*2=1", "apple*4=1", "pumpkin_pie*4=1", "cookie*18=3", "@plate*2=1"],
    "stall_presents_wrapped": ["paper*24 @small_present=1", "@red_tinsel*8=1", "@medium_present=2", "@green_rope*3=1", "@large_present=3"],
    "stall_lanterns": ["coal*15 lantern=1", "torch*16=1", "soul_lantern=1", "@string_lights*6=2", "@icicle_lights*6=3"],
    "stall_little_trees": ["@radiata_log*32 @radiata_sapling=2", "spruce_sapling*2=1", "@pine_garland*6=1", "@tree_pot=1", "@gold_star=8"],
    "stall_roast_dinners": ["porkchop*7 @ham_slice*3=1", "potato*26 baked_potato*6=1", "@turkey_leg*3=1", "@ham=4", "@turkey=5"],
    # ---- the small elf villages (build_hamlet.py)
    "hamlet_pathfinder": ["sweet_berries*10 torch*16=1 @north_pole_compass=12", "leather*6 lead=2", "string*20 map=7", "iron_ingot*4 spyglass=5", "saddle=6 iron_horse_armor=8"],
    "hamlet_store": ["white_wool*18 bread*6=1 @hot_chocolate=1", "snowball*16 @holly_jumper=6", "coal*15 lantern=1 campfire=2", "leather*6 red_bed=3", "golden_carrot*3=3 @pine_garland*6=1"],
    # ---- themselves
    "santa": ["cookie*24 carrot*22 @santa_hat=3", "milk_bucket @santa_mug=1 @santa_jumper=8", "saddle=6 @yule_log*2=3", "golden_carrot*3=3 @inflatable=10", "@radiant_star=40 @santa_ice_carving*2=2"],
    "mrs_claus": ["egg*16 cookie*18=3 @gingerbread_man*4=1", "sugar*24 @fruit_mince_pie*4=2", "milk_bucket @pavlova=3 @chocolate_cake=3", "@fruit_cake=2 @turkey=5", "enchanted_golden_apple=64 @mrs_claus_ice_carving*2=2"],
}
# The Cold Edge's own blades: what it is, its name, and what's on it.
MYSTIC = {
    "winters_bite": ("diamond_sword", "Winter's Bite", {"sharpness": 3, "looting": 2}),
    "long_night": ("bow", "The Long Night", {"power": 4, "punch": 1}),
    "thaw": ("diamond_axe", "The Thaw", {"efficiency": 3, "unbreaking": 3, "sharpness": 2}),
    "frosted_boots": ("diamond_boots", "Frosted Boots", {"frost_walker": 2, "protection": 2}),
}
SELL_XP, BUY_XP = (1, 5, 10, 15, 30), (2, 10, 20, 30, 30)


def slug(*name): return "_".join(re.sub(r"[^a-z ]", "", " ".join(name).lower()).split())


def trade(ware, level):
    """One of them, as (file name, trade) in the game's own form."""
    m = re.fullmatch(r"([@!]?)(\w+?)(?:\*(\d+))?(?:=(\d+))?", ware)
    kind, name, many, price = m[1], m[2], int(m[3] or 1), m[4]
    stack = lambda i, n: {"id": i, **({"count": n} if n > 1 else {})}
    it = stack(("xmas:" if kind == "@" else "minecraft:") + name, many)
    if kind == "!":
        base, _, on = MYSTIC[name]
        it = {"id": f"minecraft:{base}", "components": {"minecraft:item_name": {"translate": f"xmas.trade.{name}"}, "minecraft:enchantments": {f"minecraft:{k}": v for k, v in on.items()}}}
    dear = price and int(price) >= 8
    return (f"emerald_{name}" if price else f"{name}_emerald"), {
        "wants": stack("minecraft:emerald", int(price)) if price else it, "gives": it if price else stack("minecraft:emerald", 1),
        "max_uses": 3 if dear else 12 if price else 16, "reputation_discount": 0.2 if dear else 0.05, "xp": (SELL_XP if price else BUY_XP)[level]}


def write(put):
    data = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/data/xmas")
    for kind in ("villager_trade", "trade_set"): shutil.rmtree(os.path.join(data, kind, "village"), ignore_errors=True)      # a trade that's gone mustn't stay behind
    for shop, levels in SHOPS.items():
        assert len(levels) == 5, shop
        for n, wares in enumerate(levels):
            ids = []
            for ware in wares.split():
                name, t = trade(ware, n)
                ids.append(f"xmas:village/{shop}/{n + 1}/{name}")
                put(f"data/xmas/villager_trade/village/{shop}/{n + 1}/{name}.json", t)
            put(f"data/xmas/trade_set/village/{shop}/level_{n + 1}.json", {"trades": ids, "amount": len(ids)})


def village(): return {k for k in SHOPS if not k.startswith("hamlet_")}


def lang(): return {f"xmas.trade.{k}": v[1] for k, v in MYSTIC.items()}
