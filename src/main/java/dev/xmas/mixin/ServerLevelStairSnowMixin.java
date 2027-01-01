// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.snow.StairSnowBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While it's snowing, it settles on stairs too: see {@link StairSnowBlock}. */
@Mixin(ServerLevel.class)
abstract class ServerLevelStairSnowMixin {
	@Inject(method = "tickPrecipitation", at = @At("TAIL"))
	private void xmas$stairs(BlockPos pos, CallbackInfo ci) {
		ServerLevel level = (ServerLevel) (Object) this;
		if (!level.isRaining() || level.getGameRules().get(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT) <= 0) return;
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos);
		StairSnowBlock.settle(level, level.getBiome(top).value(), top, snow -> level.setBlockAndUpdate(top, snow));
	}
}
