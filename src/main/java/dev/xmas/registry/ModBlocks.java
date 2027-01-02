// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.block.RadiataRootLogBlock;
import dev.xmas.block.RadiataSaplingBlock;
import dev.xmas.block.TreePotBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.block.type.WoodTypeBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The radiata wood set, its sapling and the growing root log. */
public final class ModBlocks {
	private ModBlocks() {}

	/** Items in creative-tab order. */
	public static final List<Item> TAB_ITEMS = new ArrayList<>();

	public static final BlockSetType RADIATA_SET = BlockSetTypeBuilder.copyOf(BlockSetType.SPRUCE).register(Xmas.id("radiata"));
	public static final WoodType RADIATA_WOOD_TYPE = WoodTypeBuilder.copyOf(WoodType.SPRUCE).register(Xmas.id("radiata"), RADIATA_SET);

	// Map colours: bark is reddish brown, the cut wood pale yellow-tan, needles dark green.
	private static final MapColor BARK = MapColor.TERRACOTTA_BROWN;
	private static final MapColor WOOD = MapColor.SAND;

	public static final Block RADIATA_LOG = block("radiata_log", RotatedPillarBlock::new, log(WOOD, BARK));
	public static final Item RADIATA_LOG_ITEM = item("radiata_log", RADIATA_LOG);
	public static final Block RADIATA_WOOD = block("radiata_wood", RotatedPillarBlock::new, log(BARK, BARK));
	public static final Item RADIATA_WOOD_ITEM = item("radiata_wood", RADIATA_WOOD);
	public static final Block STRIPPED_RADIATA_LOG = block("stripped_radiata_log", RotatedPillarBlock::new, log(WOOD, WOOD));
	public static final Item STRIPPED_RADIATA_LOG_ITEM = item("stripped_radiata_log", STRIPPED_RADIATA_LOG);
	public static final Block STRIPPED_RADIATA_WOOD = block("stripped_radiata_wood", RotatedPillarBlock::new, log(WOOD, WOOD));
	public static final Item STRIPPED_RADIATA_WOOD_ITEM = item("stripped_radiata_wood", STRIPPED_RADIATA_WOOD);

	/** No item: it only exists as the bottom of a living tree, and drops a radiata log. */
	public static final Block RADIATA_ROOT_LOG = block("radiata_root_log", RadiataRootLogBlock::new,
			log(BARK, BARK).randomTicks());

	public static final Block RADIATA_PLANKS = block("radiata_planks", Block::new, planks());
	public static final Item RADIATA_PLANKS_ITEM = item("radiata_planks", RADIATA_PLANKS);

	public static final Block RADIATA_NEEDLES = block("radiata_needles",
			p -> new LeavesBlock(AmbientLeavesBlockSoundPlayer.noAmbientSound(), p), needles());
	public static final Item RADIATA_NEEDLES_ITEM = item("radiata_needles", RADIATA_NEEDLES);

	public static final Block RADIATA_SAPLING = block("radiata_sapling", RadiataSaplingBlock::new,
			Properties.of().mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak()
					.sound(SoundType.GRASS).pushReaction(PushReaction.POPPED));
	public static final Item RADIATA_SAPLING_ITEM = item("radiata_sapling", RADIATA_SAPLING);
	public static final Block POTTED_RADIATA_SAPLING = block("potted_radiata_sapling",
			p -> new FlowerPotBlock(RADIATA_SAPLING, p),
			Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.POPPED));

	/** A large pot for a Christmas tree (one state, no block entity). */
	public static final Block TREE_POT = block("tree_pot", TreePotBlock::new,
			Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).instrument(NoteBlockInstrument.BASEDRUM)
					.strength(1.0f, 4.2f).sound(SoundType.DECORATED_POT).noOcclusion());
	public static final Item TREE_POT_ITEM = item("tree_pot", TREE_POT);

	/** The potted Christmas tree: its base (holds the tree, draws it) and the parts above. No items: the tree item places them. */
	public static final Block CHRISTMAS_TREE = block("christmas_tree", p -> new dev.xmas.block.ChristmasTreeBlock(true, p), treeProps());
	public static final Block CHRISTMAS_TREE_PART = block("christmas_tree_part", p -> new dev.xmas.block.ChristmasTreeBlock(false, p), treeProps().noLootTable());

	private static Properties treeProps() {
		return Properties.of().mapColor(MapColor.PLANT).strength(0.4f).sound(SoundType.GRASS).noOcclusion()
				.ignitedByLava().pushReaction(PushReaction.IMMOVEABLE).isSuffocating(Blocks2::never)
				.isRedstoneConductor(Blocks2::never);
	}

	public static final Block RADIATA_STAIRS = block("radiata_stairs",
			p -> new StairBlock(RADIATA_PLANKS.defaultBlockState(), p) {}, planks());
	public static final Item RADIATA_STAIRS_ITEM = item("radiata_stairs", RADIATA_STAIRS);
	public static final Block RADIATA_SLAB = block("radiata_slab", SlabBlock::new, planks());
	public static final Item RADIATA_SLAB_ITEM = item("radiata_slab", RADIATA_SLAB);
	/** A slab with the stripped wood's pale bark side on every face. */
	public static final Block STRIPPED_RADIATA_WOOD_SLAB = block("stripped_radiata_wood_slab", SlabBlock::new, planks());
	public static final Item STRIPPED_RADIATA_WOOD_SLAB_ITEM = item("stripped_radiata_wood_slab", STRIPPED_RADIATA_WOOD_SLAB);
	public static final Block STRIPPED_RADIATA_WOOD_STAIRS = block("stripped_radiata_wood_stairs",
			p -> new StairBlock(STRIPPED_RADIATA_WOOD.defaultBlockState(), p) {}, planks());
	public static final Item STRIPPED_RADIATA_WOOD_STAIRS_ITEM = item("stripped_radiata_wood_stairs", STRIPPED_RADIATA_WOOD_STAIRS);
	public static final Block RADIATA_FENCE = block("radiata_fence", FenceBlock::new, planks());
	public static final Item RADIATA_FENCE_ITEM = item("radiata_fence", RADIATA_FENCE);
	public static final Block RADIATA_FENCE_GATE = block("radiata_fence_gate",
			p -> new FenceGateBlock(RADIATA_WOOD_TYPE, p), planks().forceSolidOn());
	public static final Item RADIATA_FENCE_GATE_ITEM = item("radiata_fence_gate", RADIATA_FENCE_GATE);
	public static final Block RADIATA_DOOR = block("radiata_door",
			p -> new DoorBlock(RADIATA_SET, p) {}, planks().strength(3.0f).noOcclusion().pushReaction(PushReaction.POPPED));
	public static final Item RADIATA_DOOR_ITEM = item("radiata_door", RADIATA_DOOR, DoubleHighBlockItem::new);
	public static final Block RADIATA_TRAPDOOR = block("radiata_trapdoor",
			p -> new TrapDoorBlock(RADIATA_SET, p) {},
			planks().strength(3.0f).noOcclusion().isValidSpawn(Blocks2::never));
	public static final Item RADIATA_TRAPDOOR_ITEM = item("radiata_trapdoor", RADIATA_TRAPDOOR);
	public static final Block RADIATA_PRESSURE_PLATE = block("radiata_pressure_plate",
			p -> new PressurePlateBlock(RADIATA_SET, p) {},
			Properties.of().mapColor(WOOD).forceSolidOn().instrument(NoteBlockInstrument.BASS).noCollision()
					.strength(0.5f).ignitedByLava().pushReaction(PushReaction.POPPED));
	public static final Item RADIATA_PRESSURE_PLATE_ITEM = item("radiata_pressure_plate", RADIATA_PRESSURE_PLATE);
	public static final Block RADIATA_BUTTON = block("radiata_button",
			p -> new ButtonBlock(RADIATA_SET, 30, p) {},
			Properties.of().noCollision().strength(0.5f).pushReaction(PushReaction.POPPED));
	public static final Item RADIATA_BUTTON_ITEM = item("radiata_button", RADIATA_BUTTON);

	// Gingerbread to build with (owner, 2026-12-25).
	public static final BlockSetType GINGERBREAD_SET = BlockSetTypeBuilder.copyOf(BlockSetType.SPRUCE).soundType(SoundType.PACKED_MUD).register(Xmas.id("gingerbread"));
	/** Every block of the set, by id, in creative-tab order. */
	public static final java.util.Map<String, Block> GINGERBREAD = new java.util.LinkedHashMap<>();
	public static final Block GINGERBREAD_BLOCK = gingerbread("gingerbread_block", Block::new, gingerbread());
	public static final Block GINGERBREAD_STAIRS = gingerbread("gingerbread_stairs", p -> new StairBlock(GINGERBREAD_BLOCK.defaultBlockState(), p) {}, gingerbread());
	public static final Block GINGERBREAD_SLAB = gingerbread("gingerbread_slab", SlabBlock::new, gingerbread());
	public static final Block GINGERBREAD_WALL = gingerbread("gingerbread_wall", net.minecraft.world.level.block.WallBlock::new, gingerbread().forceSolidOn());
	public static final Block GINGERBREAD_TILES = gingerbread("gingerbread_roof_tiles", Block::new, gingerbread());
	public static final Block GINGERBREAD_TILE_STAIRS = gingerbread("gingerbread_roof_tile_stairs", p -> new StairBlock(GINGERBREAD_TILES.defaultBlockState(), p) {}, gingerbread());
	public static final Block GINGERBREAD_TILE_SLAB = gingerbread("gingerbread_roof_tile_slab", SlabBlock::new, gingerbread());
	/** A pane of sugar glass with a gingerbread frame round it. */
	public static final Block GINGERBREAD_WINDOW = gingerbread("gingerbread_window", p -> new net.minecraft.world.level.block.IronBarsBlock(p) {}, gingerbread().strength(0.4f).noOcclusion());
	public static final Block GINGERBREAD_DOOR = gingerbread("gingerbread_door", p -> new DoorBlock(GINGERBREAD_SET, p) {}, gingerbread().noOcclusion().pushReaction(PushReaction.POPPED));
	public static final Block GINGERBREAD_TRAPDOOR = gingerbread("gingerbread_trapdoor", p -> new TrapDoorBlock(GINGERBREAD_SET, p) {},
			gingerbread().noOcclusion().isValidSpawn(Blocks2::never));
	/** The small one, for the table. 4 states: facing. */
	public static final Block GINGERBREAD_HOUSE = gingerbread("gingerbread_house", dev.xmas.block.GingerbreadHouseBlock::new,
			gingerbread().strength(0.4f).noOcclusion().lightLevel(s -> 7).pushReaction(PushReaction.POPPED));

	// The witch's house (owner, 2026-12-25).
	/** Bars of the witch's cage: they join up as iron bars do. */
	public static final Block CANDY_CANE_BARS = witch("candy_cane_bars", p -> new net.minecraft.world.level.block.IronBarsBlock(p) {},
			Properties.of().mapColor(MapColor.COLOR_RED).strength(2.0f, 6.0f).sound(SoundType.BONE_BLOCK).noOcclusion());
	/** A sloping handrail that stands on stairs (owner, 2026-12-31). 12 states: facing and side. */
	public static final Block CANDY_CANE_BANISTER = witch("candy_cane_banister", dev.xmas.block.BanisterBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).forceSolidOff().strength(2.0f, 6.0f).sound(SoundType.BONE_BLOCK).noOcclusion().pushReaction(PushReaction.POPPED));
	/** Has a fire in it for good. 8 states: facing and half. */
	public static final Block WITCH_OVEN = witch("witch_oven", dev.xmas.witch.WitchOvenBlock::new,
			gingerbread().strength(2.0f, 6.0f).noOcclusion().lightLevel(s -> 13).pushReaction(PushReaction.IMMOVEABLE));
	public static final Block GINGERBREAD_CRUMBS = witch("gingerbread_crumbs", dev.xmas.witch.CrumbsBlock::new,
			gingerbread().instabreak().noCollision().noOcclusion().pushReaction(PushReaction.POPPED));
	/** 4 states: colour. */
	public static final Block GUMDROP = witch("gumdrop", dev.xmas.witch.GumdropBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).strength(0.2f).sound(SoundType.SLIME_BLOCK).noOcclusion().pushReaction(PushReaction.POPPED));
	/** What's left of a gingerbread block someone has been eating: no item. 3 states: bites. */
	public static final Block NIBBLED_GINGERBREAD = block("nibbled_gingerbread", dev.xmas.witch.NibbledBlock::new, gingerbread().strength(0.6f).noOcclusion());

	private static Block witch(String name, Function<Properties, Block> factory, Properties props) {
		Block block = block(name, factory, props);
		item(name, block);
		return block;
	}

	private static Properties gingerbread() {
		return Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.0f, 3.0f).sound(SoundType.PACKED_MUD);
	}

	private static Block gingerbread(String name, Function<Properties, Block> factory, Properties props) {
		Block block = block(name, factory, props);
		item(name, block, block instanceof DoorBlock ? DoubleHighBlockItem::new : BlockItem::new);
		GINGERBREAD.put(name, block);
		return block;
	}

	/** Christmas lights: one cell (no item of its own; placed by the light items). 2 states: lit. */
	public static final Block LIGHTS = block("lights", dev.xmas.block.LightsBlock::new,
			Properties.of().noCollision().noOcclusion().dynamicShape().strength(0.2f).sound(SoundType.LANTERN)
					.lightLevel(s -> s.getValue(dev.xmas.block.LightsBlock.LIT) ? dev.xmas.block.LightsBlock.LIGHT_LEVEL : 0)
					.pushReaction(PushReaction.POPPED).isRedstoneConductor(Blocks2::never).isSuffocating(Blocks2::never)
					.isViewBlocking((s, g, p, b) -> false));
	/** The light controller. 2 states: powered. */
	public static final Block LIGHT_CONTROLLER = block("light_controller", dev.xmas.block.LightControllerBlock::new,
			Properties.of().mapColor(WOOD).instrument(NoteBlockInstrument.BASS).strength(1.5f).sound(SoundType.WOOD));
	public static final Item LIGHT_CONTROLLER_ITEM = item("light_controller", LIGHT_CONTROLLER);

	/** The town light switch: sets when every joined controller on the server comes on. 1 state. */
	public static final Block TOWN_LIGHT_SWITCH = block("town_light_switch", dev.xmas.block.TownLightSwitchBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).strength(2.0f, 6.0f).sound(SoundType.LANTERN).noOcclusion());
	public static final Item TOWN_LIGHT_SWITCH_ITEM = item("town_light_switch", TOWN_LIGHT_SWITCH);

	/** Santa's Naughty and Nice Lists, for his office: nobody can carry them off. 4 states: facing. */
	public static final Block SANTAS_LIST = block("naughty_nice_list", dev.xmas.village.SantasListBlock::new,
			Properties.of().mapColor(MapColor.WOOD).strength(-1, 3_600_000).noLootTable().sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
	public static final Item SANTAS_LIST_ITEM = item("naughty_nice_list", SANTAS_LIST);

	/** A maypole, as many high as you like. 2 states: top. */
	public static final Block MAYPOLE = block("maypole", dev.xmas.maypole.MaypoleBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.BASS).strength(1.5f, 3.0f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
	public static final Item MAYPOLE_ITEM = item("maypole", MAYPOLE);

	/** The North Pole letterbox: post Christmas lists in it. 4 states: facing. */
	public static final Block LETTERBOX = block("north_pole_letterbox", dev.xmas.block.LetterboxBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).strength(2.0f, 6.0f).sound(SoundType.LANTERN).noOcclusion());
	public static final Item LETTERBOX_ITEM = item("north_pole_letterbox", LETTERBOX);

	/** Giant candy canes for the garden, one for each flavour; the glow berry one is a light. 12 states: part and facing. */
	public static final List<Block> GIANT_CANDY_CANES = List.of(giantCane("candy_cane", MapColor.COLOR_RED, 0),
			giantCane("glow_candy_cane", MapColor.COLOR_ORANGE, 12), giantCane("chorus_candy_cane", MapColor.COLOR_PURPLE, 0),
			giantCane("watermelon_candy_cane", MapColor.COLOR_PINK, 0), giantCane("sour_apple_candy_cane", MapColor.COLOR_LIGHT_GREEN, 0));

	private static Block giantCane(String cane, MapColor colour, int light) {
		Block block = block("giant_" + cane, dev.xmas.block.GiantCandyCaneBlock::new,
				Properties.of().mapColor(colour).strength(0.8f).sound(SoundType.BONE_BLOCK).noOcclusion().lightLevel(s -> light)
						.pushReaction(PushReaction.IMMOVEABLE).isRedstoneConductor(Blocks2::never).isSuffocating(Blocks2::never)
						.isViewBlocking((s, g, p, b) -> false));
		item("giant_" + cane, block);
		return block;
	}

	// Frostheim (owner, 2026-12-30): FROSTHEIM.md.
	/** Full blocks of candy cane, the trunks of the candy forest, one for each flavour. 3 states: axis. */
	public static final List<Block> CANDY_CANE_BLOCKS = List.of(caneBlock("candy_cane", MapColor.COLOR_RED, 0),
			caneBlock("glow_candy_cane", MapColor.COLOR_ORANGE, 12), caneBlock("chorus_candy_cane", MapColor.COLOR_PURPLE, 0),
			caneBlock("watermelon_candy_cane", MapColor.COLOR_PINK, 0), caneBlock("sour_apple_candy_cane", MapColor.COLOR_LIGHT_GREEN, 0));

	/** 324 states, as every wall has. */
	public static final Block CANDY_CANE_WALL = witch("candy_cane_wall", net.minecraft.world.level.block.WallBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).strength(0.8f).sound(SoundType.BONE_BLOCK).forceSolidOn());

	private static Block caneBlock(String cane, MapColor colour, int light) {
		return witch(cane + "_block", RotatedPillarBlock::new, Properties.of().mapColor(colour).strength(0.8f).sound(SoundType.BONE_BLOCK).lightLevel(s -> light));
	}

	/** A row of them, all lit, in a brick hearth opens the way to Frostheim. 4 states: axis and lit. */
	public static final Block YULE_LOG = witch("yule_log", dev.xmas.frostheim.YuleLogBlock::new,
			Properties.of().mapColor(BARK).instrument(NoteBlockInstrument.BASS).strength(1.0f).sound(SoundType.WOOD).noOcclusion()
					.lightLevel(s -> s.getValue(dev.xmas.frostheim.YuleLogBlock.LIT) ? 12 : 0));
	/** The same magic down the chimney of a fireplace in Frostheim (no item): drop in to go home. 1 state. */
	public static final Block CHIMNEY_PORTAL = block("chimney_portal", dev.xmas.frostheim.ChimneyPortalBlock::new,
			Properties.of().noCollision().noOcclusion().strength(-1.0f).sound(SoundType.GLASS).lightLevel(s -> 13).pushReaction(PushReaction.IMMOVEABLE).noLootTable());
	/** The magic fire in a lit fireplace (no item). 2 states: axis. */
	public static final Block FIREPLACE_PORTAL = block("fireplace_portal", dev.xmas.frostheim.FireplacePortalBlock::new,
			Properties.of().noCollision().noOcclusion().strength(-1.0f).sound(SoundType.GLASS).lightLevel(s -> 13).pushReaction(PushReaction.IMMOVEABLE).noLootTable());

	/** Sugar in any pattern of nine colours (owner, 2026-12-30). 4 states: facing. */
	public static final Block SUGAR_BLOCK = block("sugar_block", dev.xmas.sugar.SugarBlock::new,
			Properties.of().mapColor(MapColor.QUARTZ).strength(0.8f).sound(SoundType.BONE_BLOCK));
	public static final Item SUGAR_BLOCK_ITEM = item("sugar_block", SUGAR_BLOCK, (b, p) -> new BlockItem(b,
			p.component(dev.xmas.sugar.SugarPattern.TYPE, dev.xmas.sugar.SugarPattern.ALL_PLAIN)));

	/** The village wall (owner, 2026-12-30: like stone bricks). Not slippery, and light doesn't melt them. */
	public static final Block ICE_BRICKS = witch("ice_bricks", Block::new, iceBricks());
	public static final Block ICE_BRICK_STAIRS = witch("ice_brick_stairs", p -> new StairBlock(ICE_BRICKS.defaultBlockState(), p) {}, iceBricks());
	public static final Block ICE_BRICK_SLAB = witch("ice_brick_slab", SlabBlock::new, iceBricks());
	public static final Block ICE_BRICK_WALL = witch("ice_brick_wall", net.minecraft.world.level.block.WallBlock::new, iceBricks().forceSolidOn());

	/** So a big wall isn't all one texture (owner, 2026-12-30). */
	public static final Block CRACKED_ICE_BRICKS = witch("cracked_ice_bricks", Block::new, iceBricks());
	public static final Block SNOWY_ICE_BRICKS = witch("snowy_ice_bricks", Block::new, iceBricks());
	public static final Block CHISELED_ICE_BRICKS = witch("chiseled_ice_bricks", Block::new, iceBricks());
	public static final Block POLISHED_ICE = witch("polished_ice", Block::new, iceBricks());

	/** Round-ended red tiles, first for Santa's workshop (owner, 2026-12-30). */
	public static final Block RED_ROOF_TILES = witch("red_roof_tiles", Block::new, redTiles());
	public static final Block RED_ROOF_TILE_STAIRS = witch("red_roof_tile_stairs", p -> new StairBlock(RED_ROOF_TILES.defaultBlockState(), p) {}, redTiles());
	public static final Block RED_ROOF_TILE_SLAB = witch("red_roof_tile_slab", SlabBlock::new, redTiles());

	private static Properties redTiles() {
		return Properties.of().mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(1.5f, 6.0f).sound(SoundType.DEEPSLATE_TILES);
	}

	/** Snow lying on stairs (owner, 2026-12-31). 1 state, no item: the stairs under it say how it lies. */
	public static final Block STAIR_SNOW = block("stair_snow", dev.xmas.snow.StairSnowBlock::new,
			Properties.of().mapColor(MapColor.SNOW).replaceable().forceSolidOff().randomTicks().strength(0.1f).requiresCorrectToolForDrops().sound(SoundType.SNOW)
					.noOcclusion().dynamicShape().pushReaction(PushReaction.POPPED).isSuffocating(Blocks2::never).isRedstoneConductor(Blocks2::never)
					.isViewBlocking((s, g, p, b) -> false));

	/** Heads carved in ice (owner, 2026-12-30): one all round, or all four on one block, which has 4 states: facing. */
	public static final Block SANTA_ICE_CARVING = witch("santa_ice_carving", Block::new, iceBricks());
	public static final Block MRS_CLAUS_ICE_CARVING = witch("mrs_claus_ice_carving", Block::new, iceBricks());
	public static final Block ELF_ICE_CARVING = witch("elf_ice_carving", Block::new, iceBricks());
	public static final Block REINDEER_ICE_CARVING = witch("reindeer_ice_carving", Block::new, iceBricks());
	public static final Block ICE_CARVING = witch("ice_carving", net.minecraft.world.level.block.GlazedTerracottaBlock::new, iceBricks());

	private static Properties iceBricks() {
		return Properties.of().mapColor(MapColor.ICE).strength(1.5f, 6.0f).sound(SoundType.GLASS);
	}

	/** One tall leaf of a great pair of doors, moved by redstone (owner, 2026-12-30). 4 states: the side it stands against. */
	public static final Block GRAND_DOOR = block("grand_door", p -> new dev.xmas.door.GrandDoorBlock(dev.xmas.door.GrandDoorBlock.GRAND, p), tallDoor());
	public static final Item GRAND_DOOR_ITEM = item("grand_door", GRAND_DOOR, dev.xmas.door.GrandDoorItem::new);

	/** A smaller leaf with half of a round top, opened by hand or redstone (owner, 2026-12-31). 4 states, as above. */
	public static final Block ARCHED_DOOR = block("arched_door", p -> new dev.xmas.door.GrandDoorBlock(dev.xmas.door.GrandDoorBlock.ARCHED, p), tallDoor());
	public static final Item ARCHED_DOOR_ITEM = item("arched_door", ARCHED_DOOR, dev.xmas.door.GrandDoorItem::new);

	private static Properties tallDoor() {
		return Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(3.0f).sound(SoundType.WOOD).noOcclusion().forceSolidOn()
				.pushReaction(PushReaction.IMMOVEABLE).isRedstoneConductor(Blocks2::never).isSuffocating(Blocks2::never).isViewBlocking((s, g, p, b) -> false);
	}

	/** An inflatable lawn ornament. 2 states: lit; the shape is in the block entity. */
	public static final Block INFLATABLE = block("inflatable", dev.xmas.inflatable.InflatableBlock::new,
			Properties.of().mapColor(MapColor.WOOL).strength(0.4f).sound(SoundType.WOOL).noOcclusion().dynamicShape().noLootTable().bounceRestitution(0.8f)
					.lightLevel(s -> s.getValue(dev.xmas.inflatable.InflatableBlock.LIT) ? dev.xmas.inflatable.InflatableBlock.LIGHT : 0)
					.pushReaction(PushReaction.IMMOVEABLE).isRedstoneConductor(Blocks2::never).isSuffocating(Blocks2::never)
					.isViewBlocking((s, g, p, b) -> false));
	public static final Item INFLATABLE_ITEM = item("inflatable", INFLATABLE, dev.xmas.inflatable.InflatableItem::new);

	/** A snowman being built out of two snow blocks (no item; drops what it was made of). 2 states: half. */
	public static final Block SNOWMAN = block("snowman", dev.xmas.snow.SnowmanBlock::new,
			Properties.of().mapColor(MapColor.SNOW).strength(0.4f).sound(SoundType.SNOW).noOcclusion().noLootTable()
					.pushReaction(PushReaction.POPPED).isRedstoneConductor(Blocks2::never).isSuffocating(Blocks2::never)
					.isViewBlocking((s, g, p, b) -> false));

	/** A mug set down (no item of its own: the mug is in the block entity), and a plate for Santa's treats. 1 state each. */
	public static final Block SET_DOWN_MUG = block("set_down_mug", p -> new dev.xmas.treats.TreatsBlock(false, p), treatsProps().noLootTable());
	public static final Block PLATE = block("plate", p -> new dev.xmas.treats.TreatsBlock(true, p), treatsProps());
	public static final Item PLATE_ITEM = item("plate", PLATE);

	/** Christmas dinner (owner, 2026-12-29): set down and cut into pieces. The cakes have 7 states each, the roasts 16. */
	public static final Block CHOCOLATE_CAKE = block("chocolate_cake", p -> new dev.xmas.block.FeastBlock.Cake(gone -> ModItems.CHOCOLATE_CAKE_SLICE, 8, p), feastProps(MapColor.COLOR_BROWN));
	public static final Block FRUIT_CAKE = block("fruit_cake", p -> new dev.xmas.block.FeastBlock.Cake(gone -> ModItems.FRUIT_CAKE_SLICE, 7, p), feastProps(MapColor.SNOW));
	public static final Block PAVLOVA = block("pavlova", p -> new dev.xmas.block.FeastBlock.Cake(gone -> ModItems.PAVLOVA_SLICE, 6, p), feastProps(MapColor.SNOW));
	public static final Block HAM = block("ham", p -> new dev.xmas.block.FeastBlock.Roast(gone -> ModItems.HAM_SLICE, p), feastProps(MapColor.COLOR_PINK));
	public static final Block TURKEY = block("turkey", p -> new dev.xmas.block.FeastBlock.Roast(gone -> gone < 2 ? ModItems.TURKEY_LEG : ModItems.TURKEY_SLICE, p), feastProps(MapColor.COLOR_ORANGE));
	public static final java.util.List<Block> FEAST = java.util.List.of(HAM, TURKEY, CHOCOLATE_CAKE, FRUIT_CAKE, PAVLOVA);

	static {
		FEAST.forEach(food -> item(BuiltInRegistries.BLOCK.getKey(food).getPath(), food, (b, p) -> new dev.xmas.item.FeastItem(b, p.stacksTo(1))));
	}

	private static Properties feastProps(MapColor colour) {
		return Properties.of().mapColor(colour).forceSolidOn().strength(0.5f).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.POPPED);
	}

	private static Properties treatsProps() {
		return Properties.of().mapColor(MapColor.QUARTZ).instabreak().sound(SoundType.DECORATED_POT).noOcclusion().pushReaction(PushReaction.POPPED);
	}

	/** Presents, one block per size (1 state each); colour, label and items are in the block entity. */
	public static final Block SMALL_PRESENT = presentBlock(dev.xmas.gift.PresentSize.SMALL);
	public static final Item SMALL_PRESENT_ITEM = item("small_present", SMALL_PRESENT, dev.xmas.item.GiftItem::new);
	public static final Block MEDIUM_PRESENT = presentBlock(dev.xmas.gift.PresentSize.MEDIUM);
	public static final Item MEDIUM_PRESENT_ITEM = item("medium_present", MEDIUM_PRESENT, dev.xmas.item.GiftItem::new);
	public static final Block LARGE_PRESENT = presentBlock(dev.xmas.gift.PresentSize.LARGE);
	public static final Item LARGE_PRESENT_ITEM = item("large_present", LARGE_PRESENT, dev.xmas.item.GiftItem::new);
	/** A stocking on a wall. 4 states: facing. */
	public static final Block STOCKING = block("stocking", dev.xmas.block.StockingBlock::new, giftProps(MapColor.COLOR_RED));
	public static final Item STOCKING_ITEM = item("stocking", STOCKING, dev.xmas.item.GiftItem::new);

	public static Block present(dev.xmas.gift.PresentSize size) {
		return switch (size) {
			case SMALL -> SMALL_PRESENT;
			case MEDIUM -> MEDIUM_PRESENT;
			case LARGE -> LARGE_PRESENT;
		};
	}

	private static Block presentBlock(dev.xmas.gift.PresentSize size) {
		return block(size.blockName, p -> new dev.xmas.block.PresentBlock(size, p), giftProps(MapColor.COLOR_RED));
	}

	/**
	 * Presents and stockings: soft to break for those allowed, but blast-proof (like bedrock: explosions never
	 * destroy them) and pistons can't move them.
	 */
	private static Properties giftProps(MapColor colour) {
		return Properties.of().mapColor(colour).strength(0.8f, 3_600_000f).sound(SoundType.WOOL).noOcclusion()
				.pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Properties log(MapColor top, MapColor side) {
		return Properties.of()
				.mapColor(state -> state.hasProperty(RotatedPillarBlock.AXIS)
						&& state.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y ? side
						: state.hasProperty(RotatedPillarBlock.AXIS) ? top : side)
				.instrument(NoteBlockInstrument.BASS).strength(2.0f).sound(SoundType.WOOD).ignitedByLava();
	}

	private static Properties planks() {
		return Properties.of().mapColor(WOOD).instrument(NoteBlockInstrument.BASS)
				.strength(2.0f, 3.0f).sound(SoundType.WOOD).ignitedByLava();
	}

	private static Properties needles() {
		return Properties.of().mapColor(MapColor.PLANT).strength(0.2f).randomTicks().sound(SoundType.GRASS)
				.noOcclusion().isValidSpawn(Blocks2::ocelotOrParrot).isSuffocating(Blocks2::never)
				.ignitedByLava().pushReaction(PushReaction.POPPED)
				.isRedstoneConductor(Blocks2::never);
	}

	private static Block block(String name, Function<Properties, Block> factory, Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Xmas.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	private static Item item(String name, Block block) {
		return item(name, block, BlockItem::new);
	}

	private static Item item(String name, Block block, BiFunction<Block, Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, key,
				factory.apply(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
		TAB_ITEMS.add(item);
		return item;
	}

	/** Property predicates, as vanilla's private ones in Blocks. */
	private static final class Blocks2 {
		static boolean never(net.minecraft.world.level.block.state.BlockState s, net.minecraft.world.level.BlockGetter g,
				net.minecraft.core.BlockPos p) {
			return false;
		}

		static Boolean never(net.minecraft.world.level.block.state.BlockState s, net.minecraft.world.level.BlockGetter g,
				net.minecraft.core.BlockPos p, net.minecraft.world.entity.EntityType<?> t) {
			return false;
		}

		static Boolean ocelotOrParrot(net.minecraft.world.level.block.state.BlockState s, net.minecraft.world.level.BlockGetter g,
				net.minecraft.core.BlockPos p, net.minecraft.world.entity.EntityType<?> t) {
			return t == net.minecraft.world.entity.EntityTypes.OCELOT || t == net.minecraft.world.entity.EntityTypes.PARROT;
		}
	}

	public static void init() {}
}
