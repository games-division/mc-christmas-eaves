// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The crystal bow (owner): now and then an ice skeleton has one, and now and then it drops it. It can't be crafted, and only another
 * crystal bow mends it. Whatever it shoots may be frozen solid ({@link Frozen}).
 */
public final class CrystalBow extends BowItem {
	/** More than netherite's 2031 (owner), and as easily enchanted as gold tools (owner). */
	public static final int DURABILITY = 2_500, ENCHANTABLE = 22;
	/** One hit in four (proposed). Warm clothes halve it. */
	static final float FREEZES = 0.25F;
	/** How many ice skeletons have one, and how many of those drop it when a player kills them (proposed): one in sixty or so. */
	static final float CARRIED = 0.08F, DROPPED = 0.2F;
	private static final TagKey<EntityType<?>> NEVER = TagKey.create(Registries.ENTITY_TYPE, Xmas.id("never_frozen_solid"));

	public CrystalBow(Properties properties) {
		super(properties);
	}

	/** Is it a bow, or as good as one? For the places in the game that only know its own. */
	public static boolean counts(Object asked, ItemStack stack) {
		return asked == Items.BOW && stack.is(ModItems.CRYSTAL_BOW);
	}

	/** Those at home in the cold can't be frozen, nor the great ones. */
	static boolean canFreeze(LivingEntity who) {
		return !who.is(NEVER);
	}
}
