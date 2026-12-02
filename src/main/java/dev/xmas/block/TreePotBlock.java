// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A large pot for a Christmas tree: one block state, no block entity. Using a Christmas tree item on it
 * rebuilds the tree on top, frozen. The tree is not tied to the pot: breaking the pot leaves the tree
 * standing (still frozen); taking the tree with an XMAS axe leaves the pot.
 */
public class TreePotBlock extends Block {
	/** A tapered body with a wide rim; the rim reaches the top of the block, so the root log sits flush on it. */
	private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 12, 14), Block.box(1, 12, 1, 15, 16, 15));

	public TreePotBlock(Properties props) {
		super(props);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}
}
