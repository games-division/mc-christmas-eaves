// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The Frost Giants' villages, as built by tools/build_giants.py. */
class GiantsTest {
	@BeforeAll
	static void start() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		dev.xmas.registry.ModBlocks.init();
	}

	@Test
	void everyVillageHasGiantsWithRoomToSit() {
		for (String look : Hamlets.GIANTS.looks) {
			int giants = 0;
			for (int i = -Hamlets.TILES; i <= Hamlets.TILES; i++) {
				for (int j = -Hamlets.TILES; j <= Hamlets.TILES; j++) {
					VillageTile tile = VillageTile.load(i, j, look);
					if (tile == null) continue;
					for (int n = 0; n < tile.giants().size(); n++) {
						var at = tile.giants().getCompoundOrEmpty(n);
						BlockPos seat = new BlockPos(i * 16 - 8 + at.getIntOr("x", 0), at.getIntOr("y", 0), j * 16 - 8 + at.getIntOr("z", 0));
						for (int up = 0; up < 8; up++) assertTrue(VillageTile.planned(look, seat.above(up)).isAir(), look + " " + seat.above(up));
						assertFalse(VillageTile.planned(look, seat.below()).isAir(), look + " " + seat);
						giants++;
					}
				}
			}
			assertEquals(5, giants, look);
		}
	}

	@Test
	void thePlanIsFoundAgainWhicheverWayItFaces() {
		for (int turns = 0; turns < 4; turns++) {
			Village.Site site = new Village.Site(-7, 12, 80, turns, "giants_1");
			for (BlockPos plan : new BlockPos[] {BlockPos.ZERO, new BlockPos(13, 4, -29), new BlockPos(-40, 1, 7)}) assertEquals(plan, site.toPlan(site.onPlan(plan.getX(), plan.getY(), plan.getZ())), "turned " + turns);
		}
	}

	@Test
	void theirNumbersAreNeverAnElfVillages() {
		assertTrue(Hamlets.is("giants_2") && Hamlets.is("hamlet_1") && !Hamlets.is("giants"));
		Village.Site giants = new Village.Site(-45, 90, 70, 0, "giants_1"), elves = new Village.Site(-45, 90, 70, 0, "hamlet_1");
		assertEquals(Hamlets.GIANTS, Hamlets.of(giants));
		assertTrue(Hamlets.GIANTS.number(giants) > 0 && Hamlets.GIANTS.number(giants) < 1 << 30);
		assertTrue(Hamlets.ELVES.number(elves) >= 1 << 30);
	}

	@Test
	void theirMugsAreWhereThePlanSaysTheyAre() {
		BlockState fire = VillageTile.planned("giants_1", new BlockPos(0, 1, 0));
		assertNotNull(fire);
		assertEquals(Blocks.CAMPFIRE, fire.getBlock());
		assertTrue(VillageTile.planned("giants_1", new BlockPos(0, 60, 0)).isAir());
	}
}
