// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import dev.xmas.Xmas;
import dev.xmas.block.GiftBlock;
import dev.xmas.block.entity.GiftBlockEntity;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemContainerContents;
import org.jspecify.annotations.Nullable;

/**
 * Labelling, unlabelling and breaking presents and stockings, and making presents in code (for Santa, later).
 *
 * <p><b>Labelling</b> is the most vanilla-feeling option: rename a name tag to the player's name in an anvil, then use
 * it on the placed present or stocking, as you would name a mob. The tag is used up. The giver (or, once it's opened,
 * its owner) can sneak + right-click with empty hands to take the label off again and get the tag back.
 */
public final class Gifts {
	private Gifts() {}

	public static void init() {
		// Creative players break blocks without getDestroyProgress; stop them here too.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (be instanceof GiftBlockEntity gift && !mayBreak(gift, player)) {
				player.sendOverlayMessage(refusalMessage((GiftBlock) state.getBlock(), gift.label(), GiftRules.Refusal.NOT_YOURS)
						.copy().append(" ").append(Component.translatable("message.xmas.cant_break")));
				return false;
			}
			return true;
		});
	}

	public static String name(Player player) {
		return player.getGameProfile().name();
	}

	public static boolean isOp(Player player) {
		return Commands.LEVEL_GAMEMASTERS.check(player.permissions());
	}

	public static boolean mayBreak(GiftBlockEntity be, Player player) {
		return GiftRules.mayBreak(be.label(), player.getUUID(), name(player), isOp(player));
	}

	/** Use a renamed name tag on a present or stocking. Returns whether it was labelled. */
	public static boolean label(ServerLevel level, BlockPos pos, GiftBlockEntity be, GiftBlock block, Player player,
			ItemStack tag) {
		Component custom = tag.get(DataComponents.CUSTOM_NAME);
		if (custom == null) {
			player.sendOverlayMessage(Component.translatable("message.xmas.rename_tag"));
			return false;
		}
		String to = custom.getString().trim();
		if (!GiftRules.isPlayerName(to)) {
			player.sendOverlayMessage(Component.translatable("message.xmas.not_a_name", to));
			return false;
		}
		GiftLabel old = be.label();
		if (!GiftRules.mayLabel(old, player.getUUID(), name(player))) {
			player.sendOverlayMessage(refusalMessage(block, old, GiftRules.Refusal.NOT_YOURS));
			return false;
		}
		MinecraftServer server = level.getServer();
		ServerPlayer online = server.getPlayerList().getPlayerByName(to);
		Optional<UUID> toId = Optional.empty();
		if (online != null) {
			toId = Optional.of(online.getUUID());
			to = name(online);
		}
		GiftLabel label = block.waitsForChristmas()
				? new GiftLabel(to, toId, name(player), Optional.of(player.getUUID()),
						XmasDate.unlockFor(XmasDate.today()).toEpochDay(), false)
				: new GiftLabel(to, toId, name(player), Optional.of(player.getUUID()), 0L, true);
		be.setLabel(label);
		if (toId.isEmpty() && server.usesAuthentication()) {
			// Not on an offline server: its lookup makes up an id from the lower-cased name, which would lock the real
			// player out. There the name alone decides until they open it.
			resolveLater(server, level, pos, be, to);
		}
		if (!player.getAbilities().instabuild) {
			tag.shrink(1);
		}
		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 1.0f);
		player.sendOverlayMessage(Component.translatable(block.waitsForChristmas() ? "message.xmas.labelled"
				: "message.xmas.named", to));
		return true;
	}

	/**
	 * Look the name up in the server's profile cache off the main thread (it may ask Mojang's servers), then store the
	 * UUID if the label still names that player.
	 */
	private static void resolveLater(MinecraftServer server, ServerLevel level, BlockPos pos, GiftBlockEntity be, String name) {
		CompletableFuture.supplyAsync(() -> server.services().nameToIdCache().get(name), Util.backgroundExecutor())
				.thenAcceptAsync(found -> found.ifPresent((NameAndId p) -> {
					GiftLabel now = be.label();
					if (!be.isRemoved() && level.getBlockEntity(pos) == be && now != null && now.toId().isEmpty()
							&& now.toName().equalsIgnoreCase(name)) {
						be.setLabel(now.withRecipientId(p.id(), p.name()));
					}
				}), server)
				.exceptionally(e -> {
					Xmas.LOG.debug("Couldn't look up player {}", name, e);
					return null;
				});
	}

	/** Sneak + right-click with empty hands: the giver (or owner) takes the label off and gets the name tag back. */
	public static void unlabel(ServerLevel level, BlockPos pos, GiftBlockEntity be, GiftBlock block, Player player) {
		GiftLabel l = be.label();
		if (l == null) {
			return;
		}
		if (!GiftRules.mayLabel(l, player.getUUID(), name(player))) {
			player.sendOverlayMessage(refusalMessage(block, l,
					l.opened() ? GiftRules.Refusal.NOT_YOURS : GiftRules.Refusal.NO_PEEKING));
			return;
		}
		be.setLabel(null);
		if (!player.getAbilities().instabuild) {
			ItemStack tag = new ItemStack(Items.NAME_TAG);
			tag.set(DataComponents.CUSTOM_NAME, Component.literal(l.toName()));
			player.getInventory().placeItemBackInInventory(tag, Prediction.SERVER_ONLY);
		}
		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 0.8f);
		player.sendOverlayMessage(Component.translatable("message.xmas.unlabelled"));
	}

	/** The recipient has been seen: remember their UUID and the server's spelling of their name. */
	public static GiftLabel recipientSeen(GiftLabel l, Player player) {
		return l.withRecipientId(player.getUUID(), name(player));
	}

	/** First opening of a labelled present. */
	public static void unwrapped(ServerLevel level, BlockPos pos, Player player) {
		level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6f, 1.4f);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 12,
				0.3, 0.3, 0.3, 0.0);
	}

	public static Component refusalMessage(GiftBlock block, @Nullable GiftLabel l, GiftRules.Refusal no) {
		String who = l == null ? "?" : l.toName();
		boolean stocking = !block.waitsForChristmas();
		Component msg = switch (no) {
			case NO_PEEKING -> Component.translatable("message.xmas.no_peeking", who);
			case NOT_YET -> Component.translatable("message.xmas.not_yet");
			case NOT_YOURS, NONE -> Component.translatable(stocking ? "message.xmas.their_stocking" : "message.xmas.their_present", who);
		};
		return msg.copy().withStyle(ChatFormatting.GOLD);
	}

	/**
	 * A wrapped present as an item, for code (Santa's gifts): place it and it keeps the items and label.
	 *
	 * @param colour the wrapping colour (RGB), or -1 for the default red
	 */
	public static ItemStack makePresent(PresentSize size, int colour, @Nullable GiftLabel label, List<ItemStack> items) {
		ItemStack stack = new ItemStack(ModBlocks.present(size));
		if (colour != -1) {
			stack.set(DataComponents.DYED_COLOR, new DyedItemColor(colour));
		}
		if (label != null) {
			stack.set(ModItems.GIFT_LABEL, label);
		}
		if (!items.isEmpty()) {
			stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items.subList(0, Math.min(items.size(), size.slots))));
		}
		return stack;
	}
}
