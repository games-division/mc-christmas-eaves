// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.wish;

import java.util.Locale;

/** Tidies a name so small differences in how it's typed don't matter. Free of Minecraft types so it can be unit-tested. */
public final class WishText {
	private WishText() {}

	/** Case, extra spaces, underscores, curly apostrophes, a "minecraft:" in front, and "armour"/"grey" don't count. */
	public static String tidy(String s) {
		return s.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replace("minecraft:", "").replace('_', ' ').strip()
				.replaceAll("\\s+", " ").replaceAll("\\barmour\\b", "armor").replaceAll("\\bgrey\\b", "gray");
	}
}
