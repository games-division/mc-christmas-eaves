// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CandyNightsTest {
	private static int nights(String date) {
		int n = 0;
		for (long day = 0; day < 3000; day++) if (CandyNights.is(LocalDate.parse(date), day, 42)) n++;
		return n;
	}

	@Test
	void onlyOverChristmas() {
		for (String d : new String[] {"2026-11-30", "2027-01-07", "2027-06-15"}) assertEquals(0, nights(d), d);
	}

	@Test
	void aboutOneNightInThree() {
		for (String d : new String[] {"2026-12-01", "2026-12-23", "2026-12-26", "2027-01-01", "2027-01-06"}) {
			int n = nights(d);
			assertTrue(n > 850 && n < 1150, d + ": " + n);
		}
	}

	@Test
	void everyNightOnChristmasEveAndDay() {
		assertEquals(3000, nights("2026-12-24"));
		assertEquals(3000, nights("2026-12-25"));
	}
}
