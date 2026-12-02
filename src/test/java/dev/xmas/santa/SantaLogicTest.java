// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SantaLogicTest {
	private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-00000000a11c");
	private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000b0b");

	private static LocalDate d(int y, int m, int day) {
		return LocalDate.of(y, m, day);
	}

	@Test
	void windowIsEighteenthToChristmasDay() {
		assertEquals(OptionalInt.empty(), SantaRules.windowYear(d(2026, 12, 17)));
		assertEquals(OptionalInt.of(2026), SantaRules.windowYear(d(2026, 12, 18)));
		assertEquals(OptionalInt.of(2026), SantaRules.windowYear(d(2026, 12, 24)));
		assertEquals(OptionalInt.of(2026), SantaRules.windowYear(d(2026, 12, 25)));
		assertEquals(OptionalInt.empty(), SantaRules.windowYear(d(2026, 12, 26)));
		assertEquals(OptionalInt.empty(), SantaRules.windowYear(d(2027, 1, 1)));
		assertEquals(OptionalInt.empty(), SantaRules.windowYear(d(2026, 6, 20)));
	}

	@Test
	void seasonRunsAcrossNewYearToTwelfthNight() {
		assertEquals(OptionalInt.empty(), SantaRules.seasonYear(d(2026, 12, 24)));
		assertEquals(OptionalInt.of(2026), SantaRules.seasonYear(d(2026, 12, 25)));
		assertEquals(OptionalInt.of(2026), SantaRules.seasonYear(d(2026, 12, 31)));
		assertEquals(OptionalInt.of(2026), SantaRules.seasonYear(d(2027, 1, 1)));
		assertEquals(OptionalInt.of(2026), SantaRules.seasonYear(d(2027, 1, 6)));
		assertEquals(OptionalInt.empty(), SantaRules.seasonYear(d(2027, 1, 7)));
		assertEquals(2027, SantaRules.currentYear(d(2027, 3, 1)));
		assertEquals(2026, SantaRules.currentYear(d(2027, 1, 2)));
	}

	@Test
	void onlyPlayersSeenInTheWindowAreDue() {
		SantaLedger l = new SantaLedger();
		l.markSeen(ALICE, "Alice", d(2026, 12, 17)); // a day too early
		l.markSeen(BOB, "Bob", d(2026, 12, 20));
		assertEquals(List.of(BOB), l.due(2026));
		l.markSeen(ALICE, "Alice", d(2026, 12, 25)); // online on the day itself
		assertEquals(List.of(BOB, ALICE), l.due(2026));
		assertEquals(List.of(), l.due(2025));
		assertEquals(List.of(), l.due(2027));
	}

	@Test
	void seenOnBoxingDayOrNewYearDoesNotCountForNextYear() {
		SantaLedger l = new SantaLedger();
		l.markSeen(ALICE, "Alice", d(2026, 12, 26));
		l.markSeen(ALICE, "Alice", d(2027, 1, 3));
		assertEquals(List.of(), l.due(2026));
		assertEquals(List.of(), l.due(2027));
		l.markSeen(ALICE, "Alice", d(2027, 12, 18));
		assertEquals(List.of(ALICE), l.due(2027));
	}

	@Test
	void oneGiftPerPlayerPerYear() {
		SantaLedger l = new SantaLedger();
		l.markSeen(ALICE, "Alice", d(2026, 12, 19));
		assertTrue(l.generate(ALICE, 2026));
		assertFalse(l.generate(ALICE, 2026));
		assertEquals(List.of(), l.due(2026));
		l.markSeen(ALICE, "Alice", d(2026, 12, 25)); // seen again on the day: still none due
		assertEquals(List.of(), l.due(2026));
		l.markSeen(ALICE, "Alice", d(2027, 12, 24)); // next year is a new year
		assertEquals(List.of(ALICE), l.due(2027));
	}

	@Test
	void resetLetsAYearBeGeneratedAgainButKeepsWhoWasSeen() {
		SantaLedger l = new SantaLedger();
		l.markSeen(ALICE, "Alice", d(2026, 12, 19));
		l.generate(ALICE, 2026);
		l.claim(ALICE, 2026);
		l.reset(2026);
		assertEquals(List.of(ALICE), l.due(2026));
		assertTrue(l.year(2026).claimed().isEmpty());
	}

	@Test
	void stockingsFillOncePerPlayerPerYearAndOnlyForTheWindow() {
		SantaLedger l = new SantaLedger();
		l.markSeen(ALICE, "Alice", d(2026, 12, 21));
		l.markSeen(BOB, "Bob", d(2026, 12, 10));
		assertTrue(l.fillStocking(ALICE, 2026));
		assertFalse(l.fillStocking(ALICE, 2026)); // a second stocking, or the same one again
		assertFalse(l.fillStocking(BOB, 2026)); // not seen in the window
		assertFalse(l.fillStocking(ALICE, 2027));
	}

	@Test
	void markSeenReportsChangesAndNamesResolve() {
		SantaLedger l = new SantaLedger();
		assertTrue(l.markSeen(ALICE, "Alice", d(2026, 12, 2)));
		assertFalse(l.markSeen(ALICE, "Alice", d(2026, 12, 2)));
		assertTrue(l.markSeen(ALICE, "Alice2", d(2026, 12, 2)));
		assertEquals(Optional.of(ALICE), l.byName("alice2"));
		assertEquals(Optional.empty(), l.byName("Alice"));
		assertEquals(LocalDate.of(2026, 12, 25).toEpochDay(), SantaRules.christmasDay(2026));
	}
}
