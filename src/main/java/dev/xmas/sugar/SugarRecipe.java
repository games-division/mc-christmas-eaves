// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sugar;

import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Working with sugar (owner, 2026-12-30). One dye colours up to eight sugar, however they're laid out; and nine sugar of
 * any colours press into one block with that pattern. A few of each are ordinary recipes too, so the recipe book shows them.
 */
public class SugarRecipe extends CustomRecipe {
	public static final SugarRecipe INSTANCE = new SugarRecipe();
	public static final RecipeSerializer<SugarRecipe> SERIALIZER = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
			Xmas.id("sugar"), new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE)));

	public static void init() {}

	@Override
	public boolean matches(CraftingInput in, Level level) {
		return !assemble(in).isEmpty();
	}

	@Override
	public ItemStack assemble(CraftingInput in) {
		List<Integer> colours = new ArrayList<>();
		DyeColor dye = null;
		int plain = 0;
		for (int i = 0; i < in.size(); i++) {
			ItemStack stack = in.getItem(i);
			if (stack.isEmpty()) continue;
			int colour = colour(stack);
			if (colour >= 0) {
				colours.add(colour);
				if (colour == SugarPattern.PLAIN) plain++;
			} else if (dye == null && stack.has(DataComponents.DYE)) {
				dye = stack.get(DataComponents.DYE);
			} else {
				return ItemStack.EMPTY;
			}
		}
		if (dye != null) {
			return plain > 0 && plain == colours.size() ? new ItemStack(ModItems.COLOURED_SUGAR.get(dye), plain) : ItemStack.EMPTY;
		}
		return colours.size() == SugarPattern.SIDE * SugarPattern.SIDE && in.width() == SugarPattern.SIDE && in.height() == SugarPattern.SIDE
				? SugarBlock.stack(new SugarPattern(colours)) : ItemStack.EMPTY;
	}

	/** Which sugar this is, or -1 if it isn't. */
	private static int colour(ItemStack stack) {
		if (stack.is(Items.SUGAR)) return SugarPattern.PLAIN;
		for (var e : ModItems.COLOURED_SUGAR.entrySet()) {
			if (stack.is(e.getValue())) return e.getKey().ordinal();
		}
		return -1;
	}

	@Override
	public RecipeSerializer<SugarRecipe> getSerializer() {
		return SERIALIZER;
	}
}
