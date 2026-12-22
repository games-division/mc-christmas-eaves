// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import dev.xmas.block.entity.RadiataRootBlockEntity;
import dev.xmas.registry.ModBlocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;

/**
 * Rebuilding a Christmas tree item as a tree in the world.
 *
 * <ul>
 *   <li><b>Planted</b> (sneaking, on soil): a fresh, growing root log. It keeps the max height it was growing towards (or rolls
 *       10-20 if unknown), never below the current height.</li>
 *   <li><b>Anywhere else:</b> the small fir ({@link #placeFir}), built for hanging things on.</li>
 * </ul>
 * Either way every present position must be free (air or replaceable, inside the world) before anything is
 * placed; otherwise nothing changes.
 */
public final class TreePlacing {
	private TreePlacing() {}

	public enum Result { PLACED, NO_ROOM }

	public static boolean isFreeAt(ServerLevel level, BlockPos p) {
		return level.isInsideBuildHeight(p) && RadiataTree.isFree(level.getBlockState(p));
	}

	/** The max height a tree planted in the ground grows towards. */
	public static int plantedMaxHeight(ChristmasTree tree, RandomSource random) {
		int max = tree.maxHeight() > 0 ? tree.maxHeight() : RadiataTree.rollMaxHeight(random);
		return Math.max(tree.height(), max);
	}

	/**
	 * The small fir (owner, 2026-12-07): a column of {@link FirTree#BLOCKS} tree blocks on the floor or a pot, the
	 * bottom one holding the tree. The column must be free; branches may reach over neighbouring blocks.
	 */
	public static Result placeFir(ServerLevel level, BlockPos root, ChristmasTree tree) {
		int blocks = FirTree.BLOCKS;
		for (int i = 0; i < blocks; i++) {
			if (!isFreeAt(level, root.above(i))) return Result.NO_ROOM;
		}
		level.setBlock(root, ModBlocks.CHRISTMAS_TREE.defaultBlockState(), Block.UPDATE_ALL);
		if (level.getBlockEntity(root) instanceof dev.xmas.block.entity.ChristmasTreeBlockEntity be) {
			be.setTree(tree);
		}
		for (int i = 1; i < blocks; i++) {
			level.setBlock(root.above(i), ModBlocks.CHRISTMAS_TREE_PART.defaultBlockState(), Block.UPDATE_ALL);
		}
		return Result.PLACED;
	}

	public static Result place(ServerLevel level, BlockPos root, ChristmasTree tree, boolean frozen) {
		if (!tree.fits(root, p -> isFreeAt(level, p))) return Result.NO_ROOM;
		int max = frozen ? Math.max(tree.height(), tree.maxHeight()) : plantedMaxHeight(tree, level.getRandom());
		level.setBlock(root, ModBlocks.RADIATA_ROOT_LOG.defaultBlockState(), Block.UPDATE_ALL);
		if (level.getBlockEntity(root) instanceof RadiataRootBlockEntity be) {
			be.init(tree.seed(), tree.height(), max);
			be.setFrozen(frozen);
		}
		for (Map.Entry<BlockPos, RadiataShape.Part> e : tree.presentEntries()) {
			if (e.getKey().equals(BlockPos.ZERO)) continue;
			BlockPos p = root.offset(e.getKey());
			level.setBlock(p, RadiataTree.stateFor(e.getValue(), level, p), Block.UPDATE_ALL);
		}
		// Hook: decorations stored with the tree will be put back here.
		return Result.PLACED;
	}
}
