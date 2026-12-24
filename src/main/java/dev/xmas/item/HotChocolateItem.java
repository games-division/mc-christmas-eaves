// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.treats.TreatsBlock;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Hot chocolate (owner, 2026-12-24). Besides its food and effect, it thaws whoever drinks it. */
public class HotChocolateItem extends Item {
	private final Item mug;

	public HotChocolateItem(Item mug, Properties properties) {
		super(properties);
		this.mug = mug;
	}

	/** The empty mug it leaves. */
	public Item mug() {
		return mug;
	}

	/** Sneaking sets it down, for Santa; otherwise it's drunk. */
	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		return ctx.getPlayer() != null && ctx.getPlayer().isSecondaryUseActive() ? TreatsBlock.setDownMug(ctx) : InteractionResult.PASS;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
		drinker.setTicksFrozen(0);
		ItemStack left = super.finishUsingItem(stack, level, drinker);
		// Given back here, not with the use_remainder component: the game applies that to setting it down as well.
		if (drinker.hasInfiniteMaterials()) {
			return left;
		}
		if (left.isEmpty()) {
			return new ItemStack(mug);
		}
		drinker.handleExtraItemsCreatedOnUse(new ItemStack(mug));
		return left;
	}
}
