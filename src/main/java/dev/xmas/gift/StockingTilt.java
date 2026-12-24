// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

/**
 * How a hung stocking is turned (owner, 2026-12-24): steps of 15 degrees either way about the loop it hangs by. Works in
 * the wall's plane: {@code u} runs across the wall and {@code y} up, in pixels, as in the model facing north.
 */
public final class StockingTilt {
	private StockingTilt() {}

	public static final int DEGREES = 15;
	/** Steps either way: up to 45 degrees. */
	public static final int MOST = 3;
	/** The loop. */
	public static final float PIVOT_U = 10, PIVOT_Y = 15.5f;
	/** The leg, the foot and the cuff (u0, y0, u1, y1), cut up so their outline follows the slant. */
	private static final float[][] PARTS = {{5.5f, 12, 10.5f, 16}, {6, 8.5f, 10, 12}, {6, 5, 10, 8.5f}, {3, 1, 6.5f, 5}, {6.5f, 1, 10, 5}};

	/** The next step round: straight, then further one way, then from the far other side back to straight. */
	public static int next(int tilt) {
		return tilt >= MOST ? -MOST : tilt + 1;
	}

	public static int clamp(int tilt) {
		return Math.clamp(tilt, -MOST, MOST);
	}

	/** Where a point of the straight stocking goes: {u, y}. */
	public static float[] turn(int tilt, float u, float y) {
		double a = Math.toRadians(tilt * DEGREES);
		double du = u - PIVOT_U, dy = y - PIVOT_Y;
		return new float[] {(float) (PIVOT_U + du * Math.cos(a) - dy * Math.sin(a)), (float) (PIVOT_Y + du * Math.sin(a) + dy * Math.cos(a))};
	}

	/** Boxes (u0, y0, u1, y1) round the turned stocking, kept inside its block. */
	public static float[][] outline(int tilt) {
		float[][] out = new float[PARTS.length][];
		for (int i = 0; i < out.length; i++) {
			float[] p = PARTS[i], b = {16, 16, 0, 0};
			for (int corner = 0; corner < 4; corner++) {
				float[] c = turn(tilt, p[corner % 2 * 2], p[corner / 2 * 2 + 1]);
				b[0] = Math.clamp(c[0], 0, b[0]);
				b[1] = Math.clamp(c[1], 0, b[1]);
				b[2] = Math.clamp(c[0], b[2], 16);
				b[3] = Math.clamp(c[1], b[3], 16);
			}
			out[i] = b;
		}
		return out;
	}

	/** Is this point on the cuff (where the name is), however the stocking is turned? */
	public static boolean onCuff(int tilt, float u, float y) {
		return turn(-tilt, u, y)[1] >= 12;
	}
}
