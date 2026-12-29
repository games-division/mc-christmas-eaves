// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.xmas.registry.ModBlocks;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Hearths and which leads to which (FROSTHEIM.md). */
class FireplaceTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	/** A few blocks in empty space. */
	private static final class Space implements BlockGetter {
		final Map<BlockPos, BlockState> blocks = new HashMap<>();

		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public int getMinY() {
			return -64;
		}

		/** A brick ring without its corners, its opening starting at the origin. */
		Space ring(Direction.Axis axis, int width, int height) {
			for (int w = 0; w < width; w++) {
				brick(BlockPos.ZERO.relative(axis, w).below());
				brick(BlockPos.ZERO.relative(axis, w).above(height));
			}
			for (int h = 0; h < height; h++) {
				brick(BlockPos.ZERO.relative(axis, -1).above(h));
				brick(BlockPos.ZERO.relative(axis, width).above(h));
			}
			return this;
		}

		void brick(BlockPos pos) {
			blocks.put(pos, Blocks.BRICKS.defaultBlockState());
		}

		Optional<Hearth> from(BlockPos pos, Direction.Axis axis) {
			return Hearth.find(this, pos, axis, s -> s.is(Blocks.BRICKS), s -> s.isAir() || s.is(ModBlocks.YULE_LOG));
		}
	}

	@Test
	void aHearthIsFoundFromAnywhereInIt() {
		for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
			Space space = new Space().ring(axis, 3, 4);
			space.blocks.put(BlockPos.ZERO, ModBlocks.YULE_LOG.defaultBlockState());
			Hearth hearth = new Hearth(axis, BlockPos.ZERO, 3, 4);
			for (BlockPos cell : hearth.cells()) {
				assertEquals(Optional.of(hearth), space.from(cell.immutable(), axis), axis + " " + cell);
			}
			Direction.Axis other = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
			assertTrue(space.from(BlockPos.ZERO, other).isEmpty());
		}
	}

	@Test
	void everyGapInTheFrameMatters() {
		Space space = new Space().ring(Direction.Axis.X, 2, 3);
		assertTrue(space.from(BlockPos.ZERO, Direction.Axis.X).isPresent());
		for (BlockPos brick : java.util.List.copyOf(space.blocks.keySet())) {
			BlockState was = space.blocks.remove(brick);
			assertTrue(space.from(BlockPos.ZERO, Direction.Axis.X).isEmpty(), "no brick at " + brick);
			space.blocks.put(brick, was);
		}
	}

	/** Owner, 2026-12-30: logs right across, and every one lit. */
	@Test
	void theRowHasToBeFullAndAllLit() {
		for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
			Space space = new Space().ring(axis, 3, 3);
			Hearth hearth = new Hearth(axis, BlockPos.ZERO, 3, 3);
			BlockState log = ModBlocks.YULE_LOG.defaultBlockState();
			BlockState lit = log.setValue(YuleLogBlock.LIT, true);
			assertEquals(new YuleLogBlock.Row(3, false), YuleLogBlock.Row.of(space, hearth));
			space.blocks.put(BlockPos.ZERO, lit);
			space.blocks.put(BlockPos.ZERO.relative(axis, 2), lit);
			assertEquals(new YuleLogBlock.Row(1, false), YuleLogBlock.Row.of(space, hearth), "a gap in the middle");
			space.blocks.put(BlockPos.ZERO.relative(axis, 1), log);
			assertEquals(new YuleLogBlock.Row(0, false), YuleLogBlock.Row.of(space, hearth), "one not lit");
			space.blocks.put(BlockPos.ZERO.relative(axis, 1), lit);
			assertEquals(new YuleLogBlock.Row(0, true), YuleLogBlock.Row.of(space, hearth));
		}
	}

	@Test
	void tooSmallOrBlocked() {
		assertTrue(new Space().ring(Direction.Axis.X, 1, 3).from(BlockPos.ZERO, Direction.Axis.X).isEmpty());
		assertTrue(new Space().ring(Direction.Axis.X, 2, 2).from(BlockPos.ZERO, Direction.Axis.X).isEmpty());
		Space blocked = new Space().ring(Direction.Axis.X, 3, 4);
		blocked.blocks.put(new BlockPos(1, 2, 0), Blocks.COBWEB.defaultBlockState());
		assertTrue(blocked.from(BlockPos.ZERO, Direction.Axis.X).isEmpty());
		assertTrue(new Space().from(BlockPos.ZERO, Direction.Axis.X).isEmpty(), "open air");
	}

	@Test
	void whereTheyLead() {
		assertEquals(Frostheim.LEVEL, Frostheim.otherEnd(Level.OVERWORLD));
		assertEquals(Level.OVERWORLD, Frostheim.otherEnd(Frostheim.LEVEL));
		assertNull(Frostheim.otherEnd(Level.NETHER));
		assertNull(Frostheim.otherEnd(Level.END));
	}

	private static GlobalPos home(int x) {
		return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
	}

	private static GlobalPos away(int x) {
		return GlobalPos.of(Frostheim.LEVEL, new BlockPos(x, 64, 0));
	}

	/** Neighbours 32 blocks apart are 2 apart at the Pole: each still gets their own way home. */
	@Test
	void fireplacesGoInPairs() {
		FireplaceLinks links = new FireplaceLinks();
		links.link(home(0), away(0));
		links.link(home(32), away(2));
		assertEquals(home(0), links.partner(away(0)));
		assertEquals(home(32), links.partner(away(2)));
		assertEquals(away(2), links.partner(home(32)));
		// The one at the Pole was knocked down, and a new one built a little way off.
		links.link(home(0), away(9));
		assertEquals(away(9), links.partner(home(0)));
		assertNull(links.partner(away(0)));
		assertEquals(home(32), links.partner(away(2)));
	}

	@Test
	void pairsAreSaved() {
		FireplaceLinks links = new FireplaceLinks();
		links.link(home(0), away(0));
		links.link(away(5), home(80));
		var saved = FireplaceLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow();
		assertEquals(2, saved.getAsJsonObject().getAsJsonArray("fireplaces").size());
		FireplaceLinks back = FireplaceLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
		assertEquals(away(0), back.partner(home(0)));
		assertEquals(home(0), back.partner(away(0)));
		assertEquals(home(80), back.partner(away(5)));
		assertFalse(back.partner(home(80)) == null);
	}
}
