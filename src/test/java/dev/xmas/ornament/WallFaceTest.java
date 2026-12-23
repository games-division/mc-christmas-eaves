// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.xmas.registry.CandyCaneTest;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WallFaceTest {
	@BeforeAll
	static void start() {
		CandyCaneTest.start();
	}

	private record World(Map<BlockPos, BlockState> blocks) implements BlockGetter {
		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Override
		public int getHeight() {
			return 16;
		}

		@Override
		public int getMinY() {
			return 0;
		}
	}

	private static World with(Block block) {
		return new World(Map.of(BlockPos.ZERO, block.defaultBlockState()));
	}

	private static void at(double x, double y, double z, Vec3 p) {
		assertNotNull(p);
		assertEquals(0, p.distanceTo(new Vec3(x, y, z)), 1e-6, p.toString());
	}

	@Test
	void sitsOnTheSurface() {
		at(0.5, 0.5, -0.1, WallFace.point(with(Blocks.STONE), BlockPos.ZERO, Direction.NORTH, 0.1));
		at(1.1, 0.5, 0.5, WallFace.point(with(Blocks.GLASS), BlockPos.ZERO, Direction.EAST, 0.1));
		at(0.5, 0.25, 1.1, WallFace.point(with(Blocks.STONE_SLAB), BlockPos.ZERO, Direction.SOUTH, 0.1));
		at(0.275, 0.5, 0.5, WallFace.point(with(Blocks.OAK_FENCE), BlockPos.ZERO, Direction.WEST, 0.1));
	}

	@Test
	void needsSomethingSolidAndUncovered() {
		assertNull(WallFace.point(with(Blocks.AIR), BlockPos.ZERO, Direction.NORTH, 0.1));
		assertNull(WallFace.point(with(Blocks.POPPY), BlockPos.ZERO, Direction.NORTH, 0.1));
		World covered = new World(Map.of(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), BlockPos.ZERO.north(), Blocks.STONE.defaultBlockState()));
		assertNull(WallFace.point(covered, BlockPos.ZERO, Direction.NORTH, 0.1));
		assertNotNull(WallFace.point(covered, BlockPos.ZERO, Direction.SOUTH, 0.1));
	}
}
