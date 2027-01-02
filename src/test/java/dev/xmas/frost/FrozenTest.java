// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FrozenTest {
	@Test
	void threeHitsCloseTogetherFreezeAndThenNotForAWhile() {
		Frozen.Cold cold = new Frozen.Cold();
		assertFalse(cold.hit(1_000, false));
		assertFalse(cold.hit(1_040, false));
		assertTrue(cold.hit(1_080, false));
		for (int t = 1_081; t < 1_080 + Frozen.LASTS + Frozen.SAFE; t += 20) assertFalse(cold.hit(t, false), "at " + t);
		int after = 1_080 + Frozen.LASTS + Frozen.SAFE;
		assertFalse(cold.hit(after, false));
		assertFalse(cold.hit(after + 1, false));
		assertTrue(cold.hit(after + 2, false));
	}

	@Test
	void hitsFarApartDoNotAddUp() {
		Frozen.Cold cold = new Frozen.Cold();
		for (int t = 1_000; t < 5_000; t += Frozen.WITHIN + 1) assertFalse(cold.hit(t, false));
	}

	@Test
	void warmClothesTakeMore() {
		Frozen.Cold cold = new Frozen.Cold();
		for (int i = 0; i < Frozen.WARM_HITS - 1; i++) assertFalse(cold.hit(1_000 + i, true));
		assertTrue(cold.hit(1_010, true));
	}

	@Test
	void aCrystalBowFreezesAtOnceOrNotAtAll() {
		Frozen.Cold cold = new Frozen.Cold();
		assertFalse(cold.struck(1_000, CrystalBow.FREEZES, false, Frozen.MOB_LASTS));
		assertFalse(cold.struck(1_000, CrystalBow.FREEZES * 0.6F, true, Frozen.MOB_LASTS), "warm clothes");
		assertTrue(cold.struck(1_000, CrystalBow.FREEZES * 0.6F, false, Frozen.MOB_LASTS));
		int after = 1_000 + Frozen.MOB_LASTS + Frozen.BETWEEN;
		assertFalse(cold.struck(after - 1, 0, false, Frozen.MOB_LASTS), "not again so soon");
		assertFalse(cold.hit(after - 1, false), "nor by ice skeletons");
		assertTrue(cold.struck(after, 0, false, Frozen.MOB_LASTS));
	}
}
