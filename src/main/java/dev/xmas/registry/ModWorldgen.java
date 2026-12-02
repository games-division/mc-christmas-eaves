// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.worldgen.RadiataPineFeature;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * The radiata pine feature type, and adding wild radiatas to biomes. The biome lists are tags
 * (data/xmas/tags/worldgen/biome) so server owners can change them without code.
 */
public final class ModWorldgen {
	private ModWorldgen() {}

	/** Biomes where radiatas grow among the other trees. */
	public static final TagKey<Biome> HAS_RADIATA_PINE = TagKey.create(Registries.BIOME, Xmas.id("has_radiata_pine"));
	/** Biomes with the odd radiata. */
	public static final TagKey<Biome> HAS_SPARSE_RADIATA_PINE = TagKey.create(Registries.BIOME, Xmas.id("has_sparse_radiata_pine"));

	public static final ResourceKey<PlacedFeature> TREES_RADIATA =
			ResourceKey.create(Registries.PLACED_FEATURE, Xmas.id("trees_radiata"));
	public static final ResourceKey<PlacedFeature> TREES_RADIATA_SPARSE =
			ResourceKey.create(Registries.PLACED_FEATURE, Xmas.id("trees_radiata_sparse"));

	public static void init() {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Xmas.id("radiata_pine"), RadiataPineFeature.CODEC);
		BiomeModifications.addFeature(BiomeSelectors.tag(HAS_RADIATA_PINE),
				GenerationStep.Decoration.VEGETAL_DECORATION, TREES_RADIATA);
		BiomeModifications.addFeature(BiomeSelectors.tag(HAS_SPARSE_RADIATA_PINE),
				GenerationStep.Decoration.VEGETAL_DECORATION, TREES_RADIATA_SPARSE);
	}
}
