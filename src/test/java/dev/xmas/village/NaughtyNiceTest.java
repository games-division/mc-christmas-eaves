// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NaughtyNiceTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	/** On one list or the other, whatever the capitals, and off again by itself. */
	@Test
	void namesComeAndGo() {
		NaughtyNice l = new NaughtyNice();
		assertTrue(l.write(0, "Somebody", true, 100));
		assertTrue(l.nice(0, "somebody", 100 + NaughtyNice.NICE_FOR - 1));
		assertFalse(l.nice(0, "somebody", 100 + NaughtyNice.NICE_FOR));
		assertFalse(l.nice(1, "Somebody", 200), "another village's lists are its own");
		assertTrue(l.write(0, "SOMEBODY", false, 200));
		assertFalse(l.nice(0, "Somebody", 300));
		assertTrue(l.naughty(0, "Somebody", 200 + NaughtyNice.NAUGHTY_FOR - 1));
		assertFalse(l.naughty(0, "Somebody", 200 + NaughtyNice.NAUGHTY_FOR));
		assertEquals(1, l.all(0, 300).size());
		NaughtyNice again = NaughtyNice.CODEC.parse(NbtOps.INSTANCE, NaughtyNice.CODEC.encodeStart(NbtOps.INSTANCE, l).getOrThrow()).getOrThrow();
		assertTrue(again.naughty(0, "Somebody", 300));
		assertTrue(again.cross(0, "somebody"));
		assertFalse(again.cross(0, "somebody"));
		assertFalse(again.naughty(0, "Somebody", 300));
	}

	@Test
	void noRoomForMore() {
		NaughtyNice l = new NaughtyNice();
		for (int i = 0; i < NaughtyNice.MOST; i++) assertTrue(l.write(0, "Player" + i, false, 0));
		assertFalse(l.write(0, "OneMore", false, 1));
		assertTrue(l.write(0, "Player3", false, 1), "there already");
		assertTrue(l.write(0, "OneMore", true, 1), "the other list has room");
		assertTrue(l.write(0, "OneMore", false, NaughtyNice.NAUGHTY_FOR + 1), "the first have come off");
	}

	@Test
	void presentsNowAndThen() {
		NaughtyNice l = new NaughtyNice();
		UUID who = new UUID(1, 2);
		assertTrue(l.owed(who, 0));
		l.gave(who, 50);
		assertFalse(l.owed(who, 50 + NaughtyNice.GIFT_EVERY - 1));
		assertTrue(l.owed(new UUID(3, 4), 60));
		assertTrue(l.owed(who, 50 + NaughtyNice.GIFT_EVERY));
	}

	/** Round the maypole nobody bumps into anybody, or goes faster than they could catch up. */
	@Test
	void nobodyBumps() {
		double nearest = 99, fastest = 0;
		for (int t = 0; t < 2_000; t++) {
			for (int a = 0; a < Dance.DANCERS; a++) {
				double[] p = Dance.step(t, a), next = Dance.step(t + 1, a);
				fastest = Math.max(fastest, Math.hypot(next[0] - p[0], next[1] - p[1]));
				for (int b = 0; b < a; b++) nearest = Math.min(nearest, Math.hypot(p[0] - Dance.step(t, b)[0], p[1] - Dance.step(t, b)[1]));
			}
		}
		assertTrue(nearest > 0.9, "as near as " + nearest);
		assertTrue(fastest < Dance.HURRY, "as fast as " + fastest);
	}

	/** One for every ribbon, all round the same pole. */
	@Test
	void dancers() {
		var places = Townsfolk.all().stream().filter(r -> r.job().equals("dancer")).map(r -> r.places().stream().filter(p -> p.doing() == Doing.DANCE).findFirst().orElseThrow()).toList();
		assertEquals(Dance.DANCERS, places.size());
		assertEquals(Dance.DANCERS, places.stream().map(p -> p.yaw() / 45).distinct().count());
		assertEquals(1, places.stream().map(Townsfolk.Place::round).distinct().count());
	}

	/** Plenty go skating, and every one of the nine reindeer is fed. */
	@Test
	void skatersAndFeeders() {
		assertTrue(Townsfolk.all().stream().filter(r -> !r.job().equals("apprentice") && r.places().stream().anyMatch(p -> p.doing() == Doing.SKATE)).count() >= 10);
		assertEquals(9, Townsfolk.all().stream().flatMap(r -> r.places().stream()).filter(p -> p.doing() == Doing.FEED).map(Townsfolk.Place::at).distinct().count());
	}
}
