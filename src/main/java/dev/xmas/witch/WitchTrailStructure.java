// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The trail of crumbs from a village to its witch's house: in two sections, as it's too long for one structure, let alone the house (DESIGN 0.26.4). */
public class WitchTrailStructure extends Structure {
	public static final MapCodec<WitchTrailStructure> CODEC = simpleCodec(WitchTrailStructure::new);
	private static final ResourceKey<Structure> HOUSE = ResourceKey.create(Registries.STRUCTURE, dev.xmas.Xmas.id("witch_house"));

	public WitchTrailStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		Structure house = context.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(HOUSE);
		if (house == null) {
			return Optional.empty();
		}
		// The same sums as the house does, so it doesn't matter which of them is made first.
		for (WitchHouseStructure.Site site : WitchHouseStructure.houses(context, house)) {
			for (int i = 0; i < VillageTrailPiece.SECTIONS; i++) {
				int section = i;
				if (NearVillagePlacement.section(section, site.chunk(), site.villageChunk()).equals(context.chunkPos())) {
					return Optional.of(new GenerationStub(new BlockPos(context.chunkPos().getMiddleBlockX(), site.from().getY(), context.chunkPos().getMiddleBlockZ()),
							pieces -> pieces.addPiece(new VillageTrailPiece(site.from(), site.away(), site.to(), site.plan().wiggle(), section))));
				}
			}
		}
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return WitchHouses.TRAIL;
	}
}
