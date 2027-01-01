// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.door;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Where a grand door's leaf goes (FROSTHEIM.md). */
class GrandDoorTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	/** The owner's layout (2026-12-30): nine rows of 7, then 5, then 3. */
	@Test
	void theTopStepsIn() {
		assertEquals(9 * 7 + 5 + 3, GrandDoorBlock.GRAND.parts().stream().distinct().count());
		assertEquals(5, GrandDoorBlock.GRAND.parts().stream().filter(p -> p.up() == 9).count());
		assertEquals(3, GrandDoorBlock.GRAND.parts().stream().filter(p -> p.up() == 10).count());
	}

	/** A block only keeps the side the leaf is against, so the way it swings has to come back out of that, open or shut. */
	@Test
	void theWayItSwingsIsKept() {
		for (Direction away : Direction.Plane.HORIZONTAL) {
			for (boolean right : new boolean[] {true, false}) {
				for (boolean open : new boolean[] {true, false}) {
					assertEquals(away, GrandDoorBlock.away(GrandDoorBlock.side(away, right, open), right, open), away + " right " + right + " open " + open);
				}
			}
		}
	}

	/** A left and a right door side by side swing the same way, and lie along opposite sides of the gateway when open. */
	@Test
	void aPairMirrors() {
		for (Direction away : Direction.Plane.HORIZONTAL) {
			assertEquals(GrandDoorBlock.across(away, true), GrandDoorBlock.across(away, false).getOpposite());
			assertEquals(GrandDoorBlock.side(away, true, false), GrandDoorBlock.side(away, false, false));
			assertNotEquals(GrandDoorBlock.side(away, true, true), GrandDoorBlock.side(away, false, true));
			assertEquals(away, GrandDoorBlock.runs(away, true, true));
		}
	}
}
