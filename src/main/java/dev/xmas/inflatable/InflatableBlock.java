// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * An inflatable lawn ornament. However big it looks, it takes up one block, so a big one can stand among other things.
 * 2 states: lit; its shape and size are in {@link InflatableBlockEntity}.
 */
public class InflatableBlock extends Block implements EntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final int LIGHT = 10;
	private static final VoxelShape MINI = Block.box(4, 0, 4, 12, 8, 12), SMALL = Block.box(2, 0, 2, 14, 15, 14), FULL = Block.box(1, 0, 1, 15, 16, 15);

	public InflatableBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(LIT, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new InflatableBlockEntity(pos, state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		Inflatable shape = level.getBlockEntity(pos) instanceof InflatableBlockEntity be ? be.shape() : null;
		return shape == null || shape.size() > 1 ? FULL : shape.size() == 1 ? SMALL : MINI;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (level.getBlockEntity(pos) instanceof InflatableBlockEntity be) {
			be.face(by == null ? 0 : by.getYRot() + 180);
			Inflatable shape = stack.get(ModItems.INFLATABLE_SHAPE);
			if (shape != null && !level.isClientSide()) {
				be.setShape(shape);
				level.setBlock(pos, state.setValue(LIT, shape.glow()), Block.UPDATE_ALL);
				wobble(level, pos);
			}
		}
	}

	/** An empty hand changes the size; sneaking, it turns the glow on or off. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof InflatableBlockEntity be) || be.shape() == null) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			if (player.isSecondaryUseActive()) {
				be.setShape(be.shape().withGlow(!be.shape().glow()));
				level.setBlock(pos, state.setValue(LIT, be.shape().glow()), Block.UPDATE_ALL);
				level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, be.shape().glow() ? 0.7F : 0.5F);
			} else {
				be.setShape(be.shape().nextSize());
				player.sendOverlayMessage(be.shape().sizeName());
				boolean smallest = be.shape().size() == 0;
				level.playSound(null, pos, smallest ? SoundEvents.PUFFER_FISH_BLOW_OUT : SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.BLOCKS, 0.7F,
						1.3F - 0.15F * be.shape().size());
				wobble(level, pos);
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** Sets it swaying, for everyone nearby. */
	private void wobble(Level level, BlockPos pos) {
		level.blockEvent(pos, this, InflatableBlockEntity.WOBBLE, 0);
	}

	@Override
	protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
		return level.getBlockEntity(pos) instanceof InflatableBlockEntity be && be.triggerEvent(id, data);
	}

	@Override
	protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (!level.isClientSide()) {
			wobble(level, pos);
		}
	}

	/** Landing on it bounces (the block's bounce restitution) and doesn't hurt. */
	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {
		if (!level.isClientSide() && distance > 0.3) {
			wobble(level, pos);
		}
		if (entity.isSuppressingBounce()) {
			super.fallOn(level, state, pos, entity, distance);
		} else {
			entity.causeFallDamage(distance, 0, level.damageSources().fall());
		}
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
		return level.getBlockEntity(pos) instanceof InflatableBlockEntity be ? be.asItem() : super.getCloneItemStack(level, pos, state, data);
	}
}
