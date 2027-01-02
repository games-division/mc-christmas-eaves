// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.Xmas;
import dev.xmas.gift.GiftRules;
import dev.xmas.gift.Gifts;
import dev.xmas.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * What comes of being on a list (owner, 2027-01-01): the elves go for anyone on the Naughty List and have presents for anyone
 * on the Nice List. Anyone may write on them, but if Santa sees it he chases them out, and it's their name that goes on the Naughty List.
 */
public final class SantasLists {
	private SantasLists() {}

	/** How far Santa sees what you're up to, and how near you can be behind his back before he hears you. */
	static final int SEES = 16, HEARS = 4;
	/** Proposed: how long he'll chase someone who won't leave. */
	static final int CHASES = 20 * 120;
	private static final ResourceKey<LootTable> GIFT = ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("nice_gift"));
	static final int GIFT_LINES = 3;

	/** Who Santa's after himself. */
	private record Chase(int village, long until) {}

	private static final Map<UUID, Chase> CHASED = new HashMap<>();
	/** Who's been told why the elves are after them, until they leave. */
	private static final Set<UUID> WARNED = new HashSet<>();

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(ListsPayload.TYPE, ListsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(WriteNamePayload.TYPE, WriteNamePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WriteNamePayload.TYPE, (payload, ctx) -> write(ctx.player(), payload));
	}

	static void clear() {
		CHASED.clear();
		WARNED.clear();
	}

	static NaughtyNice lists(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(NaughtyNice.TYPE);
	}

	/** Which village these lists are for: -1 anywhere else. */
	private static int village(ServerLevel level, BlockPos pos) {
		Village.Site site = Village.covers(level, pos) ? Village.site(level, pos.getX() >> 4, pos.getZ() >> 4, 0) : null;
		return site == null || site.hamlet() ? -1 : Village.number(level, site);
	}

	static void open(ServerPlayer player, BlockPos pos) {
		int village = village(player.level(), pos);
		if (village < 0) {
			player.sendOverlayMessage(Component.translatable("xmas.lists.elsewhere"));
			return;
		}
		long now = player.level().getGameTime();
		List<ListsPayload.Row> rows = new ArrayList<>();
		for (NaughtyNice.Name n : lists(player.level()).all(village, now)) rows.add(new ListsPayload.Row(n.name(), n.nice(), (int) (n.until() - now)));
		ServerPlayNetworking.send(player, new ListsPayload(pos, false, rows));
	}

	private static void write(ServerPlayer player, WriteNamePayload payload) {
		ServerLevel level = player.level();
		if (player.isSpectator() || !player.isWithinBlockInteractionRange(payload.pos(), 4) || !level.getBlockState(payload.pos()).is(ModBlocks.SANTAS_LIST)) return;
		int village = village(level, payload.pos());
		String name = payload.name().trim();
		if (village < 0 || !GiftRules.isPlayerName(name)) return;
		// As they spell it themselves, if they're here.
		ServerPlayer named = level.getServer().getPlayerList().getPlayerByName(name);
		if (named != null) name = Gifts.name(named);
		long now = level.getGameTime();
		NaughtyNice lists = lists(level);
		Townsperson santa = Townsfolk.santa(village);
		if (santa != null && santa.catches(player)) { // before a word's written
			caught(level, village, santa, player);
			return;
		}
		boolean nice = payload.action() == WriteNamePayload.NICE;
		boolean changed = payload.action() == WriteNamePayload.OFF ? lists.cross(village, name) : lists.write(village, name, nice, now);
		if (!changed) {
			player.sendOverlayMessage(Component.translatable("xmas.lists.full"));
			return;
		}
		level.playSound(null, payload.pos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 1);
		if (named != null && named != player && payload.action() != WriteNamePayload.OFF) named.sendOverlayMessage(Component.translatable(nice ? "xmas.lists.now_nice" : "xmas.lists.now_naughty"));
		open(player, payload.pos());
	}

	private static void caught(ServerLevel level, int village, Townsperson santa, ServerPlayer player) {
		lists(level).write(village, Gifts.name(player), false, level.getGameTime());
		CHASED.put(player.getUUID(), new Chase(village, level.getGameTime() + CHASES));
		ServerPlayNetworking.send(player, new ListsPayload(santa.blockPosition(), true, List.of()));
		player.sendOverlayMessage(Component.translatable("xmas.lists.caught"));
		level.playSound(null, santa.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 2, 0.6F);
	}

	/** Every half second: he gives up once they're out of the village, or it's been too long. */
	static void look(ServerLevel level) {
		CHASED.entrySet().removeIf(e -> {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
			return p == null || !p.isAlive() || p.level() != level || level.getGameTime() > e.getValue().until || !Village.covers(level, p.blockPosition());
		});
		for (ServerPlayer p : level.players()) {
			int village = village(level, p.blockPosition());
			boolean naughty = village >= 0 && !p.isCreative() && !p.isSpectator() && lists(level).naughty(village, Gifts.name(p), level.getGameTime());
			if (!naughty) WARNED.remove(p.getUUID());
			else if (WARNED.add(p.getUUID()) && !CHASED.containsKey(p.getUUID())) p.sendOverlayMessage(Component.translatable("xmas.lists.seen"));
		}
	}

	/** Is this one of the village's people after this player, because of the lists? */
	static boolean after(ServerLevel level, int village, Townsperson one, ServerPlayer player) {
		if (one.getType() == dev.xmas.registry.ModEntities.ELF) return lists(level).naughty(village, Gifts.name(player), level.getGameTime());
		Chase chase = one.getType() == dev.xmas.registry.ModEntities.SANTA ? CHASED.get(player.getUUID()) : null;
		return chase != null && chase.village == village;
	}

	/** An elf has come across somebody. True if they're on the Nice List and there's something for them. */
	static boolean give(ServerLevel level, Townsperson elf, ServerPlayer player) {
		if (elf.site() == null) return false;
		int village = Village.number(level, elf.site());
		long now = level.getGameTime();
		NaughtyNice lists = lists(level);
		if (!lists.nice(village, Gifts.name(player), now) || !lists.owed(player.getUUID(), now)) return false;
		lists.gave(player.getUUID(), now);
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, elf.position()).withParameter(LootContextParams.THIS_ENTITY, elf).create(LootContextParamSets.GIFT);
		List<ItemStack> inside = level.getServer().reloadableRegistries().getLootTable(GIFT).getRandomItems(params);
		ItemStack present = DyedItemColor.applyDyes(new ItemStack(ModBlocks.SMALL_PRESENT_ITEM), List.of(DyeColor.values()[level.getRandom().nextInt(16)]));
		present.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside.subList(0, Math.min(inside.size(), dev.xmas.gift.PresentSize.SMALL.slots))));
		// Tossed to them, and nobody else can have it.
		ItemEntity toss = new ItemEntity(level, elf.getX(), elf.getEyeY() - 0.2, elf.getZ(), present);
		toss.setTarget(player.getUUID());
		toss.setNoPickUpDelay();
		Vec3 to = player.position().subtract(elf.position());
		toss.setDeltaMovement(to.x * 0.1, 0.22, to.z * 0.1);
		level.addFreshEntity(toss);
		return true;
	}
}
