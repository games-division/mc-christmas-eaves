// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jspecify.annotations.Nullable;

/** Where the villages round a witch's house are, worked out just as the game does when it makes one, so it doesn't matter which is made first. */
final class Villages {
	private Villages() {}

	/** No village at all may be nearer than this, in chunks. */
	static final int NEAREST = 16;
	/** People at the edge of the village on that side, this far from the middle, mustn't see the house. */
	private static final int EDGE = 48, EYES = 2;
	/** Up to the eaves. The point of a roof may peep over a hill. */
	private static final int HOUSE = 7;

	/** The village in this square of the grid, if there is one. */
	static @Nullable ChunkPos of(Structure.GenerationContext context) {
		StructureSet villages = set(context);
		if (villages == null || !(villages.placement() instanceof RandomSpreadStructurePlacement spread)) {
			return null;
		}
		ChunkPos village = spread.getPotentialStructureChunk(context.seed(), context.chunkPos().x(), context.chunkPos().z());
		return exists(context, villages, village) ? village : null;
	}

	/** Whether this place for a house is too near its own village or any other. */
	static boolean tooNear(Structure.GenerationContext context, ChunkPos own) {
		ChunkPos here = context.chunkPos();
		if (tooNear(here, own)) {
			return true;
		}
		StructureSet villages = set(context);
		if (villages != null && villages.placement() instanceof RandomSpreadStructurePlacement spread) {
			for (int i = 0; i < 9; i++) {
				ChunkPos other = spread.getPotentialStructureChunk(context.seed(), here.x() + (i % 3 - 1) * spread.spacing(), here.z() + (i / 3 - 1) * spread.spacing());
				if (tooNear(here, other) && exists(context, villages, other)) {
					return true;
				}
			}
		}
		return false;
	}

	private static @Nullable StructureSet set(Structure.GenerationContext context) {
		return context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(BuiltinStructureSets.VILLAGES);
	}

	private static boolean tooNear(ChunkPos house, ChunkPos village) {
		int dx = village.x() - house.x(), dz = village.z() - house.z();
		return dx * dx + dz * dz < NEAREST * NEAREST;
	}

	private static boolean exists(Structure.GenerationContext context, StructureSet villages, ChunkPos there) {
		for (StructureSet.StructureSelectionEntry entry : villages.structures()) {
			Structure village = entry.structure().value();
			if (village.findValidGenerationPoint(new Structure.GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(),
					context.climateSampler(), context.randomState(), context.structureTemplateManager(), context.seed(), there, context.heightAccessor(),
					village.biomes()::contains)).isPresent()) {
				return true;
			}
		}
		return false;
	}

	/** Whether the house shows from the near edge of the village or the middle of it, going by the lie of the land. */
	static boolean canSee(Structure.GenerationContext context, BlockPos village, BlockPos house) {
		double dx = village.getX() - house.getX(), dz = village.getZ() - house.getZ(), far = Math.sqrt(dx * dx + dz * dz);
		int steps = (int) (far / 8);
		int[] ground = new int[steps + 1];
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			ground[i] = context.chunkGenerator().getFirstOccupiedHeight((int) (house.getX() + dx * t), (int) (house.getZ() + dz * t),
					Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()) + 1;
		}
		return clear(ground, house.getY() + HOUSE, steps) || clear(ground, house.getY() + HOUSE, steps - EDGE / 8);
	}

	/** Whether there's nothing in the way from someone standing at one end to the top of the house at the other. */
	static boolean clear(int[] ground, int top, int from) {
		int eyes = ground[from] + EYES;
		for (int i = 2; i < from; i++) { // not the ground the house is on
			if (ground[i] > top + (eyes - top) * (i / (double) from)) {
				return false;
			}
		}
		return true;
	}
}
