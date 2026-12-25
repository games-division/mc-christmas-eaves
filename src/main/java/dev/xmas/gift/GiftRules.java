// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Who may do what with a present or stocking, as pure functions over its {@link GiftLabel} (null = unlabelled).
 *
 * <ul>
 * <li>Unlabelled: anyone may open, fill, label or break it.</li>
 * <li>Labelled, not yet opened (presents): only the recipient may open it, and not while it's locked: until its date if
 * it has one, else in the four weeks before Christmas ({@link XmasDate#isLocked}). The giver and the recipient may break (move) it. Only the giver may relabel it or take the
 * label off.</li>
 * <li>Opened, or a named stocking: it belongs to the recipient. Only they may open, break, relabel (regift) or
 * take the label off (which makes it everyone's again).</li>
 * </ul>
 * Ops (gamemaster level) may also break any of them; it still drops whole.
 */
public final class GiftRules {
	private GiftRules() {}

	/** Player names as a name tag might carry them: Java names, plus a Bedrock (Floodgate) prefix. */
	private static final Pattern NAME = Pattern.compile("[.*]?[A-Za-z0-9_]{1,16}");

	public static boolean isPlayerName(String s) {
		return NAME.matcher(s).matches();
	}

	/** The same player: by UUID when the label knows it, else by name (names are unique, ignoring case). */
	public static boolean matches(Optional<UUID> labelId, String labelName, UUID id, String name) {
		if (labelId.isPresent()) {
			return labelId.get().equals(id);
		}
		return labelName.toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT));
	}

	public static boolean isRecipient(@Nullable GiftLabel l, UUID id, String name) {
		return l != null && matches(l.toId(), l.toName(), id, name);
	}

	public static boolean isGiver(@Nullable GiftLabel l, UUID id, String name) {
		return l != null && !l.fromName().isEmpty() && matches(l.fromId(), l.fromName(), id, name);
	}

	/** Why a player can't open it, or {@link Refusal#NONE}. */
	public static Refusal openRefusal(@Nullable GiftLabel l, UUID id, String name, long todayEpochDay) {
		if (l == null) {
			return Refusal.NONE;
		}
		if (!isRecipient(l, id, name)) {
			return l.opened() ? Refusal.NOT_YOURS : Refusal.NO_PEEKING;
		}
		return !l.opened() && XmasDate.isLocked(l, todayEpochDay) ? Refusal.NOT_YET : Refusal.NONE;
	}

	/** Who may put a (new) label on it, or take it off. */
	public static boolean mayLabel(@Nullable GiftLabel l, UUID id, String name) {
		if (l == null) {
			return true;
		}
		return l.opened() ? isRecipient(l, id, name) : isGiver(l, id, name);
	}

	public static boolean mayBreak(@Nullable GiftLabel l, UUID id, String name, boolean op) {
		if (l == null || op) {
			return true;
		}
		return isRecipient(l, id, name) || (!l.opened() && isGiver(l, id, name));
	}

	public enum Refusal {
		NONE, NO_PEEKING, NOT_YET, NOT_YOURS
	}
}
