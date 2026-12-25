// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.Claims;
import dev.xmas.registry.ModBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Eating the house (owner, 2026-12-25): sneak and use an empty hand on gingerbread when hungry. A witch nearby hears. */
public final class Nibbling {
	private Nibbling() {}

	static final int HEARS = 24;

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			BlockPos pos = hit.getBlockPos();
			if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator() || !player.getMainHandItem().isEmpty()
					|| !player.getOffhandItem().isEmpty() || !player.canEat(false) || !edible(level.getBlockState(pos))) {
				return InteractionResult.PASS;
			}
			if (!Claims.mayBuild(player, level, pos)) {
				return InteractionResult.FAIL;
			}
			if (level instanceof ServerLevel server) {
				bite(server, pos, player);
			}
			return InteractionResult.SUCCESS;
		});
	}

	static boolean edible(BlockState state) {
		return state.is(ModBlocks.GINGERBREAD_BLOCK) || state.is(ModBlocks.GINGERBREAD_TILES) || state.is(ModBlocks.NIBBLED_GINGERBREAD);
	}

	/** What's left after a bite, or null when that was the last of it. */
	static @Nullable BlockState bitten(BlockState state) {
		if (!state.is(ModBlocks.NIBBLED_GINGERBREAD)) {
			return ModBlocks.NIBBLED_GINGERBREAD.defaultBlockState();
		}
		int bites = state.getValue(NibbledBlock.BITES);
		return bites == NibbledBlock.MOST ? null : state.setValue(NibbledBlock.BITES, bites + 1);
	}

	private static void bite(ServerLevel level, BlockPos pos, Player player) {
		BlockState state = level.getBlockState(pos), left = bitten(state);
		player.getFoodData().eat(1, 0.3F);
		level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.7F, 0.9F + level.getRandom().nextFloat() * 0.3F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0);
		if (left == null) {
			level.removeBlock(pos, false);
		} else {
			level.setBlockAndUpdate(pos, left);
		}
		level.gameEvent(player, GameEvent.EAT, pos);
		overheard(level, pos, player);
	}

	private static void overheard(ServerLevel level, BlockPos pos, Player player) {
		if (player.isCreative()) {
			return;
		}
		for (GingerbreadWitch witch : level.getEntitiesOfClass(GingerbreadWitch.class, new AABB(pos).inflate(HEARS), GingerbreadWitch::isAlive)) {
			if (witch.getTarget() != player) {
				witch.setTarget(player);
				witch.playSound(SoundEvents.WITCH_CELEBRATE, 1.5F, 1);
				player.sendOverlayMessage(Component.translatable("xmas.witch.nibble"));
			}
		}
	}
}
