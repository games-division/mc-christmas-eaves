// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.Xmas;
import dev.xmas.block.GiftBlock;
import dev.xmas.block.entity.GiftBlockEntity;
import dev.xmas.gift.GiftLabel;
import dev.xmas.item.GiftItem;
import dev.xmas.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Presents and stockings on the client: the wrapping colour (tint index 0, from the block entity's colour), and "To /
 * From" (or the stocking's name) under the crosshair while looking at one.
 */
public final class GiftClient {
	private GiftClient() {}

	public static void register() {
		for (Block b : new Block[] {ModBlocks.SMALL_PRESENT, ModBlocks.MEDIUM_PRESENT, ModBlocks.LARGE_PRESENT,
				ModBlocks.STOCKING}) {
			int fallback = ((GiftBlock) b).defaultColour();
			BlockColorRegistry.register(List.of(new Wrapping(fallback)), b);
		}
		HudElementRegistry.addLast(Xmas.id("gift_label"), (graphics, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null) {
				return;
			}
			List<Component> lines = lines(mc);
			int y = graphics.guiHeight() / 2 + 10;
			for (Component line : lines) {
				graphics.centeredText(mc.font, line, graphics.guiWidth() / 2, y, 0xFFFFFFFF);
				y += mc.font.lineHeight + 1;
			}
		});
	}

	private static List<Component> lines(Minecraft mc) {
		List<Component> out = new ArrayList<>();
		HitResult hit = mc.hitResult;
		if (!(hit instanceof BlockHitResult b) || hit.getType() != HitResult.Type.BLOCK) {
			return out;
		}
		BlockPos pos = b.getBlockPos();
		if (!(mc.level.getBlockEntity(pos) instanceof GiftBlockEntity be) || be.label() == null
				|| !(be.getBlockState().getBlock() instanceof GiftBlock block)) {
			return out;
		}
		GiftLabel l = be.label();
		if (block.waitsForChristmas()) {
			out.add(Component.translatable("xmas.gift.to", l.toName()).withStyle(ChatFormatting.GOLD));
			out.add(Component.translatable("xmas.gift.from", GiftItem.fromName(l)).withStyle(ChatFormatting.GOLD));
			if (l.dated() && !l.opened()) {
				out.add(GiftItem.opens(l));
			}
		} else {
			out.add(Component.translatable("xmas.stocking.owner", l.toName()).withStyle(ChatFormatting.GOLD));
		}
		return out;
	}

	/** The colour from the block entity (render data), or the block's default. */
	private record Wrapping(int fallback) implements BlockTintSource {
		@Override
		public int color(BlockState state) {
			return ARGB.opaque(fallback);
		}

		@Override
		public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
			return level.getBlockEntityRenderData(pos) instanceof GiftBlockEntity.Look l && l.colour() != -1 ? ARGB.opaque(l.colour()) : color(state);
		}
	}
}
