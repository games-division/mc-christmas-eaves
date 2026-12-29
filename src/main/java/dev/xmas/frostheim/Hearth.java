// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The opening of a fireplace: an upright rectangle with a frame round it (the four corner blocks don't matter, as with
 * a Nether portal). {@code corner} is its lowest block, at the west or north end.
 */
public record Hearth(Direction.Axis axis, BlockPos corner, int width, int height) {
	public static final int MIN_WIDTH = 2;
	public static final int MIN_HEIGHT = 3;
	public static final int MAX = 21;

	/** The opening that {@code inside} is part of, if everything in it passes {@code filling} and it's framed all round. */
	public static Optional<Hearth> find(BlockGetter level, BlockPos inside, Direction.Axis axis, Predicate<BlockState> frame, Predicate<BlockState> filling) {
		if (!filling.test(level.getBlockState(inside))) return Optional.empty();
		Direction right = Direction.get(Direction.AxisDirection.POSITIVE, axis);
		BlockPos corner = inside;
		for (int i = 1; filling.test(level.getBlockState(corner.below())); i++) {
			if (i >= MAX) return Optional.empty();
			corner = corner.below();
		}
		for (int i = 1; filling.test(level.getBlockState(corner.relative(right, -1))); i++) {
			if (i >= MAX) return Optional.empty();
			corner = corner.relative(right, -1);
		}
		int width = 1;
		while (filling.test(level.getBlockState(corner.relative(right, width)))) {
			if (++width > MAX) return Optional.empty();
		}
		int height = 1;
		while (filling.test(level.getBlockState(corner.above(height)))) {
			if (++height > MAX) return Optional.empty();
		}
		if (width < MIN_WIDTH || height < MIN_HEIGHT) return Optional.empty();
		for (int x = 0; x < width; x++) {
			BlockPos column = corner.relative(right, x);
			if (!frame.test(level.getBlockState(column.below())) || !frame.test(level.getBlockState(column.above(height)))) return Optional.empty();
			for (int y = 0; y < height; y++) {
				if (!filling.test(level.getBlockState(column.above(y)))) return Optional.empty();
			}
		}
		for (int y = 0; y < height; y++) {
			if (!frame.test(level.getBlockState(corner.relative(right, -1).above(y))) || !frame.test(level.getBlockState(corner.relative(right, width).above(y)))) {
				return Optional.empty();
			}
		}
		return Optional.of(new Hearth(axis, corner.immutable(), width, height));
	}

	public Iterable<BlockPos> cells() {
		return BlockPos.betweenClosed(corner, corner.relative(axis, width - 1).above(height - 1));
	}
}
