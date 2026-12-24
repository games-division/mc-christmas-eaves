// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModBlocks;
import java.util.List;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Inflatable lawn ornaments: one, or a mini scene of several. However big they look, they take up one block, so a big one
 * can stand among other things. 2 states: lit; the ornaments are in {@link InflatableBlockEntity}.
 */
public class InflatableBlock extends Block implements EntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final int LIGHT = 10;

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
		return level.getBlockEntity(pos) instanceof InflatableBlockEntity be ? be.outline() : Shapes.block();
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() || type != ModBlockEntities.INFLATABLE ? null
				: (l, pos, s, be) -> InflatableBlockEntity.tick(l, pos, s, (InflatableBlockEntity) be);
	}

	static void init() {
		// Only once the block has really gone, so whatever protects the place has had its say.
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (be instanceof InflatableBlockEntity inflatables && !level.isClientSide()) {
				inflatables.brokenBy(player, level, state);
			}
		});
	}

	/** Not a loot table: each one on the block drops as itself. */
	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof InflatableBlockEntity be ? be.drops() : List.of();
	}

	@Override
	protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
		if (level instanceof ServerLevel server && projectile instanceof AbstractArrow
				&& level.getBlockEntity(hit.getBlockPos()) instanceof InflatableBlockEntity be) {
			be.hitBy(server, projectile, hit.getLocation());
		}
	}

	/** An empty hand changes the size of the one looked at; sneaking, it turns its glow on or off. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof InflatableBlockEntity be) || be.placed().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			int index = be.lookedAt(player);
			Inflatable shape = be.placed().get(index).shape();
			if (player.isSecondaryUseActive()) {
				be.set(index, shape.withGlow(!shape.glow()));
				level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, shape.glow() ? 0.5F : 0.7F);
			} else {
				Inflatable next = shape.nextSize();
				be.set(index, next);
				resized(level, pos, player, next);
				wobble(level, pos, index);
			}
		}
		return InteractionResult.SUCCESS;
	}

	static void resized(Level level, BlockPos pos, Player player, Inflatable to) {
		player.sendOverlayMessage(to.sizeName());
		level.playSound(null, pos, to.size() == 0 ? SoundEvents.PUFFER_FISH_BLOW_OUT : SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.BLOCKS, 0.7F,
				1.3F - 0.15F * to.size());
	}

	/** Sets it swaying, for everyone nearby. */
	static void wobble(Level level, BlockPos pos, int index) {
		level.blockEvent(pos, ModBlocks.INFLATABLE, InflatableBlockEntity.WOBBLE, index);
	}

	@Override
	protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
		return level.getBlockEntity(pos) instanceof InflatableBlockEntity be && be.triggerEvent(id, data);
	}

	@Override
	protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof InflatableBlockEntity be) {
			wobble(level, pos, be.lookedAt(player));
		}
	}

	/** Landing on it bounces (the block's bounce restitution) and doesn't hurt. */
	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {
		if (!level.isClientSide() && distance > 0.3) {
			wobble(level, pos, InflatableBlockEntity.ALL);
		}
		if (entity.isSuppressingBounce()) {
			super.fallOn(level, state, pos, entity, distance);
		} else {
			entity.causeFallDamage(distance, 0, level.damageSources().fall());
		}
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
		return level.getBlockEntity(pos) instanceof InflatableBlockEntity be && !be.placed().isEmpty()
				? InflatableBlockEntity.asItem(be.placed().getLast().shape()) : super.getCloneItemStack(level, pos, state, data);
	}
}
