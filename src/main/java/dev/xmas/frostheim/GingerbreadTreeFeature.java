// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import com.mojang.serialization.MapCodec;
import dev.xmas.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** A fir tree of gingerbread: a bare trunk under two to four round tiers, with gumdrops along their edges. */
public record GingerbreadTreeFeature() implements Feature {
	public static final MapCodec<GingerbreadTreeFeature> CODEC = MapCodec.unit(GingerbreadTreeFeature::new);

	@Override
	public MapCodec<GingerbreadTreeFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getBlockState(origin.below()).isSolid()) return false;
		int tiers = 2 + random.nextInt(3);
		int trunk = 2 + random.nextInt(2);
		int height = trunk + tiers * 2 + 1;
		for (int y = 0; y <= height; y++) {
			if (!FireplaceTravel.free(level.getBlockState(origin.above(y)))) return false;
		}
		BlockState bread = ModBlocks.GINGERBREAD_BLOCK.defaultBlockState();
		for (int y = 0; y < height; y++) CandyCaneTreeFeature.set(level, origin.above(y), bread);
		for (int tier = 0; tier < tiers; tier++) {
			int wide = Math.min(3, tiers - tier);
			int y = trunk + tier * 2;
			disc(level, origin.above(y), wide, bread);
			for (BlockPos p : BlockPos.betweenClosed(origin.offset(-wide, y + 1, -wide), origin.offset(wide, y + 1, wide))) {
				int dx = p.getX() - origin.getX();
				int dz = p.getZ() - origin.getZ();
				// Outside the narrower tier above, on the edge of this one.
				if (inside(dx, dz, wide) && !inside(dx, dz, wide - 1) && random.nextInt(4) == 0) {
					CandyCaneTreeFeature.set(level, p, ModBlocks.GUMDROP.defaultBlockState().setValue(dev.xmas.witch.GumdropBlock.COLOUR,
							dev.xmas.witch.GumdropBlock.Colour.values()[random.nextInt(4)]));
				}
			}
			disc(level, origin.above(y + 1), wide - 1, bread);
		}
		return true;
	}

	private static boolean inside(int dx, int dz, int radius) {
		return dx * dx + dz * dz <= radius * radius + 1;
	}

	private static void disc(WorldGenLevel level, BlockPos centre, int radius, BlockState state) {
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-radius, 0, -radius), centre.offset(radius, 0, radius))) {
			if (inside(p.getX() - centre.getX(), p.getZ() - centre.getZ(), radius)) CandyCaneTreeFeature.set(level, p, state);
		}
	}
}
