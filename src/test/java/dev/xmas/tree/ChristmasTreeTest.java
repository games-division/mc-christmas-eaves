// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class ChristmasTreeTest {
	/** A tree with some positions missing, like one that grew against a wall. */
	private static ChristmasTree partial(long seed, int height) {
		int n = RadiataShape.shape(seed, height).size();
		BitSet bits = new BitSet();
		for (int i = 0; i < n; i++) {
			if (i == 0 || i % 3 != 1) bits.set(i);
		}
		return ChristmasTree.of(seed, height, 17, bits);
	}

	@Test
	void codecRoundTrip() {
		for (long seed : new long[] {0L, -7L, 123456789L, Long.MIN_VALUE}) {
			for (int h = RadiataShape.MIN_HEIGHT; h <= RadiataShape.MAX_HEIGHT; h += 4) {
				ChristmasTree tree = partial(seed, h);
				JsonElement json = ChristmasTree.CODEC.encodeStart(JsonOps.INSTANCE, tree).getOrThrow();
				ChristmasTree back = ChristmasTree.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
				assertEquals(tree, back);
				assertEquals(tree.presentBits(), back.presentBits());
				assertEquals(tree.hashCode(), back.hashCode());
			}
		}
	}

	@Test
	void streamCodecRoundTrip() {
		ChristmasTree tree = partial(42L, 15);
		ByteBuf buf = Unpooled.buffer();
		ChristmasTree.STREAM_CODEC.encode(buf, tree);
		assertEquals(tree, ChristmasTree.STREAM_CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void presentEntriesFollowTheBitset() {
		ChristmasTree full = ChristmasTree.full(5L, 12, 12);
		List<Map.Entry<BlockPos, RadiataShape.Part>> shape = full.shapeEntries();
		assertEquals(shape, full.presentEntries());
		ChristmasTree part = partial(5L, 12);
		List<Map.Entry<BlockPos, RadiataShape.Part>> present = part.presentEntries();
		assertEquals(part.presentBits().cardinality(), present.size());
		assertTrue(present.size() < shape.size());
		assertEquals(BlockPos.ZERO, present.get(0).getKey(), "the root comes first");
	}

	@Test
	void fitCheck() {
		ChristmasTree tree = partial(99L, 10);
		BlockPos root = new BlockPos(100, 64, -20);
		Set<BlockPos> used = tree.presentEntries().stream().map(e -> root.offset(e.getKey())).collect(Collectors.toSet());
		assertTrue(tree.fits(root, p -> true));
		// A block where a missing (unset) position is doesn't matter.
		Set<BlockPos> absent = new HashSet<>();
		for (Map.Entry<BlockPos, RadiataShape.Part> e : tree.shapeEntries()) {
			BlockPos p = root.offset(e.getKey());
			if (!used.contains(p)) absent.add(p);
		}
		assertFalse(absent.isEmpty());
		assertTrue(tree.fits(root, p -> !absent.contains(p)));
		// Any one blocked present position refuses the whole tree.
		for (BlockPos blocked : used) {
			assertFalse(tree.fits(root, p -> !p.equals(blocked)), "should refuse with " + blocked + " blocked");
		}
		// A ceiling (world height) below the top refuses it too.
		assertFalse(tree.fits(root, p -> p.getY() < root.getY() + 9));
		assertTrue(tree.fits(root, p -> p.getY() < root.getY() + 10));
	}
}
