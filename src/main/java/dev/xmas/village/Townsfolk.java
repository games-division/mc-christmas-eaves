// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.door.GrandDoorBlock;
import dev.xmas.door.GrandDoorBlockEntity;
import dev.xmas.frostheim.Frostheim;
import dev.xmas.gift.XmasDate;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModEntities;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Who lives in Santa's village: Santa, Mrs Claus and the elves, with their homes, their work, their day and every way they
 * walk, from data/xmas/village_folk.nbt (made by tools/village_folk.py from the finished design).
 *
 * <p>They aren't saved with the world. Whoever ought to be near a player is there, wherever the time of day has them, and is
 * taken away again once nobody is near. So none can be lost, doubled or stuck, and a village nobody visits costs nothing.
 */
public final class Townsfolk {
	private Townsfolk() {}

	/** How near a player must be for them to be there, and how far before they're taken away. An elf can't be seen beyond about 50 blocks. */
	static final int NEAR = 72, FAR = 96;
	/** Those from outside come and go by the gates, at the far end from the square, so they're kept for longer. */
	private static final int GATES = 230;
	/** Late by no more than this, and visitors still walk in; any later and they're about already. */
	private static final int SET_OUT = 600;
	private static final int EVERY = 10;
	public static final int DAY = 24_000;

	/** Somewhere to do something, on the plan. {@code on} is the seat or the head of the bed, and {@code round} the maypole they dance round. */
	record Place(BlockPos at, int yaw, Doing doing, int least, int most, @Nullable BlockPos on, @Nullable BlockPos round) {}

	/** From this time of day on, they go round these places. */
	record Shift(int at, int[] places) {}

	/** {@code trades} is whose stock they sell from ({@link Trades}), or empty. */
	record Resident(String kind, String job, String name, String tool, String trades, boolean christmas, List<Place> places, List<Shift> day, Map<Integer, int[]> ways) {
		/** The part of the day it is for them. */
		int shift(long time) {
			int t = Math.floorMod(time, DAY), now = day.size() - 1;
			for (int i = 0; i < day.size(); i++) if (day.get(i).at <= t) now = i;
			return now;
		}

		/** Where to begin, if they're to turn up now: -1 for nowhere, as they've gone home for the night. */
		int start(long time) {
			int now = shift(time), first = day.get(now).places[0];
			if (places.get(first).doing == Doing.AWAY) return -1;
			int before = day.get(Math.floorMod(now - 1, day.size())).places[0];
			// Only just setting out, so they come in at the gates.
			return places.get(before).doing == Doing.AWAY && Math.floorMod(time - day.get(now).at, DAY) < SET_OUT ? before : first;
		}

		/** The corners of the way between two of their places (x, y, z, x, y, z…), or null if it isn't one they ever take. */
		int @Nullable [] way(int from, int to) {
			return ways.get(from * 256 + to);
		}
	}

	private static final Map<String, List<Resident>> ALL = new java.util.concurrent.ConcurrentHashMap<>();

	/** Who lives in Santa's village. */
	static List<Resident> all() {
		return all(Village.LOOKS.getFirst());
	}

	/** Who lives in a village that looks like this: the same people in all of Santa's, and others in each of the small ones. */
	static List<Resident> all(String look) {
		return ALL.computeIfAbsent(Hamlets.is(look) ? look + "_folk" : "village_folk", Townsfolk::load);
	}

	private static List<Resident> load(String file) {
		try (InputStream in = Townsfolk.class.getResourceAsStream("/data/xmas/" + file + ".nbt")) {
			if (in == null) return List.of();
			List<Resident> out = new ArrayList<>();
			ListTag folk = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()).getListOrEmpty("folk");
			for (int i = 0; i < folk.size(); i++) {
				CompoundTag tag = folk.getCompoundOrEmpty(i);
				List<Place> places = new ArrayList<>();
				ListTag list = tag.getListOrEmpty("places");
				for (int n = 0; n < list.size(); n++) {
					CompoundTag p = list.getCompoundOrEmpty(n);
					places.add(new Place(new BlockPos(p.getIntOr("x", 0), p.getIntOr("y", 0), p.getIntOr("z", 0)), p.getIntOr("yaw", 0), Doing.of(p.getStringOr("do", "look")),
							p.getIntOr("least", 20) * 20, p.getIntOr("most", 60) * 20, at(p, "on"), at(p, "round")));
				}
				List<Shift> day = new ArrayList<>();
				list = tag.getListOrEmpty("day");
				for (int n = 0; n < list.size(); n++) day.add(new Shift(list.getCompoundOrEmpty(n).getIntOr("at", 0), ints(list.getCompoundOrEmpty(n).getListOrEmpty("places"))));
				Map<Integer, int[]> ways = new HashMap<>();
				list = tag.getListOrEmpty("ways");
				for (int n = 0; n < list.size(); n++) {
					CompoundTag w = list.getCompoundOrEmpty(n);
					ways.put(w.getIntOr("from", 0) * 256 + w.getIntOr("to", 0), ints(w.getListOrEmpty("by")));
				}
				out.add(new Resident(tag.getStringOr("kind", "elf"), tag.getStringOr("job", ""), tag.getStringOr("name", ""), tag.getStringOr("tool", ""), tag.getStringOr("trades", ""), tag.getBooleanOr("christmas", false), places, day, ways));
			}
			return List.copyOf(out);
		} catch (IOException e) {
			throw new IllegalStateException("Can't read who lives in " + file, e);
		}
	}

	private static @Nullable BlockPos at(CompoundTag place, String key) {
		int[] at = ints(place.getListOrEmpty(key));
		return at.length == 3 ? new BlockPos(at[0], at[1], at[2]) : null;
	}

	private static int[] ints(ListTag list) {
		int[] out = new int[list.size()];
		for (int i = 0; i < out.length; i++) out[i] = list.getIntOr(i, 0);
		return out;
	}

	/** Who's about now, by which village it is and their number in it. */
	private static final Map<Long, Townsperson> ABOUT = new HashMap<>();

	static long person(int village, int number) {
		return (long) village << 16 | number;
	}

	public static void init() {
		SantasLists.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.getLevel(Frostheim.LEVEL);
			if (level != null && server.getTickCount() % EVERY == 0) look(level);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ABOUT.clear();
			OPENED.clear();
			Stable.clear();
			SantasLists.clear();
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((who, source) -> {
			ServerLevel level = who instanceof ServerPlayer p ? p.level().getServer().getLevel(Frostheim.LEVEL) : null;
			if (level != null) grudges(level).forgive(who.getUUID());
		});
		// Else they'd take the big doors for walls when they're after someone.
		LandPathTypeRegistry.registerDynamic(ModBlocks.ARCHED_DOOR, (state, level, pos, neighbour) ->
				neighbour ? null : level.getBlockEntity(pos) instanceof GrandDoorBlockEntity door && door.open() ? PathType.BLOCKED : PathType.DOOR_WOOD_CLOSED);
	}

	// ------------------------------------------------------------------ what they won't stand for

	/** How far off they'll see who they're after, and how far off their eyes show it. */
	static final int CHASE = 48;
	private static final int GLARE = 128;

	static Grudges grudges(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(Grudges.TYPE);
	}

	/** Somebody's hurt one of them. Hurt one and you've hurt them all. */
	static void wronged(ServerLevel level, Townsperson by, ServerPlayer player) {
		Village.Site site = by.site() != null ? by.site() : Village.site(level, by.getBlockX() >> 4, by.getBlockZ() >> 4, 0);
		wronged(level, Village.number(level, site), player);
	}

	static void wronged(ServerLevel level, int village, ServerPlayer player) {
		if (village < 0 || !grudges(level).wrong(village, player.getUUID(), level.getGameTime())) return;
		player.sendOverlayMessage(Component.translatable("xmas.folk.turned"));
		level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 2, 0.6F);
	}

	/** Whoever their village is angry with, or they're after themselves because of {@link SantasLists}, if they're this near to one of its people and can be fought. */
	private static @Nullable ServerPlayer culprit(ServerLevel level, Townsperson one, int far) {
		int village = Village.number(level, one.site());
		ServerPlayer nearest = null;
		for (ServerPlayer p : level.players()) {
			if (p.isCreative() || !one.canAttack(p) || one.distanceToSqr(p) > (double) far * far 
					|| !grudges(level).angry(village, p.getUUID(), level.getGameTime()) && !SantasLists.after(level, village, one, p)) continue;
			if (nearest == null || one.distanceToSqr(p) < one.distanceToSqr(nearest)) nearest = p;
		}
		return nearest;
	}

	/** Who one of them should go for, if anyone: nobody's chased far beyond the walls. */
	static @Nullable ServerPlayer target(ServerLevel level, Townsperson one) {
		ServerPlayer p = culprit(level, one, CHASE);
		return p != null && Village.site(level, p.getBlockX() >> 4, p.getBlockZ() >> 4, 2) == one.site() ? p : null;
	}

	/** Santa himself, if he's about. */
	static @Nullable Townsperson santa(int village) {
		for (Map.Entry<Long, Townsperson> e : ABOUT.entrySet()) {
			if (e.getKey() >> 16 == village && e.getValue().getType() == ModEntities.SANTA && !e.getValue().isRemoved()) return e.getValue();
		}
		return null;
	}

	static boolean glares(ServerLevel level, Townsperson one) {
		return culprit(level, one, GLARE) != null;
	}

	/** One of them has been killed. Another day, and they're back. */
	static void died(ServerLevel level, Townsperson who) {
		ABOUT.forEach((person, it) -> {
			if (it == who) grudges(level).died(person, level.getGameTime(), level.getDefaultClockTime());
		});
	}

	/** Doors (or the hinges of the big ones) that they've opened, to be shut again. */
	private static final Set<BlockPos> OPENED = new HashSet<>();

	static void opened(BlockPos door) {
		OPENED.add(door.immutable());
	}

	/** Shuts each door behind them, once nobody's in it or on the way to it. */
	private static void shut(ServerLevel level) {
		OPENED.removeIf(pos -> {
			if (!level.isPositionEntityTicking(pos)) return false;
			BlockState state = level.getBlockState(pos);
			boolean big = state.getBlock() instanceof GrandDoorBlock;
			if (!big && !(state.getBlock() instanceof DoorBlock)) return true;
			double close = big ? 3.2 : 0.2, coming = big ? 4.5 : 1.8;
			for (LivingEntity who : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(coming, 1, coming))) {
				if (who instanceof Townsperson t && t.walking() || who instanceof ServerPlayer || who.getBoundingBox().intersects(new AABB(pos).inflate(close, 1, close))) return false;
			}
			if (state.getBlock() instanceof DoorBlock door) door.setOpen(null, level, state, pos, false);
			else ((GrandDoorBlock) state.getBlock()).swing(level, pos, false);
			return true;
		});
	}

	/** Every other afternoon, the apprentices give up skating for a snowball fight. When, or -1 for not today. */
	static int snowballs(long day) {
		return Math.floorMod(day, 2) == 0 ? 8_500 + (int) Math.floorMod(day * 7919, 2_000L) : -1;
	}

	private static void apprentices(ServerLevel level) {
		long time = level.getDefaultClockTime();
		int start = snowballs(Math.floorDiv(time, (long) DAY)), now = (int) Math.floorMod(time, (long) DAY);
		if (start < 0 || now < start || now >= start + EVERY) return;
		for (Townsperson who : ABOUT.values()) {
			if (who.resident().job.equals("apprentice") && !who.playing()) who.play(null, Townsperson.PLAY * 2);
		}
	}

	private static void look(ServerLevel level) {
		shut(level);
		ABOUT.values().removeIf(who -> {
			if (who.isRemoved()) return true;
			boolean gone = !level.isPositionEntityTicking(who.blockPosition()) || !anyone(level, who.blockPosition(), visits(who.resident()) ? GATES : FAR)
					|| away(who.resident()) && !anyone(level, who.blockPosition(), 40) || who.goneHome();
			if (gone) who.discard();
			return gone;
		});
		apprentices(level);
		SantasLists.look(level);
		Stable.look(level, delivering(XmasDate.today(), java.time.LocalTime.now().getHour()));
		if (level.players().isEmpty()) return;
		List<Village.Site> sites = new ArrayList<>(Village.sites(level));
		sites.addAll(Hamlets.ELVES.near(level));
		for (Village.Site site : sites) {
			if (!anyone(level, site.onPlan(0, 0, 0), site.tiles() * 16 * 2)) continue;
			int village = Village.number(level, site);
			List<Resident> folk = all(site.look());
			for (int i = 0; i < folk.size(); i++) {
				Resident r = folk.get(i);
				long person = person(village, i);
				if (ABOUT.containsKey(person) || away(r) || grudges(level).dead(person, level.getGameTime())) continue;
				int place = r.start(time(level, i));
				if (place < 0) continue;
				BlockPos at = on(site, r.places.get(place).at);
				if (!anyone(level, at, r.places.get(place).doing == Doing.AWAY ? GATES : NEAR) || !level.isPositionEntityTicking(at)) continue;
				if (site.hamlet() && !housed(level, site, r)) continue;
				EntityType<Townsperson> type = switch (r.kind) {
					case "santa" -> ModEntities.SANTA;
					case "mrs_claus" -> ModEntities.MRS_CLAUS;
					default -> ModEntities.ELF;
				};
				Townsperson who = type.create(level, EntitySpawnReason.STRUCTURE);
				if (who == null) continue;
				who.settle(r, i, site, place);
				if (level.addFreshEntity(who)) ABOUT.put(person, who);
			}
		}
	}

	private static BlockPos on(Village.Site site, BlockPos plan) {
		return site.onPlan(plan.getX(), plan.getY(), plan.getZ());
	}

	/** Is their bed there? Not if that land was made before the mod had small villages, or somebody's pulled the house down. */
	private static boolean housed(ServerLevel level, Village.Site site, Resident r) {
		for (Place p : r.places) {
			if (p.doing != Doing.SLEEP || p.on == null) continue;
			BlockPos bed = on(site, p.on);
			return level.isLoaded(bed) && level.getBlockState(bed).getBlock() instanceof net.minecraft.world.level.block.BedBlock;
		}
		return false;
	}

	/** The time of day for one of them: they don't all get up on the same tick. */
	static long time(ServerLevel level, int number) {
		return level.getDefaultClockTime() - Math.floorMod(number * 7919, 500);
	}

	static boolean anyone(ServerLevel level, BlockPos at, int far) {
		for (ServerPlayer p : level.players()) if (near(p, at, far)) return true;
		return false;
	}

	private static boolean near(ServerPlayer p, BlockPos at, int far) {
		double x = p.getX() - at.getX(), z = p.getZ() - at.getZ();
		return x * x + z * z < (double) far * far;
	}

	private static boolean visits(Resident r) {
		return r.job.equals("visitor");
	}

	/** The village is at its busiest from the first of December to Twelfth Night. */
	static boolean christmas(LocalDate day) {
		return day.getMonth() == Month.DECEMBER || day.getMonth() == Month.JANUARY && day.getDayOfMonth() <= 6;
	}

	/** Santa has somewhere to be, from dark on Christmas Eve until Boxing Day. */
	private static boolean away(Resident r) {
		return r.christmas && !christmas(XmasDate.today()) || r.kind.equals("santa") && delivering(XmasDate.today(), java.time.LocalTime.now().getHour());
	}

	static boolean delivering(LocalDate day, int hour) {
		return day.getMonth() == Month.DECEMBER && (day.getDayOfMonth() == 24 && hour >= 18 || day.getDayOfMonth() == 25);
	}
}
