// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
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
				XMAS_2026, opened, false);
	}

	@Test
	void unlockIsTheNextChristmasOrTheDayItself() {
		assertEquals(LocalDate.of(2026, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 12, 2)));
		assertEquals(LocalDate.of(2026, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 1, 1)));
		assertEquals(LocalDate.of(2026, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 12, 25)));
		assertEquals(LocalDate.of(2027, 12, 25), XmasDate.unlockFor(LocalDate.of(2026, 12, 26)));
	}

	@Test
	void lockedOnlyInTheFourWeeksBeforeChristmasAndNeverAfterIt() {
		GiftLabel l = aliceToBob(false, true);
		assertEquals(Refusal.NONE, open(l, LocalDate.of(2026, 11, 26)));
		assertEquals(Refusal.NOT_YET, open(l, LocalDate.of(2026, 11, 27)));
		assertEquals(Refusal.NOT_YET, open(l, LocalDate.of(2026, 12, 24)));
		assertEquals(Refusal.NONE, open(l, LocalDate.of(2026, 12, 25)));
		assertEquals(Refusal.NONE, open(l, LocalDate.of(2026, 12, 26)));
		assertEquals(Refusal.NONE, open(l, LocalDate.of(2027, 12, 10)), "still not opened a year later");
	}

	/** The owner's bug: labelled the day after Christmas, it waited a year. Ones already labelled open too. */
	@Test
	void labelledOnBoxingDayOpensOnBoxingDay() {
		LocalDate boxingDay = LocalDate.of(2026, 12, 26);
		GiftLabel l = label(XmasDate.unlockFor(boxingDay), false);
		assertEquals(Refusal.NONE, open(l, boxingDay));
		assertEquals(Refusal.NONE, open(l, LocalDate.of(2027, 7, 1)));
		assertEquals(Refusal.NOT_YET, open(l, LocalDate.of(2027, 12, 1)), "given early for next Christmas");
	}

	@Test
	void aBirthdayPresentWaitsForItsDate() {
		GiftLabel l = label(LocalDate.of(2027, 3, 14), true);
		assertEquals(Refusal.NOT_YET, open(l, LocalDate.of(2026, 12, 26)));
		assertEquals(Refusal.NOT_YET, open(l, LocalDate.of(2027, 3, 13)));
		assertEquals(Refusal.NONE, open(l, LocalDate.of(2027, 3, 14)));
		assertEquals(Refusal.NONE, open(l, LocalDate.of(2027, 12, 10)), "not locked again for Christmas");
		assertEquals(Refusal.NO_PEEKING, GiftRules.openRefusal(l, EVE, "Eve", LocalDate.of(2027, 3, 14).toEpochDay()));
		GiftLabel december = label(LocalDate.of(2026, 12, 10), true);
		assertEquals(Refusal.NONE, open(december, LocalDate.of(2026, 12, 10)), "a December birthday opens on the day");
	}

	@Test
	void datesAreSavedAndOldLabelsStillLoad() {
		GiftLabel l = label(LocalDate.of(2027, 3, 14), true);
		JsonElement saved = GiftLabel.CODEC.encodeStart(JsonOps.INSTANCE, l).getOrThrow();
		assertEquals(l, GiftLabel.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
		saved.getAsJsonObject().remove("dated");
		assertFalse(GiftLabel.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().dated());
	}

	@Test
	void namesAndDatesOnTags() {
		LocalDate today = LocalDate.of(2026, 12, 26), march = LocalDate.of(2027, 3, 14);
		for (String s : new String[] {"Bob 14 March", "Bob, 14th mar", "Bob March 14", "Bob  14/3", "Bob 2027-03-14", "Bob 14 March 2027"}) {
			assertEquals(new AddressedTo("Bob", Optional.of(march)), AddressedTo.parse(s, today), s);
		}
		assertEquals(new AddressedTo("Bob", Optional.empty()), AddressedTo.parse(" Bob ", today));
		assertEquals(Optional.of(today), AddressedTo.parse("Bob 26 December", today).date(), "today counts");
		assertEquals(Optional.of(LocalDate.of(2027, 2, 28)), AddressedTo.parse("Bob 29 Feb", today).date());
		for (String s : new String[] {"", "14 March", "Bob Smith", "Bob 31 June", "Bob 3/14", "Bob 0 May", "Bob 25 December 2026", "Bob 14 Marsh", "Small Present"}) {
			assertNull(AddressedTo.parse(s, today), s);
		}
		assertEquals("14 March 2027", AddressedTo.words(march.toEpochDay()));
	}

	private static GiftLabel label(LocalDate opens, boolean dated) {
		return new GiftLabel("Bob", Optional.of(BOB), "Alice", Optional.of(ALICE), opens.toEpochDay(), false, dated);
	}

	private static Refusal open(GiftLabel l, LocalDate today) {
		return GiftRules.openRefusal(l, BOB, "Bob", today.toEpochDay());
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
		assertEquals(LocalDate.of(2027, 3, 14), XmasDate.parseFull("2027-03-14"));
		assertNull(XmasDate.parseFull("03-14"));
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
		GiftLabel santa = new GiftLabel("Bob", Optional.of(BOB), "", Optional.empty(), XMAS_2026, false, false);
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
