// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.registry.ModBlocks;
import dev.xmas.tree.RadiataShape;
import dev.xmas.tree.RadiataTree;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * A wild radiata pine at a random height between {@code min_height} and {@code max_height}, built from
 * {@link RadiataShape} with an initialised root log, so it keeps growing like a planted one.
 * Heights are weighted: 30% small (4-8), 45% medium (9-14), 25% large (15-20), clamped to the range.
 */
public record RadiataPineFeature(int minHeight, int maxHeight) implements Feature {
	public static final MapCodec<RadiataPineFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.intRange(RadiataShape.MIN_HEIGHT, RadiataShape.MAX_HEIGHT).fieldOf("min_height").forGetter(RadiataPineFeature::minHeight),
			Codec.intRange(RadiataShape.MIN_HEIGHT, RadiataShape.MAX_HEIGHT).fieldOf("max_height").forGetter(RadiataPineFeature::maxHeight)
	).apply(i, RadiataPineFeature::new));

	@Override
	public MapCodec<RadiataPineFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!RadiataTree.isFree(level.getBlockState(origin))) return false;
		if (!ModBlocks.RADIATA_SAPLING.defaultBlockState().canSurvive(level, origin)) return false;
		int height = rollHeight(random);
		// Shrink to fit under whatever is above (another tree's canopy, an overhang).
		while (height >= RadiataShape.MIN_HEIGHT && !RadiataTree.axisHasRoom(level, origin, 1, height - 1)) {
			height--;
		}
		if (height < RadiataShape.MIN_HEIGHT) return false;
		int max = Math.max(height, RadiataTree.rollMaxHeight(random));
		RadiataTree.placeNew(level, origin, random.nextLong(), height, max, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		return true;
	}

	private int rollHeight(RandomSource random) {
		int roll = random.nextInt(100);
		int h;
		if (roll < 30) h = Mth.nextInt(random, 4, 8);
		else if (roll < 75) h = Mth.nextInt(random, 9, 14);
		else h = Mth.nextInt(random, 15, 20);
		return Math.clamp(h, minHeight, Math.max(minHeight, maxHeight));
	}
}
