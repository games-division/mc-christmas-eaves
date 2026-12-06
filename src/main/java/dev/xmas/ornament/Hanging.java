// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Right-click radiata needles with any item: hang one of it on the hook of the face you clicked (DESIGN.md §4).
 * Sneaking does what the item normally does (place the block...). The XMAS lights and power cable keep their own use
 * on needles.
 */
public final class Hanging {
	private Hanging() {}

	public static void init() {
		UseBlockCallback.EVENT.register(Hanging::use);
	}

	private static InteractionResult use(Player player, Level level, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		ItemStack stack = player.getItemInHand(hand);
		BlockPos pos = hit.getBlockPos();
		if (stack.isEmpty() || player.isSecondaryUseActive() || player.isSpectator() || !level.getBlockState(pos).is(HungItem.HOSTS)
				|| stack.getItem() instanceof dev.xmas.item.LightItem) {
			return InteractionResult.PASS;
		}
		Direction hook = hookFor(hit);
		if (!HungItem.canHang(level, pos, hook)) {
			tell(player, "message.xmas.no_room_to_hang");
			return InteractionResult.FAIL;
		}
		if (HungItem.on(level, pos, hook).isPresent()) {
			tell(player, "message.xmas.hook_taken");
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide() && level.mayInteract(player, pos)) {
			HungItem item = new HungItem(level, pos, hook, stack);
			level.addFreshEntity(item);
			item.placeLight();
			item.playPlacementSound();
			level.gameEvent(player, GameEvent.ENTITY_PLACE, item.position());
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	/** The clicked face's hook; on the top face, the side nearest the click. */
	static Direction hookFor(BlockHitResult hit) {
		Direction face = hit.getDirection();
		if (face != Direction.UP) {
			return face;
		}
		Vec3 c = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()));
		return Math.abs(c.x) > Math.abs(c.z) ? (c.x > 0 ? Direction.EAST : Direction.WEST) : (c.z > 0 ? Direction.SOUTH : Direction.NORTH);
	}

	private static void tell(Player player, String key) {
		if (!player.level().isClientSide()) {
			player.sendOverlayMessage(Component.translatable(key));
		}
	}
}
