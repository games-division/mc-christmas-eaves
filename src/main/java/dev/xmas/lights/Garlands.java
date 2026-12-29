// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/**
 * The garland and tinsel in one cell: a {@link LightKind} id for each of its 12 edges (0 = none), 8 bits each, 6 to a
 * long. Small Christmas trees save their two the same way ({@link #pair}).
 *
 * <p>Saved with {@link #FORMAT}. Format 1 (up to 0.30.2, which saved no number) had 4 bits each, too few for every
 * colour; it's converted as it's read, and saved in the new format from then on.
 */
public record Garlands(long low, long high) {
	public static final Garlands NONE = new Garlands(0, 0);
	public static final int FORMAT = 2;
	private static final int PER_LONG = 6, BITS = 8;

	public int kind(int edge) {
		return (int) ((edge < PER_LONG ? low : high) >>> BITS * (edge % PER_LONG)) & 0xFF;
	}

	public Garlands with(int edge, int kind) {
		int shift = BITS * (edge % PER_LONG);
		long clear = ~(0xFFL << shift), set = (kind & 0xFFL) << shift;
		return edge < PER_LONG ? new Garlands(low & clear | set, high) : new Garlands(low, high & clear | set);
	}

	public boolean isEmpty() {
		return low == 0 && high == 0;
	}

	/** Bit e set when edge e carries garland or tinsel. */
	public int edgeMask() {
		int m = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			if (kind(e) != 0) {
				m |= 1 << e;
			}
		}
		return m;
	}

	/** From format 1: 4 bits for each edge in one long. */
	public static Garlands fromFormat1(long trims) {
		Garlands g = NONE;
		for (int e = 0; e < Edges.COUNT; e++) {
			g = g.with(e, (int) (trims >>> 4 * e) & 0xF);
		}
		return g;
	}

	/** The two kinds on a small tree, as saved. */
	public static int pair(LightKind first, LightKind second) {
		return first.id | second.id << BITS;
	}

	/** Which kind is in place 0 or 1 of a saved {@link #pair}, in the format it was saved in. */
	public static LightKind ofPair(int saved, int place, int format) {
		int bits = format < FORMAT ? 4 : BITS;
		return LightKind.byId(saved >>> bits * place & (1 << bits) - 1);
	}
}
