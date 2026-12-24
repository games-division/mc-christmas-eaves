// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The small gingerbread house (owner, 2026-12-25): an ornament with a light in its windows. 4 states: which way its door looks. */
public class GingerbreadHouseBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape FRONT_BACK = shape(false), SIDEWAYS = shape(true);

	private static VoxelShape shape(boolean turned) {
		VoxelShape s = Block.box(0.5, 0, 0.5, 15.5, 1, 15.5);
		s = Shapes.or(s, Block.box(3, 1, 3, 13, 7, 13));
		for (int i = 0; i < 3; i++) { // the roof, in steps
			double in = 2 + i * 2, y = 7 + i * 2;
			s = Shapes.or(s, turned ? Block.box(2, y, in, 14, y + 2, 16 - in) : Block.box(in, y, 2, 16 - in, y + 2, 14));
		}
		return s;
	}

	public GingerbreadHouseBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? FRONT_BACK : SIDEWAYS;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}
}
