// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HangingTest {
	private static final BlockPos BASE = new BlockPos(0, 1, 0);
	private static final Vec3 EYE = new Vec3(0.5, 2.6, 4.5);

	private static Vec3 tip(double x, double z) {
		return new Vec3(0.5 + x, 2, 0.5 + z);
	}

	@Test
	void branchesFacingThePlayerOrOutToTheSideCanBePicked() {
		assertFalse(Hanging.behind(EYE, BASE, 3, tip(0, 1)));
		assertFalse(Hanging.behind(EYE, BASE, 3, tip(1, 0)));
		assertFalse(Hanging.behind(EYE, BASE, 3, tip(-1, 0)));
	}

	@Test
	void branchesOnTheBackCannot() {
		assertTrue(Hanging.behind(EYE, BASE, 3, tip(0, -1)));
		assertTrue(Hanging.behind(EYE, BASE, 3, tip(0.7, -0.7)));
	}

	@Test
	void fromAboveTheTreeEverySideCanBePicked() {
		assertFalse(Hanging.behind(new Vec3(0.5, 5, 2.5), BASE, 3, tip(0, -1)));
	}
}
