// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Christmas dinner (owner, 2026-12-29): set down on a table, and cut into pieces to eat. */
public abstract class FeastBlock extends Block {
	/** What each cut gives, by how many went before. Looked up when it's needed: the items are made after the blocks. */
	private final IntFunction<Item> pieces;

	protected FeastBlock(IntFunction<Item> pieces, Properties props) {
		super(props);
		this.pieces = pieces;
		registerDefaultState(stateDefinition.any().setValue(eaten(), 0));
	}

	/** What the next cut gives. */
	public Item piece(BlockState state) {
		return pieces.apply(state.getValue(eaten()));
	}

	/** How many servings are gone. */
	public abstract IntegerProperty eaten();

	public int servings() {
		return eaten().getPossibleValues().size();
	}

	/** The state once another serving has gone; air after the last. */
	public BlockState afterServing(BlockState state) {
		int gone = state.getValue(eaten()) + 1;
		return gone < servings() ? state.setValue(eaten(), gone) : Blocks.AIR.defaultBlockState();
	}

	/** A right-click cuts the next piece, hungry or not: into the hand if it's empty or holds the same, or else the inventory. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			ItemStack piece = new ItemStack(piece(state));
			ItemStack held = player.getMainHandItem();
			if (held.isEmpty()) {
				player.setItemInHand(InteractionHand.MAIN_HAND, piece);
			} else if (ItemStack.isSameItemSameComponents(held, piece) && held.getCount() < held.getMaxStackSize()) {
				held.grow(1);
			} else {
				player.getInventory().placeItemBackInInventory(piece, Prediction.SERVER_ONLY); // dropped if it's full
			}
			level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7F, 1.2F);
			level.setBlockAndUpdate(pos, afterServing(state));
			level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return canSupportCenter(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
			BlockPos otherPos, BlockState other, RandomSource random) {
		return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, level, ticks, pos, side, otherPos, other, random);
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	/** Two for each serving left, as the game's cake. */
	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return (servings() - state.getValue(eaten())) * 2;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	/** Seven slices, cut from the west like the game's cake. 7 states. */
	public static class Cake extends FeastBlock {
		private final VoxelShape[] shapes;

		public Cake(IntFunction<Item> pieces, double height, Properties props) {
			super(pieces, props);
			shapes = Block.boxes(6, gone -> Block.box(1 + gone * 2, 0, 1, 15, height, 15));
		}

		@Override
		public IntegerProperty eaten() {
			return BlockStateProperties.BITES;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) {
			states.add(BlockStateProperties.BITES);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return shapes[state.getValue(BlockStateProperties.BITES)];
		}
	}

	/** Ham or turkey on a dish, carved in four, lying across the view of whoever set it down. 16 states: 4 facings, 4 stages. */
	public static class Roast extends FeastBlock {
		public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
		public static final IntegerProperty CARVED = IntegerProperty.create("carved", 0, 3);
		private static final VoxelShape ALONG_X = Block.box(1, 0, 2, 15, 9, 14), ALONG_Z = Block.box(2, 0, 1, 14, 9, 15);

		public Roast(IntFunction<Item> pieces, Properties props) {
			super(pieces, props);
			registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
		}

		@Override
		public IntegerProperty eaten() {
			return CARVED;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) {
			states.add(FACING, CARVED);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext ctx) {
			return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
		}

		@Override
		protected BlockState rotate(BlockState state, Rotation rotation) {
			return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
		}

		@Override
		protected BlockState mirror(BlockState state, Mirror mirror) {
			return state.rotate(mirror.getRotation(state.getValue(FACING)));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
		}
	}
}
