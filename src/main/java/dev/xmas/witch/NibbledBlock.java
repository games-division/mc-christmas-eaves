// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A gingerbread block with bites out of it. 3 states. The boxes match the models in tools/build_data.py. */
public class NibbledBlock extends Block {
	public static final int MOST = 3;
	public static final IntegerProperty BITES = IntegerProperty.create("bites", 1, MOST);
	private static final VoxelShape[] SHAPES = {
			Shapes.or(box(0, 0, 0, 16, 10, 16), box(0, 10, 0, 16, 16, 6), box(0, 10, 6, 7, 16, 16)),
			Shapes.or(box(0, 0, 0, 16, 5, 16), box(0, 5, 0, 16, 10, 8), box(0, 10, 0, 7, 14, 6)),
			Shapes.or(box(1, 0, 1, 14, 3, 14), box(2, 3, 2, 8, 6, 8))};

	public NibbledBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(BITES, 1));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BITES);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES[state.getValue(BITES) - 1];
	}
}
