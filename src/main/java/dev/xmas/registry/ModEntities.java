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

	private static final ResourceKey<EntityType<?>> FROST_GIANT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("frost_giant"));
	public static final EntityType<dev.xmas.giant.FrostGiant> FROST_GIANT = Registry.register(BuiltInRegistries.ENTITY_TYPE, FROST_GIANT_KEY,
			EntityType.Builder.<dev.xmas.giant.FrostGiant>of(dev.xmas.giant.FrostGiant::new, MobCategory.MISC)
					.sized(2.4F, 7F).eyeHeight(5.9F).clientTrackingRange(10).build(FROST_GIANT_KEY));
	private static final ResourceKey<EntityType<?>> ICE_BOULDER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id("ice_boulder"));
	public static final EntityType<dev.xmas.giant.IceBoulder> ICE_BOULDER = Registry.register(BuiltInRegistries.ENTITY_TYPE, ICE_BOULDER_KEY,
			EntityType.Builder.<dev.xmas.giant.IceBoulder>of(dev.xmas.giant.IceBoulder::new, MobCategory.MISC)
					.noLootTable().sized(0.9F, 0.9F).clientTrackingRange(6).updateInterval(5).build(ICE_BOULDER_KEY));

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Xmas.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	/** The cold ones of Frostheim (FROSTHEIM.md). */
	public static final EntityType<dev.xmas.frost.Freeze> FREEZE = register("freeze",
			EntityType.Builder.<dev.xmas.frost.Freeze>of(dev.xmas.frost.Freeze::new, MobCategory.MONSTER).sized(0.7F, 1.9F).eyeHeight(1.6F).clientTrackingRange(8).notInPeaceful());
	public static final EntityType<dev.xmas.frost.WinterPiglin> WINTER_PIGLIN = register("winter_piglin",
			EntityType.Builder.<dev.xmas.frost.WinterPiglin>of(dev.xmas.frost.WinterPiglin::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.79F).clientTrackingRange(8).notInPeaceful());
	public static final EntityType<dev.xmas.frost.WinterZombiePiglin> WINTER_ZOMBIE_PIGLIN = register("winter_zombie_piglin",
			EntityType.Builder.<dev.xmas.frost.WinterZombiePiglin>of(dev.xmas.frost.WinterZombiePiglin::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.79F).clientTrackingRange(8).notInPeaceful());
	public static final EntityType<dev.xmas.frost.IceSkeleton> ICE_SKELETON = register("ice_skeleton",
			EntityType.Builder.<dev.xmas.frost.IceSkeleton>of(dev.xmas.frost.IceSkeleton::new, MobCategory.MONSTER).sized(0.6F, 1.99F).eyeHeight(1.74F).clientTrackingRange(8).notInPeaceful());
	/** The animals of the frozen sea (owner). */
	public static final EntityType<dev.xmas.sea.Penguin> PENGUIN = register("penguin",
			EntityType.Builder.<dev.xmas.sea.Penguin>of(dev.xmas.sea.Penguin::new, MobCategory.CREATURE).sized(0.5F, 0.95F).eyeHeight(0.8F).clientTrackingRange(8));
	public static final EntityType<dev.xmas.sea.Seal> SEAL = register("seal",
			EntityType.Builder.<dev.xmas.sea.Seal>of(dev.xmas.sea.Seal::new, MobCategory.CREATURE).sized(0.9F, 0.6F).eyeHeight(0.45F).clientTrackingRange(8));
	public static final EntityType<dev.xmas.sea.SeaLion> SEA_LION = register("sea_lion",
			EntityType.Builder.<dev.xmas.sea.SeaLion>of(dev.xmas.sea.SeaLion::new, MobCategory.CREATURE).sized(1.0F, 1.0F).eyeHeight(0.85F).clientTrackingRange(8));
	public static final EntityType<dev.xmas.sea.Walrus> WALRUS = register("walrus",
			EntityType.Builder.<dev.xmas.sea.Walrus>of(dev.xmas.sea.Walrus::new, MobCategory.CREATURE).sized(1.5F, 1.4F).eyeHeight(1.0F).clientTrackingRange(10));
	/** The big cats of the snow (owner), and the yeti. */
	public static final EntityType<dev.xmas.cat.SnowLeopard> SNOW_LEOPARD = register("snow_leopard",
			EntityType.Builder.<dev.xmas.cat.SnowLeopard>of(dev.xmas.cat.SnowLeopard::new, MobCategory.CREATURE).sized(0.8F, 0.95F).eyeHeight(0.8F).clientTrackingRange(10));
	public static final EntityType<dev.xmas.cat.SnowTiger> SNOW_TIGER = register("snow_tiger",
			EntityType.Builder.<dev.xmas.cat.SnowTiger>of(dev.xmas.cat.SnowTiger::new, MobCategory.CREATURE).sized(1.2F, 1.4F).eyeHeight(1.15F).clientTrackingRange(10));
	public static final EntityType<dev.xmas.yeti.Yeti> YETI = register("yeti",
			EntityType.Builder.<dev.xmas.yeti.Yeti>of(dev.xmas.yeti.Yeti::new, MobCategory.MONSTER).sized(1.9F, 3.4F).eyeHeight(2.7F).clientTrackingRange(10));
	/** Hostile gingerbread men (owner), of the candy forest. */
	public static final EntityType<dev.xmas.frostheim.GingerbreadMan> GINGERBREAD_MAN = register("gingerbread_man",
			EntityType.Builder.<dev.xmas.frostheim.GingerbreadMan>of(dev.xmas.frostheim.GingerbreadMan::new, MobCategory.MONSTER).sized(0.7F, 1.95F).eyeHeight(1.65F).clientTrackingRange(8).notInPeaceful());
	public static final EntityType<dev.xmas.frost.IceShard> ICE_SHARD = register("ice_shard",
			EntityType.Builder.<dev.xmas.frost.IceShard>of(dev.xmas.frost.IceShard::new, MobCategory.MISC).noLootTable().sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(5));
	public static final EntityType<dev.xmas.frost.FrostBolt> FROST_BOLT = register("frost_bolt",
			EntityType.Builder.<dev.xmas.frost.FrostBolt>of(dev.xmas.frost.FrostBolt::new, MobCategory.MISC).noLootTable().sized(0.35F, 0.35F).clientTrackingRange(4).updateInterval(5));

	public static void init() {
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(FREEZE, dev.xmas.frost.Freeze.createAttributes());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(WINTER_PIGLIN, dev.xmas.frost.WinterPiglin.createAttributes());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(WINTER_ZOMBIE_PIGLIN, dev.xmas.frost.WinterZombiePiglin.createAttributes());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(ICE_SKELETON, dev.xmas.frost.IceSkeleton.createAttributes());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(GINGERBREAD_MAN, dev.xmas.frostheim.GingerbreadMan.createAttributes());
		var ground = net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND;
		var open = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(PENGUIN, dev.xmas.sea.Penguin.createAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(PENGUIN, net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS, open, dev.xmas.sea.SeaAnimal::canSpawn);
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SEAL, dev.xmas.sea.Seal.createAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(SEAL, net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS, open, dev.xmas.sea.SeaAnimal::canSpawn);
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SEA_LION, dev.xmas.sea.SeaLion.createAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(SEA_LION, net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS, open, dev.xmas.sea.SeaAnimal::canSpawn);
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(WALRUS, dev.xmas.sea.Walrus.createAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(WALRUS, net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS, open, dev.xmas.sea.SeaAnimal::canSpawn);
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SNOW_LEOPARD, dev.xmas.cat.SnowLeopard.createAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(SNOW_LEOPARD, net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS, open, dev.xmas.cat.SnowCat::canSpawn);
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SNOW_TIGER, dev.xmas.cat.SnowTiger.createAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(SNOW_TIGER, net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS, open, dev.xmas.cat.SnowCat::canSpawn);
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(YETI, dev.xmas.yeti.Yeti.createAttributes());
		net.minecraft.world.entity.SpawnPlacements.register(GINGERBREAD_MAN, ground, open, dev.xmas.frostheim.GingerbreadMan::canSpawn);
		net.minecraft.world.entity.SpawnPlacements.register(FREEZE, ground, open, net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules);
		net.minecraft.world.entity.SpawnPlacements.register(WINTER_PIGLIN, ground, open, dev.xmas.frost.WinterPiglin::canSpawn);
		net.minecraft.world.entity.SpawnPlacements.register(WINTER_ZOMBIE_PIGLIN, ground, open, dev.xmas.frost.WinterZombiePiglin::canSpawn);
		net.minecraft.world.entity.SpawnPlacements.register(ICE_SKELETON, ground, open, dev.xmas.frost.IceSkeleton::canSpawn);
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(FROST_GIANT, dev.xmas.giant.FrostGiant.createAttributes());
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
