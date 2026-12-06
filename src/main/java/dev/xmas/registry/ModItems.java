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

	/** Who a present or stocking is for (and who it's from, and whether it's been opened). */
	public static final DataComponentType<dev.xmas.gift.GiftLabel> GIFT_LABEL = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("gift_label"),
			DataComponentType.<dev.xmas.gift.GiftLabel>builder().persistent(dev.xmas.gift.GiftLabel.CODEC)
					.networkSynchronized(dev.xmas.gift.GiftLabel.STREAM_CODEC).cacheEncoding().build());

	private static final ResourceKey<Item> CHRISTMAS_TREE_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("christmas_tree"));
	public static final Item CHRISTMAS_TREE = Registry.register(BuiltInRegistries.ITEM, CHRISTMAS_TREE_KEY,
			new ChristmasTreeItem(new Item.Properties().setId(CHRISTMAS_TREE_KEY).stacksTo(1)));

	/** The light items, one per kind (string kinds first). */
	private static final java.util.Map<dev.xmas.lights.LightKind, Item> LIGHT_ITEMS = new java.util.EnumMap<>(dev.xmas.lights.LightKind.class);
	public static final Item STRING_LIGHTS = light(dev.xmas.lights.LightKind.MULTI);
	public static final Item WARM_WHITE_STRING_LIGHTS = light(dev.xmas.lights.LightKind.WARM_WHITE);
	public static final Item ICICLE_LIGHTS = light(dev.xmas.lights.LightKind.ICICLE);
	public static final Item STAR_LIGHTS = light(dev.xmas.lights.LightKind.STAR);
	public static final Item POWER_CABLE = light(dev.xmas.lights.LightKind.CABLE);

	private static Item light(dev.xmas.lights.LightKind kind) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(kind.itemName));
		Item item = Registry.register(BuiltInRegistries.ITEM, key,
				new dev.xmas.item.LightItem(kind, new Item.Properties().setId(key)));
		LIGHT_ITEMS.put(kind, item);
		ModBlocks.TAB_ITEMS.add(item);
		return item;
	}

	public static Item lightItem(dev.xmas.lights.LightKind kind) {
		return LIGHT_ITEMS.getOrDefault(kind, net.minecraft.world.item.Items.AIR);
	}

	/** Candy cane: edible like a cookie, and hooks straight over a branch when hung on a tree. */
	private static final ResourceKey<Item> CANDY_CANE_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("candy_cane"));
	public static final Item CANDY_CANE = registerTab(Registry.register(BuiltInRegistries.ITEM, CANDY_CANE_KEY,
			new Item(new Item.Properties().setId(CANDY_CANE_KEY).food(net.minecraft.world.food.Foods.COOKIE))));

	private static Item registerTab(Item item) {
		ModBlocks.TAB_ITEMS.add(item);
		return item;
	}

	/** The creative tab's sample: a full 10-block tree. */
	public static ItemStack sampleTree() {
		ItemStack stack = new ItemStack(CHRISTMAS_TREE);
		stack.set(CHRISTMAS_TREE_DATA, ChristmasTree.full(2026L, 10, 10));
		return stack;
	}

	public static void init() {}
}
