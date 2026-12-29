// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.block.LightsBlock;
import dev.xmas.registry.CandyCaneTest;
import dev.xmas.registry.ModItems;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class IcingTest {
	private static final float[] FULL = {0, 0, 0, 16, 16, 16};
	/** A stair: the lower half, and the upper half at the back (south). */
	private static final List<float[]> STAIR = List.of(new float[] {0, 0, 0, 16, 8, 16}, new float[] {0, 8, 8, 16, 16, 16});

	@BeforeAll
	static void start() {
		CandyCaneTest.start();
	}

	private static List<Icing.Bead> line(List<float[]> boxes, int host, int side) {
		return Icing.beads(boxes, host, side, false).stream().filter(b -> !b.blob()).toList();
	}

	@Test
	void everyPlaceHasItsOwnNumberAndColour() {
		Set<Integer> seen = new HashSet<>();
		Icing all = Icing.NONE;
		for (int host = 0; host < 6; host++) {
			for (int side = 0; side < 6; side++) {
				if (host >> 1 == side >> 1) {
					int h = host, s = side;
					assertThrows(IllegalArgumentException.class, () -> Icing.place(h, s));
					continue;
				}
				int p = Icing.place(host, side);
				assertTrue(seen.add(p) && p >= 0 && p < Icing.PLACES);
				assertEquals(host, Icing.host(p));
				assertEquals(side, Icing.side(p));
				all = all.with(p, p % 16);
			}
		}
		for (int p = 0; p < Icing.PLACES; p++) {
			assertEquals(p % 16, all.colour(p));
			assertEquals(-1, all.with(p, -1).colour(p));
			assertEquals(all, all.with(p, -1).with(p, p % 16));
		}
		assertTrue(Icing.NONE.with(23, 15).with(23, -1).isEmpty());
	}

	@Test
	void onAFullBlockItRunsAlongTheFacesEdge() {
		List<Icing.Bead> top = line(List.of(FULL), Edges.SOUTH, Edges.UP); // the block south of the cell, the top of its near face
		assertEquals(1, top.size());
		Icing.Bead b = top.getFirst();
		assertEquals(0, b.x0());
		assertEquals(16, b.x1());
		assertTrue(b.y0() < 16 && b.y1() > 16 && b.y1() < 17);
		assertTrue(b.z0() < 16 && b.z0() > 14 && b.z1() > 16 && b.z1() < 17); // stands out into the cell, and touches the block
		assertEquals(4, Icing.beads(List.of(FULL), Edges.SOUTH, Edges.UP, false).stream().filter(Icing.Bead::blob).count());
	}

	/** Red along the bottom of one block and green along the top of the one below: neither goes past the join. */
	@Test
	void linesOnEitherSideOfAJoinDontOverlap() {
		for (Icing.Bead b : Icing.beads(List.of(FULL), Edges.SOUTH, Edges.UP, true)) {
			assertTrue(b.y1() <= 16);
		}
		for (Icing.Bead b : Icing.beads(List.of(FULL), Edges.SOUTH, Edges.DOWN, true)) {
			assertTrue(b.y0() >= 0);
		}
		// A slab's top is nowhere near the block above it, so nothing is cut off there.
		List<float[]> slab = List.of(new float[] {0, 0, 0, 16, 8, 16});
		assertEquals(Icing.beads(slab, Edges.SOUTH, Edges.UP, false), Icing.beads(slab, Edges.SOUTH, Edges.UP, true));
	}

	@Test
	void onASlabItFollowsTheRealTop() {
		List<float[]> slab = List.of(new float[] {0, 0, 0, 16, 8, 16});
		Icing.Bead side = line(slab, Edges.EAST, Edges.UP).getFirst();
		assertTrue(side.y0() < 8 && side.y1() > 8 && side.y1() < 9);
		Icing.Bead above = line(slab, Edges.DOWN, Edges.NORTH).getFirst(); // from the cell above, down on the slab
		assertTrue(above.y0() < -8 && above.y1() > -8 && above.y1() < -6);
	}

	/** The gable end of a stair roof: along the low step, up the riser, along the high one. */
	@Test
	void itClimbsTheEndOfAStair() {
		List<Icing.Bead> gable = line(STAIR, Edges.EAST, Edges.UP);
		assertEquals(3, gable.size());
		assertTrue(gable.stream().anyMatch(b -> b.z0() == 0 && b.z1() == 8 && b.y1() > 8 && b.y1() < 9));
		assertTrue(gable.stream().anyMatch(b -> b.z0() == 8 && b.z1() == 16 && b.y1() > 16));
		assertTrue(gable.stream().anyMatch(b -> b.y0() == 8 && b.y1() == 16 && b.z0() < 8 && b.z1() > 8));
		// Along the lip of the step, from above; and the back's top from the front.
		Icing.Bead lip = line(STAIR, Edges.DOWN, Edges.NORTH).getFirst();
		assertTrue(lip.y0() < -8 && lip.y1() > -8 && lip.z0() < 0 && lip.z1() < 2);
		Icing.Bead top = line(STAIR, Edges.SOUTH, Edges.UP).getFirst();
		assertTrue(top.y1() > 16 && top.z1() > 24 && top.z0() < 24);
	}

	@Test
	void itSharesTheCellWithLightsAndComesBackWhenBroken() {
		int edge = Edges.of(Edges.UP, Edges.NORTH), place = Icing.place(Edges.NORTH, Edges.UP);
		LightsData iced = LightsData.EMPTY.withIcing(place, DyeColor.RED.getId());
		assertFalse(iced.isEmpty());
		assertFalse(iced.hasLights()); // never part of a controller's strand
		assertFalse(iced.taken(edge, false) || iced.taken(edge, true));
		assertEquals(1 << edge, iced.icing().edgeMask());
		LightsData both = iced.withEdge(edge, LightKind.MULTI.id).withTrim(edge, LightKind.GARLAND.id)
				.withDrape(Edges.WEST, LightKind.ICICLE.id, LightsData.Piece.SINGLE, 0).withIcing(Icing.place(Edges.DOWN, Edges.EAST), DyeColor.RED.getId())
				.withIcing(Icing.place(Edges.DOWN, Edges.WEST), DyeColor.WHITE.getId());
		assertEquals(DyeColor.RED.getId(), both.icing().colour(place));
		var drops = LightsBlock.drops(both);
		assertEquals(5, drops.size());
		assertEquals(2, drops.stream().filter(s -> s.is(ModItems.ICING.get(DyeColor.RED))).findFirst().orElseThrow().getCount());
		assertEquals(1, drops.stream().filter(s -> s.is(ModItems.ICING.get(DyeColor.WHITE))).findFirst().orElseThrow().getCount());
	}

	/** Owner, 2026-12-29: Christmas food can go where there's only icing. */
	@Test
	void onlyIcingGivesWayToFood() {
		int edge = Edges.of(Edges.UP, Edges.NORTH);
		LightsData iced = LightsData.EMPTY.withIcing(Icing.place(Edges.EAST, Edges.UP), DyeColor.WHITE.getId());
		assertTrue(iced.onlyIcing());
		assertFalse(LightsData.EMPTY.onlyIcing());
		assertFalse(iced.withEdge(edge, LightKind.MULTI.id).onlyIcing());
		assertFalse(iced.withEdge(edge, LightKind.CABLE.id).onlyIcing());
		assertFalse(iced.withTrim(edge, LightKind.GARLAND.id).onlyIcing());
		assertFalse(iced.withDrape(Edges.WEST, LightKind.ICICLE.id, LightsData.Piece.SINGLE, 0).onlyIcing());
	}
}
