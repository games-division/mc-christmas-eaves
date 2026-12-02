// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import net.fabricmc.fabric.api.item.v1.BlockTransformerHelper;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;

/** Stripping and flammability for the radiata wood set (vanilla values). */
public final class ModContent {
	private ModContent() {}

	public static void init() {
		BlockTransformerHelper.registerStripping(ModBlocks.RADIATA_LOG, ModBlocks.STRIPPED_RADIATA_LOG);
		BlockTransformerHelper.registerStripping(ModBlocks.RADIATA_WOOD, ModBlocks.STRIPPED_RADIATA_WOOD);

		FlammableBlockRegistry fire = FlammableBlockRegistry.getDefaultInstance();
		fire.add(ModBlocks.RADIATA_LOG, 5, 5);
		fire.add(ModBlocks.RADIATA_WOOD, 5, 5);
		fire.add(ModBlocks.STRIPPED_RADIATA_LOG, 5, 5);
		fire.add(ModBlocks.STRIPPED_RADIATA_WOOD, 5, 5);
		fire.add(ModBlocks.RADIATA_ROOT_LOG, 5, 5);
		fire.add(ModBlocks.RADIATA_PLANKS, 5, 20);
		fire.add(ModBlocks.RADIATA_SLAB, 5, 20);
		fire.add(ModBlocks.STRIPPED_RADIATA_WOOD_SLAB, 5, 20);
		fire.add(ModBlocks.RADIATA_STAIRS, 5, 20);
		fire.add(ModBlocks.STRIPPED_RADIATA_WOOD_STAIRS, 5, 20);
		fire.add(ModBlocks.RADIATA_FENCE, 5, 20);
		fire.add(ModBlocks.RADIATA_FENCE_GATE, 5, 20);
		fire.add(ModBlocks.RADIATA_NEEDLES, 30, 60);
	}
}
