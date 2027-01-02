// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.village.VillageGuard;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing blows a hole in Santa's village: see {@link VillageGuard}. */
@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
	@Shadow
	@Final
	private ServerLevel level;

	@Inject(method = "calculateExplodedPositions", at = @At("RETURN"), cancellable = true)
	private void xmas$notTheVillage(CallbackInfoReturnable<List<BlockPos>> cir) {
		List<BlockPos> all = cir.getReturnValue();
		if (all.stream().anyMatch(p -> VillageGuard.holds(level, p))) cir.setReturnValue(new java.util.ArrayList<>(all.stream().filter(p -> !VillageGuard.holds(level, p)).toList()));
	}
}
