// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import org.jspecify.annotations.Nullable;

/**
 * One place for every place a village might be, a hike from it (DESIGN 0.26.4). It uses the villages' own grid, and stays in the
 * village's square of it, so the game's search ({@code /locate}, explorer maps) finds these as it does any random spread.
 */
public class NearVillagePlacement extends RandomSpreadStructurePlacement {
	public static final MapCodec<NearVillagePlacement> CODEC = RecordCodecBuilder.mapCodec(i -> placementCodec(i).and(i.group(
			RegistryCodecs.holder(Registries.STRUCTURE_SET, StructureSet.DIRECT_CODEC, false).fieldOf("villages").forGetter(p -> p.villages),
			Codec.intRange(1, 32).fieldOf("nearest").forGetter(p -> p.nearest),
			Codec.intRange(1, 32).fieldOf("furthest").forGetter(p -> p.furthest),
			Codec.intRange(0, 99).optionalFieldOf("turn", 0).forGetter(p -> p.turn)))
			.apply(i, NearVillagePlacement::new));
	/** As vanilla's villages, for when a data pack has them placed some other way. */
	private static final int SPACING = 34, SEPARATION = 8;
	private final Holder<StructureSet> villages;
	private final int nearest, furthest, turn;

	NearVillagePlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt, Optional<ExclusionZone> exclusionZone,
			Holder<StructureSet> villages, int nearest, int furthest, int turn) {
		super(locateOffset, method, frequency, salt, exclusionZone, SPACING, SEPARATION, RandomSpreadType.LINEAR);
		this.villages = villages;
		this.nearest = nearest;
		this.furthest = furthest;
		this.turn = turn;
	}

	/** With several places to try for each village, lowest first. */
	int turn() {
		return turn;
	}

	/** Only once the registries are loaded: the villages' set may be read after ours. */
	private Optional<RandomSpreadStructurePlacement> spread() {
		return villages.value().placement() instanceof RandomSpreadStructurePlacement spread ? Optional.of(spread) : Optional.empty();
	}

	@Override
	public int spacing() {
		return spread().map(RandomSpreadStructurePlacement::spacing).orElse(SPACING);
	}

	@Override
	public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
		RandomSpreadStructurePlacement spread = spread().orElse(null);
		if (spread == null) {
			return super.getPotentialStructureChunk(seed, x, z);
		}
		int squareX = Math.floorDiv(x, spread.spacing()), squareZ = Math.floorDiv(z, spread.spacing());
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
		random.setLargeFeatureWithSalt(seed, squareX, squareZ, salt());
		return pick(ask(spread, seed, x, z).places, random.nextFloat(), turn);
	}

	/** The last village asked for, and the places round it. Every place there is to try asks for the same one, for every chunk. */
	private record Asked(RandomSpreadStructurePlacement spread, long seed, int squareX, int squareZ, int nearest, int furthest, ChunkPos village, List<ChunkPos> places) {}

	private static volatile @Nullable Asked asked;

	private Asked ask(RandomSpreadStructurePlacement spread, long seed, int x, int z) {
		int squareX = Math.floorDiv(x, spread.spacing()), squareZ = Math.floorDiv(z, spread.spacing());
		Asked last = asked;
		if (last == null || last.spread != spread || last.seed != seed || last.squareX != squareX || last.squareZ != squareZ
				|| last.nearest != nearest || last.furthest != furthest) {
			ChunkPos village = spread.getPotentialStructureChunk(seed, x, z);
			asked = last = new Asked(spread, seed, squareX, squareZ, nearest, furthest, village, places(village, spread.spacing(), nearest, furthest));
		}
		return last;
	}

	/** Asked of every chunk for every place there is to try, so most are ruled out by how far it is from the village. */
	@Override
	protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
		RandomSpreadStructurePlacement spread = spread().orElse(null);
		if (spread != null) {
			ChunkPos village = ask(spread, state.getLevelSeed(), x, z).village;
			int dx = x - village.x(), dz = z - village.z(), far = dx * dx + dz * dz;
			if (far < nearest * nearest || far > furthest * furthest) {
				return false;
			}
		}
		return super.isPlacementChunk(state, x, z);
	}

	/** Where a section of the trail to the house in this square of the grid starts: always in the square too. */
	@Nullable ChunkPos section(int section, long seed, int x, int z) {
		return spread().map(spread -> section(section, getPotentialStructureChunk(seed, x, z), ask(spread, seed, x, z).village)).orElse(null);
	}

	/** Whether it's the right distance from the village for that: much quicker, for all the chunks that aren't. */
	boolean mayBeSection(long seed, int x, int z) {
		RandomSpreadStructurePlacement spread = spread().orElse(null);
		if (spread == null) {
			return false;
		}
		ChunkPos village = ask(spread, seed, x, z).village;
		double far = Math.hypot(x - village.x(), z - village.z());
		// A quarter or three quarters of the way, give or take the rounding.
		return far >= nearest / 4.0 - 2 && far <= furthest / 4.0 + 2 || far >= nearest * 0.75 - 2 && far <= furthest * 0.75 + 2;
	}

	/** The middle of the half of the way nearest the house (0) or the village (1). */
	static ChunkPos section(int section, ChunkPos house, ChunkPos village) {
		int near = section == 0 ? 3 : 1, far = 4 - near;
		return new ChunkPos(house.x() * near + village.x() * far >> 2, house.z() * near + village.z() * far >> 2);
	}

	/** Steps of the golden ratio round a list never come back near each other. */
	private static final double GOLDEN = 0.6180339887;

	/** One of these places for each turn. With the same dice, each is well away from those of the turns before. */
	static ChunkPos pick(List<ChunkPos> places, float dice, int turn) {
		return places.get((int) ((dice + turn * GOLDEN) % 1 * places.size()));
	}

	/** Every chunk in the same square of the grid as the village that's this many chunks from it as the crow flies. */
	static List<ChunkPos> places(ChunkPos village, int spacing, int nearest, int furthest) {
		List<ChunkPos> places = new ArrayList<>();
		int minX = Math.floorDiv(village.x(), spacing) * spacing, minZ = Math.floorDiv(village.z(), spacing) * spacing;
		for (int x = minX; x < minX + spacing; x++) {
			for (int z = minZ; z < minZ + spacing; z++) {
				int dx = x - village.x(), dz = z - village.z(), far = dx * dx + dz * dz;
				if (far >= nearest * nearest && far <= furthest * furthest) {
					places.add(new ChunkPos(x, z));
				}
			}
		}
		return places.isEmpty() ? List.of(village) : List.copyOf(places); // no room: that's too near, so there won't be a house
	}

	@Override
	@SuppressWarnings("unchecked")
	public MapCodec<RandomSpreadStructurePlacement> codec() {
		return (MapCodec<RandomSpreadStructurePlacement>) (MapCodec<?>) CODEC;
	}
}
