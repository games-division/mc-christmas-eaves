// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;

/**
 * The shape of a radiata pine: one deterministic function of (seed, height).
 *
 * <p>It is <b>monotonic</b>: every position in {@code shape(seed, h)} is also in {@code shape(seed, h + 1)}.
 * The only change to an existing position is the trunk axis, where the needle tuft on top of the trunk
 * becomes a log as the trunk extends. Growth therefore only ever adds blocks.
 *
 * <p>Layout (y relative to the root log at y = 0):
 * <ul>
 *   <li>Trunk logs at y = 0 .. height-3 on the axis; needles at y = height-2 and height-1 on the axis (the leader).</li>
 *   <li>Each layer y >= 1 has a disc of needles whose radius is the smallest of: the cone radius from the
 *       tip, a cap that is small near the ground (so tall trees show a long bare-ish trunk), and a maximum
 *       for the tree's size. Every third layer (seed-phased) is one smaller, giving pine whorls.</li>
 *   <li>The outer ring of each disc is ragged: each rim position is kept or skipped by a seed hash that
 *       doesn't depend on height, so raggedness never removes anything later.</li>
 *   <li>Needles must be within 6 leaf steps of a log (vanilla leaf decay); further ones are left out.
 *       Distances only shrink as the tree grows, so this filter is monotonic too.</li>
 * </ul>
 */
public final class RadiataShape {
	private RadiataShape() {}

	public static final int MIN_HEIGHT = 4;
	public static final int MAX_HEIGHT = 20;
	/** Bump if {@link #shape} ever changes for an existing (seed, height): stored Christmas trees index it. */
	public static final int VERSION = 1;

	public enum Kind { LOG, NEEDLES }

	/** One block of the tree. {@code distance} is the leaf distance to the nearest log (0 for logs). */
	public record Part(Kind kind, int distance) {}

	/** The trunk's top log at this height (relative y). */
	public static int trunkTop(int height) {
		return height - 3;
	}

	/**
	 * Every block of a radiata of this height, relative to the root log at (0,0,0), in bottom-up order.
	 * Includes the root log itself.
	 */
	public static Map<BlockPos, Part> shape(long seed, int height) {
		int h = Math.clamp(height, MIN_HEIGHT, MAX_HEIGHT);
		Map<BlockPos, Kind> raw = new LinkedHashMap<>();
		int top = trunkTop(h);
		int phase = (int) Math.floorMod(mix(seed, 1, 0, 0), 3L);
		int bigCrown = h >= 14 && (mix(seed, 2, 0, 0) & 1L) == 0 ? 4 : 3;
		int maxR = h >= 14 ? bigCrown : 3;
		for (int y = 0; y < h; y++) {
			if (y <= top) {
				raw.put(new BlockPos(0, y, 0), Kind.LOG);
			} else {
				raw.put(new BlockPos(0, y, 0), Kind.NEEDLES);
			}
			if (y == 0) continue;
			int d = h - 1 - y;
			int r = Math.min((d + 1) / 2, Math.min(cap(y), maxR));
			if (Math.floorMod(y + phase, 3) == 0) r -= 1;
			if (r <= 0) continue;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx == 0 && dz == 0) continue;
					if (!inDisc(dx, dz, r)) continue;
					boolean rim = !inDisc(dx, dz, r - 1);
					if (rim && Math.floorMod(mix(seed, y, dx, dz), 100L) >= 72) continue;
					raw.put(new BlockPos(dx, y, dz), Kind.NEEDLES);
				}
			}
		}
		return withDistances(raw);
	}

	/** Small near the ground so low layers stay little tufts; full size from y = 8 up. */
	private static int cap(int y) {
		if (y <= 2) return 1;
		if (y <= 4) return 2;
		if (y <= 7) return 3;
		return 4;
	}

	private static boolean inDisc(int dx, int dz, int r) {
		if (r <= 0) return dx == 0 && dz == 0;
		return dx * dx + dz * dz <= r * r + r * 0.8;
	}

	/** Breadth-first leaf distance from the logs, over the tree's own needles (6-connected). */
	private static Map<BlockPos, Part> withDistances(Map<BlockPos, Kind> raw) {
		Map<BlockPos, Integer> dist = new HashMap<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		for (Map.Entry<BlockPos, Kind> e : raw.entrySet()) {
			if (e.getValue() == Kind.LOG) {
				dist.put(e.getKey(), 0);
				queue.add(e.getKey());
			}
		}
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			int dp = dist.get(p);
			if (dp >= 6) continue;
			for (BlockPos n : new BlockPos[] {p.above(), p.below(), p.north(), p.south(), p.east(), p.west()}) {
				if (raw.get(n) == Kind.NEEDLES && !dist.containsKey(n)) {
					dist.put(n, dp + 1);
					queue.add(n);
				}
			}
		}
		Map<BlockPos, Part> out = new LinkedHashMap<>();
		for (Map.Entry<BlockPos, Kind> e : raw.entrySet()) {
			Integer d = dist.get(e.getKey());
			if (d == null) continue; // too far from a log: would decay
			out.put(e.getKey(), new Part(e.getValue(), d));
		}
		return out;
	}

	/** A small, stable hash of the seed and a position (SplitMix64 finaliser). */
	private static long mix(long seed, int y, int dx, int dz) {
		long z = seed ^ (y * 0x9E3779B97F4A7C15L) ^ (dx * 0xC2B2AE3D27D4EB4FL) ^ (dz * 0x165667B19E3779F9L);
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}
}
