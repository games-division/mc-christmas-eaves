// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * The icing in one cell: piped on the faces of the blocks round it, each along one side of that face. A place is a
 * {@code host} (the direction of the iced block from this cell) and a {@code side} (which side of its face the line
 * runs along), both faces as {@link Edges}: 24 places, 5 bits each, holding the dye colour's id + 1 (0 = none).
 *
 * <p>The line follows the block's own outline ({@link #beads}): up the steps of a stair's end, along a slab's real top.
 */
public record Icing(long low, long high) {
	public static final Icing NONE = new Icing(0, 0);
	public static final int PLACES = 24;
	private static final int PER_LONG = 12, BITS = 5;

	public static int place(int host, int side) {
		int axis = host & ~1;
		if ((side & ~1) == axis) {
			throw new IllegalArgumentException("side " + side + " isn't beside face " + host);
		}
		return host * 4 + (side < axis ? side : side - 2);
	}

	public static int host(int place) {
		return place >> 2;
	}

	public static int side(int place) {
		int axis = host(place) & ~1, i = place & 3;
		return i < axis ? i : i + 2;
	}

	/** The colour (dye id) at a place, or -1. */
	public int colour(int place) {
		long bits = place < PER_LONG ? low : high;
		return (int) (bits >>> (BITS * (place % PER_LONG)) & 0x1F) - 1;
	}

	/** With this colour at a place (-1: none). */
	public Icing with(int place, int colour) {
		int shift = BITS * (place % PER_LONG);
		long clear = ~(0x1FL << shift), set = (long) (colour + 1) << shift;
		return place < PER_LONG ? new Icing(low & clear | set, high) : new Icing(low, high & clear | set);
	}

	public boolean isEmpty() {
		return low == 0 && high == 0;
	}

	/** Bit e set when there's icing along edge e of the cell ({@link Edges}), on either block beside it. */
	public int edgeMask() {
		int m = 0;
		for (int p = 0; p < PLACES; p++) {
			if (colour(p) >= 0) {
				m |= 1 << Edges.of(host(p), side(p));
			}
		}
		return m;
	}

	/** Part of a line of icing, in pixels from the cell's corner: the line itself, or a blob on it ({@code blob}). */
	public record Bead(float x0, float y0, float z0, float x1, float y1, float z1, boolean blob) {
		public double distanceSqr(double x, double y, double z) {
			double dx = Math.max(0, Math.max(x0 - x, x - x1)), dy = Math.max(0, Math.max(y0 - y, y - y1)), dz = Math.max(0, Math.max(z0 - z, z - z1));
			return dx * dx + dy * dy + dz * dz;
		}
	}

	/** Along {@code t0..t1} the block's outline reaches {@code reach}, and its surface there is at {@code surface} (all in the cell's pixels). */
	private record Run(float t0, float t1, float reach, float surface) {}

	/**
	 * The line for one place.
	 *
	 * @param boxes the iced block's shape: boxes (x0, y0, z0, x1, y1, z1) in pixels from its own corner
	 * @param beside there's icing on the next block along, just across this side: both lines stop where the blocks meet,
	 *               so two colours lie side by side instead of through each other
	 */
	public static List<Bead> beads(List<float[]> boxes, int host, int side, boolean beside) {
		int h = Edges.axisOfFace(host), d = Edges.axisOfFace(side), t = 3 - h - d;
		boolean hostHigh = Edges.positive(host), sideHigh = Edges.positive(side);
		float shift = hostHigh ? 16 : -16;
		TreeSet<Float> cuts = new TreeSet<>();
		for (float[] b : boxes) {
			cuts.add(b[t]);
			cuts.add(b[t + 3]);
		}
		List<Run> runs = new ArrayList<>();
		Float from = null;
		for (Float to : cuts) {
			if (from != null) {
				float mid = (from + to) / 2;
				float[] best = null;
				for (float[] b : boxes) {
					if (b[t] > mid || b[t + 3] < mid) {
						continue;
					}
					if (best == null) {
						best = b;
						continue;
					}
					// Furthest out to that side; then nearest this cell.
					float more = sideHigh ? b[d + 3] - best[d + 3] : best[d] - b[d];
					float nearer = hostHigh ? best[h] - b[h] : b[h + 3] - best[h + 3];
					if (more > 0.01f || more > -0.01f && nearer > 0) {
						best = b;
					}
				}
				if (best != null) {
					float reach = sideHigh ? best[d + 3] : best[d], surface = shift + (hostHigh ? best[h] : best[h + 3]);
					Run last = runs.isEmpty() ? null : runs.getLast();
					if (last != null && last.t1 == from && last.reach == reach && last.surface == surface) {
						runs.set(runs.size() - 1, new Run(last.t0, to, reach, surface));
					} else {
						runs.add(new Run(from, to, reach, surface));
					}
				}
			}
			from = to;
		}
		// Lines that cross have slightly different heights, so different colours never flicker through each other.
		float out = 1.3f - 0.06f * d, over = 0.5f - 0.03f * h, border = sideHigh ? 16 : 0;
		int in = hostHigh ? -1 : 1, outward = sideHigh ? 1 : -1;
		List<Bead> beads = new ArrayList<>();
		for (int i = 0; i < runs.size(); i++) {
			Run r = runs.get(i);
			boolean stop = beside && r.reach == border;
			float past = stop ? 0 : over, blobPast = stop ? 0 : over + 0.3f;
			beads.add(bead(t, r.t0, r.t1, d, r.reach - 1.5f * outward, r.reach + past * outward, h, r.surface - 0.25f * in, r.surface + out * in, false));
			for (float c = 2; c < 16; c += 4) {
				if (c - 1.2f >= r.t0 && c + 1.2f <= r.t1) {
					beads.add(bead(t, c - 1.2f, c + 1.2f, d, r.reach - 2 * outward, r.reach + blobPast * outward, h, r.surface - 0.25f * in, r.surface + (out + 0.5f) * in, true));
				}
			}
			if (i == 0 || runs.get(i - 1).t1 != r.t0) {
				continue;
			}
			// Where the outline steps: up the riser, on the taller side's edge; and in or out to where the surface moves to.
			Run p = runs.get(i - 1);
			boolean taller = (r.reach - p.reach) * outward > 0;
			Run tall = taller ? r : p, low = taller ? p : r;
			int solid = taller ? 1 : -1;
			if (r.reach != p.reach) {
				beads.add(bead(t, r.t0 - over * solid, r.t0 + 1.5f * solid, d, low.reach, tall.reach, h, tall.surface - 0.25f * in, tall.surface + out * in, false));
				float middle = (low.reach + tall.reach) / 2;
				if (Math.abs(tall.reach - low.reach) >= 6) {
					beads.add(bead(t, r.t0 - (over + 0.3f) * solid, r.t0 + 2 * solid, d, middle - 1.2f, middle + 1.2f, h, tall.surface - 0.25f * in, tall.surface + (out + 0.5f) * in, true));
				}
			}
			if (r.surface != p.surface) {
				boolean near = (p.surface - r.surface) * in > 0; // the last run stands further out: the line goes along its end
				int end = near ? -1 : 1;
				beads.add(bead(t, r.t0 - over * end, r.t0 + 1.5f * end, d, low.reach - 1.5f * outward, low.reach + over * outward, h, p.surface, r.surface, false));
			}
		}
		return beads;
	}

	private static Bead bead(int t, float t0, float t1, int d, float d0, float d1, int h, float h0, float h1, boolean blob) {
		float[] lo = new float[3], hi = new float[3];
		lo[t] = Math.min(t0, t1);
		hi[t] = Math.max(t0, t1);
		lo[d] = Math.min(d0, d1);
		hi[d] = Math.max(d0, d1);
		lo[h] = Math.min(h0, h1);
		hi[h] = Math.max(h0, h1);
		return new Bead(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2], blob);
	}
}
