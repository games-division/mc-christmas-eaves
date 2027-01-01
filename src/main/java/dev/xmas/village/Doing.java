// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** What the people of Santa's village do in a place, and what's in their hand while they do it. Named in tools/village_folk.py. */
public enum Doing {
	NOTHING(""), WALK(""), MAKE("minecraft:stick"), HAMMER("minecraft:mace"), PAINT("minecraft:brush"), SEW("minecraft:shears"), BAKE("minecraft:bowl"), READ("minecraft:book"),
	STACK("xmas:small_present"), WRAP("xmas:small_present"), SERVE(""), SWEEP("minecraft:wooden_shovel"), TEND("minecraft:bone_meal"), DELIVER("xmas:small_present"), LOOK(""), WAVE(""),
	TALK(""), SIT("xmas:hot_chocolate"), SING("minecraft:paper"), LEAD("minecraft:paper"), SKATE(""), SLEEP(""),
	SHOP(""), DECORATE("xmas:string_lights"), PLAY("minecraft:goat_horn"), FEED("minecraft:wheat"),
	/** Round the maypole, with a ribbon. */
	DANCE(""),
	/** Gone home, out through the gates. */
	AWAY("");

	private final String held;

	Doing(String held) {
		this.held = held;
	}

	static Doing of(String name) {
		return valueOf(name.toUpperCase(Locale.ROOT));
	}

	ItemStack held() {
		return stack(held);
	}

	static ItemStack stack(String id) {
		return id.isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
	}
}
