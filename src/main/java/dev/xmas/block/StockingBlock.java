// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.block.entity.GiftBlockEntity;
import dev.xmas.gift.StockingFiller;
import dev.xmas.registry.ModBlockEntities;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A Christmas stocking hung on a wall. Four block states ({@code facing}: away from the wall). Named with a name tag,
 * it belongs to that player. Santa fills it on Christmas Day ({@link StockingFiller}).
 *
 * <p>It needs a wall to be hung, but once hung it stays even if the wall goes: popping off would let anyone carry it
 * away by breaking the wall.
 */
public class StockingBlock extends GiftBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final int DEFAULT_COLOUR = 0xB3202A;
	public static final int SLOTS = 9;
	private static final int FILL_CHECK_TICKS = 200;
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(3, 1, 13, 11, 15, 16));

	public StockingBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public int slots() {
		return SLOTS;
	}

	@Override
	public boolean waitsForChristmas() {
		return false;
	}

	@Override
	public int defaultColour() {
		return DEFAULT_COLOUR;
	}

	@Override
	protected SoundEvent openSound() {
		return SoundEvents.WOOL_PLACE;
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
		for (Direction d : ctx.getNearestLookingDirections()) {
			if (d.getAxis().isHorizontal()) {
				BlockState s = defaultBlockState().setValue(FACING, d.getOpposite());
				if (canHang(s, ctx.getLevel(), ctx.getClickedPos())) {
					return s;
				}
			}
		}
		return null;
	}

	private static boolean canHang(BlockState state, LevelReader level, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		BlockPos wall = pos.relative(facing.getOpposite());
		return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES.get(state.getValue(FACING));
	}

	/** Every 10 s, a named stocking asks {@link StockingFiller} whether Santa has been (it does nothing out of season). */
	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlockEntities.GIFT) {
			return null;
		}
		return (l, pos, s, be) -> {
			if (Math.floorMod(l.getGameTime() + pos.hashCode(), FILL_CHECK_TICKS) == 0 && be instanceof GiftBlockEntity g
					&& g.label() != null && l instanceof ServerLevel server) {
				StockingFiller.get().fill(server, pos, g);
			}
		};
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}
}
