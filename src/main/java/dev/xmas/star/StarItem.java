// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.star;

import dev.xmas.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A star for the top of a Christmas tree (owner, 2026-12-24), named after what it's made of. {@code points} is the item
 * at its five points in the recipe and {@code centre} the one in the middle. It may be {@link Speckle speckled}.
 */
public class StarItem extends Item {
	private final String material;
	private final Item points, centre;
	private final int light;
	private final @Nullable StarPower power;

	public StarItem(String material, Item points, Item centre, int light, @Nullable StarPower power, Properties properties) {
		super(properties);
		this.material = material;
		this.points = points;
		this.centre = centre;
		this.light = light;
		this.power = power;
	}

	public String material() {
		return material;
	}

	public Item points() {
		return points;
	}

	public Item centre() {
		return centre;
	}

	public int light() {
		return light;
	}

	public @Nullable StarPower power() {
		return power;
	}

	/** "Gold-Speckled Diamond Star". */
	@Override
	public Component getName(ItemStack stack) {
		Speckle s = stack.get(ModItems.SPECKLE);
		Component plain = super.getName(stack);
		return s == null ? plain : Component.translatable("item.xmas.speckled_star", Component.translatable("xmas.speckle." + s.getSerializedName()), plain);
	}
}
