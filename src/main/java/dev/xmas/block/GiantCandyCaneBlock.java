// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A giant candy cane for the garden (DESIGN §4), three blocks high. Its crook hangs over the block in front, which stays
 * free. 12 states: which part (0 at the bottom) and which way the crook points.
 */
public class GiantCandyCaneBlock extends Block {
	public static final int HIGH = 3;
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, HIGH - 1);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final VoxelShape POST = Block.box(4, 0, 4, 12, 16, 12);

	public GiantCandyCaneBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART, FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return POST;
	}

	/** The crook points to the player's right, so they see the shape of it. */
	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockPos pos = ctx.getClickedPos();
		for (int i = 1; i < HIGH; i++) {
			if (!ctx.getLevel().isInsideBuildHeight(pos.above(i)) || !ctx.getLevel().getBlockState(pos.above(i)).canBeReplaced(ctx)) {
				return null;
			}
		}
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getClockWise());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		for (int i = 1; i < HIGH; i++) {
			level.setBlock(pos.above(i), state.setValue(PART, i), Block.UPDATE_ALL);
		}
	}

	/** It stands or falls as one. Only the bottom part drops anything. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
			BlockPos otherPos, BlockState other, RandomSource random) {
		int next = state.getValue(PART) + side.getStepY();
		if (side.getAxis().isVertical() && next >= 0 && next < HIGH && !(other.is(this) && other.getValue(PART) == next)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, side, otherPos, other, random);
	}

	/** In creative, take the bottom out first, so it doesn't drop. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		int part = state.getValue(PART);
		BlockPos bottom = pos.below(part);
		if (!level.isClientSide() && part > 0 && player.preventsBlockDrops() && level.getBlockState(bottom).is(this)) {
			level.setBlock(bottom, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}
}
