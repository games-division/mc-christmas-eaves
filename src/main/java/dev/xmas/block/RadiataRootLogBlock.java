// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.block.entity.RadiataRootBlockEntity;
import dev.xmas.registry.ModBlocks;
import dev.xmas.tree.RadiataShape;
import dev.xmas.tree.RadiataTree;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The bottom trunk block of a living radiata pine. It looks like an upright radiata log and has one block
 * state; the tree's seed, height, max height and frozen flag live in its block entity. Random ticks grow
 * the tree one layer at a time.
 */
public class RadiataRootLogBlock extends Block implements EntityBlock {
	/** One growth step per this many random ticks on average (about 0.55 in-game days at the default speed). */
	public static final int GROWTH_CHANCE = 8;
	/** Same light rule as a vanilla sapling, measured at the tree's top. */
	public static final int MIN_LIGHT = 9;

	public RadiataRootLogBlock(Properties props) {
		super(props);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new RadiataRootBlockEntity(pos, state);
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		return new ItemStack(ModBlocks.RADIATA_LOG_ITEM);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!(level.getBlockEntity(pos) instanceof RadiataRootBlockEntity root)) return;
		if (!root.isInitialised()) {
			ensureInitialised(level, pos, root);
			return;
		}
		if (root.frozen() || root.decorated() != 0 || root.height() >= root.maxHeight()) return;
		if (random.nextInt(GROWTH_CHANCE) != 0) return;
		tryGrow(level, pos, root);
	}

	/**
	 * A tree whose block entity couldn't be set where it was made (e.g. some worldgen paths) works out its
	 * data from its trunk, with a seed from its position.
	 */
	public static void ensureInitialised(LevelReader level, BlockPos pos, RadiataRootBlockEntity root) {
		if (root.isInitialised()) return;
		int height = RadiataTree.measureHeight(level, pos);
		long seed = RadiataTree.seedFromPos(pos);
		int max = RadiataTree.MIN_MAX_HEIGHT + (int) Math.floorMod(seed, (long) (RadiataTree.MAX_MAX_HEIGHT - RadiataTree.MIN_MAX_HEIGHT + 1));
		root.init(seed, height, max);
	}

	/** Grows the tree by one height step if it can. Returns true if it grew. */
	public static boolean tryGrow(ServerLevel level, BlockPos pos, RadiataRootBlockEntity root) {
		int h = root.height();
		int next = h + 1;
		if (next > RadiataShape.MAX_HEIGHT) return false;
		if (level.getMaxLocalRawBrightness(pos.above(next)) < MIN_LIGHT) return false;
		if (!RadiataTree.trunkIntact(level, pos, h)) return false;
		if (!RadiataTree.axisHasRoom(level, pos, RadiataShape.trunkTop(next), next - 1)) return false;
		RadiataTree.addBlocks(level, pos, root.seed(), h, next, Block.UPDATE_ALL);
		root.setHeight(next);
		return true;
	}
}
