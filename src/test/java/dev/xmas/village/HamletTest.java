// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.registry.ModBlocks;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The elves' small villages, and the way home from Santa's. */
class HamletTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	private static BlockState block(String look, BlockPos plan) {
		VillageTile tile = VillageTile.load(Math.floorDiv(plan.getX() + 8, 16), Math.floorDiv(plan.getZ() + 8, 16), look);
		int n = (plan.getY() - tile.y()) * 256 + Math.floorMod(plan.getZ() + 8, 16) * 16 + Math.floorMod(plan.getX() + 8, 16);
		return n < tile.blocks().length ? tile.palette()[tile.blocks()[n] & 0xFF] : Blocks.AIR.defaultBlockState();
	}

	@Test
	void everyTileLoads() {
		for (String look : Hamlets.ELVES.looks) {
			int tiles = 0;
			for (int i = -Hamlets.TILES; i <= Hamlets.TILES; i++) {
				for (int j = -Hamlets.TILES; j <= Hamlets.TILES; j++) {
					VillageTile tile = VillageTile.load(i, j, look);
					if (tile == null) continue;
					tiles++;
					for (int n = 1; n < tile.palette().length; n++) assertFalse(tile.palette()[n].is(Blocks.AIR), "an unknown block in " + look + " " + i + ", " + j);
				}
			}
			assertTrue(tiles > 40, look + ": " + tiles);
		}
	}

	/** Everyone's bed is where they think it is, and every way starts and ends in the right place. */
	@Test
	void elvesLiveThere() throws Exception {
		try (var in = new InputStreamReader(HamletTest.class.getResourceAsStream("/assets/xmas/lang/en_us.json"), StandardCharsets.UTF_8)) {
			var lang = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
			for (String look : Hamlets.ELVES.looks) {
				List<Townsfolk.Resident> all = Townsfolk.all(look);
				Set<BlockPos> beds = new HashSet<>();
				assertEquals(11, all.size());
				for (Townsfolk.Resident r : all) {
					assertEquals("elf", r.kind());
					for (int i = 1; i <= Townsperson.LINES; i++) assertTrue(lang.has("xmas.folk." + r.job() + "." + i), r.job());
					BlockPos bed = r.places().stream().filter(p -> p.doing() == Doing.SLEEP).findFirst().orElseThrow().on();
					assertTrue(beds.add(bed));
					assertTrue(block(look, bed).getBlock() instanceof net.minecraft.world.level.block.BedBlock, r.name() + " in " + look + " sleeps on " + block(look, bed));
					for (var s : r.day()) for (int i = 0; i < s.places().length; i++) {
						int from = s.places()[i], to = s.places()[(i + 1) % s.places().length];
						if (from != to && !r.places().get(from).at().equals(r.places().get(to).at())) assertNotNull(r.way(from, to), r.name());
					}
				}
				assertEquals(1, all.stream().filter(r -> r.trades().equals("hamlet_pathfinder")).count());
			}
			for (int i = 1; i <= Townsperson.WAY_LINES; i++) assertTrue(lang.has("xmas.folk.way." + i));
			for (int i = 0; i < 8; i++) assertTrue(lang.has("xmas.folk.compass." + i));
			for (String far : List.of("near", "some", "long", "very_long")) assertTrue(lang.has("xmas.folk.far." + far));
		}
	}

	/** Whichever way round it is, the middle of the plan is in the middle chunk. */
	@Test
	void standsWhereItShould() {
		for (int turns = 0; turns < 4; turns++) {
			Village.Site site = new Village.Site(40, -25, 70, turns, "hamlet_1");
			BlockPos middle = site.onPlan(0, 0, 0);
			assertEquals(40, middle.getX() >> 4);
			assertEquals(-25, middle.getZ() >> 4);
			assertTrue(site.covers(44, -29, 0) && !site.covers(45, -25, 0));
			assertTrue(VillageTile.stands(site, 40, -25).cardinality() == 256, "all of the middle's theirs");
		}
	}

	/** The inn's fireplace: one, two wide and three high, in every look. */
	@Test
	void oneFireLeadsHome() {
		for (String look : Village.LOOKS) {
			int fire = 0;
			for (int i = -Village.TILES; i <= Village.TILES; i++) {
				for (int j = -Village.TILES; j <= Village.TILES; j++) {
					VillageTile tile = VillageTile.load(i, j, look);
					if (tile != null) for (byte b : tile.blocks()) if (tile.palette()[b & 0xFF].is(ModBlocks.FIREPLACE_PORTAL)) fire++;
				}
			}
			assertEquals(6, fire, look);
		}
	}

	@Test
	void whatMayBeUsed() throws Exception {
		try (var in = new InputStreamReader(HamletTest.class.getResourceAsStream("/data/xmas/tags/block/village_usable.json"), StandardCharsets.UTF_8)) {
			String tag = in.readAllAsString();
			for (String not : List.of("chest\"", "barrel", "shelf", "trapdoor", "anvil", "furnace")) assertFalse(tag.replace("ender_chest", "").contains(not), not);
		}
	}
}
