// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RadiataShapeTest {
	private static final long[] SEEDS = {0L, 1L, -1L, 42L, 123456789L, 0xDEADBEEFL, Long.MIN_VALUE, 987654321987L};

	@Test
	void growthOnlyAddsBlocks() {
		for (long seed : SEEDS) {
			for (int h = RadiataShape.MIN_HEIGHT; h < RadiataShape.MAX_HEIGHT; h++) {
				Map<BlockPos, RadiataShape.Part> a = RadiataShape.shape(seed, h);
				Map<BlockPos, RadiataShape.Part> b = RadiataShape.shape(seed, h + 1);
				for (Map.Entry<BlockPos, RadiataShape.Part> e : a.entrySet()) {
					RadiataShape.Part next = b.get(e.getKey());
					assertNotNull(next, "seed " + seed + " h " + h + " loses " + e.getKey());
					if (next.kind() != e.getValue().kind()) {
						// Only the trunk extending through its own leader.
						assertEquals(RadiataShape.Kind.NEEDLES, e.getValue().kind());
						assertEquals(RadiataShape.Kind.LOG, next.kind());
						assertEquals(0, e.getKey().getX());
						assertEquals(0, e.getKey().getZ());
					}
				}
				assertTrue(b.size() > a.size(), "seed " + seed + " h " + h + " doesn't grow");
			}
		}
	}

	@Test
	void deterministicAndWithinLimits() {
		for (long seed : SEEDS) {
			for (int h = RadiataShape.MIN_HEIGHT; h <= RadiataShape.MAX_HEIGHT; h++) {
				Map<BlockPos, RadiataShape.Part> s = RadiataShape.shape(seed, h);
				assertEquals(s, RadiataShape.shape(seed, h));
				assertEquals(RadiataShape.Kind.LOG, s.get(BlockPos.ZERO).kind());
				for (Map.Entry<BlockPos, RadiataShape.Part> e : s.entrySet()) {
					BlockPos p = e.getKey();
					assertTrue(p.getY() >= 0 && p.getY() < h, "y out of range " + p);
					assertTrue(Math.abs(p.getX()) <= 4 && Math.abs(p.getZ()) <= 4, "too wide " + p);
					int d = e.getValue().distance();
					assertTrue(e.getValue().kind() == RadiataShape.Kind.LOG ? d == 0 : d >= 1 && d <= 6, "distance " + p + " " + d);
				}
				assertEquals(RadiataShape.Kind.NEEDLES, s.get(new BlockPos(0, h - 1, 0)).kind(), "leader at top");
			}
		}
	}
}
