// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.frost.CrystalBow;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A skeleton with a {@link CrystalBow} shoots with the hand it's in. */
@Mixin(ProjectileUtil.class)
abstract class ProjectileUtilMixin {
	@Inject(method = "getWeaponHoldingHand", at = @At("HEAD"), cancellable = true)
	private static void xmas$crystalBow(LivingEntity mob, Item weapon, CallbackInfoReturnable<InteractionHand> cir) {
		if (CrystalBow.counts(weapon, mob.getMainHandItem())) cir.setReturnValue(InteractionHand.MAIN_HAND);
	}
}
