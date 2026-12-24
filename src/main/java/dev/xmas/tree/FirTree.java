// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * The small Christmas tree a chopped tree becomes, on the floor or in a pot (DESIGN.md §2, owner 2026-12-07 and
 * 2026-12-23: it fits in the corner of a room): a classic fir cone, a straight
 * trunk with tiers of drooping branches that get shorter towards the top, built for hanging things on. Every branch
 * tip is a hook. Deterministic from the chopped tree's seed, so the server (hooks) and client (drawing)
 * agree without sending the shape.
 *
 * <p>Coordinates are relative to the bottom centre of the tree's base block (the lowest one), in blocks.
 */
public final class FirTree {
	/** One branch: from its root on the trunk to its tip (the hook). */
	public record Branch(Vec3 root, Vec3 tip, float thickness) {}

	/** The whole tree: height in blocks (the block column it fills), trunk top, branches in hook order. */
	public record Design(long seed, int blocks, double trunkTop, double leaderTop, List<Branch> branches) {
		public Vec3 hook(int i) {
			Vec3 tip = branches.get(i).tip();
			return tip.y >= LOWEST_HOOK ? tip : new Vec3(tip.x, LOWEST_HOOK, tip.z);
		}

		public int hooks() {
			return branches.size();
		}
	}

	/** Every tree is this tall, however big the one chopped: 3 blocks on the floor, 4 with a pot under it. */
	public static final int BLOCKS = 3;
	/** The lowest branches droop to the floor: hang things from this height there, so they stay clear of it. */
	public static final double LOWEST_HOOK = 0.36;
	/** The hook index of the very top, where a star goes, and the height of the star's middle: inside the tree's 3 blocks. */
	public static final int TOP = 1000;
	public static final double STAR_Y = 2.7;
	private static final double TIER_GAP = 0.4, FIRST_TIER = 0.3, TRUNK_RADIUS = 0.06;
	/** How far the top tier reaches, and how much further the bottom one does. */
	private static final double TOP_REACH = 0.24, BOTTOM_REACH = 0.88;

	private FirTree() {}

	private static final Map<Long, Design> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Design> e) {
			return size() > 64;
		}
	});

	public static Design design(long seed) {
		return CACHE.computeIfAbsent(seed, k -> build(seed, BLOCKS));
	}

	/** How far branches reach at height {@code y}: a cone with full sides (it narrows slowly at first, then faster). */
	private static double reach(double y, double lastTier) {
		double f = Math.clamp((y - FIRST_TIER) / (lastTier - FIRST_TIER), 0, 1);
		return TOP_REACH + BOTTOM_REACH * Math.pow(1 - f, 0.8);
	}

	/** The same outline for drawing, carried on from the last tier to a point at the top of the tree. */
	public static double outline(Design d, double y) {
		double lastTier = d.trunkTop() - 0.05;
		double above = Math.clamp((y - lastTier) / (d.leaderTop() - lastTier), 0, 1);
		return reach(y, lastTier) * (1 - above);
	}

	private static Design build(long seed, int blocks) {
		Random rnd = new Random(seed ^ 0x5EEDF12L);
		double top = blocks - 0.45;
		int tiers = (int) Math.floor((top - FIRST_TIER) / TIER_GAP) + 1;
		double lastTier = FIRST_TIER + (tiers - 1) * TIER_GAP;
		List<Branch> branches = new ArrayList<>();
		for (int t = 0; t < tiers; t++) {
			double y = FIRST_TIER + t * TIER_GAP;
			double f = (double) t / (tiers - 1);
			double r = reach(y, lastTier);
			int n = (int) Math.max(4, Math.min(12, Math.round(2 * Math.PI * r / 0.32)));
			double offset = rnd.nextDouble() * 2 * Math.PI / n + (t % 2) * Math.PI / n;
			for (int b = 0; b < n; b++) {
				double a = offset + b * 2 * Math.PI / n + (rnd.nextDouble() - 0.5) * 0.25;
				double len = r * (0.92 + rnd.nextDouble() * 0.16);
				double cos = Math.cos(a), sin = Math.sin(a);
				Vec3 root = new Vec3(cos * TRUNK_RADIUS, y + 0.02, sin * TRUNK_RADIUS);
				Vec3 tip = new Vec3(cos * len, y - 0.10 - 0.08 * len, sin * len);
				branches.add(new Branch(root, tip, (float) (0.07 + 0.05 * (1 - f))));
			}
		}
		double trunkTop = FIRST_TIER + (tiers - 1) * TIER_GAP + 0.05;
		return new Design(seed, blocks, trunkTop, blocks - 0.05, List.copyOf(branches));
	}
}
