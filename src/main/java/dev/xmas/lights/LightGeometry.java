// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the wire and bulbs of one light cell go, in block units (0..1). Shared by the chunk mesh (wire and dark bulb
 * sockets), the block entity renderer (lit bulbs, drawn over the sockets) and the server (bulb counts for chase order).
 * Pure: depends only on the cell's data and position.
 */
public final class LightGeometry {
	private LightGeometry() {}

	/** An axis-aligned box and its colour (RGB). */
	public record Box(float x0, float y0, float z0, float x1, float y1, float z1, int rgb) {}

	/**
	 * One glowing part: a bulb, or one bar of a star (a star's bars share an index). {@code drop} names the icicle drop
	 * it hangs on ((face - 2) * 4 + drop number, for the drip effect), or -1 for anything else.
	 */
	public record Bulb(Box box, int index, int drop) {
		public Bulb(Box box, int index) {
			this(box, index, -1);
		}
	}

	/** Icicle drops per hanging strip per cell. */
	public static final int DROPS = 4;
	/** Height (pixels) of a strip's top wire in its top cell: drops are measured down from here. */
	public static final float STRIP_TOP = 15;

	/** Garland or tinsel along an edge; {@link #rope} says where it runs. */
	public record Rope(int edge, LightKind kind) {}

	public record Layout(List<Box> wire, List<Bulb> bulbs, List<Rope> ropes, int bulbCount) {
		public static final Layout EMPTY = new Layout(List.of(), List.of(), List.of(), 0);
	}

	/** How far (pixels) garland's middle runs from the block faces, and how far it dips between its ends along a top edge. */
	public static final float ROPE_IN = 2.75f, SAG = 4;

	/** Does garland on this edge hang in a swag? Along top edges it does; along the floor or upright it's straight. */
	public static boolean sags(int edge) {
		return Edges.axis(edge) != Edges.Y && Edges.coord(edge, Edges.Y) == 1;
	}

	/** The middle of the garland on an edge (pixels), {@code t} (0..1) of the way along the cell. */
	public static float[] rope(int edge, float t) {
		float[] p = new float[3];
		p[Edges.axis(edge)] = 16 * t;
		for (int axis : new int[] {Edges.axisA(edge), Edges.axisB(edge)}) {
			p[axis] = Edges.coord(edge, axis) == 0 ? ROPE_IN : 16 - ROPE_IN;
		}
		if (sags(edge)) {
			p[Edges.Y] -= SAG * 4 * t * (1 - t);
		}
		return p;
	}

	/** String lights: bulbs per edge (one every 4 pixels). */
	public static final int BULBS_PER_EDGE = 4;

	public static Layout layout(LightsData d, int x, int y, int z) {
		if (d.isEmpty()) {
			return Layout.EMPTY;
		}
		List<Box> wire = new ArrayList<>();
		List<Bulb> bulbs = new ArrayList<>();
		int[] cell = {x, y, z};
		int index = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			LightKind k = LightKind.byId(d.edgeKind(e));
			if (k == LightKind.NONE) {
				continue;
			}
			int a = Edges.axis(e), pa = Edges.axisA(e), pb = Edges.axisB(e);
			int ca = Edges.coord(e, pa), cb = Edges.coord(e, pb);
			float[] lo = new float[3], hi = new float[3];
			set(lo, hi, a, 0, 16);
			if (d.trimKind(e) != 0) { // woven through garland: no wire to see, and the bulbs follow it, on its outside
				for (int i = 0; k.bulbs() && i < BULBS_PER_EDGE; i++) {
					float[] c = rope(e, (2 + 4 * i) / 16f);
					for (int axis : new int[] {pa, pb}) {
						float out = sags(e) ? (axis == Edges.Y ? 0.5f : 2.75f) : 2;
						c[axis] += Edges.coord(e, axis) == 0 ? out : -out;
					}
					for (int axis = 0; axis < 3; axis++) {
						set(lo, hi, axis, c[axis] - 1, c[axis] + 1);
					}
					bulbs.add(new Bulb(box(lo, hi, k.colour(cell[a] * BULBS_PER_EDGE + i)), index++));
				}
				continue;
			}
			float thick = k.bulbs() ? 1.25f : 1.75f; // cable is a little thicker
			side(lo, hi, pa, ca, 0.25f, thick);
			side(lo, hi, pb, cb, 0.25f, thick);
			wire.add(box(lo, hi, k.wire));
			for (int i = 0; k.bulbs() && i < BULBS_PER_EDGE; i++) {
				float c = 2 + 4 * i;
				set(lo, hi, a, c - 1, c + 1);
				side(lo, hi, pa, ca, 1.25f, 3.25f);
				side(lo, hi, pb, cb, 1.25f, 3.25f);
				bulbs.add(new Bulb(box(lo, hi, k.colour(cell[a] * BULBS_PER_EDGE + i)), index++));
			}
		}
		for (int f = 2; f <= 5; f++) {
			if (d.hasDrape(f)) {
				index = drape(d, f, cell, wire, bulbs, index);
			}
		}
		List<Rope> ropes = new ArrayList<>();
		for (int e = 0; e < Edges.COUNT; e++) {
			if (d.trimKind(e) != 0) {
				ropes.add(new Rope(e, LightKind.byId(d.trimKind(e))));
			}
		}
		return new Layout(List.copyOf(wire), List.copyOf(bulbs), List.copyOf(ropes), index);
	}

	private static int drape(LightsData d, int face, int[] cell, List<Box> wire, List<Bulb> bulbs, int index) {
		LightKind k = LightKind.byId(d.drapeKind(face));
		LightsData.Piece piece = d.piece(face);
		int da = Edges.axisOfFace(face);
		int ha = da == Edges.Z ? Edges.X : Edges.Z;
		int cd = Edges.positive(face) ? 1 : 0;
		float[] lo = new float[3], hi = new float[3];
		float top = piece.top() ? STRIP_TOP : 16;
		if (piece.top()) {
			set(lo, hi, ha, 0, 16);
			set(lo, hi, Edges.Y, 14.75f, 15.75f);
			side(lo, hi, da, cd, 0.25f, 1.25f);
			wire.add(box(lo, hi, k.wire));
		}
		int column = cell[ha];
		if (k == LightKind.STAR) {
			for (int i = 0; i < 2; i++) {
				float hc = 4 + 8 * i;
				int h = Pattern.hash(cell[0] * 31L + cell[2], i + 2 * (face - 2), cell[1]);
				float yc = piece == LightsData.Piece.SINGLE ? 16 - (7 + h % 5) : 16 - (4 + h % 9);
				float wireBottom = piece.end() ? yc + 2.5f : 0;
				if (wireBottom < top) {
					set(lo, hi, ha, hc - 0.3f, hc + 0.3f);
					set(lo, hi, Edges.Y, wireBottom, top);
					side(lo, hi, da, cd, 1.2f, 1.8f);
					wire.add(box(lo, hi, k.wire));
				}
				if (piece.end()) {
					int rgb = k.colour(column * 2 + i);
					set(lo, hi, ha, hc - 2.5f, hc + 2.5f);
					set(lo, hi, Edges.Y, yc - 0.7f, yc + 0.7f);
					side(lo, hi, da, cd, 1.0f, 2.0f);
					bulbs.add(new Bulb(box(lo, hi, rgb), index));
					set(lo, hi, ha, hc - 0.7f, hc + 0.7f);
					set(lo, hi, Edges.Y, yc - 2.5f, yc + 2.5f);
					bulbs.add(new Bulb(box(lo, hi, rgb), index));
					set(lo, hi, ha, hc - 1.2f, hc + 1.2f);
					set(lo, hi, Edges.Y, yc - 1.2f, yc + 1.2f);
					side(lo, hi, da, cd, 0.6f, 2.4f);
					bulbs.add(new Bulb(box(lo, hi, rgb), index));
					index++;
				}
			}
			return index;
		}
		// Icicles (and any other hanging kind): four drops, every 4 pixels, of mixed lengths at the bottom.
		for (int i = 0; i < DROPS; i++) {
			float hc = 2 + 4 * i;
			float bottom = icicleBottom(cell[0], cell[1], cell[2], face, i, piece);
			set(lo, hi, ha, hc - 0.4f, hc + 0.4f);
			set(lo, hi, Edges.Y, bottom, top);
			side(lo, hi, da, cd, 1.1f, 1.9f);
			wire.add(box(lo, hi, k.wire));
			int rgb = k.colour(column * 4 + i);
			for (float yc = bottom + 1.25f; yc <= top - 1.0f; yc += 4) {
				set(lo, hi, ha, hc - 0.7f, hc + 0.7f);
				set(lo, hi, Edges.Y, yc - 1.1f, yc + 1.1f);
				side(lo, hi, da, cd, 0.8f, 2.2f);
				bulbs.add(new Bulb(box(lo, hi, rgb), index++, (face - 2) * DROPS + i));
			}
		}
		return index;
	}

	/** Which of the four drops along the edge a bulb's {@code drop} is (0..3, in world order). */
	public static int along(int drop) {
		return drop % DROPS;
	}

	/** Where (pixels up from the cell's floor) icicle drop {@code i} of the strip on {@code face} ends in this cell. */
	public static float icicleBottom(int x, int y, int z, int face, int i, LightsData.Piece piece) {
		if (!piece.end()) {
			return 0;
		}
		int h = Pattern.hash(x * 31L + z, i + DROPS * (face - 2), y);
		return piece == LightsData.Piece.SINGLE ? 16 - (5 + h % 9) : 16 - (3 + h % 12);
	}

	/**
	 * Outline boxes in pixels (x0, y0, z0, x1, y1, z1): a 3-pixel bar per edge and a 3-pixel slab per hanging strip
	 * (bit f - 2 of {@code drapeMask} for side face f), and a thicker bar per garlanded edge.
	 */
	public static List<float[]> outline(int edgeMask, int drapeMask, int trimMask) {
		List<float[]> out = new ArrayList<>();
		float[] lo = new float[3], hi = new float[3];
		for (int e = 0; e < Edges.COUNT; e++) {
			boolean trim = (trimMask & (1 << e)) != 0;
			if (!trim && (edgeMask & (1 << e)) == 0) {
				continue;
			}
			int pa = Edges.axisA(e), pb = Edges.axisB(e);
			set(lo, hi, Edges.axis(e), 0, 16);
			side(lo, hi, pa, Edges.coord(e, pa), 0, !trim ? 3 : pa == Edges.Y && sags(e) ? 9 : 6);
			side(lo, hi, pb, Edges.coord(e, pb), 0, !trim ? 3 : pb == Edges.Y && sags(e) ? 9 : 6);
			out.add(new float[] {lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]});
		}
		for (int drapeFace = 2; drapeFace <= 5; drapeFace++) {
			if ((drapeMask & (1 << (drapeFace - 2))) == 0) {
				continue;
			}
			int da = Edges.axisOfFace(drapeFace);
			set(lo, hi, da == Edges.Z ? Edges.X : Edges.Z, 0, 16);
			set(lo, hi, Edges.Y, 0, 16);
			side(lo, hi, da, Edges.positive(drapeFace) ? 1 : 0, 0, 3);
			out.add(new float[] {lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]});
		}
		return out;
	}

	private static void set(float[] lo, float[] hi, int axis, float a, float b) {
		lo[axis] = a;
		hi[axis] = b;
	}

	/** A range measured in from the low side (c = 0) or the high side (c = 1) of the cell. */
	private static void side(float[] lo, float[] hi, int axis, int c, float in0, float in1) {
		if (c == 0) {
			set(lo, hi, axis, in0, in1);
		} else {
			set(lo, hi, axis, 16 - in1, 16 - in0);
		}
	}

	private static Box box(float[] lo, float[] hi, int rgb) {
		return new Box(lo[0] / 16, lo[1] / 16, lo[2] / 16, hi[0] / 16, hi[1] / 16, hi[2] / 16, rgb);
	}
}
