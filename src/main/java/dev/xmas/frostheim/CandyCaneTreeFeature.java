// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import com.mojang.serialization.MapCodec;
import dev.xmas.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** A candy cane as big as a tree: a striped trunk that hooks over at the top, all one flavour. */
public record CandyCaneTreeFeature() implements Feature {
	public static final MapCodec<CandyCaneTreeFeature> CODEC = MapCodec.unit(CandyCaneTreeFeature::new);

	@Override
	public MapCodec<CandyCaneTreeFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getBlockState(origin.below()).isSolid()) return false;
		BlockState cane = ModBlocks.CANDY_CANE_BLOCKS.get(random.nextInt(ModBlocks.CANDY_CANE_BLOCKS.size())).defaultBlockState();
		Direction over = Direction.from2DDataValue(random.nextInt(4));
		int height = 6 + random.nextInt(5);
		int reach = height > 7 ? 3 : 2;
		int drop = height > 7 ? 3 : 2;
		for (int y = 0; y <= height; y++) {
			if (!FireplaceTravel.free(level.getBlockState(origin.above(y)))) return false;
		}
		BlockPos top = origin.above(height);
		for (int y = 0; y < height; y++) set(level, origin.above(y), cane);
		for (int i = 0; i <= reach; i++) set(level, top.relative(over, i), cane.setValue(RotatedPillarBlock.AXIS, over.getAxis()));
		for (int y = 1; y <= drop; y++) set(level, top.relative(over, reach).below(y), cane);
		return true;
	}

	static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
		if (FireplaceTravel.free(level.getBlockState(pos))) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
	}
}
