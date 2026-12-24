// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Hot chocolate (owner, 2026-12-24). Besides its food and effect, it thaws whoever drinks it. */
public class HotChocolateItem extends Item {
	public HotChocolateItem(Properties properties) {
		super(properties);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
		drinker.setTicksFrozen(0);
		return super.finishUsingItem(stack, level, drinker);
	}
}
