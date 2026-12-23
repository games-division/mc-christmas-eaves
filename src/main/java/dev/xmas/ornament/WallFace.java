// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The side of an ordinary block, for hanging a wreath on: on its actual surface, so it sits right on fences and slabs too. */
public final class WallFace {
	private WallFace() {}

	/**
	 * A point {@code out} blocks in front of the middle of this side of the block, or null if nothing can hang there: the
	 * block has nothing solid to it (air, a flower), or another block covers that side.
	 */
	public static @Nullable Vec3 point(BlockGetter level, BlockPos pos, Direction side, double out) {
		BlockState state = level.getBlockState(pos);
		VoxelShape shape = state.getShape(level, pos);
		if (shape.isEmpty() || state.getCollisionShape(level, pos).isEmpty()) {
			return null;
		}
		AABB box = shape.bounds();
		double surface = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(side.getAxis()) : 1 - box.min(side.getAxis());
		BlockPos front = pos.relative(side);
		if (surface > 0.95 && level.getBlockState(front).isFaceSturdy(level, front, side.getOpposite())) {
			return null;
		}
		Vec3 middle = box.getCenter();
		double toSurface = (side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(side.getAxis()) - middle.get(side.getAxis())
				: middle.get(side.getAxis()) - box.min(side.getAxis()));
		return Vec3.atLowerCornerOf(pos).add(middle).add(side.getUnitVec3().scale(toSurface + out));
	}
}
