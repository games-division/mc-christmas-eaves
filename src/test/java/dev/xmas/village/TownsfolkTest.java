// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TownsfolkTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	/** Wherever a day takes them, there's a way that starts and ends in the right place. */
	@Test
	void everyWayIsThere() {
		List<Townsfolk.Resident> all = Townsfolk.all();
		assertTrue(all.size() > 150, "only " + all.size());
		for (Townsfolk.Resident r : all) {
			for (int s = 0; s < r.day().size(); s++) {
				int[] now = r.day().get(s).places(), then = r.day().get((s + 1) % r.day().size()).places();
				for (int i = 0; i < now.length; i++) {
					check(r, now[i], now[(i + 1) % now.length]);
					check(r, now[i], then[0]);
				}
			}
		}
	}

	private static void check(Townsfolk.Resident r, int from, int to) {
		BlockPos a = r.places().get(from).at(), b = r.places().get(to).at();
		if (from == to || a.equals(b)) return;
		int[] way = r.way(from, to);
		assertNotNull(way, r.name() + " can't get from " + a + " to " + b);
		assertEquals(a, new BlockPos(way[0], way[1], way[2]), r.name());
		assertEquals(b, new BlockPos(way[way.length - 3], way[way.length - 2], way[way.length - 1]), r.name());
	}

	/** One Santa, one Mrs Claus; everyone else has a name of their own, and nobody shares a bed. */
	@Test
	void everyoneIsSomebody() {
		Set<String> names = new HashSet<>();
		Set<BlockPos> beds = new HashSet<>();
		for (Townsfolk.Resident r : Townsfolk.all()) {
			assertTrue(names.add(r.name()), r.name());
			List<Townsfolk.Place> asleep = r.places().stream().filter(p -> p.doing() == Doing.SLEEP).toList();
			if (r.job().equals("visitor")) { // home to bed, somewhere else
				assertTrue(asleep.isEmpty(), r.name());
				assertEquals(-1, r.start(18_000), r.name());
				assertTrue(r.start(7_500) >= 0, r.name());
				assertEquals(Doing.AWAY, r.places().get(r.start(r.day().getFirst().at() + 10)).doing(), r.name() + " comes in by the gates");
				continue;
			}
			assertEquals(1, asleep.size(), r.name());
			assertTrue(beds.add(asleep.getFirst().on()), r.name());
		}
		assertEquals(1, Townsfolk.all().stream().filter(r -> r.kind().equals("santa")).count());
		assertEquals(1, Townsfolk.all().stream().filter(r -> r.kind().equals("mrs_claus")).count());
	}

	@Test
	void everyJobHasSomethingToSay() throws Exception {
		try (var in = new InputStreamReader(TownsfolkTest.class.getResourceAsStream("/assets/xmas/lang/en_us.json"), java.nio.charset.StandardCharsets.UTF_8)) {
			var lang = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
			for (Townsfolk.Resident r : Townsfolk.all()) {
				for (int i = 1; i <= Townsperson.LINES; i++) assertTrue(lang.has("xmas.folk." + r.job() + "." + i), r.job());
			}
			for (int i = 1; i <= Townsperson.CROSS_WORDS; i++) assertTrue(lang.has("xmas.folk.angry." + i));
			for (int i = 1; i <= Townsperson.SMALL_TALK; i++) assertTrue(lang.has("xmas.folk.any." + i));
		}
	}

	@Test
	void timeOfDay() {
		Townsfolk.Resident santa = Townsfolk.all().stream().filter(r -> r.kind().equals("santa")).findFirst().orElseThrow();
		int asleep = santa.day().get(santa.shift(18_000)).places()[0];
		assertEquals(Doing.SLEEP, santa.places().get(asleep).doing());
		assertEquals(asleep, santa.day().get(santa.shift(18_000 + 24_000L * 9)).places()[0]);
		assertEquals(santa.day().size() - 1, santa.shift(100), "before the first change of the day it's still the last of the day before");
	}

	/** A village's grudge lasts a day after the last blow, or until they've died for it, and is no other village's business. */
	@Test
	void grudges() {
		Grudges g = new Grudges();
		java.util.UUID who = new java.util.UUID(1, 2), other = new java.util.UUID(3, 4);
		assertTrue(g.wrong(0, who, 100));
		assertFalse(g.wrong(0, who, 5_000), "they were angry already");
		assertTrue(g.angry(0, who, 5_000 + Grudges.HELD - 1), "it's a day from the last blow");
		assertFalse(g.angry(0, who, 5_000 + Grudges.HELD));
		assertFalse(g.angry(1, who, 5_000));
		assertFalse(g.angry(0, other, 5_000));
		g.died(7, 1_000, 24_000 * 3 + 18_000);
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		Grudges again = Grudges.CODEC.parse(ops, Grudges.CODEC.encodeStart(ops, g).getOrThrow()).getOrThrow();
		assertTrue(again.angry(0, who, 6_000));
		assertTrue(again.dead(7, 6_999), "gone until dawn");
		assertFalse(again.dead(7, 7_000));
		assertFalse(again.dead(8, 1_000));
		again.forgive(who);
		assertFalse(again.angry(0, who, 6_000));
	}

	/** The apprentices only have a snowball fight when they'd be skating, with time to finish it. */
	@Test
	void apprenticesSnowballs() {
		for (long day = 0; day < 50; day++) {
			int start = Townsfolk.snowballs(day);
			assertEquals(day % 2 == 0, start >= 0);
			if (start < 0) continue;
			for (Townsfolk.Resident r : Townsfolk.all()) {
				if (!r.job().equals("apprentice")) continue;
				for (int t : new int[] {start - 500, start + Townsperson.PLAY * 2}) {
					assertEquals(Doing.SKATE, r.places().get(r.day().get(r.shift(t)).places()[0]).doing(), r.name() + " at " + t);
				}
			}
		}
	}

	/** Santa and Mrs Claus have the Ender Dragon's health. */
	@Test
	void health() {
		var health = net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;
		double dragon = net.minecraft.world.entity.boss.enderdragon.EnderDragon.createAttributes().build().getValue(health);
		assertEquals(dragon, Townsperson.createAttributes(dev.xmas.registry.ModEntities.SANTA).build().getValue(health));
		assertEquals(dragon, Townsperson.createAttributes(dev.xmas.registry.ModEntities.MRS_CLAUS).build().getValue(health));
		assertEquals(20, Townsperson.createAttributes(dev.xmas.registry.ModEntities.ELF).build().getValue(health));
	}

	/** More of them over Christmas, but plenty all year round. */
	@Test
	void busiestAtChristmas() {
		assertTrue(Townsfolk.christmas(LocalDate.of(2026, 12, 1)));
		assertTrue(Townsfolk.christmas(LocalDate.of(2027, 1, 6)));
		assertFalse(Townsfolk.christmas(LocalDate.of(2027, 1, 7)));
		assertFalse(Townsfolk.christmas(LocalDate.of(2026, 11, 30)));
		assertTrue(Townsfolk.all().stream().filter(r -> !r.christmas()).count() > 150);
		assertTrue(Townsfolk.all().stream().filter(Townsfolk.Resident::christmas).count() >= 12);
	}

	/** Santa's out from dark on Christmas Eve until Boxing Day. */
	@Test
	void santaIsAwayAtChristmas() {
		assertFalse(Townsfolk.delivering(LocalDate.of(2026, 12, 24), 12));
		assertTrue(Townsfolk.delivering(LocalDate.of(2026, 12, 24), 18));
		assertTrue(Townsfolk.delivering(LocalDate.of(2026, 12, 25), 9));
		assertFalse(Townsfolk.delivering(LocalDate.of(2026, 12, 26), 0));
		assertFalse(Townsfolk.delivering(LocalDate.of(2026, 7, 25), 20));
	}
}
