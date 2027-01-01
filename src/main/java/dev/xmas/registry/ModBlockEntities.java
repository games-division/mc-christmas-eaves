// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.block.entity.RadiataRootBlockEntity;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Block entity types. */
public final class ModBlockEntities {
	private ModBlockEntities() {}

	public static final BlockEntityType<RadiataRootBlockEntity> RADIATA_ROOT = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("radiata_root"),
			new BlockEntityType<>(RadiataRootBlockEntity::new, Set.of(ModBlocks.RADIATA_ROOT_LOG)));

	public static final BlockEntityType<dev.xmas.block.entity.ChristmasTreeBlockEntity> CHRISTMAS_TREE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("christmas_tree"),
			new BlockEntityType<>(dev.xmas.block.entity.ChristmasTreeBlockEntity::new, Set.of(ModBlocks.CHRISTMAS_TREE)));

	public static final BlockEntityType<dev.xmas.block.entity.LightsBlockEntity> LIGHTS = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("lights"),
			new BlockEntityType<>(dev.xmas.block.entity.LightsBlockEntity::new, Set.of(ModBlocks.LIGHTS)));

	public static final BlockEntityType<dev.xmas.block.entity.LightControllerBlockEntity> LIGHT_CONTROLLER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("light_controller"),
			new BlockEntityType<>(dev.xmas.block.entity.LightControllerBlockEntity::new, Set.of(ModBlocks.LIGHT_CONTROLLER)));

	/** Presents and stockings (one type; the block says how many slots and whether it waits for Christmas). */
	public static final BlockEntityType<dev.xmas.block.entity.GiftBlockEntity> GIFT = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("gift"),
			new BlockEntityType<>(dev.xmas.block.entity.GiftBlockEntity::new, Set.of(ModBlocks.SMALL_PRESENT,
					ModBlocks.MEDIUM_PRESENT, ModBlocks.LARGE_PRESENT, ModBlocks.STOCKING)));

	/** A mug set down, or a plate and its treats. */
	public static final BlockEntityType<dev.xmas.treats.TreatsBlockEntity> TREATS = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("treats"),
			new BlockEntityType<>(dev.xmas.treats.TreatsBlockEntity::new, Set.of(ModBlocks.SET_DOWN_MUG, ModBlocks.PLATE)));

	public static final BlockEntityType<dev.xmas.inflatable.InflatableBlockEntity> INFLATABLE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("inflatable"),
			new BlockEntityType<>(dev.xmas.inflatable.InflatableBlockEntity::new, Set.of(ModBlocks.INFLATABLE)));

	/** A snowman being built (in its lower block). */
	public static final BlockEntityType<dev.xmas.snow.SnowmanBlockEntity> SNOWMAN = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("snowman"),
			new BlockEntityType<>(dev.xmas.snow.SnowmanBlockEntity::new, Set.of(ModBlocks.SNOWMAN)));

	public static final BlockEntityType<dev.xmas.witch.WitchOvenBlockEntity> WITCH_OVEN = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("witch_oven"),
			new BlockEntityType<>(dev.xmas.witch.WitchOvenBlockEntity::new, Set.of(ModBlocks.WITCH_OVEN)));

	/** Each block of a grand door; the foot of the hinge draws it. */
	public static final BlockEntityType<dev.xmas.door.GrandDoorBlockEntity> GRAND_DOOR = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("grand_door"),
			new BlockEntityType<>(dev.xmas.door.GrandDoorBlockEntity::new, Set.of(ModBlocks.GRAND_DOOR, ModBlocks.ARCHED_DOOR)));

	/** The pattern of a sugar block. */
	public static final BlockEntityType<dev.xmas.sugar.SugarBlockEntity> SUGAR = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("sugar_block"),
			new BlockEntityType<>(dev.xmas.sugar.SugarBlockEntity::new, Set.of(ModBlocks.SUGAR_BLOCK)));

	/** The ribbons on a maypole. */
	public static final BlockEntityType<dev.xmas.maypole.MaypoleBlockEntity> MAYPOLE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("maypole"),
			new BlockEntityType<>(dev.xmas.maypole.MaypoleBlockEntity::new, Set.of(ModBlocks.MAYPOLE)));

	public static void init() {}
}
