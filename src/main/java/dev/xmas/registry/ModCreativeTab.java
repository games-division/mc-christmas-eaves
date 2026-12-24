// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The "XMAS" creative inventory tab. */
public final class ModCreativeTab {
	private ModCreativeTab() {}

	public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Xmas.id("xmas"));

	public static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY, FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.xmas"))
				.icon(() -> new ItemStack(ModItems.CHRISTMAS_TREE))
				.displayItems((params, output) -> {
					for (Item item : ModBlocks.TAB_ITEMS) output.accept(item);
					output.accept(ModItems.sampleTree());
					for (dev.xmas.star.Speckle s : dev.xmas.star.Speckle.values()) { // one of each speckle; the rest are crafted
						ItemStack star = new ItemStack(ModItems.STARS.get("quartz"));
						star.set(ModItems.SPECKLE, s);
						output.accept(star);
					}
					// Ready-made inflatables (owner's list, 2026-12-24); any other mob: use a blank one on it.
					for (String shape : new String[] {"xmas:santa", "xmas:reindeer", "xmas:sleigh", "xmas:snowman", "creeper", "zombie",
							"witch", "dolphin", "ghast", "blaze", "piglin", "pig", "sheep"}) {
						ItemStack inflatable = new ItemStack(ModBlocks.INFLATABLE_ITEM);
						inflatable.set(ModItems.INFLATABLE_SHAPE,
								dev.xmas.inflatable.Inflatable.of(net.minecraft.resources.Identifier.parse(shape)));
						output.accept(inflatable);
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
	}
}
