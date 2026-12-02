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
					// A few wrapped colours to start with (any colour: craft with dyes).
					for (net.minecraft.world.item.DyeColor c : new net.minecraft.world.item.DyeColor[] {
							net.minecraft.world.item.DyeColor.GREEN, net.minecraft.world.item.DyeColor.BLUE,
							net.minecraft.world.item.DyeColor.YELLOW, net.minecraft.world.item.DyeColor.PURPLE}) {
						for (Item present : new Item[] {ModBlocks.SMALL_PRESENT_ITEM, ModBlocks.MEDIUM_PRESENT_ITEM,
								ModBlocks.LARGE_PRESENT_ITEM}) {
							output.accept(net.minecraft.world.item.component.DyedItemColor.applyDyes(new ItemStack(present),
									java.util.List.of(c)));
						}
					}
				})
				.build());
	}
}
