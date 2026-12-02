// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/**
 * The 12 edges of a block cell, as indices 0..11. Faces are numbered like {@code Direction.get3DDataValue()}:
 * 0 down, 1 up, 2 north, 3 south, 4 west, 5 east. Axes: 0 x, 1 y, 2 z.
 * <p>
 * Edge {@code axis * 4 + a * 2 + b}, where {@code a} and {@code b} say which side of the cell the edge is on along
 * the other two axes, in x, y, z order (0 = the low side, 1 = the high side). For example edge 0 runs along x at the
 * bottom-north of the cell, edge 3 along x at the top-south.
 */
public final class Edges {
	private Edges() {}

	public static final int COUNT = 12;
	public static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;
	public static final int X = 0, Y = 1, Z = 2;

	public static int axisOfFace(int face) {
		return face < 2 ? Y : face < 4 ? Z : X;
	}

	/** Up, south and east are the high side. */
	public static boolean positive(int face) {
		return (face & 1) == 1;
	}

	public static int face(int axis, boolean positive) {
		return switch (axis) {
			case X -> positive ? EAST : WEST;
			case Y -> positive ? UP : DOWN;
			default -> positive ? SOUTH : NORTH;
		};
	}

	public static int axis(int edge) {
		return edge >> 2;
	}

	/** The lower-numbered of the two axes the edge doesn't run along. */
	public static int axisA(int edge) {
		return axis(edge) == X ? Y : X;
	}

	/** The higher-numbered of the two axes the edge doesn't run along. */
	public static int axisB(int edge) {
		return axis(edge) == Z ? Y : Z;
	}

	/** The face on {@link #axisA}. */
	public static int faceA(int edge) {
		return face(axisA(edge), ((edge >> 1) & 1) == 1);
	}

	/** The face on {@link #axisB}. */
	public static int faceB(int edge) {
		return face(axisB(edge), (edge & 1) == 1);
	}

	/** The edge where two faces of different axes meet. */
	public static int of(int face1, int face2) {
		int a1 = axisOfFace(face1), a2 = axisOfFace(face2);
		if (a1 == a2) {
			throw new IllegalArgumentException("faces " + face1 + " and " + face2 + " are parallel");
		}
		int axis = 3 - a1 - a2;
		boolean p1 = positive(face1), p2 = positive(face2);
		boolean a = a1 < a2 ? p1 : p2;
		boolean b = a1 < a2 ? p2 : p1;
		return axis * 4 + (a ? 2 : 0) + (b ? 1 : 0);
	}

	/** Where the edge lies on one of its two perpendicular axes: 0 or 1. */
	public static int coord(int edge, int axis) {
		if (axis == axisA(edge)) {
			return (edge >> 1) & 1;
		}
		if (axis == axisB(edge)) {
			return edge & 1;
		}
		throw new IllegalArgumentException("edge " + edge + " runs along axis " + axis);
	}

	/** The edge in {@code mask} nearest to a point inside the cell (0..1 on each axis), or -1 if the mask is empty. */
	public static int nearest(int mask, double x, double y, double z) {
		double[] p = {x, y, z};
		int best = -1;
		double bestD = Double.MAX_VALUE;
		for (int e = 0; e < COUNT; e++) {
			if ((mask & (1 << e)) == 0) {
				continue;
			}
			double da = p[axisA(e)] - coord(e, axisA(e));
			double db = p[axisB(e)] - coord(e, axisB(e));
			double d = da * da + db * db;
			if (d < bestD) {
				bestD = d;
				best = e;
			}
		}
		return best;
	}
}
