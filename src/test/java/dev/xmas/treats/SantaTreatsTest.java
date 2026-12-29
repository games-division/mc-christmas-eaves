// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.treats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Owner, 2026-12-24: hot chocolate for Santa, and plates of cookies and carrots for him and the reindeer. */
class SantaTreatsTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
		// Tags come with a world too: here a book is another mod's pie block, and paper its juice.
		var items = (MappedRegistry<Item>) BuiltInRegistries.ITEM;
		items.bindAllTagsToEmpty();
		items.freeze();
		items.prepareTagReload(new TagLoader.LoadResult<>(Registries.ITEM,
				Map.of(ConventionalItemTags.EDIBLE_WHEN_PLACED_FOODS, List.of(items.wrapAsHolder(Items.BOOK)),
						ConventionalItemTags.DRINKS, List.of(items.wrapAsHolder(Items.PAPER))))).apply();
	}

	private static TreatsBlockEntity mug(String item) {
		var be = new TreatsBlockEntity(BlockPos.ZERO, ModBlocks.SET_DOWN_MUG.defaultBlockState());
		be.setMug(new ItemStack(item.endsWith("full") ? ModItems.HOT_CHOCOLATES.get("santa_mug") : ModItems.MUGS.get("santa_mug")), 200);
		return be;
	}

	@Test
	void santaDrinksTheHotChocolateAndLeavesTheSameMug() {
		var be = mug("full");
		assertEquals(new TreatsBlockEntity.Enjoyed(true, false, false), be.enjoy());
		assertTrue(be.mug().is(ModItems.MUGS.get("santa_mug")));
		assertEquals(TreatsBlockEntity.Enjoyed.NOTHING, be.enjoy());
		assertEquals(TreatsBlockEntity.Enjoyed.NOTHING, mug("empty").enjoy());
	}

	@Test
	void aPlateHoldsFourAndIsClearedToCrumbs() {
		var be = new TreatsBlockEntity(BlockPos.ZERO, ModBlocks.PLATE.defaultBlockState());
		assertEquals(TreatsBlockEntity.Enjoyed.NOTHING, be.enjoy());
		assertFalse(be.crumbs());
		for (int i = 0; i < 4; i++) {
			assertTrue(be.add(new ItemStack(i < 2 ? Items.COOKIE : Items.CARROT)));
		}
		assertFalse(be.add(new ItemStack(Items.COOKIE)));
		assertTrue(be.takeLast().is(Items.CARROT));
		assertEquals(new TreatsBlockEntity.Enjoyed(false, true, true), be.enjoy());
		assertTrue(be.crumbs());
		assertTrue(be.items().stream().allMatch(ItemStack::isEmpty));
		assertTrue(be.add(new ItemStack(Items.CARROT)));
		assertFalse(be.crumbs());
		assertEquals(new TreatsBlockEntity.Enjoyed(false, false, true), be.enjoy());
	}

	/** Owner, 2026-12-29: any food, not only cookies and carrots. */
	@Test
	void anyFoodGoesOnAPlate() {
		for (var food : List.of(Items.COOKIE, Items.CARROT, Items.COOKED_BEEF, Items.PUMPKIN_PIE, Items.APPLE, Items.CAKE, Items.MUSHROOM_STEW,
				ModItems.GINGERBREAD_MAN, ModItems.CANDY_CANE, ModItems.MARSHMALLOW)) {
			assertTrue(ModItems.goesOnPlate(new ItemStack(food)), food.toString());
		}
		for (var other : List.of(Items.STICK, Items.BOWL, Items.HONEY_BOTTLE, Items.MILK_BUCKET, Items.POTION, ModItems.HOT_CHOCOLATE, ModItems.GINGERBREAD_DOUGH)) {
			assertFalse(ModItems.goesOnPlate(new ItemStack(other)), other.toString());
		}
		assertFalse(ModItems.goesOnPlate(ItemStack.EMPTY));
	}

	/** Owner, 2026-12-29: other mods' food too, but no drinks. */
	@Test
	void otherModsFoodGoesOnButNotTheirDrinks() {
		var food = new FoodProperties.Builder().nutrition(4).build();
		assertTrue(ModItems.goesOnPlate(modded(Items.STICK, food, Consumables.DEFAULT_FOOD)));
		assertTrue(ModItems.goesOnPlate(modded(Items.STICK, food, null)));
		assertTrue(ModItems.goesOnPlate(modded(Items.STICK, null, Consumables.DEFAULT_FOOD)));
		assertTrue(ModItems.goesOnPlate(new ItemStack(Items.BOOK))); // tagged as edible when placed
		assertFalse(ModItems.goesOnPlate(modded(Items.STICK, food, Consumables.DEFAULT_DRINK)));
		assertFalse(ModItems.goesOnPlate(modded(Items.PAPER, food, Consumables.DEFAULT_FOOD))); // tagged as a drink
	}

	private static ItemStack modded(Item item, FoodProperties food, Consumable use) {
		var stack = new ItemStack(item);
		stack.set(DataComponents.FOOD, food);
		stack.set(DataComponents.CONSUMABLE, use);
		return stack;
	}

	@Test
	void santaLeavesTheBowl() {
		var be = new TreatsBlockEntity(BlockPos.ZERO, ModBlocks.PLATE.defaultBlockState());
		be.add(new ItemStack(Items.MUSHROOM_STEW));
		be.add(new ItemStack(Items.COOKED_BEEF));
		assertEquals(new TreatsBlockEntity.Enjoyed(false, true, false), be.enjoy());
		assertTrue(be.items().get(0).is(Items.BOWL) && be.items().get(1).isEmpty());
		assertEquals(TreatsBlockEntity.Enjoyed.NOTHING, be.enjoy()); // an empty bowl isn't a treat
		assertTrue(be.items().get(0).is(Items.BOWL));
	}
}
