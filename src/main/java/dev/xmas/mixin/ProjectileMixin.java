// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.village.VillageGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Arrows break no pots in Santa's village: see {@link VillageGuard}. */
@Mixin(Projectile.class)
abstract class ProjectileMixin {
	@Inject(method = {"mayInteract", "mayBreak"}, at = @At("HEAD"), cancellable = true)
	private void xmas$notInTheVillage(ServerLevel level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (VillageGuard.holds(level, pos)) cir.setReturnValue(false);
	}
}
