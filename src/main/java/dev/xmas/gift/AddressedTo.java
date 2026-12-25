// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * What's written on a gift's name tag: who it's for and, for a birthday, the day it may be opened from. "Bob",
 * "Bob 14 March", "Bob March 14th", "Bob 14/3" (the day first) or "Bob 2027-03-14". A date without a year is the next one
 * to come, today included.
 */
public record AddressedTo(String name, Optional<LocalDate> date) {
	private static final Pattern DAY_MONTH = Pattern.compile("(\\d{1,2})(?:st|nd|rd|th)? ([a-z]{3,9})(?: (\\d{4}))?");
	private static final Pattern MONTH_DAY = Pattern.compile("([a-z]{3,9}) (\\d{1,2})(?:st|nd|rd|th)?(?: (\\d{4}))?");
	private static final Pattern SLASHES = Pattern.compile("(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}))?");
	private static final Pattern ISO = Pattern.compile("(\\d{4})-(\\d{1,2})-(\\d{1,2})");
	private static final DateTimeFormatter WORDS = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

	/** Null if it isn't a player's name, or what follows isn't a day still to come (or today). */
	public static @Nullable AddressedTo parse(String written, LocalDate today) {
		String[] parts = written.trim().split("[\\s,]+", 2);
		if (!GiftRules.isPlayerName(parts[0])) {
			return null;
		}
		if (parts.length == 1 || parts[1].isBlank()) {
			return new AddressedTo(parts[0], Optional.empty());
		}
		LocalDate day = date(parts[1], today);
		return day == null || day.isBefore(today) ? null : new AddressedTo(parts[0], Optional.of(day));
	}

	/** "14 March 2027". */
	public static String words(long epochDay) {
		return WORDS.format(LocalDate.ofEpochDay(epochDay));
	}

	private static @Nullable LocalDate date(String s, LocalDate today) {
		String t = s.toLowerCase(Locale.ROOT).replaceAll("[\\s,]+", " ").trim();
		try {
			Matcher m = DAY_MONTH.matcher(t);
			if (m.matches()) {
				return day(m.group(3), month(m.group(2)), m.group(1), today);
			}
			m = MONTH_DAY.matcher(t);
			if (m.matches()) {
				return day(m.group(3), month(m.group(1)), m.group(2), today);
			}
			m = SLASHES.matcher(t);
			if (m.matches()) {
				return day(m.group(3), Integer.parseInt(m.group(2)), m.group(1), today);
			}
			m = ISO.matcher(t);
			return m.matches() ? day(m.group(1), Integer.parseInt(m.group(2)), m.group(3), today) : null;
		} catch (DateTimeException e) {
			return null; // 31 June, or month 13
		}
	}

	private static LocalDate day(@Nullable String year, int month, String day, LocalDate today) {
		int d = Integer.parseInt(day);
		if (year != null) {
			return LocalDate.of(Integer.parseInt(year), month, d);
		}
		MonthDay birthday = MonthDay.of(month, d); // 29 February is the 28th in most years
		LocalDate thisYear = birthday.atYear(today.getYear());
		return thisYear.isBefore(today) ? birthday.atYear(today.getYear() + 1) : thisYear;
	}

	/** "mar", "sept" or "march"; 0 (not a month) for anything else. */
	private static int month(String name) {
		for (Month m : Month.values()) {
			if (m.name().toLowerCase(Locale.ROOT).startsWith(name)) {
				return m.getValue();
			}
		}
		return 0;
	}
}
