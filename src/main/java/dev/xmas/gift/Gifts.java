// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import net.minecraft.world.item.BlockItem;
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
 * <p><b>Labelling</b> can be done in an anvil, with the gift and a name tag ({@link #labelled}), or on a placed one: rename a name tag to the player's name in an anvil (and a date, for a birthday: {@link AddressedTo}), then use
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
		AddressedTo addressed = addressed(block, to);
		if (addressed == null) {
			boolean date = block.waitsForChristmas() && GiftRules.isPlayerName(to.split("[\\s,]+", 2)[0]);
			player.sendOverlayMessage(Component.translatable(date ? "message.xmas.not_a_date" : "message.xmas.not_a_name", to));
			return false;
		}
		GiftLabel old = be.label();
		if (!GiftRules.mayLabel(old, player.getUUID(), name(player))) {
			player.sendOverlayMessage(refusalMessage(block, old, GiftRules.Refusal.NOT_YOURS));
			return false;
		}
		GiftLabel label = newLabel(level.getServer(), block, player, addressed);
		to = label.toName();
		be.setLabel(label);
		resolve(level, pos, be);
		if (!player.getAbilities().instabuild) {
			tag.shrink(1);
		}
		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 1.0f);
		player.sendOverlayMessage(!block.waitsForChristmas() ? Component.translatable("message.xmas.named", to)
				: label.dated() ? Component.translatable("message.xmas.labelled_date", to, AddressedTo.words(label.unlockDay()))
				: Component.translatable(XmasDate.isLocked(label, XmasDate.today().toEpochDay()) ? "message.xmas.labelled"
						: "message.xmas.labelled_now", to));
		return true;
	}

	/** Who a tag says a gift is for, and from what day if it's a present; null if it doesn't make sense. */
	private static @Nullable AddressedTo addressed(GiftBlock block, String written) {
		AddressedTo to = AddressedTo.parse(written, XmasDate.today());
		return to != null && to.date().isPresent() && !block.waitsForChristmas() ? null : to; // stockings are open all year
	}

	/** A label from this player to that one. With the server at hand and them online, it knows who they are for certain. */
	private static GiftLabel newLabel(@Nullable MinecraftServer server, GiftBlock block, Player from, AddressedTo addressed) {
		String to = addressed.name();
		ServerPlayer online = server == null ? null : server.getPlayerList().getPlayerByName(to);
		Optional<UUID> toId = online == null ? Optional.empty() : Optional.of(online.getUUID());
		String name = online == null ? to : name(online);
		return block.waitsForChristmas()
				? new GiftLabel(name, toId, name(from), Optional.of(from.getUUID()),
						addressed.date().orElseGet(() -> XmasDate.unlockFor(XmasDate.today())).toEpochDay(), false, addressed.date().isPresent())
				: new GiftLabel(name, toId, name(from), Optional.of(from.getUUID()), 0L, true, false);
	}

	/**
	 * What an anvil makes of a gift and a name tag: the gift, labelled for the name (and date) typed, or else what's on the tag.
	 * Empty if there's no player's name, the date makes no sense, or it isn't this player's to label.
	 */
	public static ItemStack labelled(Player player, ItemStack gift, ItemStack tag, @Nullable String typed) {
		Component onTag = tag.get(DataComponents.CUSTOM_NAME);
		String to = typed != null && !typed.isBlank() ? typed.trim() : onTag == null ? "" : onTag.getString().trim();
		if (!(gift.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof GiftBlock block)
				|| !GiftRules.mayLabel(gift.get(ModItems.GIFT_LABEL), player.getUUID(), name(player))) {
			return ItemStack.EMPTY;
		}
		AddressedTo addressed = addressed(block, to);
		if (addressed == null) {
			return ItemStack.EMPTY;
		}
		ItemStack out = gift.copy();
		out.set(ModItems.GIFT_LABEL, newLabel(player.level().getServer(), block, player, addressed));
		return out;
	}

	/** If the label has only a name, find out which player it is. */
	public static void resolve(ServerLevel level, BlockPos pos, GiftBlockEntity be) {
		// Not on an offline server: its lookup makes up an id from the lower-cased name, which would lock the real
		// player out. There the name alone decides until they open it.
		if (be.label() != null && be.label().toId().isEmpty() && level.getServer().usesAuthentication()) {
			resolveLater(level.getServer(), level, pos, be, be.label().toName());
		}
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
			case NOT_YET -> l != null && l.dated() ? Component.translatable("message.xmas.not_yet_date", AddressedTo.words(l.unlockDay()))
					: Component.translatable("message.xmas.not_yet");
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
