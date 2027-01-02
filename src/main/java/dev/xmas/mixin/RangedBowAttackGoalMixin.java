// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.registry.ModItems;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skeletons shoot with a crystal bow as with any other. */
@Mixin(RangedBowAttackGoal.class)
abstract class RangedBowAttackGoalMixin {
	@Shadow
	@Final
	private Monster mob;

	@Inject(method = "isHoldingBow", at = @At("RETURN"), cancellable = true)
	private void xmas$crystalBow(CallbackInfoReturnable<Boolean> cir) {
		if (mob.isHolding(ModItems.CRYSTAL_BOW)) cir.setReturnValue(true);
	}
}
