// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.snow.StairSnowBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** New land comes with snow on its stairs too: see {@link StairSnowBlock}. */
@Mixin(SnowAndFreezeFeature.class)
abstract class SnowAndFreezeFeatureMixin {
	@Inject(method = "place", at = @At("RETURN"))
	private void xmas$stairs(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin, CallbackInfoReturnable<Boolean> cir) {
		for (int i = 0; i < 256; i++) {
			int x = origin.getX() + (i & 15), z = origin.getZ() + (i >> 4);
			BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
			StairSnowBlock.settle(level, level.getBiome(top).value(), top, snow -> level.setBlock(top, snow, 2));
		}
	}
}
