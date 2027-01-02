// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.Xmas;
import dev.xmas.frostheim.Frostheim;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Small elf villages, here and there all over Frostheim (owner): an elf there will point you roughly the way to Santa's. Built
 * and lived in just as Santa's village is ({@link VillageTile}, {@link Townsfolk}), from designs made by tools/build_hamlet.py.
 *
 * <p>Frostheim is divided into squares, and each has one or none: worked out from the world's seed whenever it's asked for, so
 * there's nothing to save, and any thread that makes chunks gets the same answer.
 */
public final class Hamlets {
	/** Tiles each way from the middle one, as in tools/build_hamlet.py and tools/build_giants.py; and a castle's, as in tools/build_castle.py. */
	static final int TILES = 4, CASTLE_TILES = 5;
	/** Clear of Santa's village, and of each other, by this many chunks. */
	private static final int APART = 6;
	/** Small elf villages (owner). The bottom of their numbers is far above any of Santa's villages'. Proposed: how common and how level. */
	public static final Hamlets ELVES = new Hamlets("hamlet", 3, 34, 8, 6, 3.5, 12, 0xE1FE1FL, 1 << 30, 15, null, "ice_fields", "tundra", "snowy_pine_forest");
	/** Frost Giants' villages, in the snowy pine forest (owner). The forest's hillier, so there's more digging out. */
	public static final Hamlets GIANTS = new Hamlets("giants", 2, 40, 10, 14, 6, 22, 0x61A27L, 1 << 29, 14, ELVES, "snowy_pine_forest");
	/** Frozen castles, stepped up the side of an ice mountain (owner: where they go was mine to propose). Never on the flat. */
	public static final Hamlets CASTLES = new Hamlets("castle", 2, 48, 9, 24, 9, 34, 0xCA571EL, 1 << 28, 13, GIANTS, "ice_mountains");
	static final List<Hamlets> KINDS = List.of(ELVES, GIANTS, CASTLES);

	final List<String> looks;
	final int tiles;
	/** How big the squares are, in chunks, how many in ten have somewhere level looked for, and how many places are tried in each. */
	private final int spacing, inTen, tries;
	/** How uneven the ground may be there, in blocks up or down on average and at most. */
	private final double uneven;
	private final int steep;
	private final long salt;
	private final int numbers, bits;
	/** Those that were there first. */
	private final @Nullable Hamlets before;
	private final Set<ResourceKey<Biome>> biomes = new java.util.HashSet<>();
	private final Map<ServerLevel, Map<Long, Optional<Village.Site>>> found = Collections.synchronizedMap(new WeakHashMap<>());

	private Hamlets(String name, int looks, int spacing, int inTen, int tries, double uneven, int steep, long salt, int numbers, int bits, @Nullable Hamlets before, String... biomes) {
		this.looks = java.util.stream.IntStream.rangeClosed(1, looks).mapToObj(i -> name + "_" + i).toList();
		this.tiles = name.equals("castle") ? CASTLE_TILES : TILES;
		this.spacing = spacing;
		this.inTen = inTen;
		this.tries = tries;
		this.uneven = uneven;
		this.steep = steep;
		this.salt = salt;
		this.numbers = numbers;
		this.bits = bits;
		this.before = before;
		for (String b : biomes) this.biomes.add(ResourceKey.create(Registries.BIOME, Xmas.id(b)));
	}

	static boolean is(String look) {
		return KINDS.stream().anyMatch(k -> k.looks.contains(look));
	}

	static Hamlets of(Village.Site site) {
		for (Hamlets kind : KINDS) if (kind.looks.contains(site.look())) return kind;
		throw new IllegalArgumentException(site.look());
	}

	static void forget(ServerLevel level) {
		KINDS.forEach(k -> k.found.remove(level));
	}

	/** Any kind's. */
	static Village.@Nullable Site any(ServerLevel level, int chunkX, int chunkZ, int margin) {
		for (Hamlets kind : KINDS) {
			Village.Site site = kind.at(level, chunkX, chunkZ, margin);
			if (site != null) return site;
		}
		return null;
	}

	/** The one in this square, if it has one. */
	Village.@Nullable Site in(ServerLevel level, int squareX, int squareZ) {
		if (level.dimension() != Frostheim.LEVEL) return null;
		Map<Long, Optional<Village.Site>> squares = found.computeIfAbsent(level, l -> new ConcurrentHashMap<>());
		long key = ChunkPos.pack(squareX, squareZ);
		Optional<Village.Site> site = squares.get(key);
		if (site == null) { // two threads may both work it out: they'd come to the same answer, but must share one
			Optional<Village.Site> mine = Optional.ofNullable(find(level, squareX, squareZ));
			site = squares.putIfAbsent(key, mine);
			if (site == null) site = mine;
		}
		return site.orElse(null);
	}

	private Village.@Nullable Site find(ServerLevel level, int squareX, int squareZ) {
		RandomSource random = RandomSource.create(level.getSeed() ^ squareX * 341873128712L ^ squareZ * 132897987541L ^ salt);
		random.nextInt(); // the first ones of seeds this close are alike
		if (random.nextInt(10) >= inTen) return null;
		int turns = random.nextInt(4);
		String look = looks.get(random.nextInt(looks.size()));
		for (int i = 0; i < tries; i++) {
			int x = squareX * spacing + tiles + 1 + random.nextInt(spacing - 2 * tiles - 2), z = squareZ * spacing + tiles + 1 + random.nextInt(spacing - 2 * tiles - 2);
			if (Village.sites(level).stream().anyMatch(s -> s.covers(x, z, tiles + APART))) continue;
			int midX = (x << 4) + 8, midZ = (z << 4) + 8;
			if (!level.getUncachedNoiseBiome(QuartPos.fromBlock(midX), QuartPos.fromBlock(80), QuartPos.fromBlock(midZ)).unwrapKey().filter(biomes::contains).isPresent()) continue;
			if (taken(level, x, z)) continue;
			if (this == CASTLES) {
				Village.Site site = hillside(level, x, z, look);
				if (site != null) return site;
				continue;
			}
			Integer y = level(level, midX, midZ);
			if (y != null) return new Village.Site(x, z, y, turns, look);
		}
		return null;
	}

	private boolean taken(ServerLevel level, int x, int z) {
		for (Hamlets kind = before; kind != null; kind = kind.before) if (kind.at(level, x, z, tiles + 2) != null) return true;
		return false;
	}

	/** How much higher than its front gate a castle's ground is, this far back: as in tools/build_castle.py. */
	static int rises(int planZ) {
		return (int) Math.round(20 * Math.clamp((14 - planZ) / 52.0, 0, 1));
	}

	/** A mountainside that climbs much as a castle does, and which way it has to face for that. */
	private Village.@Nullable Site hillside(ServerLevel level, int x, int z, String look) {
		var chunks = level.getChunkSource();
		int[][] places = new int[25][];
		for (int i = 0; i < 25; i++) {
			int dx = (i % 5 - 2) * 30, dz = (i / 5 - 2) * 30;
			places[i] = new int[] {dx, dz, chunks.getGenerator().getBaseHeight((x << 4) + 8 + dx, (z << 4) + 8 + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState()) - 1};
			if (places[i][2] < level.getSeaLevel()) return null;
		}
		Village.Site best = null;
		double least = uneven;
		for (int turns = 0; turns < 4; turns++) {
			List<Integer> bases = new ArrayList<>();
			for (int[] p : places) bases.add(p[2] - rises(Village.turn(p[0], p[1], -turns)[1]));
			bases.sort(null);
			int base = bases.get(bases.size() / 2);
			if (base > 210 || bases.getLast() - base > steep || base - bases.getFirst() > steep) continue;
			double off = bases.stream().mapToInt(b -> Math.abs(b - base)).average().orElse(99);
			if (off > least) continue;
			least = off;
			best = new Village.Site(x, z, base, turns, look);
		}
		return best;
	}

	/** How high the ground is round here, if it's dry and nearly flat. */
	private @Nullable Integer level(ServerLevel level, int midX, int midZ) {
		var chunks = level.getChunkSource();
		List<Integer> heights = new ArrayList<>();
		for (int dx = -48; dx <= 48; dx += 24) {
			for (int dz = -48; dz <= 48; dz += 24) {
				int y = chunks.getGenerator().getBaseHeight(midX + dx, midZ + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState()) - 1;
				if (y < level.getSeaLevel()) return null;
				heights.add(y);
			}
		}
		heights.sort(null);
		int middle = heights.get(heights.size() / 2);
		if (heights.getLast() - middle > steep || middle - heights.getFirst() > steep) return null;
		return heights.stream().mapToInt(y -> Math.abs(y - middle)).average().orElse(99) <= uneven ? middle : null;
	}

	/** The one this chunk is part of, or this many chunks from. */
	Village.@Nullable Site at(ServerLevel level, int chunkX, int chunkZ, int margin) {
		// They keep a chunk or more inside their squares, so only the nearest squares can reach here.
		for (int x = Math.floorDiv(chunkX - margin, spacing); x <= Math.floorDiv(chunkX + margin, spacing); x++) {
			for (int z = Math.floorDiv(chunkZ - margin, spacing); z <= Math.floorDiv(chunkZ + margin, spacing); z++) {
				Village.Site site = in(level, x, z);
				if (site != null && site.covers(chunkX, chunkZ, margin)) return site;
			}
		}
		return null;
	}

	/** All those with a player in or beside them. */
	Collection<Village.Site> near(ServerLevel level) {
		Set<Village.Site> out = new LinkedHashSet<>();
		for (ServerPlayer p : level.players()) {
			Village.Site site = at(level, p.getBlockX() >> 4, p.getBlockZ() >> 4, tiles);
			if (site != null) out.add(site);
		}
		return out;
	}

	/** The nearest to here, looking this many squares out. */
	public Village.@Nullable Site nearest(ServerLevel level, BlockPos from, int squares) {
		int x = Math.floorDiv(from.getX() >> 4, spacing), z = Math.floorDiv(from.getZ() >> 4, spacing);
		Village.Site best = null;
		for (int dx = -squares; dx <= squares; dx++) {
			for (int dz = -squares; dz <= squares; dz++) {
				Village.Site site = in(level, x + dx, z + dz);
				if (site != null && (best == null || far(site, from) < far(best, from))) best = site;
			}
		}
		return best;
	}

	private static double far(Village.Site site, BlockPos from) {
		return site.onPlan(0, 0, 0).atY(0).distSqr(from.atY(0));
	}

	/** Each one's own number, which it keeps: for what its elves remember and what they've sold. */
	int number(Village.Site site) {
		return numbers | (Math.floorDiv(site.x(), spacing) & (1 << bits) - 1) << bits | Math.floorDiv(site.z(), spacing) & (1 << bits) - 1;
	}
}
