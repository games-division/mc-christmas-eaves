// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import static org.junit.jupiter.api.Assertions.*;

import dev.xmas.frost.Castle;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CastleTest {
	@BeforeAll
	static void start() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		dev.xmas.registry.ModBlocks.init();
	}

	@Test
	void everybodyHasSomewhereToStand() {
		for (String look : Hamlets.CASTLES.looks) {
			int piglins = 0, freezes = 0, spawners = 0;
			for (int i = -Hamlets.CASTLE_TILES; i <= Hamlets.CASTLE_TILES; i++) {
				for (int j = -Hamlets.CASTLE_TILES; j <= Hamlets.CASTLE_TILES; j++) {
					VillageTile tile = VillageTile.load(i, j, look);
					if (tile == null) continue;
					for (int n = 0; n < tile.entities().size(); n++) if (tile.entities().getCompoundOrEmpty(n).getCompoundOrEmpty("nbt").getStringOr("id", "").equals("minecraft:mob_spawner")) spawners++;
					for (int n = 0; n < tile.garrison().size(); n++) {
						var at = tile.garrison().getCompoundOrEmpty(n);
						BlockPos post = new BlockPos(i * 16 - 8 + at.getIntOr("x", 0), at.getIntOr("y", 0), j * 16 - 8 + at.getIntOr("z", 0));
						for (int up = 0; up < 2; up++) assertFalse(VillageTile.planned(look, post.above(up)).isSolid(), look + " " + post.above(up));
						if (at.getIntOr("kind", 0) == Castle.FREEZE) {
							freezes++;
							continue;
						}
						assertTrue(VillageTile.planned(look, post.below()).isSolid(), look + " " + post);
						piglins++;
					}
				}
			}
			assertEquals(3, freezes, look);
			assertEquals(1, spawners, look);
			assertTrue(piglins >= 20 && piglins <= 26, look + " " + piglins);
		}
	}

	@Test
	void theLandMeetsItAtTheRightHeight() {
		assertEquals(0, Hamlets.rises(60));
		assertEquals(20, Hamlets.rises(-60));
		for (int j = -Hamlets.CASTLE_TILES; j <= Hamlets.CASTLE_TILES; j++) { // its west side, top to bottom
			VillageTile tile = VillageTile.load(-Hamlets.CASTLE_TILES, j, "castle_1");
			if (tile == null) continue;
			for (int z = 0; z < 16; z++) assertEquals(Hamlets.rises(j * 16 - 8 + z), tile.rim()[z * 16 + 15], 1, "z " + (j * 16 - 8 + z));
		}
	}

	@Test
	void itIsItsOwnKind() {
		Village.Site castle = new Village.Site(-45, 90, 70, 1, "castle_2");
		assertEquals(Hamlets.CASTLES, Hamlets.of(castle));
		assertEquals(5, castle.tiles());
		int number = Hamlets.CASTLES.number(castle);
		assertTrue(number >= 1 << 28 && number < 1 << 29);
		assertEquals(Blocks.SPAWNER, VillageTile.planned("castle_1", new BlockPos(0, 35, -29)).getBlock());
		assertTrue(dev.xmas.village.VillageTile.planned("castle_1", new BlockPos(0, 1, 60)).isAir());
	}
}
