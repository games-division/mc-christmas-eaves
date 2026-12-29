// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.block.LightsBlock;
import dev.xmas.block.entity.LightsBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Christmas dinner, whole. It can be set down where there's only icing (owner, 2026-12-29): the icing pops off and is
 * given back. {@link LightsBlock} decides when it gives way.
 */
public class FeastItem extends BlockItem {
	public FeastItem(Block block, Properties props) {
		super(block, props);
	}

	@Override
	protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
		Level level = ctx.getLevel();
		BlockPos pos = ctx.getClickedPos();
		// Read before the food takes the space.
		List<ItemStack> icing = !level.isClientSide() && level.getBlockEntity(pos) instanceof LightsBlockEntity cell
				? LightsBlock.drops(cell.data()) : List.of();
		if (!super.placeBlock(ctx, state)) {
			return false;
		}
		if (ctx.getPlayer() == null || !ctx.getPlayer().hasInfiniteMaterials()) { // creative: none back, as when it's broken
			icing.forEach(stack -> Block.popResourceFromFace(level, pos, Direction.UP, stack)); // above the food, not inside it
		}
		return true;
	}
}
