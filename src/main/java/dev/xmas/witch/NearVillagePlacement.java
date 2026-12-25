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
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/**
 * One place for every place a village might be, a short walk from it (DESIGN 0.26.3). It uses the villages' own grid, and stays in the
 * village's square of it, so the game's search ({@code /locate}, explorer maps) finds these as it does any random spread.
 */
public class NearVillagePlacement extends RandomSpreadStructurePlacement {
	public static final MapCodec<NearVillagePlacement> CODEC = RecordCodecBuilder.mapCodec(i -> placementCodec(i).and(i.group(
			RegistryCodecs.holder(Registries.STRUCTURE_SET, StructureSet.DIRECT_CODEC, false).fieldOf("villages").forGetter(p -> p.villages),
			Codec.intRange(1, 16).fieldOf("nearest").forGetter(p -> p.nearest),
			Codec.intRange(1, 16).fieldOf("furthest").forGetter(p -> p.furthest),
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
		return beside(spread.getPotentialStructureChunk(seed, x, z), spread.spacing(), nearest, furthest, random.nextInt(Integer.MAX_VALUE));
	}

	/**
	 * A chunk in the same square of the grid as the village: clear of its streets (so many chunks along one side or the other),
	 * and no further than that as the crow flies.
	 */
	static ChunkPos beside(ChunkPos village, int spacing, int nearest, int furthest, int pick) {
		List<ChunkPos> places = new ArrayList<>();
		for (int dx = -furthest; dx <= furthest; dx++) {
			for (int dz = -furthest; dz <= furthest; dz++) {
				int x = village.x() + dx, z = village.z() + dz;
				if (Math.max(Math.abs(dx), Math.abs(dz)) >= nearest && dx * dx + dz * dz <= furthest * furthest
						&& Math.floorDiv(x, spacing) == Math.floorDiv(village.x(), spacing) && Math.floorDiv(z, spacing) == Math.floorDiv(village.z(), spacing)) {
					places.add(new ChunkPos(x, z));
				}
			}
		}
		return places.isEmpty() ? village : places.get(pick % places.size()); // the village itself: the exclusion zone rules it out
	}

	@Override
	@SuppressWarnings("unchecked")
	public MapCodec<RandomSpreadStructurePlacement> codec() {
		return (MapCodec<RandomSpreadStructurePlacement>) (MapCodec<?>) CODEC;
	}
}
