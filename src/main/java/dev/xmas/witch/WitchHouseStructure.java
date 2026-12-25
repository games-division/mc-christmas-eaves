// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** A witch's gingerbread house in the snow (DESIGN 0.26.0): one of a few houses, facing any way, on fairly level dry ground. */
public class WitchHouseStructure extends Structure {
	public static final MapCodec<WitchHouseStructure> CODEC = simpleCodec(WitchHouseStructure::new);
	/** The most the ground may rise or fall under the house. */
	private static final int SLOPE = 5;

	public WitchHouseStructure(StructureSettings settings) {
		super(settings);
	}

	/** Everything about a house that's left to chance. */
	record Plan(Rotation rotation, Identifier house, int colours, int wiggle, boolean kids) {
		static Plan pick(RandomSource random) {
			return new Plan(Rotation.getRandom(random), WitchHousePiece.HOUSES.get(random.nextInt(WitchHousePiece.HOUSES.size())),
					random.nextInt(WitchHousePiece.COLOURS.length), random.nextInt(1024), random.nextFloat() < Captives.CHANCE);
		}
	}

	/** A good place for a house, and the trail that leads to it. */
	record Site(ChunkPos chunk, ChunkPos villageChunk, Plan plan, BlockPos corner, BlockPos middle, Rotation rotation, BlockPos from, BlockPos to) {
		Direction away() {
			return rotation.rotate(Direction.SOUTH);
		}
	}

	/** The most houses one village can have, each off in a different direction: at least this far round from the other. */
	private static final int HOUSES = 2;
	private static final double APART = Math.cos(Math.toRadians(30));
	/** The houses of the villages looked at lately, as each of a village's places and sections of trail asks for them again. */
	private static final Map<ChunkGenerator, Map<Long, List<Site>>> LATELY = new WeakHashMap<>();
	private static final int REMEMBERED = 512;

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (!context.couldValidBiomeExistOnTopOfChunkCenter()) {
			return Optional.empty();
		}
		return houses(context, this).stream().filter(site -> site.chunk.equals(context.chunkPos())).findFirst().map(site -> new GenerationStub(site.middle, pieces -> {
			WitchHousePiece piece = new WitchHousePiece(context.structureTemplateManager(), site.plan.house, site.corner, site.rotation, site.plan.colours, site.plan.kids);
			pieces.addPiece(piece);
			pieces.addPiece(new CrumbTrailPiece(piece.trailStart(), site.away(), site.plan.wiggle));
		}));
	}

	/** The houses of the village in this square of the grid. It has a number of places to try, one structure set for each, and the first good ones get a house. */
	static List<Site> houses(GenerationContext context, Structure house) {
		List<NearVillagePlacement> places = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements().map(set -> set.value())
				.filter(set -> set.structures().stream().anyMatch(entry -> entry.structure().value() == house))
				.map(StructureSet::placement).filter(NearVillagePlacement.class::isInstance).map(NearVillagePlacement.class::cast)
				.sorted(Comparator.comparingInt(NearVillagePlacement::turn)).toList();
		if (places.isEmpty()) {
			return List.of();
		}
		int spacing = places.getFirst().spacing();
		long square = ChunkPos.pack(Math.floorDiv(context.chunkPos().x(), spacing), Math.floorDiv(context.chunkPos().z(), spacing));
		synchronized (LATELY) {
			List<Site> known = LATELY.computeIfAbsent(context.chunkGenerator(), g -> new LinkedHashMap<>()).get(square);
			if (known != null) {
				return known;
			}
		}
		// Not while holding the lock: two threads may both work it out, and get the same.
		List<Site> houses = new ArrayList<>();
		ChunkPos village = Villages.of(context);
		for (int i = 0; village != null && i < places.size() && houses.size() < HOUSES; i++) {
			ChunkPos place = places.get(i).getPotentialStructureChunk(context.seed(), context.chunkPos().x(), context.chunkPos().z());
			if (houses.stream().allMatch(other -> apart(village, other.chunk, place))) {
				site(new GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(), context.climateSampler(),
						context.randomState(), context.structureTemplateManager(), context.seed(), place, context.heightAccessor(), house.biomes()::contains), village)
						.ifPresent(houses::add);
			}
		}
		synchronized (LATELY) {
			Map<Long, List<Site>> lately = LATELY.computeIfAbsent(context.chunkGenerator(), g -> new LinkedHashMap<>());
			if (lately.size() >= REMEMBERED) {
				lately.remove(lately.keySet().iterator().next());
			}
			lately.put(square, List.copyOf(houses));
		}
		return houses;
	}

	/** Whether two places are in different directions from the village. */
	static boolean apart(ChunkPos village, ChunkPos one, ChunkPos other) {
		double ax = one.x() - village.x(), az = one.z() - village.z(), bx = other.x() - village.x(), bz = other.z() - village.z();
		return ax * bx + az * bz <= APART * Math.hypot(ax, az) * Math.hypot(bx, bz);
	}

	private static Optional<Site> site(GenerationContext context, ChunkPos villageChunk) {
		if (!context.couldValidBiomeExistOnTopOfChunkCenter()) {
			return Optional.empty();
		}
		WorldgenRandom random = context.random();
		Plan plan = Plan.pick(random);
		// The door's on the village's side.
		if (Villages.tooNear(context, villageChunk)) {
			return Optional.empty();
		}
		BlockPos village = new BlockPos(villageChunk.getMinBlockX(), 0, villageChunk.getMinBlockZ());
		BlockPos middle = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
		Rotation rotation = facing(village.subtract(middle));
		Identifier house = plan.house;
		int colours = plan.colours;
		// In the middle of the chunk, whichever way it's turned.
		Vec3i size = context.structureTemplateManager().getOrCreate(house).getSize(rotation);
		int minX = context.chunkPos().getMiddleBlockX() - size.getX() / 2, minZ = context.chunkPos().getMiddleBlockZ() - size.getZ() / 2;
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		int[] heights = new int[9];
		for (int i = 0; i < 9; i++) {
			int x = minX + size.getX() * (i % 3) / 2, z = minZ + size.getZ() * (i / 3) / 2;
			int ground = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
			int bed = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
			if (bed < ground) {
				return Optional.empty(); // water
			}
			heights[i] = ground;
			low = Math.min(low, ground);
			high = Math.max(high, ground);
		}
		if (high - low > SLOPE) {
			return Optional.empty();
		}
		java.util.Arrays.sort(heights);
		int floor = Math.max(heights[4], high - 2) + 1;
		// Where the template's own corner has to go for the turned house to fill that box.
		BlockPos wanted = new BlockPos(minX, floor - WitchHousePiece.FLOOR, minZ);
		BoundingBox atOrigin = context.structureTemplateManager().getOrCreate(house).getBoundingBox(WitchHousePiece.settings(rotation, colours), BlockPos.ZERO);
		BlockPos at = wanted.offset(-atOrigin.minX(), 0, -atOrigin.minZ());
		WitchHousePiece piece = new WitchHousePiece(context.structureTemplateManager(), house, at, rotation, colours, plan.kids);
		Direction away = rotation.rotate(Direction.SOUTH);
		BlockPos start = piece.trailStart();
		BlockPos from = start.relative(away, CrumbTrailPiece.LENGTH).relative(away.getClockWise(), CrumbTrailPiece.aside(CrumbTrailPiece.LENGTH, plan.wiggle));
		BlockPos to = VillageTrailPiece.end(middle.atY(start.getY()), village);
		BlockPos on = middle.atY(floor);
		if (!context.isValidBiome(new GenerationStub(on, pieces -> {})) || !VillageTrailPiece.walkable(context, from, away, to, plan.wiggle)
				|| Villages.canSee(context, village, on)) {
			return Optional.empty();
		}
		return Optional.of(new Site(context.chunkPos(), villageChunk, plan, at, on, rotation, from, to));
	}

	/** The way to turn a house for its door to look most nearly this way. */
	static Rotation facing(Vec3i way) {
		Direction front = Math.abs(way.getX()) > Math.abs(way.getZ()) ? (way.getX() > 0 ? Direction.EAST : Direction.WEST)
				: way.getZ() > 0 ? Direction.SOUTH : Direction.NORTH;
		for (Rotation rotation : Rotation.values()) {
			if (rotation.rotate(Direction.SOUTH) == front) {
				return rotation;
			}
		}
		throw new IllegalStateException();
	}

	@Override
	public StructureType<?> type() {
		return WitchHouses.STRUCTURE;
	}
}
