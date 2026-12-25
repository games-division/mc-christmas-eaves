// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.block.entity.ChristmasTreeBlockEntity;
import dev.xmas.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The small Christmas tree (DESIGN.md §2): a column of these on the floor or a tree pot. The bottom one ({@code base}) holds the
 * tree ({@link ChristmasTreeBlockEntity}) and its renderer draws the whole fir; the ones above only keep the space and
 * give something to aim at. Breaking any of them takes the whole tree, which drops as the same Christmas tree item.
 */
public class ChristmasTreeBlock extends BaseEntityBlock {
	/** Collision: just the trunk. Outline: a narrow column, so the tree can be aimed at and broken. */
	private static final VoxelShape TRUNK = Block.box(6, 0, 6, 10, 16, 10);
	private static final VoxelShape OUTLINE = Block.box(3, 0, 3, 13, 16, 13);

	private final boolean base;

	public ChristmasTreeBlock(boolean base, Properties props) {
		super(props);
		this.base = base;
	}

	public boolean isBase() {
		return base;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return base ? new ChristmasTreeBlockEntity(pos, state) : null;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE; // drawn by the base's renderer
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return OUTLINE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return TRUNK;
	}

	@Override
	protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return Shapes.empty();
	}

	/** The base of the tree this block belongs to (itself for the base), or null if the column is broken. */
	public static BlockPos baseOf(BlockGetter level, BlockPos pos) {
		BlockPos p = pos;
		for (int i = 0; i < 8; i++) {
			BlockState s = level.getBlockState(p);
			if (!(s.getBlock() instanceof ChristmasTreeBlock t)) {
				return null;
			}
			if (t.base) {
				return p;
			}
			p = p.below();
		}
		return null;
	}

	/** Sneak and right-click with an empty hand: take off the last garland or tinsel wound round it. */
	@Override
	protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.phys.BlockHitResult hit) {
		BlockPos b = player.isSecondaryUseActive() ? baseOf(level, pos) : null;
		if (b == null || !(level.getBlockEntity(b) instanceof ChristmasTreeBlockEntity be)) {
			return net.minecraft.world.InteractionResult.PASS;
		}
		if (be.trim(0) == dev.xmas.lights.LightKind.NONE) {
			return net.minecraft.world.InteractionResult.PASS;
		}
		if (!level.isClientSide() && dev.xmas.Claims.mayBuild(player, level, b)) {
			net.minecraft.world.item.ItemStack off = be.unwind();
			if (!player.hasInfiniteMaterials()) {
				player.getInventory().placeItemBackInInventory(off, net.minecraft.util.Prediction.SERVER_ONLY);
			}
		}
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	/** Breaking a part breaks the base (which drops the tree); the parts above then go with it. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!base && !level.isClientSide()) {
			BlockPos b = baseOf(level, pos);
			if (b != null) {
				level.destroyBlock(b, !player.hasInfiniteMaterials(), player);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** A part with no tree under it goes (no drop): the tree came down. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		if (!base && dir == Direction.DOWN && !(neighbour.getBlock() instanceof ChristmasTreeBlock)) {
			return Blocks.AIR.defaultBlockState();
		}
		return state;
	}

	public static boolean isTree(BlockState state) {
		return state.is(ModBlocks.CHRISTMAS_TREE) || state.is(ModBlocks.CHRISTMAS_TREE_PART);
	}
}
