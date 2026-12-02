// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/**
 * Everything a light cell's look depends on (its block entity's render data). Immutable, so the chunk mesher can read
 * it off-thread.
 *
 * @param edgeKinds 4 bits per edge (edge e at bits 4e..4e+3): the {@link LightKind} id of the string lights on it, 0 = none
 * @param drapeFace the face (2..5, as {@link Edges}) a hanging strand drapes down, or -1 for none
 * @param drapeKind the hanging strand's {@link LightKind} id
 * @param piece     the hanging strand's {@link Piece} ordinal
 */
public record LightsData(long edgeKinds, int drapeFace, int drapeKind, int piece) {
	public static final LightsData EMPTY = new LightsData(0L, -1, 0, 0);

	/** The pieces of a hanging strand, one per cell. A strand one cell long is a single piece. */
	public enum Piece {
		SINGLE, TOP, MIDDLE, BOTTOM;

		/** The top cell carries the wire along the upper edge. */
		public boolean top() {
			return this == SINGLE || this == TOP;
		}

		/** The bottom cell carries the ends of the drops. */
		public boolean end() {
			return this == SINGLE || this == BOTTOM;
		}

		public static Piece byId(int id) {
			Piece[] v = values();
			return id >= 0 && id < v.length ? v[id] : SINGLE;
		}
	}

	public int edgeKind(int edge) {
		return (int) (edgeKinds >>> (4 * edge)) & 0xF;
	}

	public static long withEdge(long edgeKinds, int edge, int kind) {
		long cleared = edgeKinds & ~(0xFL << (4 * edge));
		return cleared | ((long) (kind & 0xF) << (4 * edge));
	}

	/** Bit e set when edge e carries lights. */
	public int edgeMask() {
		int m = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			if (edgeKind(e) != 0) {
				m |= 1 << e;
			}
		}
		return m;
	}

	public boolean hasDrape() {
		return drapeFace >= 2 && drapeFace <= 5 && drapeKind != 0;
	}

	public boolean isEmpty() {
		return edgeKinds == 0 && !hasDrape();
	}

	/** Items this cell gives back when broken: one per lit edge and one for the hanging piece. */
	public int itemCount(LightKind kind) {
		int n = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			if (edgeKind(e) == kind.id) {
				n++;
			}
		}
		if (hasDrape() && drapeKind == kind.id) {
			n++;
		}
		return n;
	}
}
