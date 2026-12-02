// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LightsLogicTest {
	@Test
	void everyPairOfPerpendicularFacesNamesOneEdgeAndBack() {
		Set<Integer> seen = new HashSet<>();
		for (int f1 = 0; f1 < 6; f1++) {
			for (int f2 = 0; f2 < 6; f2++) {
				if (Edges.axisOfFace(f1) == Edges.axisOfFace(f2)) {
					int a = f1, b = f2;
					assertThrows(IllegalArgumentException.class, () -> Edges.of(a, b));
					continue;
				}
				int e = Edges.of(f1, f2);
				assertEquals(e, Edges.of(f2, f1), "order doesn't matter");
				assertTrue(e >= 0 && e < Edges.COUNT);
				assertEquals(Set.of(f1, f2), Set.of(Edges.faceA(e), Edges.faceB(e)));
				assertEquals(3 - Edges.axisOfFace(f1) - Edges.axisOfFace(f2), Edges.axis(e));
				seen.add(e);
			}
		}
		assertEquals(Edges.COUNT, seen.size(), "all 12 edges reached");
	}

	@Test
	void edgeExamplesMatchTheDocs() {
		assertEquals(0, Edges.of(Edges.DOWN, Edges.NORTH)); // along x, bottom-north
		assertEquals(3, Edges.of(Edges.UP, Edges.SOUTH)); // along x, top-south
		assertEquals(Edges.Y, Edges.axis(Edges.of(Edges.WEST, Edges.NORTH)));
		int e = Edges.of(Edges.EAST, Edges.UP);
		assertEquals(Edges.Z, Edges.axis(e));
		assertEquals(1, Edges.coord(e, Edges.X));
		assertEquals(1, Edges.coord(e, Edges.Y));
	}

	@Test
	void nearestEdgePicksTheClosest() {
		int all = (1 << Edges.COUNT) - 1;
		assertEquals(Edges.of(Edges.UP, Edges.NORTH), Edges.nearest(all, 0.5, 0.95, 0.05));
		assertEquals(Edges.of(Edges.DOWN, Edges.EAST), Edges.nearest(all, 0.9, 0.1, 0.5));
		int only = 1 << Edges.of(Edges.DOWN, Edges.WEST);
		assertEquals(Edges.of(Edges.DOWN, Edges.WEST), Edges.nearest(only, 0.9, 0.9, 0.9));
		assertEquals(-1, Edges.nearest(0, 0.5, 0.5, 0.5));
	}

	@Test
	void edgeKindsPackFourBitsEach() {
		long k = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			k = LightsData.withEdge(k, e, (e % 4) + 1);
		}
		LightsData d = new LightsData(k, -1, 0, 0);
		for (int e = 0; e < Edges.COUNT; e++) {
			assertEquals((e % 4) + 1, d.edgeKind(e));
		}
		assertEquals(0xFFF, d.edgeMask());
		LightsData cleared = new LightsData(LightsData.withEdge(k, 5, 0), -1, 0, 0);
		assertEquals(0xFFF & ~(1 << 5), cleared.edgeMask());
		assertEquals(3, d.itemCount(LightKind.MULTI));
	}

	@Test
	void layoutCountsBulbsAndIndexesThemInOrder() {
		LightsData two = new LightsData(LightsData.withEdge(LightsData.withEdge(0, 0, 1), 3, 2), -1, 0, 0);
		LightGeometry.Layout l = LightGeometry.layout(two, 4, 64, -7);
		assertEquals(2 * LightGeometry.BULBS_PER_EDGE, l.bulbCount());
		assertEquals(2, l.wire().size());
		for (int i = 0; i < l.bulbs().size(); i++) {
			assertEquals(i, l.bulbs().get(i).index());
		}
		// Everything stays inside the cell.
		for (LightGeometry.Bulb b : l.bulbs()) {
			assertTrue(b.box().x0() >= 0 && b.box().x1() <= 1 && b.box().y0() >= 0 && b.box().y1() <= 1);
		}
		assertEquals(0, LightGeometry.layout(LightsData.EMPTY, 0, 0, 0).bulbCount());
	}

	@Test
	void stringColoursFollowTheRunAcrossCells() {
		// Along x, cell x=1's first bulb continues where cell x=0's last left off.
		LightsData d = new LightsData(LightsData.withEdge(0, Edges.of(Edges.UP, Edges.NORTH), LightKind.MULTI.id), -1, 0, 0);
		int last0 = LightGeometry.layout(d, 0, 0, 0).bulbs().get(3).box().rgb();
		int first1 = LightGeometry.layout(d, 1, 0, 0).bulbs().get(0).box().rgb();
		assertEquals(LightKind.MULTI.colour(3), last0);
		assertEquals(LightKind.MULTI.colour(4), first1);
	}

	@Test
	void hangingPiecesAndStarsShareAnIndexPerStar() {
		for (LightsData.Piece p : LightsData.Piece.values()) {
			LightsData icicle = new LightsData(0, Edges.NORTH, LightKind.ICICLE.id, p.ordinal());
			LightGeometry.Layout l = LightGeometry.layout(icicle, 3, 70, 9);
			assertTrue(l.bulbCount() >= 4, p + " has bulbs");
			for (LightGeometry.Box b : l.wire()) {
				assertTrue(b.z0() < 0.2f, "drapes against the north face");
			}
			LightsData star = new LightsData(0, Edges.EAST, LightKind.STAR.id, p.ordinal());
			LightGeometry.Layout s = LightGeometry.layout(star, 3, 70, 9);
			assertEquals(p.end() ? 2 : 0, s.bulbCount(), p + " stars");
			assertEquals(p.end() ? 6 : 0, s.bulbs().size());
		}
	}

	@Test
	void steadyIsTheBaseColour() {
		assertEquals(0xFF123456, Pattern.STEADY.colour(0x123456, 9, 3, 1234.5f));
	}

	@Test
	void chaseLightsOneInThreeAndMoves() {
		for (float t = 0; t < 40; t += 1) {
			int bright = 0;
			for (int i = 0; i < 3; i++) {
				if (Pattern.CHASE.colour(0xFFFFFF, 1, i, t) == 0xFFFFFFFF) bright++;
			}
			assertEquals(1, bright, "t=" + t);
		}
		assertNotEquals(Pattern.CHASE.colour(0xFFFFFF, 1, 0, 0), Pattern.CHASE.colour(0xFFFFFF, 1, 0, Pattern.CHASE_STEP));
	}

	@Test
	void fadeBreathesBetweenDimAndFull() {
		int full = Pattern.FADE.colour(0xFFFFFF, 0, 0, Pattern.FADE_PERIOD / 2);
		int dim = Pattern.FADE.colour(0xFFFFFF, 0, 0, 0);
		assertEquals(0xFFFFFFFF, full);
		assertTrue((dim & 0xFF) < 40);
	}

	@Test
	void rainbowMovesThroughHues() {
		Set<Integer> colours = new HashSet<>();
		for (int t = 0; t < (int) Pattern.RAINBOW_PERIOD; t += 10) {
			int c = Pattern.RAINBOW.colour(0, 0, 0, t);
			assertEquals(0xFF, c >>> 24);
			colours.add(c);
		}
		assertTrue(colours.size() >= 10);
	}

	@Test
	void twinkleIsDeterministicAndMostlyOn() {
		int on = 0, total = 0;
		for (int i = 0; i < 50; i++) {
			for (int t = 0; t < 400; t += 8) {
				int c = Pattern.TWINKLE.colour(0xFFFFFF, 77, i, t);
				assertEquals(c, Pattern.TWINKLE.colour(0xFFFFFF, 77, i, t));
				on += c == 0xFFFFFFFF ? 1 : 0;
				total++;
			}
		}
		double share = on / (double) total;
		assertTrue(share > 0.7 && share < 0.95, "on share " + share);
	}

	@Test
	void patternsCycleBothWays() {
		assertEquals(Pattern.TWINKLE, Pattern.STEADY.cycle(1));
		assertEquals(Pattern.CHASE, Pattern.STEADY.cycle(-1));
		assertEquals(Pattern.STEADY, Pattern.CHASE.cycle(1));
	}
}
