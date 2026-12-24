// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.star;

import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Speckled stars (owner, 2026-12-24): any star's own recipe with a {@link Speckle} in the empty square at the bottom.
 * One recipe for every pair, so the recipe book isn't filled with hundreds of them.
 */
public class SpeckledStarRecipe extends CustomRecipe {
	public static final SpeckledStarRecipe INSTANCE = new SpeckledStarRecipe();
	public static final RecipeSerializer<SpeckledStarRecipe> SERIALIZER = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
			Xmas.id("speckled_star"), new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE)));
	/** The squares of a 3 x 3 grid: the star's points (as its plain recipe), its middle, and the speckle. */
	private static final int[] POINTS = {1, 3, 5, 6, 8};
	private static final int CENTRE = 4, SPECKLE = 7;

	public static void init() {}

	@Override
	public boolean matches(CraftingInput in, Level level) {
		return !assemble(in).isEmpty();
	}

	@Override
	public ItemStack assemble(CraftingInput in) {
		if (in.width() != 3 || in.height() != 3 || !in.getItem(0).isEmpty() || !in.getItem(2).isEmpty()) {
			return ItemStack.EMPTY;
		}
		Speckle speckle = Speckle.of(in.getItem(SPECKLE).getItem());
		if (speckle == null) {
			return ItemStack.EMPTY;
		}
		Item point = in.getItem(POINTS[0]).getItem();
		for (int i : POINTS) {
			if (!in.getItem(i).is(point)) {
				return ItemStack.EMPTY;
			}
		}
		for (StarItem star : ModItems.STARS.values()) {
			// Gold flecks wouldn't show on a gold star.
			if (star.points() == point && in.getItem(CENTRE).is(star.centre()) && !star.material().equals(speckle.getSerializedName())) {
				ItemStack made = new ItemStack(star);
				made.set(ModItems.SPECKLE, speckle);
				return made;
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public RecipeSerializer<SpeckledStarRecipe> getSerializer() {
		return SERIALIZER;
	}
}
