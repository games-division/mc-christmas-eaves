// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.xmas.frost.CrystalBow;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skeletons know what to do with a {@link CrystalBow}. */
@Mixin(AbstractSkeleton.class)
abstract class AbstractSkeletonMixin {
	@WrapOperation(method = "reassessWeaponGoal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
	private boolean xmas$crystalBow(ItemStack stack, Object item, Operation<Boolean> original) {
		return original.call(stack, item) || CrystalBow.counts(item, stack);
	}

	@Inject(method = "canUseNonMeleeWeapon", at = @At("RETURN"), cancellable = true)
	private void xmas$canUseCrystalBow(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (stack.getItem() instanceof CrystalBow) cir.setReturnValue(true);
	}
}
