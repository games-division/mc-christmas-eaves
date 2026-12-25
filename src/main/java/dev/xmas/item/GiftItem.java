// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.block.GiftBlock;
import dev.xmas.gift.AddressedTo;
import dev.xmas.gift.GiftLabel;
import dev.xmas.registry.ModItems;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/**
 * A present or stocking as an item. It stacks to 1 and keeps its items, colour and label (shulker-box style), but the
 * tooltip never lists what's inside, and it can't go inside bundles, presents or shulker boxes.
 */
public class GiftItem extends BlockItem {
	public GiftItem(Block block, Properties props) {
		super(block, props.stacksTo(1)
				.component(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.CONTAINER, true)));
	}

	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out,
			TooltipFlag flag) {
		GiftLabel l = stack.get(ModItems.GIFT_LABEL);
		boolean present = getBlock() instanceof GiftBlock g && g.waitsForChristmas();
		if (l != null) {
			if (present) {
				out.accept(Component.translatable("xmas.gift.to", l.toName()).withStyle(ChatFormatting.GOLD));
				out.accept(Component.translatable("xmas.gift.from", fromName(l)).withStyle(ChatFormatting.GOLD));
				if (l.dated() && !l.opened()) {
					out.accept(opens(l));
				}
				if (l.opened()) {
					out.accept(Component.translatable("xmas.gift.opened").withStyle(ChatFormatting.GRAY));
				}
			} else {
				out.accept(Component.translatable("xmas.stocking.owner", l.toName()).withStyle(ChatFormatting.GOLD));
			}
		}
		if (stack.has(DataComponents.CONTAINER)) {
			out.accept(Component.translatable("xmas.gift.filled").withStyle(ChatFormatting.GRAY));
		}
	}

	/** "Opens 14 March 2027", for a present with a date. */
	public static Component opens(GiftLabel l) {
		return Component.translatable("xmas.gift.opens", AddressedTo.words(l.unlockDay())).withStyle(ChatFormatting.YELLOW);
	}

	public static Component fromName(GiftLabel l) {
		return l.fromName().isEmpty() ? Component.translatable("xmas.gift.santa") : Component.literal(l.fromName());
	}
}
