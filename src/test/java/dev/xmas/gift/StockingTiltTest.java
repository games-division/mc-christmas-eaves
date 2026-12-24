// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StockingTiltTest {
	@Test
	void clickingRoundVisitsEveryAngleAndComesBackStraight() {
		Set<Integer> seen = new HashSet<>();
		int t = 0;
		do {
			seen.add(t);
			t = StockingTilt.next(t);
		} while (t != 0);
		assertEquals(2 * StockingTilt.MOST + 1, seen.size());
	}

	@Test
	void theLoopStaysPutAndTheToeSwings() {
		for (int t = -StockingTilt.MOST; t <= StockingTilt.MOST; t++) {
			assertArrayEquals(new float[] {StockingTilt.PIVOT_U, StockingTilt.PIVOT_Y}, StockingTilt.turn(t, StockingTilt.PIVOT_U, StockingTilt.PIVOT_Y), 1e-4f);
			float[] there = StockingTilt.turn(t, 3, 1);
			assertArrayEquals(new float[] {3, 1}, StockingTilt.turn(-t, there[0], there[1]), 1e-3f);
		}
		assertTrue(StockingTilt.turn(1, 8, 1)[0] > 8 && StockingTilt.turn(-1, 8, 1)[0] < 8);
	}

	@Test
	void outlineStaysInTheBlockAndTheCuffIsFoundAtAnyAngle() {
		for (int t = -StockingTilt.MOST; t <= StockingTilt.MOST; t++) {
			for (float[] b : StockingTilt.outline(t)) {
				assertTrue(b[0] >= 0 && b[1] >= 0 && b[2] <= 16 && b[3] <= 16 && b[2] > b[0] && b[3] > b[1], "tilt " + t);
			}
			float[] cuff = StockingTilt.turn(t, 8, 13.5f), leg = StockingTilt.turn(t, 8, 8);
			assertTrue(StockingTilt.onCuff(t, cuff[0], cuff[1]));
			assertFalse(StockingTilt.onCuff(t, leg[0], leg[1]));
		}
	}
}
