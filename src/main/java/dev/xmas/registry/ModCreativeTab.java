// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.inflatable.Inflatable;
import dev.xmas.inflatable.InflatableItem;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

/** The creative inventory tabs: everything, and the inflatables. */
public final class ModCreativeTab {
	private ModCreativeTab() {}

	public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Xmas.id("xmas"));
	/** (Tabs go in order of id, so this comes second.) Every inflatable, so they don't fill the main tab (owner, 2026-12-24). */
	public static final ResourceKey<CreativeModeTab> INFLATABLES = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Xmas.id("xmas_inflatables"));

	public static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY, FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.xmas"))
				.icon(() -> new ItemStack(ModItems.CHRISTMAS_TREE))
				.displayItems((params, output) -> {
					for (Item item : ModBlocks.TAB_ITEMS) {
						if (item != ModBlocks.INFLATABLE_ITEM) { // has a tab of its own
							output.accept(item);
						}
					}
					output.accept(ModItems.sampleTree());
					for (String stripes : new String[] {"SSSSSRSRR", "RRRRRSRSS", "SSRSRSRSS"}) { // candy cane sugar: wide stripes (two blocks) and thin
						output.accept(dev.xmas.sugar.SugarBlock.stack(new dev.xmas.sugar.SugarPattern(stripes.chars()
								.mapToObj(c -> c == 'R' ? net.minecraft.world.item.DyeColor.RED.ordinal() : dev.xmas.sugar.SugarPattern.PLAIN).toList())));
					}
					for (dev.xmas.star.Speckle s : dev.xmas.star.Speckle.values()) { // one of each speckle; the rest are crafted
						ItemStack star = new ItemStack(ModItems.STARS.get("quartz"));
						star.set(ModItems.SPECKLE, s);
						output.accept(star);
					}
					// Every dye colour for each present size and the stocking (more shades: mix dyes in a crafting grid).
					for (Item gift : new Item[] {ModBlocks.SMALL_PRESENT_ITEM, ModBlocks.MEDIUM_PRESENT_ITEM,
							ModBlocks.LARGE_PRESENT_ITEM, ModBlocks.STOCKING_ITEM}) {
						for (net.minecraft.world.item.DyeColor c : net.minecraft.world.item.DyeColor.values()) {
							output.accept(net.minecraft.world.item.component.DyedItemColor.applyDyes(new ItemStack(gift),
									java.util.List.of(c)));
						}
					}
				})
				.build());
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, INFLATABLES, FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.xmas.inflatables"))
				.icon(() -> inflatable(Inflatable.SANTA))
				.displayItems((params, output) -> {
					output.accept(ModBlocks.INFLATABLE_ITEM);
					for (Identifier shape : List.of(Inflatable.SANTA, Inflatable.REINDEER, Inflatable.SLEIGH, BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.SNOW_PERSON))) {
						output.accept(inflatable(shape));
					}
					mobs(params.enabledFeatures()).forEach(mob -> output.accept(inflatable(BuiltInRegistries.ENTITY_TYPE.getKey(mob))));
				})
				.build());
	}

	/** Every mob, other mods' included, by name: whatever has a spawn egg, and the illusioner, which hasn't. */
	private static List<EntityType<?>> mobs(FeatureFlagSet enabled) {
		return BuiltInRegistries.ENTITY_TYPE.stream()
				.filter(t -> t == EntityTypes.ILLUSIONER || SpawnEggItem.byId(t).isPresent())
				.filter(t -> t != ModEntities.REINDEER) // Santa's is in there already
				.filter(t -> t.requiredFeatures().isSubsetOf(enabled) && !t.builtInRegistryHolder().is(InflatableItem.NOT_INFLATABLE))
				.sorted(Comparator.comparing((EntityType<?> t) -> t.getDescription().getString())).<EntityType<?>>map(t -> t).toList();
	}

	private static ItemStack inflatable(Identifier shape) {
		ItemStack stack = new ItemStack(ModBlocks.INFLATABLE_ITEM);
		stack.set(ModItems.INFLATABLE_SHAPE, Inflatable.of(shape));
		return stack;
	}
}
