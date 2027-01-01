// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import dev.xmas.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Snow lying on a flight of stairs (owner, 2026-12-31): on the upper half of the step and on the lower one. The game's own snow
 * needs a flat top, so it never settles there. It stands in the space above the stairs and reaches down to the lower half.
 * It has one state: how the stairs below are turned, corners included, is read from them when it's drawn, so it suits anyone's.
 */
public class StairSnowBlock extends Block {
	/** As thick as one layer of the game's snow. */
	public static final double THICK = 2 / 16.0;
	private static final VoxelShape[] SHAPES = new VoxelShape[16];

	static {
		for (int high = 0; high < 16; high++) {
			VoxelShape all = Shapes.empty();
			for (int q = 0; q < 4; q++) {
				double x = (q & 1) / 2.0, z = (q >> 1) / 2.0, y = (high >> q & 1) == 1 ? 0 : -0.5;
				all = Shapes.or(all, Shapes.box(x, y, z, x + 0.5, y + THICK, z + 0.5));
			}
			SHAPES[high] = all;
		}
	}

	public StairSnowBlock(Properties properties) {
		super(properties);
	}

	/** Can snow lie on this? Upside-down stairs have a flat top, which the game's own snow takes. */
	public static boolean holds(BlockState below) {
		return below.getBlock() instanceof StairBlock && below.getValue(StairBlock.HALF) == Half.BOTTOM && below.getFluidState().isEmpty();
	}

	/** Which quarters of the stairs are the upper ones: bit 1 for east, or 2 for south, added up and used as the bit's number. */
	public static int high(BlockState stairs) {
		if (!holds(stairs)) return 15;
		Direction front = stairs.getValue(StairBlock.FACING);
		StairsShape shape = stairs.getValue(StairBlock.SHAPE);
		int straight = half(front);
		return switch (shape) {
			case STRAIGHT -> straight;
			case OUTER_LEFT -> straight & half(front.getCounterClockWise());
			case OUTER_RIGHT -> straight & half(front.getClockWise());
			case INNER_LEFT -> straight | half(front.getCounterClockWise());
			case INNER_RIGHT -> straight | half(front.getClockWise());
		};
	}

	private static int half(Direction side) {
		return switch (side) {
			case EAST -> 0b1010;
			case WEST -> 0b0101;
			case SOUTH -> 0b1100;
			default -> 0b0011;
		};
	}

	/** Lays it on the stairs under {@code top}, if the game would lay snow there on a flat block. */
	public static void settle(LevelReader level, Biome biome, BlockPos top, java.util.function.Consumer<BlockState> put) {
		if (!level.isInsideBuildHeight(top.getY()) || !holds(level.getBlockState(top.below())) || !level.getBlockState(top).isAir()) return;
		if (biome.getPrecipitationAt(top, level.getSeaLevel()) != Biome.Precipitation.SNOW || warmth(level, top) >= 10) return;
		if (!dev.xmas.village.Village.swept(level, top)) put.accept(ModBlocks.STAIR_SNOW.defaultBlockState());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[high(level.getBlockState(pos.below()))];
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return type == PathComputationType.LAND;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return holds(level.getBlockState(pos.below()));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos from, BlockState neighbour, RandomSource random) {
		return canSurvive(state, level, pos) ? super.updateShape(state, level, ticks, pos, side, from, neighbour, random) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
	}

	/**
	 * The light that reaches it from anything hot, up to 5 blocks off. Christmas lights don't count (owner, 2026-12-31): they hang along
	 * nearly every roof, and the snow came off beside them a step at a time. It's worked out from the blocks, not the level's light, since
	 * new land has none yet: snow would settle by a lantern and then melt.
	 */
	public static int warmth(LevelReader level, BlockPos pos) {
		// Most steps have nothing hot near them, and a new village has some thirty thousand.
		boolean any = false;
		BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
		for (int x = -5; x <= 5 && !any; x++) for (int y = Math.abs(x) - 5; y <= 5 - Math.abs(x) && !any; y++) {
			int left = 5 - Math.abs(x) - Math.abs(y);
			for (int z = -left; z <= left && !any; z++) {
				near.setWithOffset(pos, x, y, z);
				if (!level.isInsideBuildHeight(near.getY())) continue;
				BlockState state = level.getBlockState(near);
				any = state.getLightEmission() > 0 && !state.is(ModBlocks.LIGHTS);
			}
		}
		if (!any) return 0;
		java.util.Set<BlockPos> seen = new java.util.HashSet<>(java.util.Set.of(pos));
		java.util.List<BlockPos> edge = java.util.List.of(pos);
		int most = 0;
		for (int far = 0; far <= 5 && !edge.isEmpty(); far++) {
			java.util.List<BlockPos> next = new java.util.ArrayList<>();
			for (BlockPos at : edge) {
				BlockState state = level.getBlockState(at);
				if (!state.is(ModBlocks.LIGHTS)) most = Math.max(most, state.getLightEmission() - far);
				if (far > 0 && (state.getLightDampening() >= 15 || state.useShapeForLightOcclusion())) continue;
				for (Direction side : Direction.values()) {
					BlockPos beside = at.relative(side);
					if (level.isInsideBuildHeight(beside.getY()) && seen.add(beside)) next.add(beside);
				}
			}
			edge = next;
		}
		return most;
	}

	/** Melts beside a bright flame, like the game's, and leaves nothing. */
	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.getBrightness(LightLayer.BLOCK, pos) <= 11 || warmth(level, pos) <= 11) return;
		level.removeBlock(pos, false);
		level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(state));
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
		return new ItemStack(Items.SNOW);
	}
}
