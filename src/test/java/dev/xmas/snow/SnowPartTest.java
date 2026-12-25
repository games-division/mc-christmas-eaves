// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import static org.junit.jupiter.api.Assertions.*;

import dev.xmas.registry.CandyCaneTest;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SnowPartTest {
	@BeforeAll
	static void bootstrap() {
		CandyCaneTest.start();
	}

	@Test
	void takesTwoSticksButOneCarrot() {
		ItemStack stick = new ItemStack(Items.STICK), carrot = new ItemStack(Items.CARROT);
		int parts = 0;
		assertEquals(SnowPart.RIGHT_ARM, SnowPart.next(stick, parts));
		parts |= SnowPart.RIGHT_ARM.bit();
		assertEquals(SnowPart.LEFT_ARM, SnowPart.next(stick, parts));
		parts |= SnowPart.LEFT_ARM.bit();
		assertNull(SnowPart.next(stick, parts));
		assertEquals(SnowPart.CARROT, SnowPart.next(carrot, parts));
		assertNull(SnowPart.next(carrot, parts | SnowPart.CARROT.bit()));
		assertNull(SnowPart.next(new ItemStack(Items.DIRT), 0));
		ItemStack bush = new ItemStack(Items.DEAD_BUSH);
		assertEquals(SnowPart.RIGHT_ARM, SnowPart.next(bush, 0));
		assertEquals(SnowPart.LEFT_ARM, SnowPart.next(bush, SnowPart.RIGHT_ARM.bit()));
		assertNull(SnowPart.next(bush, SnowPart.RIGHT_ARM.bit() | SnowPart.LEFT_ARM.bit()));
		assertEquals(SnowPart.COAL, SnowPart.next(new ItemStack(Items.CHARCOAL), 0));
	}

	@Test
	void knowsWhatIsMissing() {
		assertEquals(List.of(), SnowPart.missing(SnowPart.ALL));
		assertEquals(List.of(SnowPart.COAL, SnowPart.LEFT_ARM), SnowPart.missing(SnowPart.CARROT.bit() | SnowPart.RIGHT_ARM.bit()));
	}
}
