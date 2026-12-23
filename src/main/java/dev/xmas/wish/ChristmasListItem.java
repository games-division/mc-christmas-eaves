// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.wish;

import dev.xmas.gift.Gifts;
import dev.xmas.registry.ModItems;
import dev.xmas.santa.SantaData;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Christmas list (owner, 2026-12-23): write one item a line, and Santa brings one of them, picked at random, with
 * your presents. Writing it is enough: the server remembers each player's latest list, so the paper can go anywhere.
 */
public class ChristmasListItem extends Item {
	/** Opens the writing screen; set by the client. */
	public static BiConsumer<Player, InteractionHand> openScreen = (player, hand) -> {};

	public ChristmasListItem(Properties properties) {
		super(properties);
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(WriteListPayload.TYPE, WriteListPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WriteListPayload.TYPE, (payload, ctx) -> write(ctx.player(), payload));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			openScreen.accept(player, hand);
		}
		return InteractionResult.SUCCESS;
	}

	private static void write(ServerPlayer player, WriteListPayload payload) {
		ItemStack stack = player.getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
		if (!(stack.getItem() instanceof ChristmasListItem)
				|| !stack.getOrDefault(ModItems.CHRISTMAS_LIST_DATA, ChristmasList.BLANK).canEdit(player.getUUID())) {
			return;
		}
		List<ChristmasList.Line> lines = payload.lines().stream()
				.map(l -> new ChristmasList.Line(StringUtil.filterText(l.text()), l.items())).toList();
		ChristmasList list = new ChristmasList(Gifts.name(player), Optional.of(player.getUUID()), lines);
		stack.set(ModItems.CHRISTMAS_LIST_DATA, list);
		SantaData.get(player.level().getServer()).setWishes(player.getUUID(),
				lines.stream().map(ChristmasList.Line::items).filter(l -> !l.isEmpty()).toList());
		player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 0.6F, 1.2F);
		player.sendOverlayMessage(Component.translatable("message.xmas.list_sent", list.wishes()));
	}
}
