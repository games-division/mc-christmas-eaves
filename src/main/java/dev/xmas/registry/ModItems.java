// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.item.ChristmasTreeItem;
import dev.xmas.tree.ChristmasTree;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The Christmas tree item and its data component. */
public final class ModItems {
	private ModItems() {}

	/** The whole tree a Christmas tree item carries (seed, height, max height, which shape positions). */
	public static final DataComponentType<ChristmasTree> CHRISTMAS_TREE_DATA = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("christmas_tree"),
			DataComponentType.<ChristmasTree>builder().persistent(ChristmasTree.CODEC)
					.networkSynchronized(ChristmasTree.STREAM_CODEC).cacheEncoding().build());

	private static final ResourceKey<Item> CHRISTMAS_TREE_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("christmas_tree"));
	public static final Item CHRISTMAS_TREE = Registry.register(BuiltInRegistries.ITEM, CHRISTMAS_TREE_KEY,
			new ChristmasTreeItem(new Item.Properties().setId(CHRISTMAS_TREE_KEY).stacksTo(1)));

	/** The creative tab's sample: a full 10-block tree. */
	public static ItemStack sampleTree() {
		ItemStack stack = new ItemStack(CHRISTMAS_TREE);
		stack.set(CHRISTMAS_TREE_DATA, ChristmasTree.full(2026L, 10, 10));
		return stack;
	}

	public static void init() {}
}
