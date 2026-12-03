// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.lights.Strand;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Redstone dust carries a light controller's link, so placing or removing dust re-links the strands it touches (next
 * tick, batched). Power changes don't come through here: only a new dust block, or dust going.
 */
@Mixin(RedstoneWireBlock.class)
abstract class RedstoneWireBlockMixin {
	@Inject(method = "onPlace", at = @At("TAIL"))
	private void xmas$placed(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston, CallbackInfo ci) {
		if (!old.is(state.getBlock())) {
			Strand.dustChanged(level, pos);
		}
	}

	@Inject(method = "affectNeighborsAfterRemoval", at = @At("TAIL"))
	private void xmas$removed(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston, CallbackInfo ci) {
		Strand.dustChanged(level, pos);
	}
}
