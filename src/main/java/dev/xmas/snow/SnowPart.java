// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** What a snowman needs before a hat will wake it: coal for the eyes, mouth and buttons, a carrot, and two stick arms.
 * Dead bushes do for arms too: claim mods such as GriefPrevention use the stick as their own tool and take its clicks. */
public enum SnowPart {
	COAL(() -> Items.COAL),
	CARROT(() -> Items.CARROT),
	RIGHT_ARM(() -> Items.STICK),
	LEFT_ARM(() -> Items.STICK);

	private final Supplier<Item> item;

	SnowPart(Supplier<Item> item) {
		this.item = item;
	}

	public Item item() {
		return item.get();
	}

	public int bit() {
		return 1 << ordinal();
	}

	public static final int ALL = (1 << values().length) - 1;

	/** The part {@code stack} would add to a snowman that has {@code parts}; null if it's no part, or is on already. */
	public static @Nullable SnowPart next(ItemStack stack, int parts) {
		for (SnowPart p : values()) {
			if ((parts & p.bit()) == 0 && p.is(stack)) {
				return p;
			}
		}
		return null;
	}

	public static boolean isPart(ItemStack stack) {
		return next(stack, 0) != null;
	}

	private boolean is(ItemStack stack) {
		return stack.is(item()) || stack.is(this == COAL ? Items.CHARCOAL : this == CARROT ? Items.CARROT : Items.DEAD_BUSH);
	}

	public static List<SnowPart> missing(int parts) {
		return java.util.Arrays.stream(values()).filter(p -> (parts & p.bit()) == 0).toList();
	}
}
