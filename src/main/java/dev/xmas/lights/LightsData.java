// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/**
 * Everything a light cell's look depends on (its block entity's render data). Immutable, so the chunk mesher can read
 * it off-thread.
 *
 * <p>A cell can hold string lights on any of its 12 edges and a hanging strip on each of its 4 side faces. Each
 * hanging strip has its own kind, piece and attachment; a strip's cells may differ in kind (a strip is the run of
 * cells hanging on the same face, one above the other).
 *
 * @param edgeKinds 4 bits per edge (edge e at bits 4e..4e+3): the {@link LightKind} id of the string lights on it, 0 = none
 * @param drapes    8 bits per side face (face f, 2..5 as {@link Edges}, at bits 8(f-2)..): bits 0-3 the hanging
 *                  strip's {@link LightKind} id (0 = none), bits 4-5 its {@link Piece}, bit 6 its attachment
 *                  ({@link #ATTACH_LOWER} or {@link #ATTACH_UPPER})
 * @param icing     icing on the blocks round the cell, which follows their shape and is no part of the lights
 * @param garlands  garland and tinsel, in a layer of their own: an edge can have lights and garland together
 */
public record LightsData(long edgeKinds, int drapes, Garlands garlands, Icing icing) {
	public static final LightsData EMPTY = new LightsData(0L, 0);

	/** What the chunk mesh is given for lights that are always lit and never change: it draws their bulbs too. */
	public record Steady(LightsData data) {}

	/** The lights in a block entity's render data, or null if it's something else's. */
	public static @org.jspecify.annotations.Nullable LightsData of(@org.jspecify.annotations.Nullable Object renderData) {
		return renderData instanceof Steady s ? s.data() : renderData instanceof LightsData d ? d : null;
	}

	public LightsData(long edgeKinds, int drapes) {
		this(edgeKinds, drapes, Garlands.NONE, Icing.NONE);
	}

	/** How a hanging strip's top cell is held: from the lower edge of the block above, or the upper edge of the block beside. */
	public static final int ATTACH_LOWER = 0, ATTACH_UPPER = 1;

	/** The pieces of a hanging strip, one per cell. A strip one cell long is a single piece. */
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

	public LightsData withEdge(int edge, int kind) {
		return new LightsData(withEdge(edgeKinds, edge, kind), drapes, garlands, icing);
	}

	/** The garland or tinsel on an edge (0 = none). */
	public int trimKind(int edge) {
		return garlands.kind(edge);
	}

	public LightsData withTrim(int edge, int kind) {
		return new LightsData(edgeKinds, drapes, garlands.with(edge, kind), icing);
	}

	/** Icing of this colour (dye id, -1: none) at one of the cell's {@link Icing places}. */
	public LightsData withIcing(int place, int colour) {
		return new LightsData(edgeKinds, drapes, garlands, icing.with(place, colour));
	}

	/** Bit e set when edge e carries garland or tinsel. */
	public int trimMask() {
		return garlands.edgeMask();
	}

	/** Any garland or tinsel? */
	public boolean hasTrim() {
		return !garlands.isEmpty();
	}

	/** Any lights or cable (not just garland)? Only these join a controller's strand. */
	public boolean hasLights() {
		return edgeKinds != 0 || drapes != 0;
	}

	/** Is edge e in use in this layer: garland and tinsel, or lights? */
	public boolean taken(int edge, boolean trim) {
		return trim ? trimKind(edge) != 0 : edgeTaken(edge);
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

	/** Is edge e in use: string lights on it, or the top wire of a hanging strip running along it? */
	public boolean edgeTaken(int edge) {
		if (edgeKind(edge) != 0) {
			return true;
		}
		if (Edges.axis(edge) == Edges.Y) {
			return false;
		}
		int fa = Edges.faceA(edge), fb = Edges.faceB(edge);
		int side = fa == Edges.UP ? fb : fb == Edges.UP ? fa : -1;
		return side >= 2 && hasDrape(side) && piece(side).top();
	}

	private static boolean side(int face) {
		return face >= 2 && face <= 5;
	}

	private int slot(int face) {
		return side(face) ? (drapes >>> (8 * (face - 2))) & 0xFF : 0;
	}

	/** The kind id of the hanging strip on {@code face} (0 = none). */
	public int drapeKind(int face) {
		return slot(face) & 0xF;
	}

	public boolean hasDrape(int face) {
		return drapeKind(face) != 0;
	}

	public Piece piece(int face) {
		return Piece.byId((slot(face) >> 4) & 3);
	}

	public int attach(int face) {
		return (slot(face) >> 6) & 1;
	}

	/** Any hanging strip at all? */
	public boolean hasDrape() {
		return drapeMask() != 0;
	}

	/** Bit (f - 2) set when side face f has a hanging strip. */
	public int drapeMask() {
		int m = 0;
		for (int f = 2; f <= 5; f++) {
			if (hasDrape(f)) {
				m |= 1 << (f - 2);
			}
		}
		return m;
	}

	public LightsData withDrape(int face, int kind, Piece piece, int attach) {
		if (!side(face)) {
			throw new IllegalArgumentException("not a side face: " + face);
		}
		int s = kind == 0 ? 0 : (kind & 0xF) | piece.ordinal() << 4 | (attach & 1) << 6;
		int shift = 8 * (face - 2);
		return new LightsData(edgeKinds, (drapes & ~(0xFF << shift)) | s << shift, garlands, icing);
	}

	public LightsData withPiece(int face, Piece piece) {
		return withDrape(face, drapeKind(face), piece, attach(face));
	}

	public LightsData withoutDrape(int face) {
		return withDrape(face, 0, Piece.SINGLE, 0);
	}

	/** Icing, and no lights, cable, garland or tinsel? */
	public boolean onlyIcing() {
		return !icing.isEmpty() && !hasLights() && !hasTrim();
	}

	public boolean isEmpty() {
		return edgeKinds == 0 && drapes == 0 && !hasTrim() && icing.isEmpty();
	}

	/** The same cell turned with the building it's on: {@code turn} says which way each face goes. */
	public LightsData turned(java.util.function.IntUnaryOperator turn) {
		LightsData d = EMPTY;
		for (int e = 0; e < Edges.COUNT; e++) {
			int to = Edges.of(turn.applyAsInt(Edges.faceA(e)), turn.applyAsInt(Edges.faceB(e)));
			d = d.withEdge(to, edgeKind(e)).withTrim(to, trimKind(e));
		}
		for (int f = 2; f <= 5; f++) {
			if (hasDrape(f)) {
				d = d.withDrape(turn.applyAsInt(f), drapeKind(f), piece(f), attach(f));
			}
		}
		for (int p = 0; p < Icing.PLACES; p++) {
			d = d.withIcing(Icing.place(turn.applyAsInt(Icing.host(p)), turn.applyAsInt(Icing.side(p))), icing.colour(p));
		}
		return d;
	}

	/** Items this cell gives back when broken: one per lit edge, garlanded edge and hanging strip. */
	public int itemCount(LightKind kind) {
		int n = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			if ((kind.trim() ? trimKind(e) : edgeKind(e)) == kind.id) {
				n++;
			}
		}
		for (int f = 2; f <= 5; f++) {
			if (drapeKind(f) == kind.id && kind != LightKind.NONE) {
				n++;
			}
		}
		return n;
	}

	/**
	 * The saved data. Up to 0.6.1 a cell held one hanging piece ({@code drape_face}, {@code drape_kind}, {@code piece},
	 * {@code attach}); from 0.6.2 the strips on all four sides are packed in {@code drapes} (null when absent).
	 */
	public static LightsData read(long edges, Integer drapes, int oldFace, int oldKind, int oldPiece, int oldAttach) {
		if (drapes != null) {
			return new LightsData(edges, drapes);
		}
		LightsData d = new LightsData(edges, 0);
		if (side(oldFace) && oldKind != 0) {
			d = d.withDrape(oldFace, oldKind, Piece.byId(oldPiece), oldAttach);
		}
		return d;
	}
}
