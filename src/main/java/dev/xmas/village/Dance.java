// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

/** The steps round the maypole: half of them go one way and half the other, in and out past each other, so that the ribbons plait. */
public final class Dance {
	private Dance() {}

	/** As many dancers as there are ribbons. */
	public static final int DANCERS = 8;
	/** How far out they are, how far in and out they go, and how far round each tick. */
	static final double OUT = 4.3, WEAVE = 0.75, TURN = 0.022;
	/** The most one can move in a tick, for catching up. */
	static final double HURRY = 0.22;

	/** Even ones go clockwise, seen from above. */
	public static boolean clockwise(int dancer) {
		return dancer % 2 == 0;
	}

	/** Where a dancer is at this time, east and south of the pole. */
	static double[] step(long time, int dancer) {
		double round = time % 100_000 * TURN, way = clockwise(dancer) ? 1 : -1;
		double angle = Math.PI / 4 * dancer + way * round, out = OUT + way * WEAVE * Math.sin(4 * round);
		return new double[] {Math.cos(angle) * out, Math.sin(angle) * out};
	}
}
