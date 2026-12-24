// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.town;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TownLightsTest {
	@BeforeAll
	static void bootstrap() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static GlobalPos at(int x) {
		return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
	}

	@Test
	void countsDownOncePerSecond() {
		List<Integer> said = new ArrayList<>();
		long before = Long.MAX_VALUE;
		for (long left = 4000; left >= 0; left--) {
			for (int again = 0; again < 3; again++) {
				int a = SwitchOnTimes.announcement(before, left);
				if (a > 0) said.add(a);
				before = left;
			}
		}
		assertEquals(List.of(3600, 600, 60, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1), said);
	}

	@Test
	void settingItMidwayDoesNotAnnounceTheWrongTime() {
		assertEquals(0, SwitchOnTimes.announcement(Long.MAX_VALUE, 300));
		assertEquals(0, SwitchOnTimes.announcement(Long.MAX_VALUE, 3000));
	}

	@Test
	void lateMeansNoCeremony() {
		LocalDateTime at = LocalDateTime.of(2026, 12, 1, 18, 0);
		assertEquals(1, SwitchOnTimes.secondsLeft(at.minusNanos(500_000_000), at));
		assertEquals(0, SwitchOnTimes.secondsLeft(at, at));
		assertFalse(SwitchOnTimes.late(SwitchOnTimes.secondsLeft(at.plusSeconds(30), at)));
		assertTrue(SwitchOnTimes.late(SwitchOnTimes.secondsLeft(at.plusHours(2), at)));
	}

	@Test
	void suggestsTheFirstOfDecemberThenTonight() {
		assertEquals(LocalDateTime.of(2027, 12, 1, 18, 0), SwitchOnTimes.suggest(LocalDateTime.of(2027, 3, 4, 9, 0)));
		assertEquals(LocalDateTime.of(2026, 12, 24, 18, 0), SwitchOnTimes.suggest(LocalDateTime.of(2026, 12, 24, 9, 0)));
		assertEquals(LocalDateTime.of(2027, 1, 1, 18, 0), SwitchOnTimes.suggest(LocalDateTime.of(2026, 12, 31, 20, 0)));
	}

	@Test
	void lightSpreadsFromTheSwitchToJoinedControllersOnly() {
		TownLightsData data = new TownLightsData();
		assertTrue(data.toggle(at(0)));
		assertTrue(data.toggle(at(40)));
		assertTrue(data.toggle(at(5000)));
		data.schedule(null, at(0));
		assertFalse(data.lights(at(0), 1000));
		data.setOn(true, 1000);
		assertTrue(data.lights(at(0), 1000));
		assertFalse(data.lights(at(40), 1010));
		assertTrue(data.lights(at(40), 1020));
		assertFalse(data.lights(at(5000), 1099));
		assertTrue(data.lights(at(5000), 1100));
		assertFalse(data.lights(at(7), 2000));
		assertFalse(data.toggle(at(40)));
		assertFalse(data.lights(at(40), 2000));
	}

	@Test
	void survivesSaving() {
		TownLightsData data = new TownLightsData();
		data.toggle(at(3));
		data.schedule(LocalDateTime.of(2026, 12, 24, 18, 0), at(9));
		data.setOn(true, 5);
		var json = TownLightsData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
		TownLightsData back = TownLightsData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertTrue(back.on() && back.has(at(3)) && back.size() == 1);
		assertEquals(LocalDateTime.of(2026, 12, 24, 18, 0), back.at());
		assertEquals(at(9), back.switchPos());
	}
}
