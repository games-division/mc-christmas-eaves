// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.town;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** The sums behind the town switch-on: what to announce when, and when each set of lights catches. */
public final class SwitchOnTimes {
	private SwitchOnTimes() {}

	/** "Switch on now" still counts down. */
	public static final int NOW_SECONDS = 10;
	/** Later than this (the server was off or paused at the time): the lights just come on, with no ceremony. */
	static final int LATE_SECONDS = 60;
	/** The light spreads this many blocks a tick from the switch, and has reached everywhere after {@link #MAX_SPREAD}. */
	static final int BLOCKS_PER_TICK = 2;
	static final int MAX_SPREAD = 100;
	private static final List<Integer> ANNOUNCE = List.of(3600, 600, 60);

	/** Whole seconds until {@code at}, rounded up; 0 or less once it's time. */
	public static long secondsLeft(LocalDateTime now, LocalDateTime at) {
		return Math.ceilDiv(Duration.between(now, at).toMillis(), 1000L);
	}

	/** The announcement passed on the way from {@code before} to {@code now} seconds left, or 0 for none. */
	public static int announcement(long before, long now) {
		if (now >= 1 && now <= NOW_SECONDS) {
			return now < before ? (int) now : 0;
		}
		for (int a : ANNOUNCE) {
			if (now <= a && before > a && now > a - 5) {
				return a;
			}
		}
		return 0;
	}

	public static boolean late(long secondsLeft) {
		return secondsLeft < -LATE_SECONDS;
	}

	/** Ticks after the switch-on until lights {@code distance} blocks from the switch come on. */
	public static int spread(double distance) {
		return (int) Math.min(MAX_SPREAD, distance / BLOCKS_PER_TICK);
	}

	/** What the screen starts with: 1 December at 18:00 if that's to come, else the next 18:00. */
	public static LocalDateTime suggest(LocalDateTime now) {
		LocalDateTime first = LocalDateTime.of(now.getYear(), 12, 1, 18, 0);
		if (first.isAfter(now)) {
			return first;
		}
		LocalDateTime today = now.toLocalDate().atTime(18, 0);
		return today.isAfter(now) ? today : today.plusDays(1);
	}
}
