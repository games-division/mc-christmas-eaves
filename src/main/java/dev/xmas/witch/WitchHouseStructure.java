// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import com.mojang.serialization.MapCodec;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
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

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		return tryHere(context).filter(here -> !context.isValidBiome(here) || !triedBefore(context));
	}

	/** Each village has a few places to try, one structure set for each, and only the first good one gets a house. */
	private boolean triedBefore(GenerationContext context) {
		return context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements().map(set -> set.value())
				.filter(set -> set.structures().stream().anyMatch(entry -> entry.structure().value() == this))
				.map(StructureSet::placement).filter(NearVillagePlacement.class::isInstance).map(NearVillagePlacement.class::cast)
				.sorted(Comparator.comparingInt(NearVillagePlacement::turn))
				.map(placement -> placement.getPotentialStructureChunk(context.seed(), context.chunkPos().x(), context.chunkPos().z()))
				.takeWhile(place -> !place.equals(context.chunkPos()))
				.anyMatch(place -> {
					GenerationContext there = new GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(), context.climateSampler(),
							context.randomState(), context.structureTemplateManager(), context.seed(), place, context.heightAccessor(), context.validBiome());
					return tryHere(there).filter(there::isValidBiome).isPresent();
				});
	}

	private static Optional<GenerationStub> tryHere(GenerationContext context) {
		if (!context.couldValidBiomeExistOnTopOfChunkCenter()) {
			return Optional.empty();
		}
		WorldgenRandom random = context.random();
		Plan plan = Plan.pick(random);
		// The door's on the village's side, with a trail of crumbs from there. No village, no house.
		BlockPos village = VillageTrailPiece.nearestVillage(context);
		if (village == null) {
			return Optional.empty();
		}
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
		if (!VillageTrailPiece.walkable(context, from, away, to, plan.wiggle)) {
			return Optional.empty();
		}
		return Optional.of(new GenerationStub(new BlockPos(context.chunkPos().getMiddleBlockX(), floor, context.chunkPos().getMiddleBlockZ()), pieces -> {
			pieces.addPiece(piece);
			pieces.addPiece(new CrumbTrailPiece(start, away, plan.wiggle));
			pieces.addPiece(new VillageTrailPiece(from, away, to, plan.wiggle));
		}));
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
