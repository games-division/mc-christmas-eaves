// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.treats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Owner, 2026-12-24: hot chocolate for Santa, and plates of cookies and carrots for him and the reindeer. */
class SantaTreatsTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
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
}
