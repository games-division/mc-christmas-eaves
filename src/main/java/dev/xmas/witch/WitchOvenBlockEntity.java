// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Nothing to remember: see {@link WitchOvenBlock#newBlockEntity}. */
public class WitchOvenBlockEntity extends BlockEntity {
	public WitchOvenBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WITCH_OVEN, pos, state);
	}
}
