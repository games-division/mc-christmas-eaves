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
 * day with {@code /xmas date MM-DD} or {@code YYYY-MM-DD} (kept in memory only, so a restart goes back to the real date).
 */
public final class XmasDate {
	private XmasDate() {}

	public static final MonthDay CHRISTMAS = MonthDay.of(Month.DECEMBER, 25);

	private static volatile @Nullable MonthDay override;
	/** The year to pretend it is, or 0 for the real one. */
	private static volatile int overrideYear;
	private static Clock clock = Clock.systemDefaultZone();

	/** Today: the real date, or this year's {@code MM-DD} while an op override is set. */
	public static LocalDate today() {
		LocalDate real = LocalDate.now(clock);
		return today(overrideYear == 0 ? real : real.withYear(overrideYear), override);
	}

	static LocalDate today(LocalDate real, @Nullable MonthDay pretend) {
		return pretend == null ? real : pretend.atYear(real.getYear());
	}

	public static @Nullable MonthDay override() {
		return override;
	}

	/** Pretend it is {@code day} (null: back to the real date). */
	public static void setOverride(@Nullable MonthDay day) {
		overrideYear = 0;
		override = day;
	}

	/** Pretend it is {@code day}, that year too. */
	public static void setOverride(LocalDate day) {
		overrideYear = day.getYear();
		override = MonthDay.from(day);
	}

	/** {@code MM-DD} (e.g. 12-25), or null if it isn't a real day. */
	public static @Nullable MonthDay parse(String s) {
		try {
			return MonthDay.parse("--" + s.trim());
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	/** {@code YYYY-MM-DD}, or null if it isn't a real day. */
	public static @Nullable LocalDate parseFull(String s) {
		try {
			return LocalDate.parse(s.trim());
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	/** The Christmas a present labelled on {@code labelled} waits for: the next 25 December, or that day itself. */
	public static LocalDate unlockFor(LocalDate labelled) {
		LocalDate xmas = CHRISTMAS.atYear(labelled.getYear());
		return labelled.isAfter(xmas) ? xmas.plusYears(1) : xmas;
	}

	/** Presents without a date of their own are locked for this long before Christmas (owner, 2026-12-26). */
	public static final int LOCKED_DAYS = 28;

	/**
	 * Whether a present is still locked. With a date: until that day. Without: only in the four weeks before the first
	 * Christmas after it was labelled, so 27 November to 24 December. Once that Christmas has come it's never locked again.
	 */
	public static boolean isLocked(GiftLabel label, long todayEpochDay) {
		return todayEpochDay < label.unlockDay() && (label.dated() || todayEpochDay >= label.unlockDay() - LOCKED_DAYS);
	}

	/** Whether today is 25 December (for Santa, later). */
	public static boolean isChristmasDay() {
		return MonthDay.from(today()).equals(CHRISTMAS);
	}
}
