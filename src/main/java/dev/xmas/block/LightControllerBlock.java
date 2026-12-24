// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.block.entity.LightControllerBlockEntity;
import dev.xmas.lights.Pattern;
import dev.xmas.lights.Strand;
import dev.xmas.registry.ModBlockEntities;
import dev.xmas.town.TownLightsData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * The light controller: placed touching a strand of lights, it drives them. Redstone into it switches them on and off;
 * right-clicking picks the pattern. Right-clicking with glowstone dust joins it to the town light switch, or takes it off
 * again; a joined controller is on while the town is, or while it has a signal. Two block states ({@code powered}); the pattern is in the block entity.
 */
public class LightControllerBlock extends Block implements EntityBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public LightControllerBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(POWERED);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LightControllerBlockEntity(pos, state);
	}

	/** Is the town switch on for the controller here? */
	public static boolean townOn(ServerLevel level, BlockPos pos) {
		return TownLightsData.get(level.getServer()).lights(GlobalPos.of(level.dimension(), pos),
				level.getServer().overworld().getGameTime());
	}

	private static boolean shouldLight(ServerLevel level, BlockPos pos) {
		return level.hasNeighborSignal(pos) || townOn(level, pos);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() || type != ModBlockEntities.LIGHT_CONTROLLER ? null
				: (l, p, s, be) -> LightControllerBlockEntity.serverTick(l, p, s, (LightControllerBlockEntity) be);
	}

	/** Glowstone dust (kept): join the town light switch, or leave it. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(Items.GLOWSTONE_DUST)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		TownLightsData data = TownLightsData.get(server.getServer());
		boolean joined = data.toggle(GlobalPos.of(level.dimension(), pos));
		player.sendOverlayMessage(Component.translatable(joined ? "message.xmas.town_joined" : "message.xmas.town_left", data.size()));
		level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.5f, joined ? 1.4f : 0.7f);
		if (joined) {
			server.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Right-click: next pattern; sneak + right-click (empty hand): the one before. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof LightControllerBlockEntity be)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		be.cycle(player.isSecondaryUseActive() ? -1 : 1);
		player.sendOverlayMessage(patternMessage(be.pattern()));
		level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.4f,
				0.6f + 0.1f * be.pattern().ordinal());
		return InteractionResult.SUCCESS_SERVER;
	}

	public static Component patternMessage(Pattern p) {
		return Component.translatable("message.xmas.pattern", Component.translatable("pattern.xmas." + p.key));
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
		if (!old.is(this)) {
			level.scheduleTick(pos, this, 1);
		}
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
			@Nullable Orientation orientation, boolean movedByPiston) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		boolean powered = shouldLight(server, pos);
		if (powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
			if (level.getBlockEntity(pos) instanceof LightControllerBlockEntity be) {
				Strand.applyPower(server, pos, be, powered);
			}
		}
	}

	/**
	 * The controller is gone (broken, or replaced by a command, which skips block entity side effects): every light
	 * it could have driven checks its link next tick, goes dark, and may be taken by another controller it touches.
	 */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		TownLightsData.get(level.getServer()).remove(GlobalPos.of(level.dimension(), pos));
		Strand.release(level, pos);
	}

	/** Scheduled when the controller is placed or a light near its strand changes: find the strand again. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean powered = shouldLight(level, pos);
		if (powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
		}
		if (level.getBlockEntity(pos) instanceof LightControllerBlockEntity be) {
			Strand.relink(level, pos, be, powered);
		}
	}
}
