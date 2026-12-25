// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ExplorationMapFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/** Everything about the witch's house that has to be registered, and where the maps to one turn up. */
public final class WitchHouses {
	private WitchHouses() {}

	public static final StructureType<WitchHouseStructure> STRUCTURE =
			Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Xmas.id("witch_house"), () -> WitchHouseStructure.CODEC);
	public static final StructureType<WitchTrailStructure> TRAIL =
			Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Xmas.id("witch_trail"), () -> WitchTrailStructure.CODEC);
	public static final StructurePieceType HOUSE_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Xmas.id("witch_house"),
			(StructurePieceType) (context, tag) -> new WitchHousePiece(context.structureTemplateManager(), tag));
	public static final StructurePieceType TRAIL_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Xmas.id("crumb_trail"),
			(StructurePieceType) (context, tag) -> new CrumbTrailPiece(tag));
	public static final StructurePieceType VILLAGE_TRAIL_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Xmas.id("village_trail"),
			(StructurePieceType) (context, tag) -> new VillageTrailPiece(tag));
	/** The house drawn on a Gingerbread Map. */
	public static final Holder<MapDecorationType> MAP_MARKER = Registry.registerForHolder(BuiltInRegistries.MAP_DECORATION_TYPE,
			ResourceKey.create(Registries.MAP_DECORATION_TYPE, Xmas.id("witch_house")), new MapDecorationType(Xmas.id("witch_house"), true, false));

	public static ResourceKey<LootTable> table(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, Xmas.id(name));
	}

	/** Structures a Gingerbread Map leads to. */
	static final TagKey<Structure> ON_MAPS = TagKey.create(Registries.STRUCTURE, Xmas.id("on_gingerbread_maps"));
	/** How far a map looks for a house, in squares of the structure's grid (the villages', 34 chunks): the same as in tools/build_data.py. */
	private static final int SEARCH = 12;

	/** Vanilla chests that may have a Gingerbread Map as well. */
	private static final Set<Identifier> MAP_CHESTS = Set.of(Identifier.withDefaultNamespace("chests/igloo_chest"),
			Identifier.withDefaultNamespace("chests/village/village_snowy_house"));

	public static void init() {
		Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, Xmas.id("near_village"), NearVillagePlacement.CODEC);
		Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, Xmas.id("witch_trail"), TrailPlacement.CODEC);
		Registry.register(BuiltInRegistries.STRUCTURE_PROCESSOR, Xmas.id("witch_house_icing"), WitchHousePiece.IcingProcessor.CODEC);
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (source.isBuiltin() && MAP_CHESTS.contains(key.identifier())) {
				table.withPool(mapPool(key.identifier().getPath().equals("chests/igloo_chest") ? 0.5F : 0.15F, registries));
			}
		});
		Nibbling.init();
		Captives.init();
	}

	/** As in data/xmas/loot_table/gingerbread_map.json, which can't be referred to from here: tables are still being read. */
	private static LootPool.Builder mapPool(float chance, HolderLookup.Provider registries) {
		HolderSet<Structure> houses = registries.lookupOrThrow(Registries.STRUCTURE).getOrThrow(ON_MAPS);
		return LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(chance)).add(LootItem.lootTableItem(ModItems.GINGERBREAD_MAP)
				.apply(ExplorationMapFunction.makeExplorationMap(houses).setMapDecoration(MAP_MARKER).setZoom((byte) 2).setSearchRadius(SEARCH)));
	}
}
