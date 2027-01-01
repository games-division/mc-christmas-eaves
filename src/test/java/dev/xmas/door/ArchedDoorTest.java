// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.door;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The round-topped pair (FROSTHEIM.md). The game itself checks opening them: tools/recipe-shots. */
class ArchedDoorTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	/** Its blocks fill a square doorway; the curve is only drawn. The column between a joined pair belongs to the right-hand leaf. */
	@Test
	void itFillsItsDoorway() {
		assertEquals(3 * 6, GrandDoorBlock.ARCHED.parts().size());
		assertEquals(4 * 6, GrandDoorBlock.ARCHED.middle().size());
		assertTrue(GrandDoorBlock.ARCHED.middle().containsAll(GrandDoorBlock.ARCHED.parts()));
		assertEquals(0, GrandDoorBlock.ARCHED.inset(5));
	}
}
