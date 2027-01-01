// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.reindeer;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The colours of Rudolph's nose (owner, 2026-12-31): what he's fed changes it for a while. Each has an item tag,
 * {@code xmas:rudolph_nose/<colour>}. Any other food or flower, from any mod, has a colour too, always the same one for the same thing.
 */
public enum Nose {
	/** As he was born: food tagged with it puts his nose back. */
	RED(0xFF2A1E), ORANGE(0xFF8A1A), YELLOW(0xFFE63C), GOLD(0xFFC628), GREEN(0x3CDC46), BLUE(0x3C8CFF), PURPLE(0xA846FF), PINK(0xFF78C0), WHITE(0xF4FAFF), BROWN(0x9A5A2C),
	/** Red and white by turns. */
	CANDY(0xFF2A1E),
	/** Every colour, round and round. */
	RAINBOW(0xFF2A1E),
	// Only flowers do these (owner, 2026-12-31).
	SKY(0x6CD8FF), MAGENTA(0xF03CD8), CYAN(0x18C8B4), LIME(0xB4FF32), SILVER(0xA4ACB8), BLACK(0x1C1622),
	/** It flickers like a fire. */
	EMBER(0xFF6A14);

	/** How long a colour lasts: five minutes (proposed). */
	public static final int TICKS = 6000;
	/** For food that isn't in any of the tags. Never red, so there's always something to see. */
	private static final List<Nose> ANY = List.of(ORANGE, YELLOW, GREEN, BLUE, PURPLE, PINK, WHITE, BROWN);
	private static final List<Nose> ANY_FLOWER = List.of(ORANGE, YELLOW, BLUE, PURPLE, PINK, WHITE, SKY, MAGENTA, CYAN, LIME, SILVER);
	private static final Nose[] ALL = values();

	private final int rgb;
	private final TagKey<Item> tag = TagKey.create(Registries.ITEM, Xmas.id("rudolph_nose/" + name().toLowerCase(Locale.ROOT)));

	Nose(int rgb) {
		this.rgb = rgb;
	}

	public static Nose of(int number) {
		return ALL[Math.floorMod(number, ALL.length)];
	}

	/** What this would do to his nose, or null if he can't eat it. */
	public static @Nullable Nose from(ItemStack food) {
		for (Nose nose : ALL) if (food.is(nose.tag)) return nose;
		String name = BuiltInRegistries.ITEM.getKey(food.getItem()).toString();
		return food.is(BlockItemTags.FLOWERS.item()) ? pick(ANY_FLOWER, name) : ModItems.goesOnPlate(food) ? any(name) : null;
	}

	static Nose any(String food) {
		return pick(ANY, food);
	}

	private static Nose pick(List<Nose> from, String name) {
		return from.get(Math.floorMod(name.hashCode(), from.size()));
	}

	/** Its colour at this time (in ticks), fully opaque. */
	public int colour(float time) {
		return switch (this) {
			case CANDY -> ARGB.srgbLerp(Mth.clamp(0.5F + 2 * Mth.sin(time * 0.2F), 0, 1), 0xFFFF2A1E, 0xFFFFFFFF);
			case RAINBOW -> Mth.hsvToArgb(Mth.positiveModulo(time / 80, 1), 0.8F, 1, 255);
			case GOLD -> ARGB.srgbLerp(0.5F + 0.5F * Mth.sin(time * 0.25F), 0xFFFFB414, 0xFFFFF2A0);
			case EMBER -> ARGB.srgbLerp(Mth.clamp(0.5F + 0.3F * Mth.sin(time * 0.7F) + 0.3F * Mth.sin(time * 1.9F), 0, 1), 0xFFE03A0A, 0xFFFFB03C);
			default -> 0xFF000000 | rgb;
		};
	}
}
