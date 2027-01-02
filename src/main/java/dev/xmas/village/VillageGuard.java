// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.Xmas;
import dev.xmas.frostheim.Frostheim;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Nothing in Santa's village can be broken, built or taken (owner): by hand, by explosions, by fire, or by water, lava or
 * pistons from outside. Doors, buttons, beds and workbenches can be used ({@code #xmas:village_usable}), and fallen snow dug,
 * as there's always more. Creative players aren't held back: that's how the owner changes the village. The small elf villages
 * are ordinary places.
 */
public final class VillageGuard {
	private VillageGuard() {}

	private static final TagKey<Block> USABLE = TagKey.create(Registries.BLOCK, Xmas.id("village_usable"));

	public static void init() {
		AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
			if (level.isClientSide() || !stops(player, level, pos) || dug(level.getBlockState(pos))) return InteractionResult.PASS;
			refuse(player);
			return InteractionResult.FAIL;
		});
		// Also what the mod's own things ask before they change anything: see Claims.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (!stops(player, level, pos) || dug(state)) return true;
			refuse(player);
			return false;
		});
		UseBlockCallback.EVENT.register(VillageGuard::use);
		// Lily pads go down without a block being clicked.
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() || !(player.getItemInHand(hand).getItem() instanceof PlaceOnWaterBlockItem) || !stops(player, level, player.blockPosition())) return InteractionResult.PASS;
			refuse(player);
			return InteractionResult.FAIL;
		});
	}

	private static boolean dug(BlockState state) {
		return state.is(Blocks.SNOW);
	}

	/** Is this part of the village, which nothing may change? */
	public static boolean holds(Level level, BlockPos pos) {
		return level instanceof ServerLevel in && in.dimension() == Frostheim.LEVEL && Village.holds(in, pos);
	}

	public static boolean stops(Player player, Level level, BlockPos pos) {
		return !player.isCreative() && !player.isSpectator() && holds(level, pos);
	}

	/** As the game does it, but only the block's own part: what's in their hand does nothing to it. */
	private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		if (level.isClientSide()) return InteractionResult.PASS;
		boolean here = stops(player, level, pos);
		if (!here && !stops(player, level, pos.relative(hit.getDirection()))) return InteractionResult.PASS;
		BlockState state = level.getBlockState(pos);
		ItemStack stack = player.getItemInHand(hand);
		boolean holding = !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty();
		if ((!here || state.is(USABLE)) && !(player.isSecondaryUseActive() && holding)) {
			InteractionResult result = state.useItemOn(stack, level, player, hand, hit);
			if (result.consumesAction()) return result;
			if (result instanceof InteractionResult.TryEmptyHandInteraction && hand == InteractionHand.MAIN_HAND) {
				result = state.useWithoutItem(level, player, hit);
				if (result.consumesAction()) return result;
			}
		}
		if (stack.getItem() instanceof BlockItem || here && hand == InteractionHand.MAIN_HAND && level.getBlockEntity(pos) instanceof Container) refuse(player);
		// Their game may think it's been put down, or used up.
		player.containerMenu.sendAllDataToRemote();
		return InteractionResult.FAIL;
	}

	public static void refuse(Player player) {
		if (player instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("xmas.village.protected"));
	}
}
