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
 *   <li><b>Ground:</b> a fresh, growing root log. It keeps the max height it was growing towards (or rolls
 *       10-20 if unknown), never below the current height.</li>
 *   <li><b>Pot:</b> the root log sits on top of the {@code tree_pot} and is frozen: it never grows.</li>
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
