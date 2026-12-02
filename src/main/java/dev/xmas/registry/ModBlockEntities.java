// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.block.entity.RadiataRootBlockEntity;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Block entity types. */
public final class ModBlockEntities {
	private ModBlockEntities() {}

	public static final BlockEntityType<RadiataRootBlockEntity> RADIATA_ROOT = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Xmas.id("radiata_root"),
			new BlockEntityType<>(RadiataRootBlockEntity::new, Set.of(ModBlocks.RADIATA_ROOT_LOG)));

	public static void init() {}
}
