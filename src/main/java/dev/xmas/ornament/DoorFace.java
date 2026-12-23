// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.Vec3;

/**
 * Where the two faces of a door are, open or closed. The front is the side the player who placed it stood on; it's the
 * same side of the door itself however far it swings.
 */
public final class DoorFace {
	private DoorFace() {}

	/** From the middle of the block to the middle of the 3-pixel-thick door, and from there to its faces. */
	private static final double SLAB = 6.5 / 16, HALF_THICKNESS = 1.5 / 16;

	/** The door lies against the block side opposite this. */
	private static Direction swung(BlockState door) {
		Direction facing = door.getValue(DoorBlock.FACING);
		if (!door.getValue(DoorBlock.OPEN)) {
			return facing;
		}
		return door.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT ? facing.getCounterClockWise() : facing.getClockWise();
	}

	/** Which way this side of the door looks now. The front looks out of the block when closed, and into it when open. */
	public static Direction normal(BlockState door, boolean front) {
		Direction swung = swung(door);
		return door.getValue(DoorBlock.OPEN) == front ? swung : swung.getOpposite();
	}

	/** A point {@code out} blocks in front of the middle of this side of the door's top half. */
	public static Vec3 point(BlockState door, BlockPos lower, boolean front, double out) {
		return new Vec3(lower.getX() + 0.5, lower.getY() + 1.5, lower.getZ() + 0.5)
				.add(swung(door).getUnitVec3().scale(-SLAB))
				.add(normal(door, front).getUnitVec3().scale(HALF_THICKNESS + out));
	}

	/** Is this point on the front side of the door? */
	public static boolean inFront(BlockState door, BlockPos lower, Vec3 eye) {
		return eye.subtract(point(door, lower, true, -HALF_THICKNESS)).dot(normal(door, true).getUnitVec3()) > 0;
	}
}
