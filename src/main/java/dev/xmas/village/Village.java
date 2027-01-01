// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import dev.xmas.frostheim.Frostheim;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * Santa's village (FROSTHEIM.md): the only one, somewhere in Frostheim. It's one fixed design, a file for each chunk
 * ({@link VillageTile}); only its place and the way it faces change from world to world. It's wider than the game's own
 * structures can be, so {@link dev.xmas.mixin.ChunkGeneratorMixin} puts it down in place of the chunks' usual scenery.
 */
public final class Village {
	private Village() {}

	/** Tiles each way from the middle one, as in tools/build_village.py. */
	public static final int TILES = 15;
	/** Proposed: a real journey on foot, in blocks from the middle of the world. */
	private static final int NEAREST = 600, FURTHEST = 1200;
	/** Places to look at, and how far apart to test the ground there. */
	private static final int TRIES = 32, STEP = 32, REACH = 192;
	private static final ResourceKey<Biome> ICE_FIELDS = ResourceKey.create(Registries.BIOME, Xmas.id("ice_fields"));
	private static final ResourceKey<PlacedFeature> SNOW = ResourceKey.create(Registries.PLACED_FEATURE, Identifier.withDefaultNamespace("freeze_top_layer"));
	/** Streets and walls, where snow doesn't settle: the elves keep them swept. */
	private static final TagKey<Block> SWEPT = TagKey.create(Registries.BLOCK, Xmas.id("village_paving"));

	/** What Santa's workshop is built of (owner, 2026-12-31): each new world gets one. As in tools/village_styles.py; the first is in every tile, the others only where they differ. */
	public static final List<String> LOOKS = List.of("cream", "red", "timber");

	/** Where it is: the chunk its middle tile goes in, the height of its streets, how it's turned, and which look it has. */
	public record Site(int x, int z, int y, int turns, String look) {
		static final com.mojang.serialization.MapCodec<Site> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.INT.fieldOf("x").forGetter(Site::x), Codec.INT.fieldOf("z").forGetter(Site::z),
				Codec.INT.fieldOf("y").forGetter(Site::y), Codec.intRange(0, 3).fieldOf("turns").forGetter(Site::turns),
				Codec.STRING.optionalFieldOf("look", LOOKS.getFirst()).forGetter(Site::look)).apply(i, Site::new));
		static final Codec<Site> CODEC = MAP_CODEC.codec();

		public Rotation rotation() {
			return Rotation.values()[turns];
		}

		/** Is this chunk part of it, or this many chunks from it? */
		public boolean covers(int chunkX, int chunkZ, int margin) {
			return Math.abs(chunkX - x) <= TILES + margin && Math.abs(chunkZ - z) <= TILES + margin;
		}

		/** A place on the plan (0,0 is the middle of the square, z towards the gates), in the world. */
		public BlockPos onPlan(int planX, int up, int planZ) {
			int bx = planX - PLAN_X, bz = planZ - PLAN_Z;
			int[] tile = turn(Math.floorDiv(bx, 16) - TILES, Math.floorDiv(bz, 16) - TILES, turns), in = turnIn(Math.floorMod(bx, 16), Math.floorMod(bz, 16), turns);
			return new BlockPos((x + tile[0] << 4) + in[0], y + up, (z + tile[1] << 4) + in[1]);
		}
	}

	/** The corner of the first tile on the plan, as in tools/build_village.py. */
	private static final int PLAN_X = -248, PLAN_Z = -260;

	/** A tile's place, turned clockwise about the middle tile. */
	static int[] turn(int i, int j, int turns) {
		return switch (turns & 3) {
			case 1 -> new int[] {-j, i};
			case 2 -> new int[] {-i, -j};
			case 3 -> new int[] {j, -i};
			default -> new int[] {i, j};
		};
	}

	/** A block's place in its tile, turned clockwise. */
	static int[] turnIn(int x, int z, int turns) {
		return switch (turns & 3) {
			case 1 -> new int[] {15 - z, x};
			case 2 -> new int[] {15 - x, 15 - z};
			case 3 -> new int[] {z, 15 - x};
			default -> new int[] {x, z};
		};
	}

	/** Kept with the world: once chosen it must never move, even if a later version would choose otherwise. */
	private static final class Kept extends SavedData {
		static final SavedDataType<Kept> TYPE = new SavedDataType<>(Xmas.id("village"), Kept::new, RecordCodecBuilder.create(i -> i.group(
				Site.MAP_CODEC.forGetter(k -> k.site), Site.CODEC.listOf().optionalFieldOf("others", List.of()).forGetter(k -> k.others)).apply(i, Kept::new)), null);
		@Nullable Site site;
		/** Normally none. The owner's inspection worlds have one of each look, side by side. */
		List<Site> others = List.of();

		Kept() {}

		Kept(Site site, List<Site> others) {
			this.site = site;
			this.others = others;
		}
	}

	/** For the worker threads that make chunks, which mustn't touch saved data. */
	private static final Map<ServerLevel, List<Site>> SITES = java.util.Collections.synchronizedMap(new WeakHashMap<>());

	public static void init() {
		ServerLevelEvents.LOAD.register((server, level) -> {
			if (level.dimension() == Frostheim.LEVEL) SITES.put(level, choose(level));
		});
		ServerLevelEvents.UNLOAD.register((server, level) -> SITES.remove(level));
	}

	public static @Nullable Site site(ServerLevel level) {
		List<Site> all = sites(level);
		return all.isEmpty() ? null : all.getFirst();
	}

	static List<Site> sites(ServerLevel level) {
		return SITES.getOrDefault(level, List.of());
	}

	/** The village this chunk is part of, or this many chunks from. */
	static @Nullable Site site(ServerLevel level, int chunkX, int chunkZ, int margin) {
		for (int near = 0; near <= margin; near++) {
			for (Site site : sites(level)) if (site.covers(chunkX, chunkZ, near)) return site;
		}
		return null;
	}

	private static List<Site> choose(ServerLevel level) {
		Kept kept = level.getDataStorage().computeIfAbsent(Kept.TYPE);
		if (kept.site == null) {
			long start = System.nanoTime();
			kept.site = find(level);
			kept.setDirty();
			Xmas.LOG.info("Found a place for Santa's village in {} ms", (System.nanoTime() - start) / 1_000_000);
		}
		List<Site> all = new ArrayList<>(List.of(kept.site));
		all.addAll(kept.others);
		return all;
	}

	/** The flattest of a few places, on dry land in the ice fields if it can be, where nobody has been yet. */
	private static Site find(ServerLevel level) {
		RandomSource random = RandomSource.create(level.getSeed() ^ 0x5A17A5L);
		int turns = random.nextInt(4);
		String look = LOOKS.get(RandomSource.create(level.getSeed() ^ 0x100C5L).nextInt(LOOKS.size()));
		Site best = null;
		double least = Double.MAX_VALUE;
		for (int i = 0; i < TRIES; i++) {
			double angle = random.nextDouble() * Math.PI * 2, far = NEAREST + random.nextDouble() * (FURTHEST - NEAREST);
			ChunkPos at = ChunkPos.containing(BlockPos.containing(Math.cos(angle) * far, 0, Math.sin(angle) * far));
			double cost = 0;
			for (int dx = -REACH; dx <= REACH; dx += REACH) {
				for (int dz = -REACH; dz <= REACH; dz += REACH) {
					if (!biome(level, at.getMiddleBlockX() + dx, at.getMiddleBlockZ() + dz)) cost += dx == 0 && dz == 0 ? 6 : 1;
				}
			}
			if (cost >= least) continue; // no need to measure it
			List<Integer> heights = new ArrayList<>();
			int wet = 0;
			for (int dx = -REACH; dx <= REACH; dx += STEP) {
				for (int dz = -REACH; dz <= REACH; dz += STEP) {
					int y = level.getChunkSource().getGenerator().getBaseHeight(at.getMiddleBlockX() + dx, at.getMiddleBlockZ() + dz, Heightmap.Types.OCEAN_FLOOR_WG, level,
							level.getChunkSource().randomState()) - 1;
					heights.add(y);
					if (y < level.getSeaLevel()) wet++;
				}
			}
			heights.sort(null);
			int middle = Math.max(heights.get(heights.size() / 2), level.getSeaLevel() + 1);
			cost += heights.stream().mapToInt(y -> Math.abs(y - middle)).average().orElse(0) + 40.0 * wet / heights.size();
			if (cost < least && explored(level, at)) cost += 1000;
			if (cost < least) {
				least = cost;
				best = new Site(at.x(), at.z(), middle, turns, look);
			}
		}
		return best;
	}

	private static boolean biome(ServerLevel level, int x, int z) {
		return level.getUncachedNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(80), QuartPos.fromBlock(z)).is(ICE_FIELDS);
	}

	/** Has any of it been made already, before the village was thought of? Every fourth chunk is enough: nobody sees only one. */
	private static boolean explored(ServerLevel level, ChunkPos at) {
		for (int dx = -TILES; dx <= TILES; dx += 3) {
			for (int dz = -TILES; dz <= TILES; dz += 3) {
				if (level.getChunkSource().chunkMap.read(new ChunkPos(at.x() + dx, at.z() + dz)).join().isPresent()) return true;
			}
		}
		return false;
	}

	/**
	 * Instead of the usual ponds, spikes and trees: the village, then the snow that lies on everything. Chunks next to it
	 * only get the snow, as their trees could lean into the streets. Returns false for any other chunk.
	 */
	public static boolean decorate(WorldGenLevel level, ChunkAccess chunk, ChunkGenerator generator) {
		if (level.getLevel().dimension() != Frostheim.LEVEL) return false;
		ChunkPos pos = chunk.getPos();
		Site site = site(level.getLevel(), pos.x(), pos.z(), 1);
		if (site == null) return false;
		VillageTile.place(level, chunk, site);
		PlacedFeature snow = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).getValue(SNOW);
		BlockPos corner = new BlockPos(pos.getMinBlockX(), level.getMinY(), pos.getMinBlockZ());
		if (snow != null) snow.feature().value().place(level, generator, RandomSource.create(corner.asLong()), corner);
		return true;
	}

	/** Writes it as it stands now into a folder, in the same form as the mod's own files. */
	public static int save(ServerLevel level, java.nio.file.Path folder) throws java.io.IOException {
		return VillageTile.save(level, site(level), folder);
	}

	/** Monsters don't turn up by themselves anywhere in the village or just outside its walls. Animals and the villagers to come may. */
	public static boolean safeFrom(net.minecraft.world.entity.EntityType<?> type, ServerLevel level, BlockPos pos) {
		if (type.getCategory() != net.minecraft.world.entity.MobCategory.MONSTER || level.dimension() != Frostheim.LEVEL) return false;
		return site(level, pos.getX() >> 4, pos.getZ() >> 4, 0) != null;
	}

	/** Is this in the village or just outside its walls? */
	public static boolean covers(ServerLevel level, BlockPos pos) {
		return level.dimension() == Frostheim.LEVEL && site(level, pos.getX() >> 4, pos.getZ() >> 4, 0) != null;
	}

	/** Snow stays off the streets and the tops of the walls. */
	public static boolean swept(net.minecraft.world.level.LevelReader reader, BlockPos pos) {
		if (!(reader instanceof net.minecraft.world.level.ServerLevelAccessor in) || in.getLevel().dimension() != Frostheim.LEVEL) return false;
		return site(in.getLevel(), pos.getX() >> 4, pos.getZ() >> 4, 0) != null && reader.getBlockState(pos.below()).is(SWEPT);
	}
}
