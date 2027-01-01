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

	private static final ResourceKey<EntityType<?>> SNOW_PERSON_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("snowman"));
	/** A snowman or snow woman a hat has brought to life. Drops its hat and parts itself, so no loot table. */
	public static final EntityType<dev.xmas.snow.SnowPerson> SNOW_PERSON = Registry.register(BuiltInRegistries.ENTITY_TYPE, SNOW_PERSON_KEY,
			EntityType.Builder.<dev.xmas.snow.SnowPerson>of(dev.xmas.snow.SnowPerson::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.8F, 1.85F)
					.eyeHeight(1.6F)
					.clientTrackingRange(8)
					.build(SNOW_PERSON_KEY));

	private static final ResourceKey<EntityType<?>> GINGERBREAD_WITCH_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("gingerbread_witch"));
	public static final EntityType<dev.xmas.witch.GingerbreadWitch> GINGERBREAD_WITCH = Registry.register(BuiltInRegistries.ENTITY_TYPE, GINGERBREAD_WITCH_KEY,
			EntityType.Builder.<dev.xmas.witch.GingerbreadWitch>of(dev.xmas.witch.GingerbreadWitch::new, MobCategory.MONSTER)
					.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(8).notInPeaceful().build(GINGERBREAD_WITCH_KEY));
	private static final ResourceKey<EntityType<?>> ICING_BLOB_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("icing_blob"));
	public static final EntityType<dev.xmas.witch.IcingBlob> ICING_BLOB = Registry.register(BuiltInRegistries.ENTITY_TYPE, ICING_BLOB_KEY,
			EntityType.Builder.<dev.xmas.witch.IcingBlob>of(dev.xmas.witch.IcingBlob::new, MobCategory.MISC)
					.noLootTable().sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build(ICING_BLOB_KEY));

	private static EntityType<dev.xmas.village.Townsperson> townsperson(String name, float wide, float high, float eyes) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<dev.xmas.village.Townsperson>of(dev.xmas.village.Townsperson::new, MobCategory.MISC)
				.noLootTable().sized(wide, high).eyeHeight(eyes).clientTrackingRange(8).build(key));
	}

	/** The people of Santa's village. */
	public static final EntityType<dev.xmas.village.Townsperson> ELF = townsperson("elf", 0.5F, 1.25F, 1.0F);
	public static final EntityType<dev.xmas.village.Townsperson> SANTA = townsperson("santa", 0.6F, 1.95F, 1.65F);
	public static final EntityType<dev.xmas.village.Townsperson> MRS_CLAUS = townsperson("mrs_claus", 0.6F, 1.85F, 1.6F);

	private static final ResourceKey<EntityType<?>> REINDEER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("reindeer"));
	public static final EntityType<dev.xmas.reindeer.Reindeer> REINDEER = Registry.register(BuiltInRegistries.ENTITY_TYPE, REINDEER_KEY,
			EntityType.Builder.<dev.xmas.reindeer.Reindeer>of(dev.xmas.reindeer.Reindeer::new, MobCategory.CREATURE)
					.sized(1.4F, 1.9F).eyeHeight(1.75F).passengerAttachments(1.66F).clientTrackingRange(10).build(REINDEER_KEY));

	public static void init() {
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(REINDEER, dev.xmas.reindeer.Reindeer.createBaseHorseAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(REINDEER, net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
				net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dev.xmas.reindeer.Reindeer::canSpawn);
		for (EntityType<dev.xmas.village.Townsperson> type : java.util.List.of(ELF, SANTA, MRS_CLAUS)) {
			net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(type, dev.xmas.village.Townsperson.createAttributes(type));
		}
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(GINGERBREAD_WITCH,
				net.minecraft.world.entity.monster.Witch.createAttributes());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SNOW_PERSON,
				dev.xmas.snow.SnowPerson.createAttributes());
	}
}
