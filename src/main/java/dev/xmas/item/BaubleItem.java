// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.ornament.Hanging;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * A bauble: hangs on trees like anything else ({@link Hanging}), and also under any block a lantern could hang from
 * (owner, 2026-12-23). As with a lantern, clicking a wall just below a ceiling works too.
 */
public class BaubleItem extends Item {
	public BaubleItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		Direction face = ctx.getClickedFace();
		BlockPos above = face == Direction.DOWN ? ctx.getClickedPos() : ctx.getClickedPos().relative(face).above();
		return ctx.getPlayer() == null ? InteractionResult.PASS : Hanging.hangUnder(ctx.getPlayer(), level, ctx.getItemInHand(), above);
	}
}
