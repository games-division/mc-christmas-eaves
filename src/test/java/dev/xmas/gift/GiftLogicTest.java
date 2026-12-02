// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.gift.GiftRules.Refusal;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GiftLogicTest {
	private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-00000000a11c");
	private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000b0b");
	private static final UUID EVE = UUID.fromString("00000000-0000-0000-0000-000000000e5e");
	private static final long XMAS_2026 = LocalDate.of(2026, 12, 25).toEpochDay();

	private static GiftLabel aliceToBob(boolean opened, boolean bobKnown) {
		return new GiftLabel("Bob", bobKnown ? Optional.of(BOB) : Optional.empty(), "Alice", Optional.of(ALICE),
				XMAS_2026, opened);
	}

	@Test
	void unlockIsTheNextChristmasOrTheDayItself() {
		assertEquals(LocalDate.of(2026, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 12, 2)));
		assertEquals(LocalDate.of(2026, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 1, 1)));
		assertEquals(LocalDate.of(2026, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 12, 25)));
		assertEquals(LocalDate.of(2027, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 12, 26)));
	}

	@Test
	void lockOpensOnChristmasAndStaysOpen() {
		assertFalse(XmasDate.isUnlocked(XMAS_2026, LocalDate.of(2026, 12, 24)));
		assertTrue(XmasDate.isUnlocked(XMAS_2026, LocalDate.of(2026, 12, 25)));
		assertTrue(XmasDate.isUnlocked(XMAS_2026, LocalDate.of(2027, 3, 1)));
	}

	@Test
	void overrideKeepsTheRealYear() {
		LocalDate real = LocalDate.of(2026, 12, 2);
		assertEquals(real, XmasDate.today(real, null));
		assertEquals(LocalDate.of(2026, 12, 25), XmasDate.today(real, MonthDay.of(12, 25)));
	}

	@Test
	void parsesMonthDay() {
		assertEquals(MonthDay.of(12, 25), XmasDate.parse("12-25"));
		assertEquals(MonthDay.of(2, 29), XmasDate.parse("02-29"));
		assertNull(XmasDate.parse("13-01"));
		assertNull(XmasDate.parse("12/25"));
		assertNull(XmasDate.parse("real"));
	}

	@Test
	void recipientMatchesByUuidWhenKnownElseByName() {
		GiftLabel known = aliceToBob(false, true);
		assertTrue(GiftRules.isRecipient(known, BOB, "Bob"));
		assertTrue(GiftRules.isRecipient(known, BOB, "Bobby"), "renamed account, same UUID");
		assertFalse(GiftRules.isRecipient(known, EVE, "Bob"), "someone who took the name later");
		GiftLabel byName = aliceToBob(false, false);
		assertTrue(GiftRules.isRecipient(byName, BOB, "bob"), "names ignore case");
		assertFalse(GiftRules.isRecipient(byName, EVE, "Eve"));
	}

	@Test
	void onlyTheRecipientOpensAndNotBeforeChristmas() {
		GiftLabel l = aliceToBob(false, true);
		long dec2 = LocalDate.of(2026, 12, 2).toEpochDay();
		assertEquals(Refusal.NO_PEEKING, GiftRules.openRefusal(l, EVE, "Eve", XMAS_2026));
		assertEquals(Refusal.NO_PEEKING, GiftRules.openRefusal(l, ALICE, "Alice", XMAS_2026), "not even the giver");
		assertEquals(Refusal.NOT_YET, GiftRules.openRefusal(l, BOB, "Bob", dec2));
		assertEquals(Refusal.NONE, GiftRules.openRefusal(l, BOB, "Bob", XMAS_2026));
		assertEquals(Refusal.NONE, GiftRules.openRefusal(null, EVE, "Eve", dec2), "unlabelled: anyone");
		GiftLabel opened = l.asOpened();
		assertEquals(Refusal.NONE, GiftRules.openRefusal(opened, BOB, "Bob", dec2), "kept as a container");
		assertEquals(Refusal.NOT_YOURS, GiftRules.openRefusal(opened, ALICE, "Alice", XMAS_2026));
	}

	@Test
	void labellingAndBreakingRights() {
		GiftLabel l = aliceToBob(false, true);
		assertTrue(GiftRules.mayLabel(null, EVE, "Eve"));
		assertTrue(GiftRules.mayLabel(l, ALICE, "Alice"), "the giver fixes the label");
		assertFalse(GiftRules.mayLabel(l, BOB, "Bob"));
		assertFalse(GiftRules.mayLabel(l, EVE, "Eve"));
		assertTrue(GiftRules.mayLabel(l.asOpened(), BOB, "Bob"), "regift");
		assertFalse(GiftRules.mayLabel(l.asOpened(), ALICE, "Alice"));

		assertTrue(GiftRules.mayBreak(l, ALICE, "Alice", false));
		assertTrue(GiftRules.mayBreak(l, BOB, "Bob", false));
		assertFalse(GiftRules.mayBreak(l, EVE, "Eve", false));
		assertTrue(GiftRules.mayBreak(l, EVE, "Eve", true), "ops");
		assertFalse(GiftRules.mayBreak(l.asOpened(), ALICE, "Alice", false));
		assertTrue(GiftRules.mayBreak(l.asOpened(), BOB, "Bob", false));
	}

	@Test
	void santaHasNoGiverRights() {
		GiftLabel santa = new GiftLabel("Bob", Optional.of(BOB), "", Optional.empty(), XMAS_2026, false);
		assertFalse(GiftRules.isGiver(santa, EVE, ""));
		assertFalse(GiftRules.mayLabel(santa, EVE, "Eve"));
	}

	@Test
	void playerNames() {
		assertTrue(GiftRules.isPlayerName("Notch"));
		assertTrue(GiftRules.isPlayerName("a_b_9"));
		assertTrue(GiftRules.isPlayerName(".BedrockPlayer"));
		assertFalse(GiftRules.isPlayerName("two words"));
		assertFalse(GiftRules.isPlayerName(""));
		assertFalse(GiftRules.isPlayerName("abcdefghijklmnopq"));
	}
}
