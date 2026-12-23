// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.ornament.Wreath;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * A holly wreath: hangs on the side of any block (owner, 2026-12-23). Doors are handled in {@link Wreath#init}, before the
 * click opens them; other blocks that do something when clicked (a chest) still do, unless you sneak.
 */
public class WreathItem extends Item {
	public WreathItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Player player = ctx.getPlayer();
		Direction face = ctx.getClickedFace();
		if (player == null || face.getAxis().isVertical()) {
			return InteractionResult.PASS;
		}
		return Wreath.hang(player, ctx.getItemInHand(), new Wreath(ctx.getLevel(), ctx.getClickedPos(), face));
	}
}
