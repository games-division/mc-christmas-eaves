// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Santa's village: one design, turned any of four ways. */
class VillageTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	/** Neighbours on the plan are neighbours in the world, on the side the blocks are turned to. */
	@Test
	void turnsWithoutTearing() {
		for (int turns = 0; turns < 4; turns++) {
			Village.Site site = new Village.Site(40, -25, 70, turns, "cream");
			for (int x = -40; x < 40; x += 3) {
				for (int z = -40; z < 40; z++) {
					BlockPos here = site.onPlan(x, 0, z);
					assertEquals(here.relative(site.rotation().rotate(net.minecraft.core.Direction.SOUTH)), site.onPlan(x, 0, z + 1));
					assertEquals(here.relative(site.rotation().rotate(net.minecraft.core.Direction.EAST)), site.onPlan(x + 1, 0, z));
				}
			}
			assertArrayEquals(new int[] {5, -3}, Village.turn(Village.turn(5, -3, turns)[0], Village.turn(5, -3, turns)[1], -turns));
			assertEquals(Rotation.values()[turns], site.rotation());
		}
	}

	/** Every file can be read, every block in it exists, and the gates' two doors are whole. */
	@Test
	void everyTileLoads() {
		for (String look : Village.LOOKS) {
		int tiles = 0, doors = 0;
		for (int i = -Village.TILES; i <= Village.TILES; i++) {
			for (int j = -Village.TILES; j <= Village.TILES; j++) {
				VillageTile tile = VillageTile.load(i, j, look);
				if (tile == null) continue;
				tiles++;
				assertEquals(256, tile.edge().length);
				assertEquals(0, tile.blocks().length % 256);
				for (int n = 0; n < tile.palette().length; n++) assertFalse(n > 0 && tile.palette()[n].is(Blocks.AIR), "an unknown block in " + i + ", " + j);
				for (byte b : tile.blocks()) if (tile.palette()[b & 0xFF].is(dev.xmas.registry.ModBlocks.GRAND_DOOR)) doors++;
			}
		}
		assertTrue(tiles > 200, "tiles: " + tiles);
		assertEquals(2 * dev.xmas.door.GrandDoorBlock.GRAND.parts().size(), doors, look);
		}
	}

	/** The other looks are there, and are only the workshop: the town is the same in all of them. */
	@Test
	void looksDiffer() {
		for (String look : Village.LOOKS.subList(1, Village.LOOKS.size())) {
			int other = 0;
			for (int i = -Village.TILES; i <= Village.TILES; i++) {
				for (int j = -Village.TILES; j <= Village.TILES; j++) {
					VillageTile plain = VillageTile.load(i, j, "cream"), tile = VillageTile.load(i, j, look);
					assertEquals(plain == null, tile == null);
					if (plain == null || java.util.Arrays.equals(plain.blocks(), tile.blocks()) && java.util.Arrays.equals(plain.palette(), tile.palette())) continue;
					other++;
					assertTrue(Math.abs(i) <= 4 && j < 0, look + " differs at " + i + ", " + j);
				}
			}
			assertTrue(other > 10, look + ": " + other);
		}
	}

	/** A village from before there were looks keeps the one it was built with. */
	@Test
	void oldVillagesStayCream() {
		com.google.gson.JsonObject old = new com.google.gson.JsonObject();
		for (String k : new String[] {"x", "z", "y", "turns"}) old.addProperty(k, 1);
		assertEquals("cream", Village.Site.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, old).getOrThrow().look());
	}
}
