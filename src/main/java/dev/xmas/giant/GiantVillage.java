// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.giant;

import dev.xmas.frostheim.Frostheim;
import dev.xmas.village.GiantGrudges;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** What a village of Frost Giants won't stand for: hurting one of them, or being seen helping yourself to what's theirs (owner). */
public final class GiantVillage {
	private GiantVillage() {}


	public static void init() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (level instanceof ServerLevel in && GiantGrudges.theirs(in, pos, state)) taking(in, player, pos);
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level instanceof ServerLevel in && !player.isSpectator() && level.getBlockEntity(hit.getBlockPos()) instanceof net.minecraft.world.Container
					&& GiantGrudges.theirs(in, hit.getBlockPos(), level.getBlockState(hit.getBlockPos()))) taking(in, player, hit.getBlockPos());
			return InteractionResult.PASS;
		});
	}

	/** Somebody's helping themselves. It only matters if it's seen. */
	private static void taking(ServerLevel level, Player player, BlockPos at) {
		if (!(player instanceof ServerPlayer thief) || thief.isCreative()) return;
		for (FrostGiant giant : level.getEntitiesOfClass(FrostGiant.class, new AABB(at).inflate(32, 16, 32))) {
			if (!giant.sees(thief)) continue;
			wronged(level, giant, thief);
			return;
		}
	}

	public static void moveIn(WorldGenLevel level, BlockPos seat, BlockPos fire, int look) {
		FrostGiant.moveIn(level, seat, facing(seat, fire), fire, look);
	}

	/** Square to the log they sit on, towards the fire. */
	static float facing(BlockPos seat, BlockPos fire) {
		return Math.round(Mth.atan2(fire.getZ() - seat.getZ(), fire.getX() - seat.getX()) * Mth.RAD_TO_DEG / 90) * 90F - 90;
	}

	/** Cross one and you've crossed them all. One from a spawn egg has only itself. */
	static void wronged(ServerLevel level, FrostGiant by, ServerPlayer player) {
		if (!GiantGrudges.wrong(level, village(by), player)) return;
		player.sendOverlayMessage(Component.translatable("xmas.giant.turned"));
		level.playSound(null, by.blockPosition(), dev.xmas.registry.ModSounds.GIANT_ROAR, SoundSource.NEUTRAL, 4, 0.8F);
	}

	private static @Nullable BlockPos village(FrostGiant giant) {
		return giant.hasHome() && giant.level().dimension() == Frostheim.LEVEL ? giant.getHomePosition() : null;
	}

	/** Is this someone their village is angry with, near enough to go for, and not too far from home? */
	static boolean after(ServerLevel level, FrostGiant giant, ServerPlayer p) {
		BlockPos home = village(giant);
		return home != null && !p.isCreative() && !p.isSpectator() && p.isAlive() && p.level() == level && giant.canAttack(p) && giant.distanceToSqr(p) < (double) FrostGiant.CHASE * FrostGiant.CHASE
				&& home.distToCenterSqr(p.position()) < (double) FrostGiant.LEASH * FrostGiant.LEASH && GiantGrudges.angry(level, home, p);
	}

	static @Nullable ServerPlayer culprit(ServerLevel level, FrostGiant giant) {
		ServerPlayer nearest = null;
		for (ServerPlayer p : level.players()) {
			if (after(level, giant, p) && (nearest == null || giant.distanceToSqr(p) < giant.distanceToSqr(nearest))) nearest = p;
		}
		return nearest;
	}
}
