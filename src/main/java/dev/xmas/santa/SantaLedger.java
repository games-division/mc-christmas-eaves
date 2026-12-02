// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Santa's book-keeping, free of Minecraft types so it can be unit-tested: who was seen when, and per Christmas who was
 * in the window, who has had a gift generated, who has claimed it and whose stocking has been filled. The items of
 * unclaimed gifts live in {@link SantaData}.
 */
public final class SantaLedger {
	/** One Christmas: the sets are insertion-ordered so status lists read in the order players were seen. */
	public record Year(Set<UUID> seen, Set<UUID> generated, Set<UUID> claimed, Set<UUID> stockings) {
		public Year() {
			this(new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>());
		}
	}

	private final Map<UUID, Long> lastSeen = new HashMap<>();
	private final Map<UUID, String> names = new HashMap<>();
	private final Map<Integer, Year> years = new TreeMap<>();

	public Map<UUID, Long> lastSeen() {
		return lastSeen;
	}

	public Map<UUID, String> names() {
		return names;
	}

	public Map<Integer, Year> years() {
		return years;
	}

	public Year year(int year) {
		return years.computeIfAbsent(year, y -> new Year());
	}

	/** A player is on the server on {@code day}. Returns whether anything changed. */
	public boolean markSeen(UUID id, String name, LocalDate day) {
		boolean changed = false;
		Long before = lastSeen.put(id, day.toEpochDay());
		changed |= before == null || before != day.toEpochDay();
		changed |= !name.equals(names.put(id, name));
		OptionalInt y = SantaRules.windowYear(day);
		if (y.isPresent()) {
			changed |= year(y.getAsInt()).seen().add(id);
		}
		return changed;
	}

	/** Players in {@code year}'s window who haven't had a gift generated yet. */
	public List<UUID> due(int year) {
		Year y = years.get(year);
		return y == null ? List.of() : y.seen().stream().filter(id -> !y.generated().contains(id)).toList();
	}

	/** Record a generated gift. Returns false (and changes nothing) if this player already had one this year. */
	public boolean generate(UUID id, int year) {
		return year(year).generated().add(id);
	}

	public void claim(UUID id, int year) {
		year(year).claimed().add(id);
	}

	/**
	 * Whether a stocking named for this player may be filled for {@code year}: they were in the window, and no stocking
	 * of theirs has been filled that year. Marks it filled if so.
	 */
	public boolean fillStocking(UUID owner, int year) {
		Year y = years.get(year);
		return y != null && y.seen().contains(owner) && y.stockings().add(owner);
	}

	/** A player's UUID from the name they were last seen with (case-insensitive). */
	public Optional<UUID> byName(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		return names.entrySet().stream().filter(e -> e.getValue().toLowerCase(Locale.ROOT).equals(n))
				.map(Map.Entry::getKey).findFirst();
	}

	public String name(UUID id) {
		return names.getOrDefault(id, id.toString());
	}

	/** Forget one Christmas's gifts and stockings (who was seen stays). Op testing only. */
	public void reset(int year) {
		Year y = years.get(year);
		if (y != null) {
			y.generated().clear();
			y.claimed().clear();
			y.stockings().clear();
		}
	}
}
