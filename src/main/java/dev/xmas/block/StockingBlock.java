// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.gift.StockingTilt;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
	/** By tilt, from furthest one way to furthest the other. */
	private static final List<Map<Direction, VoxelShape>> SHAPES = IntStream.rangeClosed(-StockingTilt.MOST, StockingTilt.MOST).mapToObj(tilt -> {
		VoxelShape s = Shapes.empty();
		for (float[] b : StockingTilt.outline(tilt)) {
			if (b[2] > b[0] && b[3] > b[1]) {
				s = Shapes.or(s, Block.box(b[0], b[1], 13, b[2], b[3], 16));
			}
		}
		return Shapes.rotateHorizontal(s);
	}).toList();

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
		int tilt = level.getBlockEntity(pos) instanceof GiftBlockEntity be ? be.tilt() : 0;
		return SHAPES.get(tilt + StockingTilt.MOST).get(state.getValue(FACING));
	}

	/**
	 * Sneak + right-click with empty hands: turn it a step, for those who may open it. On the cuff of a named one, take the
	 * name off instead (as any gift).
	 */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player.isSecondaryUseActive() && level.getBlockEntity(pos) instanceof GiftBlockEntity be && mayOpenNow(be, player)
				&& level.mayInteract(player, pos)) {
			Direction across = state.getValue(FACING).getClockWise();
			Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(pos));
			float u = (float) (8 + 16 * (at.x * across.getStepX() + at.z * across.getStepZ())), y = (float) (8 + 16 * at.y);
			if (be.label() == null || !StockingTilt.onCuff(be.tilt(), u, y)) {
				if (!level.isClientSide()) {
					be.setTilt(StockingTilt.next(be.tilt()));
					level.playSound(null, pos, SoundEvents.WOOL_HIT, SoundSource.BLOCKS, 0.6F, 1.2F);
				}
				return InteractionResult.SUCCESS;
			}
		}
		return super.useWithoutItem(state, level, pos, player, hit);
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
