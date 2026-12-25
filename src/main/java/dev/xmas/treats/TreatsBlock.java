// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.treats;

import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Something left out for Santa (owner, 2026-12-24): a mug, or a plate of cookies and carrots. One state each; what's on
 * it is in the {@link TreatsBlockEntity}.
 */
public class TreatsBlock extends Block implements EntityBlock {
	private static final VoxelShape MUG = Block.box(4.5, 0, 4.5, 11.5, 7, 11.5), PLATE = Block.box(2, 0, 2, 14, 1.5, 14);

	private final boolean plate;

	public TreatsBlock(boolean plate, Properties props) {
		super(props);
		this.plate = plate;
	}

	/** Set the mug in hand down on the block clicked. */
	public static InteractionResult setDownMug(UseOnContext use) {
		BlockPlaceContext ctx = new BlockPlaceContext(use);
		Player player = ctx.getPlayer();
		Level level = ctx.getLevel();
		BlockPos pos = ctx.getClickedPos();
		BlockState state = ModBlocks.SET_DOWN_MUG.defaultBlockState();
		if (player == null || !ctx.canPlace() || !player.mayUseItemAt(pos, ctx.getClickedFace(), ctx.getItemInHand())
				|| !level.getFluidState(pos).isEmpty() || !state.canSurvive(level, pos)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			if (!dev.xmas.Claims.mayBuild(player, level, pos) || !level.setBlock(pos, state, Block.UPDATE_ALL) || !(level.getBlockEntity(pos) instanceof TreatsBlockEntity be)) {
				return InteractionResult.FAIL;
			}
			be.setMug(ctx.getItemInHand().copyWithCount(1), player.getYRot());
			ctx.getItemInHand().consume(1, player);
			level.playSound(null, pos, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.7F, 1.4F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TreatsBlockEntity(pos, state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return plate ? PLATE : MUG;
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

	/** A cookie or carrot goes on the plate. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!plate || !stack.is(ModItems.SANTA_TREATS) || !(level.getBlockEntity(pos) instanceof TreatsBlockEntity be)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (be.items().stream().noneMatch(ItemStack::isEmpty)) {
			return InteractionResult.FAIL; // full: don't eat it instead
		}
		if (!level.isClientSide()) {
			be.add(stack.copyWithCount(1));
			stack.consume(1, player);
			level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.3F);
		}
		return InteractionResult.SUCCESS;
	}

	/** An empty hand picks up the mug, or the last treat on the plate. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof TreatsBlockEntity be)
				|| be.items().stream().allMatch(ItemStack::isEmpty)) {
			return InteractionResult.PASS;
		}
		if (!plate && !dev.xmas.Claims.mayBuild(player, level, pos)) {
			return InteractionResult.FAIL; // picking up someone's mug takes a block away
		}
		if (!level.isClientSide()) {
			player.setItemInHand(InteractionHand.MAIN_HAND, be.takeLast());
			if (!plate) {
				level.removeBlock(pos, false);
			}
			level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1.2F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
		return !plate && level.getBlockEntity(pos) instanceof TreatsBlockEntity be ? be.mug().copy() : super.getCloneItemStack(level, pos, state, data);
	}

	/** Steam off a full mug. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0 && level.getBlockEntity(pos) instanceof TreatsBlockEntity be && !ModItems.emptyMug(be.mug()).isEmpty()) {
			level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.4 + random.nextDouble() * 0.2, pos.getY() + 0.5,
					pos.getZ() + 0.4 + random.nextDouble() * 0.2, 0, 0.01, 0);
		}
	}
}
