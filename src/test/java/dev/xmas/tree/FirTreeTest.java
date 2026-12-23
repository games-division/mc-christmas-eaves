// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FirTreeTest {
	/** Owner, 2026-12-23: 3-4 blocks high (3, or 4 with its pot), and small enough for the corner of a room. */
	@Test
	void everyTreeIsThreeHighAndFitsAThreeByThreeSpace() {
		for (long seed = -500; seed < 500; seed++) {
			FirTree.Design d = FirTree.design(seed * 0x9E3779B97F4A7C15L);
			assertEquals(3, d.blocks());
			assertTrue(d.leaderTop() > 2.5 && d.leaderTop() <= 3);
			for (int i = 0; i < d.hooks(); i++) {
				assertTrue(d.hook(i).y >= FirTree.LOWEST_HOOK, "hung items would go through the floor");
			}
			for (FirTree.Branch b : d.branches()) {
				assertTrue(Math.abs(b.tip().x) < 1.5 && Math.abs(b.tip().z) < 1.5, "reaches out of 3x3: " + b);
				assertTrue(b.tip().y > 0 && b.tip().y < 3, "outside the height: " + b);
			}
		}
	}
}
