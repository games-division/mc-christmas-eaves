// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import java.util.random.RandomGenerator;

/**
 * When Santa flies over (DESIGN §6), free of Minecraft types so it can be unit-tested: on 25 December, one chance each
 * in-game night, at a random time that night. While an op pretends it's the 25th he always comes, soon after dark.
 */
public final class SantaNight {
	/** Dark enough to see him against the sky, and the latest he sets off (times of day in ticks). */
	public static final int NIGHT_START = 13_000, NIGHT_END = 23_000, LATEST_START = 22_000;
	/** One night in this many. */
	public static final int ONE_IN = 3;
	/** How soon he comes when an op pretends it's Christmas. */
	public static final int PRETEND_DELAY = 200;

	private boolean decided;
	private int wait = -1;

	/** Called every tick. True on the tick Santa sets off. */
	public boolean tick(boolean christmasDay, boolean pretending, long timeOfDay, RandomGenerator random) {
		if (!christmasDay || timeOfDay < NIGHT_START || timeOfDay >= NIGHT_END) {
			decided = false;
			wait = -1;
			return false;
		}
		if (!decided) {
			decided = true;
			if (pretending) {
				wait = PRETEND_DELAY;
			} else if (timeOfDay < LATEST_START && random.nextInt(ONE_IN) == 0) {
				wait = 1 + random.nextInt((int) (LATEST_START - timeOfDay));
			}
		}
		return wait > 0 && --wait == 0;
	}
}
