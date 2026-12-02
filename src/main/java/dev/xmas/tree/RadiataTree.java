// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import dev.xmas.block.entity.RadiataRootBlockEntity;
import dev.xmas.registry.ModBlocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/** Placing and growing radiata pines in the world. All of it goes through {@link RadiataShape}. */
public final class RadiataTree {
	private RadiataTree() {}

	public static final int MIN_MAX_HEIGHT = 10;
	public static final int MAX_MAX_HEIGHT = 20;

	/** Air, or something a tree may grow into (grass, flowers, snow layer, water). Never another solid block. */
	public static boolean isFree(BlockState state) {
		return state.isAir() || state.canBeReplaced();
	}

	public static boolean isOurNeedles(BlockState state) {
		return state.is(ModBlocks.RADIATA_NEEDLES);
	}

	public static int rollMaxHeight(RandomSource random) {
		return Mth.nextInt(random, MIN_MAX_HEIGHT, MAX_MAX_HEIGHT);
	}

	/**
	 * True if the axis above the root from {@code fromY} to {@code toY} (inclusive) is free or our own
	 * needles. A new tree of height h needs 1..h-1; growing h to h+1 needs trunkTop(h+1)..h.
	 */
	public static boolean axisHasRoom(LevelReader level, BlockPos root, int fromY, int toY) {
		for (int y = fromY; y <= toY; y++) {
			BlockPos p = root.above(y);
			if (!level.isInsideBuildHeight(p)) return false;
			BlockState s = level.getBlockState(p);
			if (!isFree(s) && !isOurNeedles(s)) return false;
		}
		return true;
	}

	/** The logs between the root and the trunk top are all still radiata logs standing upright. */
	public static boolean trunkIntact(LevelReader level, BlockPos root, int height) {
		for (int y = 1; y <= RadiataShape.trunkTop(height); y++) {
			BlockState s = level.getBlockState(root.above(y));
			if (!s.is(ModBlocks.RADIATA_LOG) || s.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y) return false;
		}
		return true;
	}

	/**
	 * Adds every block of {@code shape(seed, toHeight)} that isn't in {@code shape(seed, fromHeight)}
	 * (fromHeight 0 = a new tree), except the root itself. A block goes only into a free position; the one
	 * exception is the trunk extending through its own needle leader. Returns how many blocks were placed.
	 */
	public static int addBlocks(LevelAccessor level, BlockPos root, long seed, int fromHeight, int toHeight, int flags) {
		Map<BlockPos, RadiataShape.Part> before = fromHeight > 0 ? RadiataShape.shape(seed, fromHeight) : Map.of();
		Map<BlockPos, RadiataShape.Part> after = RadiataShape.shape(seed, toHeight);
		int placed = 0;
		for (Map.Entry<BlockPos, RadiataShape.Part> e : after.entrySet()) {
			BlockPos rel = e.getKey();
			if (rel.equals(BlockPos.ZERO)) continue;
			RadiataShape.Part part = e.getValue();
			RadiataShape.Part old = before.get(rel);
			if (old != null && old.kind() == part.kind()) continue;
			BlockPos p = root.offset(rel);
			if (!level.isInsideBuildHeight(p)) continue;
			BlockState current = level.getBlockState(p);
			boolean trunkThroughLeader = part.kind() == RadiataShape.Kind.LOG && isOurNeedles(current);
			if (!isFree(current) && !trunkThroughLeader) continue;
			level.setBlock(p, stateFor(part, level, p), flags);
			placed++;
		}
		return placed;
	}

	private static BlockState stateFor(RadiataShape.Part part, LevelAccessor level, BlockPos p) {
		if (part.kind() == RadiataShape.Kind.LOG) {
			return ModBlocks.RADIATA_LOG.defaultBlockState();
		}
		return ModBlocks.RADIATA_NEEDLES.defaultBlockState()
				.setValue(LeavesBlock.DISTANCE, Math.clamp(part.distance(), 1, 7))
				.setValue(LeavesBlock.PERSISTENT, false)
				.setValue(LeavesBlock.WATERLOGGED, level.getFluidState(p).is(Fluids.WATER));
	}

	/**
	 * Places a whole new tree: the root log (with its growth data) and the shape for {@code height}.
	 * The caller has checked the root position and the trunk's room.
	 */
	public static void placeNew(LevelAccessor level, BlockPos root, long seed, int height, int maxHeight, int flags) {
		level.setBlock(root, ModBlocks.RADIATA_ROOT_LOG.defaultBlockState(), flags);
		BlockEntity be = level.getBlockEntity(root);
		if (be instanceof RadiataRootBlockEntity rootBe) {
			rootBe.init(seed, height, maxHeight);
		}
		// If there's no block entity yet (it can't be created here), the root initialises itself from the
		// trunk on its first random tick, with a seed from its position. See RadiataRootLogBlock.
		addBlocks(level, root, seed, 0, height, flags);
	}

	/** The seed a root uses when it has to initialise itself: stable for the position. */
	public static long seedFromPos(BlockPos pos) {
		return Mth.getSeed(pos) ^ 0x58_4D_41_53L; // "XMAS"
	}

	/** Measures an uninitialised tree from its trunk: logs above the root + 3 (the trunk-top rule of the shape). */
	public static int measureHeight(LevelReader level, BlockPos root) {
		int logs = 0;
		while (logs < RadiataShape.MAX_HEIGHT && level.getBlockState(root.above(logs + 1)).is(ModBlocks.RADIATA_LOG)) {
			logs++;
		}
		return Math.clamp(logs + 3, RadiataShape.MIN_HEIGHT, RadiataShape.MAX_HEIGHT);
	}
}
