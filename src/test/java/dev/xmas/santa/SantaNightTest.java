// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SantaNightTest {
	/** Runs one whole day; returns the time of day he set off, or -1. */
	private static int day(SantaNight n, boolean christmas, boolean pretending, Random r) {
		int at = -1;
		for (int t = 0; t < 24_000; t++) {
			if (n.tick(christmas, pretending, t, r)) {
				assertEquals(-1, at, "came twice in one night");
				at = t;
			}
		}
		return at;
	}

	@Test
	void aboutOneChristmasNightInThreeAndOnlyAfterDark() {
		SantaNight n = new SantaNight();
		Random r = new Random(25);
		int seen = 0;
		for (int i = 0; i < 600; i++) {
			int at = day(n, true, false, r);
			if (at >= 0) {
				seen++;
				assertTrue(at >= SantaNight.NIGHT_START && at <= SantaNight.LATEST_START, "set off at " + at);
			}
		}
		assertTrue(seen > 160 && seen < 240, seen + " of 600");
	}

	@Test
	void neverOnOtherDays() {
		SantaNight n = new SantaNight();
		for (int i = 0; i < 100; i++) {
			assertEquals(-1, day(n, false, false, new Random(i)));
			assertEquals(-1, day(n, false, true, new Random(i)));
		}
	}

	@Test
	void alwaysSoonAfterDarkWhenPretending() {
		SantaNight n = new SantaNight();
		for (int i = 0; i < 20; i++) {
			assertEquals(SantaNight.NIGHT_START + SantaNight.PRETEND_DELAY - 1, day(n, true, true, new Random(i)));
		}
	}

	@Test
	void sleepingThroughTheNightMissesHim() {
		SantaNight n = new SantaNight();
		n.tick(true, true, 13_000, new Random(1));
		assertFalse(n.tick(true, true, 0, new Random(1)));
		for (int t = 1; t < 12_999; t++) {
			assertFalse(n.tick(true, true, t, new Random(1)));
		}
	}
}
