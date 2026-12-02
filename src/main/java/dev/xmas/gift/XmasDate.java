// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.time.format.DateTimeParseException;
import org.jspecify.annotations.Nullable;

/**
 * The one place that decides what day it is, for everything that waits for Christmas (labelled presents now, Santa
 * later). The real date comes from the server's clock (its time zone: AEDT on The Farm). Ops can pretend it is another
 * day with {@code /xmas date MM-DD} (kept in memory only, so a restart goes back to the real date).
 */
public final class XmasDate {
	private XmasDate() {}

	public static final MonthDay CHRISTMAS = MonthDay.of(Month.DECEMBER, 25);

	private static volatile @Nullable MonthDay override;
	private static Clock clock = Clock.systemDefaultZone();

	/** Today: the real date, or this year's {@code MM-DD} while an op override is set. */
	public static LocalDate today() {
		return today(LocalDate.now(clock), override);
	}

	static LocalDate today(LocalDate real, @Nullable MonthDay pretend) {
		return pretend == null ? real : pretend.atYear(real.getYear());
	}

	public static @Nullable MonthDay override() {
		return override;
	}

	/** Pretend it is {@code day} (null: back to the real date). */
	public static void setOverride(@Nullable MonthDay day) {
		override = day;
	}

	/** {@code MM-DD} (e.g. 12-25), or null if it isn't a real day. */
	public static @Nullable MonthDay parse(String s) {
		try {
			return MonthDay.parse("--" + s.trim());
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	/** The day a present labelled on {@code labelled} opens: the next 25 December, or that day itself. */
	public static LocalDate unlockFor(LocalDate labelled) {
		LocalDate xmas = CHRISTMAS.atYear(labelled.getYear());
		return labelled.isAfter(xmas) ? xmas.plusYears(1) : xmas;
	}

	/** Whether a present that opens on {@code unlockEpochDay} may be opened today. */
	public static boolean isUnlocked(long unlockEpochDay) {
		return isUnlocked(unlockEpochDay, today());
	}

	static boolean isUnlocked(long unlockEpochDay, LocalDate today) {
		return today.toEpochDay() >= unlockEpochDay;
	}

	/** Whether today is 25 December (for Santa, later). */
	public static boolean isChristmasDay() {
		return MonthDay.from(today()).equals(CHRISTMAS);
	}
}
