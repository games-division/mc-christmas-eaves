// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.maypole;

import dev.xmas.item.RopeItem;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A piece of a maypole (owner, 2027-01-01), as many high as you like. 2 states: whether it's the top one, which has the crown and keeps the ribbons. */
public class MaypoleBlock extends Block implements EntityBlock {
	public static final BooleanProperty TOP = BlockStateProperties.UP;
	private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

	public MaypoleBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(TOP, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TOP);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(TOP, !ctx.getLevel().getBlockState(ctx.getClickedPos().above()).is(this));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos at, BlockState neighbour, RandomSource random) {
		return side == Direction.UP ? state.setValue(TOP, !neighbour.is(this)) : state;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MaypoleBlockEntity(pos, state);
	}

	/** Made taller: the ribbons go up to the new top. */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (state.getValue(TOP) && level.getBlockEntity(pos) instanceof MaypoleBlockEntity top && level.getBlockEntity(pos.below()) instanceof MaypoleBlockEntity was) was.moveTo(top);
	}

	private @Nullable MaypoleBlockEntity top(Level level, BlockPos pos) {
		while (level.getBlockState(pos).is(this) && !level.getBlockState(pos).getValue(TOP)) pos = pos.above();
		return level.getBlockEntity(pos) instanceof MaypoleBlockEntity top ? top : null;
	}

	/** Coloured rope on any part of it: another ribbon, or once there are enough, in place of the oldest. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof RopeItem rope)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
		if (!(level instanceof ServerLevel)) return InteractionResult.SUCCESS;
		MaypoleBlockEntity top = top(level, pos);
		if (top == null) return InteractionResult.PASS;
		DyeColor old = top.tie(rope.colour());
		stack.consume(1, player);
		if (old != null && !player.hasInfiniteMaterials()) giveBack(player, old);
		level.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS, 1, 1);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Sneaking, with nothing in hand: the newest comes off again. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
		if (!(level instanceof ServerLevel)) return InteractionResult.SUCCESS;
		MaypoleBlockEntity top = top(level, pos);
		DyeColor off = top == null ? null : top.untie();
		if (off == null) return InteractionResult.PASS;
		giveBack(player, off);
		level.playSound(null, pos, SoundEvents.LEAD_UNTIED, SoundSource.BLOCKS, 1, 1);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void giveBack(Player player, DyeColor colour) {
		player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.ROPES.get(colour)), net.minecraft.util.Prediction.SERVER_ONLY);
	}
}
