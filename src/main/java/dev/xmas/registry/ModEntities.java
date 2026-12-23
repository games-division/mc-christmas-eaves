// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.ornament.HungItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entities: items hung on tree branches, and wreaths on doors and walls. */
public final class ModEntities {
	private ModEntities() {}

	private static final ResourceKey<EntityType<?>> HUNG_ITEM_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("hung_item"));
	/** Like an item frame: no loot table, fixed in place, tracked within 10 chunks. */
	public static final EntityType<HungItem> HUNG_ITEM = Registry.register(BuiltInRegistries.ENTITY_TYPE, HUNG_ITEM_KEY,
			EntityType.Builder.<HungItem>of(HungItem::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.4F, 0.4F)
					.eyeHeight(0.0F)
					.clientTrackingRange(10)
					.noUpdateInterval()
					.dontTrackDeltas()
					.build(HUNG_ITEM_KEY));

	private static final ResourceKey<EntityType<?>> WREATH_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("wreath"));
	/** A holly wreath on a door or wall. Its position is never sent: both sides work it out from the block. */
	public static final EntityType<dev.xmas.ornament.Wreath> WREATH = Registry.register(BuiltInRegistries.ENTITY_TYPE, WREATH_KEY,
			EntityType.Builder.<dev.xmas.ornament.Wreath>of(dev.xmas.ornament.Wreath::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.76F, 0.76F)
					.eyeHeight(0.0F)
					.clientTrackingRange(10)
					.noUpdateInterval()
					.dontTrackDeltas()
					.build(WREATH_KEY));

	public static void init() {}
}
