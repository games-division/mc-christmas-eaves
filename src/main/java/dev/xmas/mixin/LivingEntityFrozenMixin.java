// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.frost.Frozen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob that's {@link Frozen} solid does nothing at all. */
@Mixin(LivingEntity.class)
abstract class LivingEntityFrozenMixin {
	@Inject(method = "isImmobile", at = @At("RETURN"), cancellable = true)
	private void xmas$frozen(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Mob mob && mob.hasEffect(Frozen.EFFECT)) cir.setReturnValue(true);
	}
}
