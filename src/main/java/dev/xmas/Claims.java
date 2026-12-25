// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Respect for other mods' land claims. */
public final class Claims {
	private Claims() {}

	/**
	 * May this player change what's here? Claim mods (GriefPrevention...) stop clicks with vanilla's building items but
	 * let ours through, as they can't know what coal on a snowman or icing does. So we ask whether the player could
	 * break a block here, which they all answer (and tell the player why not). The question is put about air, so that
	 * mods which act on breaking (felling trees, say) find nothing to do. Always true on the client, which can't know.
	 */
	public static boolean mayBuild(Player player, Level level, BlockPos pos) {
		return level.mayInteract(player, pos)
				&& (level.isClientSide() || PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, Blocks.AIR.defaultBlockState(), null));
	}
}
