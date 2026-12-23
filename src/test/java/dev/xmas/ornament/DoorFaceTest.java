// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.registry.CandyCaneTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DoorFaceTest {
	@BeforeAll
	static void start() {
		CandyCaneTest.start();
	}

	private static BlockState door(Direction facing, DoorHingeSide hinge, boolean open) {
		return Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, hinge).setValue(DoorBlock.OPEN, open);
	}

	/** Just outside the door is outside its shape, just inside is in it, for every way a door can stand. */
	@Test
	void theFacesAreOnTheDoor() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			for (DoorHingeSide hinge : DoorHingeSide.values()) {
				for (boolean open : new boolean[] {false, true}) {
					BlockState s = door(facing, hinge, open);
					AABB box = s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds().expandTowards(0, 1, 0);
					for (boolean front : new boolean[] {true, false}) {
						assertTrue(box.contains(DoorFace.point(s, BlockPos.ZERO, front, -0.01)), s + " " + front);
						assertFalse(box.contains(DoorFace.point(s, BlockPos.ZERO, front, 0.01)), s + " " + front);
					}
				}
			}
		}
	}

	/** Opening turns the door a quarter about its hinge: a wreath must turn about the same corner, to the same side. */
	@Test
	void theWreathSwingsAboutTheHinge() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			for (DoorHingeSide hinge : DoorHingeSide.values()) {
				Direction toHinge = hinge == DoorHingeSide.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
				Vec3 corner = new Vec3(0.5, 1.5, 0.5).add(toHinge.getUnitVec3().scale(0.5 - 1.5 / 16))
						.add(facing.getOpposite().getUnitVec3().scale(0.5 - 1.5 / 16));
				for (boolean front : new boolean[] {true, false}) {
					Vec3 closed = DoorFace.point(door(facing, hinge, false), BlockPos.ZERO, front, 0.06).subtract(corner);
					Vec3 open = DoorFace.point(door(facing, hinge, true), BlockPos.ZERO, front, 0.06).subtract(corner);
					// Left hinge: anticlockwise from above; right hinge: clockwise.
					Vec3 turned = hinge == DoorHingeSide.LEFT ? new Vec3(closed.z, 0, -closed.x) : new Vec3(-closed.z, 0, closed.x);
					assertEquals(0, turned.distanceTo(open), 1e-6, facing + " " + hinge + " " + front);
				}
			}
		}
	}

	@Test
	void thePlacerIsInFront() {
		BlockState s = door(Direction.NORTH, DoorHingeSide.LEFT, false); // placed by someone to the south, looking north
		assertTrue(DoorFace.inFront(s, BlockPos.ZERO, new Vec3(0.5, 1.6, 3)));
		assertFalse(DoorFace.inFront(s, BlockPos.ZERO, new Vec3(0.5, 1.6, -3)));
	}
}
