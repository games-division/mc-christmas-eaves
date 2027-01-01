// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StairSnowTest {
	@BeforeAll
	static void start() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** The quarters it takes for the upper ones are the ones the game builds up, for every way stairs can stand. */
	@Test
	void liesWhereTheStairsAre() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			for (StairsShape shape : StairsShape.values()) {
				BlockState stairs = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.SHAPE, shape);
				VoxelShape solid = stairs.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
				for (int q = 0; q < 4; q++) {
					double x = (q & 1) / 2.0, z = (q >> 1) / 2.0;
					VoxelShape upper = Shapes.box(x, 0.5, z, x + 0.5, 1, z + 0.5);
					boolean built = !Shapes.joinIsNotEmpty(upper, solid, BooleanOp.ONLY_FIRST);
					assertEquals(built, (StairSnowBlock.high(stairs) >> q & 1) == 1, facing + " " + shape + " quarter " + q);
				}
			}
		}
	}

	@Test
	void onlyOnStairsTheRightWayUp() {
		assertTrue(StairSnowBlock.holds(ModBlocks.RED_ROOF_TILE_STAIRS.defaultBlockState()));
		assertFalse(StairSnowBlock.holds(Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP)));
		assertFalse(StairSnowBlock.holds(Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.WATERLOGGED, true)));
		assertFalse(StairSnowBlock.holds(Blocks.OAK_PLANKS.defaultBlockState()));
	}

	/** The mod's lights hang along the eaves and don't melt it; a lantern does, unless there's a wall between. */
	@Test
	void christmasLightsAreCold() {
		java.util.Map<BlockPos, BlockState> there = new java.util.HashMap<>();
		net.minecraft.world.level.LevelReader level = (net.minecraft.world.level.LevelReader) java.lang.reflect.Proxy.newProxyInstance(StairSnowTest.class.getClassLoader(),
				new Class<?>[] {net.minecraft.world.level.LevelReader.class}, (self, method, args) -> switch (method.getName()) {
					case "getBlockState" -> there.getOrDefault(args[0], Blocks.AIR.defaultBlockState());
					case "isInsideBuildHeight" -> true;
					default -> throw new UnsupportedOperationException(method.getName());
				});
		there.put(BlockPos.ZERO.east(2), ModBlocks.LIGHTS.defaultBlockState().setValue(dev.xmas.block.LightsBlock.LIT, true));
		assertEquals(0, StairSnowBlock.warmth(level, BlockPos.ZERO));
		there.put(BlockPos.ZERO.west(2), Blocks.LANTERN.defaultBlockState());
		assertEquals(13, StairSnowBlock.warmth(level, BlockPos.ZERO));
		for (Direction side : Direction.values()) if (side != Direction.WEST) there.put(BlockPos.ZERO.west(2).relative(side), Blocks.STONE.defaultBlockState());
		there.put(BlockPos.ZERO.west(), Blocks.STONE.defaultBlockState());
		assertTrue(StairSnowBlock.warmth(level, BlockPos.ZERO) < 10);
	}

	@Test
	void banistersGoOnTheEdgeYouPointAt() {
		var left = dev.xmas.block.BanisterBlock.Side.LEFT;
		var right = dev.xmas.block.BanisterBlock.Side.RIGHT;
		BlockPos pos = new BlockPos(-5, 64, 7);
		var east = new net.minecraft.world.phys.Vec3(-4.1, 64, 7.5);
		var north = new net.minecraft.world.phys.Vec3(-4.5, 64, 7.1);
		assertEquals(right, dev.xmas.block.BanisterBlock.nearest(Direction.NORTH, pos, east));
		assertEquals(left, dev.xmas.block.BanisterBlock.nearest(Direction.SOUTH, pos, east));
		assertEquals(left, dev.xmas.block.BanisterBlock.nearest(Direction.EAST, pos, north));
		assertEquals(right, dev.xmas.block.BanisterBlock.nearest(Direction.WEST, pos, north));
	}
}
