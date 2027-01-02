// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.xmas.village.VillageGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Buckets find what they're pointed at by themselves, so they have to be told about Santa's village: see {@link VillageGuard}. */
@Mixin(BucketItem.class)
abstract class BucketItemMixin {
	@WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;mayInteract(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean xmas$notInTheVillage(Level level, Entity who, BlockPos pos, Operation<Boolean> original) {
		if (who instanceof Player player) {
			// Or beside it, where it might be poured in over the edge.
			for (BlockPos p : new BlockPos[] {pos, pos.above(), pos.north(), pos.south(), pos.east(), pos.west()}) {
				if (!VillageGuard.stops(player, level, p)) continue;
				VillageGuard.refuse(player);
				return false;
			}
		}
		return original.call(level, who, pos);
	}
}
