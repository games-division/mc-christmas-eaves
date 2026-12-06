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
 * The scaled-down Christmas tree a potted tree becomes (DESIGN.md §2, owner 2026-12-07): a classic fir cone, a straight
 * trunk with tiers of drooping branches that get shorter towards the top, built for hanging things on. Every branch
 * tip is a hook. Deterministic from the chopped tree's seed and height, so the server (hooks) and client (drawing)
 * agree without sending the shape.
 *
 * <p>Coordinates are relative to the bottom centre of the tree's base block (the block on the pot), in blocks.
 */
public final class FirTree {
	/** One branch: from its root on the trunk to its tip (the hook). */
	public record Branch(Vec3 root, Vec3 tip, float thickness) {}

	/** The whole tree: height in blocks (the block column it fills), trunk top, branches in hook order. */
	public record Design(int blocks, double trunkTop, double leaderTop, List<Branch> branches) {
		public Vec3 hook(int i) {
			return branches.get(i).tip();
		}

		public int hooks() {
			return branches.size();
		}
	}

	public static final int MIN_BLOCKS = 2, MAX_BLOCKS = 6;
	private static final double TIER_GAP = 0.4, FIRST_TIER = 0.3, TRUNK_RADIUS = 0.06;

	private FirTree() {}

	/** How many blocks tall the potted tree is: a chopped 4-block tree makes 2, a 20-block one makes 6. */
	public static int blocksFor(int choppedHeight) {
		return Math.max(MIN_BLOCKS, Math.min(MAX_BLOCKS, 1 + Math.round(choppedHeight / 4.0F)));
	}

	private static final Map<Long, Design> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Design> e) {
			return size() > 64;
		}
	});

	public static Design design(long seed, int blocks) {
		return CACHE.computeIfAbsent(seed * 31 + blocks, k -> build(seed, blocks));
	}

	private static Design build(long seed, int blocks) {
		Random rnd = new Random(seed ^ 0x5EEDF12L);
		double top = blocks - 0.45;
		double rMax = 0.45 + 0.2 * blocks;
		int tiers = (int) Math.floor((top - FIRST_TIER) / TIER_GAP) + 1;
		List<Branch> branches = new ArrayList<>();
		for (int t = 0; t < tiers; t++) {
			double y = FIRST_TIER + t * TIER_GAP;
			double f = tiers == 1 ? 0 : (double) t / (tiers - 1);
			double r = rMax * (1 - f) * 0.9 + 0.18;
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
		return new Design(blocks, trunkTop, blocks - 0.05, List.copyOf(branches));
	}
}
