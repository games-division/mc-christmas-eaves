// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A sloping handrail for a flight of stairs (owner, 2026-12-31: bars on stairs look broken, since each one stops at its own step).
 * It stands on the stairs themselves, in the space above them, along either edge or both, and reaches down to the lower half.
 * 12 states: facing (the way up, as the stairs') and side.
 */
public class BanisterBlock extends Block {
	public enum Side implements StringRepresentable {
		LEFT, RIGHT, BOTH;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		boolean has(Side other) {
			return this == BOTH || this == other;
		}
	}

	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<Side> SIDE = EnumProperty.create("side", Side.class);
	/** How far in from the edge it comes, in sixteenths: there's room to walk between two on a flight one block wide. */
	public static final int WIDE = 3;
	private static final Map<Side, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Side.class);

	static {
		// Going up to the north: over the lower half of the step, then the upper.
		VoxelShape left = Shapes.or(Block.box(0, -8, 8, WIDE, 8, 16), Block.box(0, 0, 0, WIDE, 15, 8));
		VoxelShape right = Shapes.or(Block.box(16 - WIDE, -8, 8, 16, 8, 16), Block.box(16 - WIDE, 0, 0, 16, 15, 8));
		SHAPES.put(Side.LEFT, Shapes.rotateHorizontal(left));
		SHAPES.put(Side.RIGHT, Shapes.rotateHorizontal(right));
		SHAPES.put(Side.BOTH, Shapes.rotateHorizontal(Shapes.or(left, right)));
	}

	public BanisterBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SIDE, Side.LEFT));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, SIDE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(SIDE)).get(state.getValue(FACING));
	}

	/** The edge of the flight that's nearest to where the player pointed. */
	public static Side nearest(Direction up, BlockPos pos, Vec3 at) {
		Direction right = up.getClockWise();
		double across = (at.x - pos.getX() - 0.5) * right.getStepX() + (at.z - pos.getZ() - 0.5) * right.getStepZ();
		return across > 0 ? Side.RIGHT : Side.LEFT;
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		BlockState below = context.getLevel().getBlockState(pos.below()), there = context.getLevel().getBlockState(pos);
		if (!holds(below)) return null;
		if (there.is(this)) return there.setValue(SIDE, Side.BOTH);
		Direction up = below.getValue(StairBlock.FACING);
		return defaultBlockState().setValue(FACING, up).setValue(SIDE, nearest(up, pos, context.getClickLocation()));
	}

	/** A second one goes on the other edge of the same step. */
	@Override
	protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
		if (!context.getItemInHand().is(asItem()) || state.getValue(SIDE) == Side.BOTH) return super.canBeReplaced(state, context);
		return !state.getValue(SIDE).has(nearest(state.getValue(FACING), context.getClickedPos(), context.getClickLocation()));
	}

	public static boolean holds(BlockState below) {
		return below.getBlock() instanceof StairBlock && below.getValue(StairBlock.HALF) == Half.BOTTOM;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return holds(below) && below.getValue(StairBlock.FACING) == state.getValue(FACING);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos from, BlockState neighbour, RandomSource random) {
		return canSurvive(state, level, pos) ? super.updateShape(state, level, ticks, pos, side, from, neighbour, random) : Blocks.AIR.defaultBlockState();
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		if (mirror == Mirror.NONE) return state;
		Side side = state.getValue(SIDE), other = side == Side.LEFT ? Side.RIGHT : side == Side.RIGHT ? Side.LEFT : side;
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(SIDE, other);
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return type == PathComputationType.LAND;
	}
}
