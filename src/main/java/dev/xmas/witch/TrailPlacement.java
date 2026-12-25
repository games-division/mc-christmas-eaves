// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/** The middle of each half of the way between each village and each place its witch's house might be, so that every bit of the trail is within a structure's reach (8 chunks). */
public record TrailPlacement(List<Holder<StructureSet>> houses) implements StructurePlacement {
	public static final MapCodec<TrailPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			RegistryCodecs.holder(Registries.STRUCTURE_SET, StructureSet.DIRECT_CODEC, false).listOf().fieldOf("houses").forGetter(TrailPlacement::houses))
			.apply(i, TrailPlacement::new));

	@Override
	public boolean isStructureChunk(ChunkGeneratorStructureState state, int x, int z) {
		for (Holder<StructureSet> set : houses) {
			if (set.value().placement() instanceof NearVillagePlacement placement && placement.mayBeSection(state.getLevelSeed(), x, z)) {
				for (int section = 0; section < VillageTrailPiece.SECTIONS; section++) {
					var start = placement.section(section, state.getLevelSeed(), x, z);
					if (start != null && start.x() == x && start.z() == z) {
						return true;
					}
				}
			}
		}
		return false;
	}

	@Override
	public MapCodec<TrailPlacement> codec() {
		return CODEC;
	}
}
