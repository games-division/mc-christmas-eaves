// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.xmas.frost.Frozen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ice doesn't put a creeper's fuse out: see {@link Frozen#fuse} and {@link Frozen#burst}. */
@Mixin(Creeper.class)
abstract class CreeperMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void xmas$fuse(CallbackInfo ci) {
		Frozen.fuse((Creeper) (Object) this);
	}

	@WrapOperation(method = "explodeCreeper", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"))
	private void xmas$burst(ServerLevel level, Entity source, double x, double y, double z, float radius, Level.ExplosionInteraction how, Operation<Void> original) {
		Creeper creeper = (Creeper) (Object) this;
		boolean iced = Frozen.shed(creeper);
		original.call(level, source, x, y, z, iced ? radius * Frozen.MUFFLED : radius, how);
		if (iced) Frozen.burst(level, creeper);
	}
}
