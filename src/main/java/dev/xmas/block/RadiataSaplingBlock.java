// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.tree.RadiataShape;
import dev.xmas.tree.RadiataTree;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A radiata sapling. Like a vanilla sapling it has two stages (random ticks or bone meal), but instead of
 * a full tree it becomes a small 4-block radiata with a root log that keeps growing to 10-20 blocks.
 */
public class RadiataSaplingBlock extends SaplingBlock {
	public RadiataSaplingBlock(Properties props) {
		// The grower is never used: advanceTree and isValidBonemealTarget are overridden.
		super(TreeGrower.SPRUCE, props);
	}

	@Override
	public void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		if (state.getValue(STAGE) == 0) {
			level.setBlock(pos, state.cycle(STAGE), Block.UPDATE_NONE);
			return;
		}
		int height = RadiataShape.MIN_HEIGHT;
		if (!RadiataTree.axisHasRoom(level, pos, 1, height - 1)) return;
		RadiataTree.placeNew(level, pos, random.nextLong(), height, RadiataTree.rollMaxHeight(random), Block.UPDATE_ALL);
	}

	@Override
	public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
		return level.isInsideBuildHeight(pos.above(RadiataShape.MIN_HEIGHT));
	}
}
