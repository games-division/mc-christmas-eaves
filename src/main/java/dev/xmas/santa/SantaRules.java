// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.util.OptionalInt;

/**
 * The calendar rules for Santa's visit, as pure functions of a date (JUnit-tested).
 *
 * <ul>
 * <li><b>The window:</b> a player seen on 18–25 December counts for that year's Christmas (the 7 days before, plus
 * anyone online on the day itself).</li>
 * <li><b>The season:</b> 25 December to 6 January (Twelfth Night). Gifts are generated and stockings filled any time
 * in the season, so a server that's down on the day still delivers when it comes back. A gift that's been generated
 * waits for its player for ever.</li>
 * </ul>
 */
public final class SantaRules {
	private SantaRules() {}

	public static final MonthDay WINDOW_START = MonthDay.of(Month.DECEMBER, 18);
	public static final MonthDay CHRISTMAS = MonthDay.of(Month.DECEMBER, 25);
	public static final MonthDay SEASON_END = MonthDay.of(Month.JANUARY, 6);

	/** The Christmas a player seen on {@code day} counts for, if {@code day} is in 18–25 December. */
	public static OptionalInt windowYear(LocalDate day) {
		MonthDay md = MonthDay.from(day);
		return !md.isBefore(WINDOW_START) && !md.isAfter(CHRISTMAS) ? OptionalInt.of(day.getYear()) : OptionalInt.empty();
	}

	/** The Christmas whose gifts may be generated (and stockings filled) on {@code day}: 25 Dec – 6 Jan. */
	public static OptionalInt seasonYear(LocalDate day) {
		MonthDay md = MonthDay.from(day);
		if (!md.isBefore(CHRISTMAS)) {
			return OptionalInt.of(day.getYear());
		}
		if (!md.isAfter(SEASON_END)) {
			return OptionalInt.of(day.getYear() - 1);
		}
		return OptionalInt.empty();
	}

	/** The Christmas the op commands talk about: the season's, else this calendar year's. */
	public static int currentYear(LocalDate day) {
		return seasonYear(day).orElse(day.getYear());
	}

	/** The epoch day of 25 December {@code year} (a Santa present's unlock day). */
	public static long christmasDay(int year) {
		return CHRISTMAS.atYear(year).toEpochDay();
	}
}
