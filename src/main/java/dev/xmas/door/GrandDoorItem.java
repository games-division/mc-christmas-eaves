// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.door;

import dev.xmas.Claims;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Sets a grand door down with its hinge on the block clicked: click the left half and it runs to the right, or the other way round. */
public class GrandDoorItem extends BlockItem {
	public GrandDoorItem(Block block, Properties props) {
		super(block, props);
	}

	private GrandDoorBlock door() {
		return (GrandDoorBlock) getBlock();
	}

	/** Which way it would run from here: true is to the right, null is no room either way. */
	private @Nullable Boolean right(BlockPlaceContext ctx) {
		Direction away = ctx.getHorizontalDirection();
		Direction r = away.getClockWise();
		BlockPos pos = ctx.getClickedPos();
		double along = (ctx.getClickLocation().x - pos.getX() - 0.5) * r.getStepX() + (ctx.getClickLocation().z - pos.getZ() - 0.5) * r.getStepZ();
		boolean first = along <= 0;
		for (boolean way : new boolean[] {first, !first}) {
			if (door().fits(ctx.getLevel(), pos, GrandDoorBlock.across(away, way))) return way;
		}
		return null;
	}

	@Override
	protected @Nullable BlockState getPlacementState(BlockPlaceContext ctx) {
		Boolean right = right(ctx);
		Player player = ctx.getPlayer();
		if (right == null) {
			if (player != null && !ctx.getLevel().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.xmas.grand_door.no_room", getBlock().getName(), door().leaf().wide(), door().leaf().high()));
			}
			return null;
		}
		return getBlock().defaultBlockState().setValue(GrandDoorBlock.SIDE, GrandDoorBlock.side(ctx.getHorizontalDirection(), right, false));
	}

	@Override
	protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
		Boolean right = right(ctx);
		if (right == null) return false;
		Level level = ctx.getLevel();
		Direction away = ctx.getHorizontalDirection();
		BlockPos hinge = ctx.getClickedPos();
		Player player = ctx.getPlayer();
		if (player != null) { // it may reach into someone else's land, shut or open
			Direction across = GrandDoorBlock.across(away, right);
			for (BlockPos end : new BlockPos[] {hinge.relative(across, door().leaf().wide() - 1), hinge.relative(away, door().leaf().wide() - 1)}) {
				if (!Claims.mayBuild(player, level, end)) return false;
			}
		}
		if (!super.placeBlock(ctx, state)) return false;
		if (!level.isClientSide()) door().build(level, hinge, away, right);
		return true;
	}
}
