// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import dev.xmas.Xmas;
import dev.xmas.block.entity.GiftBlockEntity;
import dev.xmas.block.entity.RadiataRootBlockEntity;
import dev.xmas.gift.GiftLabel;
import dev.xmas.gift.Gifts;
import dev.xmas.gift.PresentSize;
import dev.xmas.gift.StockingFiller;
import dev.xmas.gift.XmasDate;
import dev.xmas.registry.ModBlocks;
import dev.xmas.treats.TreatsBlockEntity;
import dev.xmas.wish.Wishes;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Santa's gifts and stockings (DESIGN §6).
 *
 * <ul>
 * <li><b>Seen:</b> every player is recorded on join and every 30 s while online ({@link SantaLedger#markSeen}).</li>
 * <li><b>Generated:</b> every 30 s in the season (25 Dec – 6 Jan), each player in that Christmas's window (seen 18–25
 * Dec) who hasn't had theirs gets three presents, large, medium and small (owner, 2026-12-23), rolled from
 * {@code xmas:santa_large} and so on, labelled "To: them, From: Santa" and openable from 25 December. One set per
 * player per year. One thing at random from their Christmas list ({@link Wishes}) goes in the large one too.</li>
 * <li><b>Delivered</b> (any later date, for ever): on join and every 30 s, an online player with a gift waiting gets it
 * under the nearest Christmas tree within 48 blocks, on free ground round its foot. With no tree near after 2
 * minutes online, it goes into their inventory (dropped at their feet if full).</li>
 * <li><b>Stockings</b> named for a player in the window are filled once per player per year from
 * {@code xmas:stocking} when loaded in the season ({@link #fillStocking}).</li>
 * </ul>
 */
public final class Santa {
	private Santa() {}

	/** What's in each present: great enchanted gear in the large one, rarities in the medium, treats in the small. */
	private static final Map<PresentSize, ResourceKey<LootTable>> GIFT_TABLES = Map.of(
			PresentSize.LARGE, ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("santa_large")),
			PresentSize.MEDIUM, ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("santa_medium")),
			PresentSize.SMALL, ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("santa_small")));
	public static final ResourceKey<LootTable> STOCKING_TABLE = ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("stocking"));

	public static final int TREE_RANGE = 48;
	/** How far from the tree Santa looks for what's been left out for him: two chunks (owner, 2026-12-24). */
	public static final int TREATS_RANGE = 32;
	public static final int CHECK_TICKS = 30 * 20;
	public static final int INVENTORY_AFTER_TICKS = 2 * 60 * 20;

	/** Wrapping colours for Santa's presents: the default red plus all 16 dye colours. */
	private static final int[] PAPER = java.util.stream.IntStream.concat(java.util.stream.IntStream.of(0xB3202A),
			java.util.Arrays.stream(net.minecraft.world.item.DyeColor.values())
					.mapToInt(c -> c.getTextureDiffuseColor() & 0xFFFFFF)).toArray();

	/** Server tick each online player joined at (in memory: the 2-minute fallback counts from this login). */
	private static final Map<UUID, Integer> joinedAt = new HashMap<>();

	public static void init() {
		StockingFiller.set(Santa::fillStocking);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			joinedAt.put(player.getUUID(), server.getTickCount());
			SantaData data = SantaData.get(server);
			seen(data, player);
			generate(server, data);
			deliver(data, player, 0);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> joinedAt.remove(handler.getPlayer().getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> joinedAt.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CHECK_TICKS == 0) {
				tick(server);
			}
		});
	}

	private static void tick(MinecraftServer server) {
		SantaData data = SantaData.get(server);
		List<ServerPlayer> online = server.getPlayerList().getPlayers();
		for (ServerPlayer p : online) {
			seen(data, p);
		}
		generate(server, data);
		for (ServerPlayer p : online) {
			deliver(data, p, server.getTickCount() - joinedAt.getOrDefault(p.getUUID(), server.getTickCount()));
		}
	}

	public static void seen(SantaData data, ServerPlayer player) {
		if (data.ledger().markSeen(player.getUUID(), Gifts.name(player), XmasDate.today())) {
			data.setDirty();
		}
	}

	/** In the season, give everyone due their presents. Returns how many presents were wrapped. */
	public static int generate(MinecraftServer server, SantaData data) {
		OptionalInt year = SantaRules.seasonYear(XmasDate.today());
		return year.isPresent() ? generate(server, data, year.getAsInt()) : 0;
	}

	public static int generate(MinecraftServer server, SantaData data, int year) {
		int n = 0;
		for (UUID id : data.ledger().due(year)) {
			if (data.ledger().generate(id, year)) {
				for (ItemStack gift : wrap(server, data, id, data.ledger().name(id), SantaRules.christmasDay(year))) {
					data.addPending(new SantaData.Pending(id, year, gift));
					n++;
				}
			}
		}
		if (n > 0) {
			Xmas.LOG.info("Santa wrapped {} present(s) for Christmas {}", n, year);
		}
		return n;
	}

	/** A player's three presents, wrapped: To: them, From: Santa (blank "from"), openable from {@code unlockDay} (0 = now). */
	private static List<ItemStack> wrap(MinecraftServer server, SantaData data, UUID id, String name, long unlockDay) {
		ServerLevel level = server.overworld();
		RandomSource r = level.getRandom();
		GiftLabel label = new GiftLabel(name, Optional.of(id), "", Optional.empty(), unlockDay, false);
		List<ItemStack> presents = new ArrayList<>();
		for (PresentSize size : new PresentSize[] {PresentSize.LARGE, PresentSize.MEDIUM, PresentSize.SMALL}) {
			List<ItemStack> items = roll(level, GIFT_TABLES.get(size), null, Vec3.ZERO);
			if (size == PresentSize.LARGE) {
				Wishes.pick(data.wishes(id), level, r).ifPresent(items::add);
			}
			presents.add(Gifts.makePresent(size, PAPER[r.nextInt(PAPER.length)], label, items));
		}
		return presents;
	}

	private static List<ItemStack> roll(ServerLevel level, ResourceKey<LootTable> table, @Nullable ServerPlayer player, Vec3 at) {
		LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, at)
				.withOptionalParameter(LootContextParams.THIS_ENTITY, player)
				.create(LootContextParamSets.CHEST);
		return new ArrayList<>(level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(params));
	}

	/**
	 * Hand over this player's waiting gifts: under the nearest Christmas tree in range, else (after
	 * {@link #INVENTORY_AFTER_TICKS} online) into their inventory. Returns how many were delivered.
	 */
	public static int deliver(SantaData data, ServerPlayer player, int ticksOnline) {
		List<SantaData.Pending> mine = data.pendingFor(player.getUUID());
		if (mine.isEmpty()) {
			return 0;
		}
		ServerLevel level = player.level();
		int under = 0, carried = 0;
		BlockPos foot = nearestTree(level, player.blockPosition(), TREE_RANGE);
		for (SantaData.Pending p : mine) {
			if (foot != null && placeUnderTree(level, foot, p.gift()) != null) {
				data.claimed(p);
				under++;
			} else if (ticksOnline >= INVENTORY_AFTER_TICKS) {
				handOver(player, p.gift());
				data.claimed(p);
				carried++;
			}
		}
		tell(player, under, carried);
		if (under > 0) {
			enjoyTreats(level, foot, player);
		}
		return under + carried;
	}

	private static void tell(ServerPlayer player, int underTree, int carried) {
		if (underTree > 0) {
			player.sendSystemMessage(Component.translatable("message.xmas.santa_tree").withStyle(ChatFormatting.GOLD));
		}
		if (carried > 0) {
			player.sendSystemMessage(Component.translatable("message.xmas.santa_inventory").withStyle(ChatFormatting.GOLD));
		}
	}

	/**
	 * While he's at the tree, Santa has the hot chocolate and cookies left out within {@link #TREATS_RANGE} of it, and his
	 * reindeer the carrots (owner, 2026-12-24). The player whose presents he brought gets his thanks.
	 */
	private static void enjoyTreats(ServerLevel level, BlockPos foot, ServerPlayer player) {
		TreatsBlockEntity.Enjoyed had = TreatsBlockEntity.Enjoyed.NOTHING;
		for (int x = (foot.getX() - TREATS_RANGE) >> 4; x <= (foot.getX() + TREATS_RANGE) >> 4; x++) {
			for (int z = (foot.getZ() - TREATS_RANGE) >> 4; z <= (foot.getZ() + TREATS_RANGE) >> 4; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
					if (be instanceof TreatsBlockEntity treats && be.getBlockPos().distSqr(foot) <= TREATS_RANGE * TREATS_RANGE) {
						had = had.and(treats.enjoy());
					}
				}
			}
		}
		if (had.drink() || had.food()) {
			player.sendSystemMessage(Component.translatable("message.xmas.treats_" + (!had.food() ? "drink" : had.drink() ? "both" : "food")).withStyle(ChatFormatting.GOLD));
		}
		if (had.carrots()) {
			player.sendSystemMessage(Component.translatable("message.xmas.treats_carrots").withStyle(ChatFormatting.GOLD));
		}
	}

	private static void handOver(ServerPlayer player, ItemStack gift) {
		player.getInventory().placeItemBackInInventory(gift.copy(), Prediction.SERVER_ONLY);
		player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.6f);
	}

	/** What {@link #testVisit} did: how many presents went under a tree and into the inventory, and stockings filled. */
	public record TestVisit(int underTree, int carried, int stockings) {}

	/**
	 * A pretend visit for op testing, on any date and as often as you like: three presents (openable straight away) under
	 * the nearest tree, or into the inventory at once if there's no tree or no room, and the player's stockings in range
	 * filled. Nothing is written to the ledger, so the player still gets their real gifts and stocking at Christmas.
	 */
	public static TestVisit testVisit(ServerPlayer player) {
		TestVisit presents = leavePresents(player);
		ServerLevel level = player.level();
		List<GiftBlockEntity> stockings = stockingsOf(level, player);
		for (GiftBlockEntity s : stockings) {
			fill(level, s.getBlockPos(), s, player);
		}
		return new TestVisit(presents.underTree(), presents.carried(), stockings.size());
	}

	/** Just the presents of a {@link #testVisit}: no stockings. */
	public static TestVisit leavePresents(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos foot = nearestTree(level, player.blockPosition(), TREE_RANGE);
		int under = 0, carried = 0;
		for (ItemStack gift : wrap(level.getServer(), SantaData.get(level.getServer()), player.getUUID(), Gifts.name(player), 0L)) {
			if (foot != null && placeUnderTree(level, foot, gift) != null) {
				under++;
			} else {
				handOver(player, gift);
				carried++;
			}
		}
		tell(player, under, carried);
		if (under > 0) {
			enjoyTreats(level, foot, player);
		}
		return new TestVisit(under, carried, 0);
	}

	/** The stockings named for this player within {@link #TREE_RANGE}, in loaded chunks. */
	private static List<GiftBlockEntity> stockingsOf(ServerLevel level, ServerPlayer player) {
		List<GiftBlockEntity> found = new ArrayList<>();
		BlockPos from = player.blockPosition();
		int c = (TREE_RANGE >> 4) + 1;
		for (int x = (from.getX() >> 4) - c; x <= (from.getX() >> 4) + c; x++) {
			for (int z = (from.getZ() >> 4) - c; z <= (from.getZ() >> 4) + c; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof GiftBlockEntity g && be.getBlockState().is(ModBlocks.STOCKING) && g.label() != null
							&& be.getBlockPos().distSqr(from) <= TREE_RANGE * TREE_RANGE
							&& g.label().toId().map(player.getUUID()::equals)
									.orElseGet(() -> g.label().toName().equalsIgnoreCase(Gifts.name(player)))) {
						found.add(g);
					}
				}
			}
		}
		return found;
	}

	/** The foot of the nearest Christmas tree within {@code range}: its pot, or its lowest block if it stands on the floor. */
	public static @Nullable BlockPos nearestTree(ServerLevel level, BlockPos from, int range) {
		BlockPos best = null;
		double bestD = (double) range * range;
		int c = (range >> 4) + 1;
		int cx = from.getX() >> 4, cz = from.getZ() >> 4;
		for (int x = cx - c; x <= cx + c; x++) {
			for (int z = cz - c; z <= cz + c; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					boolean small = be instanceof dev.xmas.block.entity.ChristmasTreeBlockEntity;
					if (small || (be instanceof RadiataRootBlockEntity root && root.frozen())) { // or an older full-size potted tree
						BlockPos below = be.getBlockPos().below();
						boolean pot = level.getBlockState(below).is(ModBlocks.TREE_POT);
						if (!pot && !small) {
							continue;
						}
						BlockPos foot = pot ? below : be.getBlockPos();
						double d = foot.distSqr(from);
						if (d <= bestD) {
							best = foot;
							bestD = d;
						}
					}
				}
			}
		}
		return best;
	}

	/** Place the present on free ground round its foot (nearest ring first). Returns where, or null if no room. */
	public static @Nullable BlockPos placeUnderTree(ServerLevel level, BlockPos foot, ItemStack gift) {
		if (!(gift.getItem() instanceof BlockItem item)) {
			return null;
		}
		for (int ring = 1; ring <= 3; ring++) {
			List<BlockPos> spots = new ArrayList<>();
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) {
						for (int dy : new int[] {0, -1, 1}) {
							spots.add(foot.offset(dx, dy, dz));
						}
					}
				}
			}
			Collections.shuffle(spots, new java.util.Random(level.getRandom().nextLong()));
			for (BlockPos at : spots) {
				if (freeGround(level, at)) {
					return place(level, at, item.getBlock(), gift) ? at : null;
				}
			}
		}
		return null;
	}

	private static boolean freeGround(ServerLevel level, BlockPos at) {
		BlockState here = level.getBlockState(at);
		BlockPos below = at.below();
		return here.canBeReplaced() && here.getFluidState().isEmpty() && !here.is(ModBlocks.LIGHTS)
				&& level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	private static boolean place(ServerLevel level, BlockPos at, Block block, ItemStack gift) {
		if (!level.setBlock(at, block.defaultBlockState(), Block.UPDATE_ALL)) {
			return false;
		}
		if (level.getBlockEntity(at) instanceof GiftBlockEntity be) {
			be.applyComponentsFromItemStack(gift);
			be.setChanged();
			level.sendBlockUpdated(at, be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
		}
		level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.2f);
		level.sendParticles(ParticleTypes.SNOWFLAKE, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.02);
		return true;
	}

	/**
	 * The real {@link StockingFiller}: in the season, a stocking named for a player who was in the window gets a few
	 * small things from {@code xmas:stocking}, once per player per year (however many stockings they hang).
	 */
	public static void fillStocking(ServerLevel level, BlockPos pos, GiftBlockEntity stocking) {
		GiftLabel l = stocking.label();
		LocalDate today = XmasDate.today();
		OptionalInt year = SantaRules.seasonYear(today);
		if (l == null || year.isEmpty()) {
			return;
		}
		SantaData data = SantaData.get(level.getServer());
		Optional<UUID> owner = l.toId().isPresent() ? l.toId() : data.ledger().byName(l.toName());
		if (owner.isEmpty() || !data.ledger().fillStocking(owner.get(), year.getAsInt())) {
			return;
		}
		data.setDirty();
		fill(level, pos, stocking, level.getServer().getPlayerList().getPlayer(owner.get()));
	}

	/** Roll the stocking table into this stocking, with a chime and snowflakes. */
	private static void fill(ServerLevel level, BlockPos pos, GiftBlockEntity stocking, @Nullable ServerPlayer online) {
		for (ItemStack s : roll(level, STOCKING_TABLE, online, Vec3.atCenterOf(pos))) {
			stocking.insert(s); // what doesn't fit is left out
		}
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.5f);
		level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.4, 0.3, 0.02);
	}
}
