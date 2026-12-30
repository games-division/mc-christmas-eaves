// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

	/** Santa's village can face four ways: its lights, garland and icing turn with it, and four turns bring them back. */
	@Test
	void turnsWithTheBuilding() {
		java.util.function.IntUnaryOperator quarter = f -> net.minecraft.world.level.block.Rotation.CLOCKWISE_90.rotate(net.minecraft.core.Direction.from3DDataValue(f)).get3DDataValue();
		LightsData d = LightsData.EMPTY.withEdge(Edges.of(Edges.NORTH, Edges.UP), LightKind.MULTI.id).withTrim(Edges.of(Edges.WEST, Edges.NORTH), LightKind.GOLD_TINSEL.id)
				.withDrape(Edges.SOUTH, LightKind.ICICLE.id, LightsData.Piece.TOP, LightsData.ATTACH_UPPER).withIcing(Icing.place(Edges.NORTH, Edges.EAST), 14);
		LightsData once = d.turned(quarter);
		assertEquals(LightKind.MULTI.id, once.edgeKind(Edges.of(Edges.EAST, Edges.UP)));
		assertEquals(LightKind.GOLD_TINSEL.id, once.trimKind(Edges.of(Edges.NORTH, Edges.EAST)));
		assertEquals(LightKind.ICICLE.id, once.drapeKind(Edges.WEST));
		assertEquals(LightsData.Piece.TOP, once.piece(Edges.WEST));
		assertEquals(14, once.icing().colour(Icing.place(Edges.EAST, Edges.SOUTH)));
		assertEquals(d, once.turned(quarter).turned(quarter).turned(quarter));
	}

	@Test
	void edgeKindsPackFourBitsEach() {
		long k = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			k = LightsData.withEdge(k, e, (e % 4) + 1);
		}
		LightsData d = new LightsData(k, 0);
		for (int e = 0; e < Edges.COUNT; e++) {
			assertEquals((e % 4) + 1, d.edgeKind(e));
		}
		assertEquals(0xFFF, d.edgeMask());
		LightsData cleared = new LightsData(LightsData.withEdge(k, 5, 0), 0);
		assertEquals(0xFFF & ~(1 << 5), cleared.edgeMask());
		assertEquals(3, d.itemCount(LightKind.MULTI));
	}

	@Test
	void layoutCountsBulbsAndIndexesThemInOrder() {
		LightsData two = new LightsData(LightsData.withEdge(LightsData.withEdge(0, 0, 1), 3, 2), 0);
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
		LightsData d = new LightsData(LightsData.withEdge(0, Edges.of(Edges.UP, Edges.NORTH), LightKind.MULTI.id), 0);
		int last0 = LightGeometry.layout(d, 0, 0, 0).bulbs().get(3).box().rgb();
		int first1 = LightGeometry.layout(d, 1, 0, 0).bulbs().get(0).box().rgb();
		assertEquals(LightKind.MULTI.colour(3), last0);
		assertEquals(LightKind.MULTI.colour(4), first1);
	}

	@Test
	void hangingPiecesAndStarsShareAnIndexPerStar() {
		for (LightsData.Piece p : LightsData.Piece.values()) {
			LightsData icicle = LightsData.EMPTY.withDrape(Edges.NORTH, LightKind.ICICLE.id, p, LightsData.ATTACH_LOWER);
			LightGeometry.Layout l = LightGeometry.layout(icicle, 3, 70, 9);
			assertTrue(l.bulbCount() >= 4, p + " has bulbs");
			for (LightGeometry.Box b : l.wire()) {
				assertTrue(b.z0() < 0.2f, "drapes against the north face");
			}
			LightsData star = LightsData.EMPTY.withDrape(Edges.EAST, LightKind.STAR.id, p, LightsData.ATTACH_LOWER);
			LightGeometry.Layout s = LightGeometry.layout(star, 3, 70, 9);
			assertEquals(p.end() ? 2 : 0, s.bulbCount(), p + " stars");
			assertEquals(p.end() ? 6 : 0, s.bulbs().size());
		}
	}

	@Test
	void eachSideFaceHoldsItsOwnStrip() {
		LightsData d = LightsData.EMPTY
				.withDrape(Edges.NORTH, LightKind.ICICLE.id, LightsData.Piece.TOP, LightsData.ATTACH_LOWER)
				.withDrape(Edges.SOUTH, LightKind.STAR.id, LightsData.Piece.BOTTOM, LightsData.ATTACH_UPPER)
				.withDrape(Edges.EAST, LightKind.ICICLE.id, LightsData.Piece.SINGLE, LightsData.ATTACH_UPPER);
		assertEquals(0b1011, d.drapeMask());
		assertEquals(LightKind.ICICLE.id, d.drapeKind(Edges.NORTH));
		assertEquals(LightsData.Piece.TOP, d.piece(Edges.NORTH));
		assertEquals(LightsData.ATTACH_LOWER, d.attach(Edges.NORTH));
		assertEquals(LightKind.STAR.id, d.drapeKind(Edges.SOUTH));
		assertEquals(LightsData.Piece.BOTTOM, d.piece(Edges.SOUTH));
		assertEquals(LightsData.ATTACH_UPPER, d.attach(Edges.SOUTH));
		assertFalse(d.hasDrape(Edges.WEST));
		assertEquals(2, d.itemCount(LightKind.ICICLE));
		assertEquals(1, d.itemCount(LightKind.STAR));
		LightsData moved = d.withPiece(Edges.NORTH, LightsData.Piece.MIDDLE);
		assertEquals(LightsData.Piece.MIDDLE, moved.piece(Edges.NORTH));
		assertEquals(LightKind.ICICLE.id, moved.drapeKind(Edges.NORTH));
		LightsData cut = d.withoutDrape(Edges.SOUTH);
		assertEquals(0b1001, cut.drapeMask());
		assertTrue(LightsData.EMPTY.withDrape(Edges.WEST, 3, LightsData.Piece.SINGLE, 0).withoutDrape(Edges.WEST).isEmpty());
		assertThrows(IllegalArgumentException.class, () -> d.withDrape(Edges.UP, 3, LightsData.Piece.SINGLE, 0));
	}

	@Test
	void theOldSingleDrapeFormatStillLoads() {
		LightsData old = LightsData.read(5L, null, Edges.WEST, LightKind.ICICLE.id, LightsData.Piece.MIDDLE.ordinal(), 1);
		assertEquals(5L, old.edgeKinds());
		assertEquals(1 << (Edges.WEST - 2), old.drapeMask());
		assertEquals(LightsData.Piece.MIDDLE, old.piece(Edges.WEST));
		assertEquals(1, old.attach(Edges.WEST));
		assertTrue(LightsData.read(0, null, -1, 0, 0, 0).isEmpty());
		assertEquals(old, LightsData.read(5L, old.drapes(), -1, 0, 0, 0));
	}

	@Test
	void topWiresOfStripsTakeTheirEdge() {
		LightsData d = LightsData.EMPTY.withDrape(Edges.NORTH, LightKind.ICICLE.id, LightsData.Piece.SINGLE, 0);
		assertTrue(d.edgeTaken(Edges.of(Edges.UP, Edges.NORTH)));
		assertFalse(d.edgeTaken(Edges.of(Edges.UP, Edges.SOUTH)));
		assertFalse(d.withPiece(Edges.NORTH, LightsData.Piece.BOTTOM).edgeTaken(Edges.of(Edges.UP, Edges.NORTH)));
	}

	@Test
	void twoStripsInOneCellLayOutOnTheirOwnSides() {
		LightsData d = LightsData.EMPTY
				.withDrape(Edges.NORTH, LightKind.ICICLE.id, LightsData.Piece.SINGLE, 0)
				.withDrape(Edges.SOUTH, LightKind.ICICLE.id, LightsData.Piece.SINGLE, 0);
		LightGeometry.Layout l = LightGeometry.layout(d, 3, 70, 9);
		Set<Integer> drops = new HashSet<>();
		for (int i = 0; i < l.bulbs().size(); i++) {
			LightGeometry.Bulb b = l.bulbs().get(i);
			assertEquals(i, b.index());
			drops.add(b.drop());
			boolean north = b.drop() / LightGeometry.DROPS == Edges.NORTH - 2;
			assertTrue(north ? b.box().z1() < 0.2f : b.box().z0() > 0.8f, "bulb on its own side");
		}
		assertEquals(8, drops.size(), "4 drops a side");
		assertEquals(l.bulbs().size(), l.bulbCount());
		assertEquals(2, LightGeometry.outline(0, d.drapeMask(), 0).size());
	}

	@Test
	void dripRestsDimAndRunsDownEachDropOnItsOwn() {
		long seed = Drip.seed(10, 70, -4, Edges.NORTH, 1);
		float length = 40;
		// Over a long time every bulb on the drop is mostly at the base level, sometimes lit by the pulse.
		int bright = 0, total = 0;
		float firstTop = -1, firstLow = -1;
		for (float t = 0; t < 4000; t += 0.5f) {
			float top = Drip.level(seed, 2, length, t), low = Drip.level(seed, 30, length, t);
			assertTrue(top >= Drip.BASE && top <= 1 && low >= Drip.BASE && low <= 1);
			if (top > 0.95f && firstTop < 0) firstTop = t;
			if (firstTop >= 0 && low > 0.95f && firstLow < 0) firstLow = t;
			bright += low > 0.95f ? 1 : 0;
			total++;
		}
		assertTrue(firstTop >= 0 && firstLow > firstTop, "the pulse reaches the lower bulb after the upper one");
		assertEquals((30 - 2) / Drip.SPEED, firstLow - firstTop, 1.0f, "at the drip's speed");
		assertTrue(bright > 0 && bright < total / 5, "bright share " + bright + "/" + total);
		assertEquals(Drip.level(seed, 7, length, 123.5f), Drip.level(seed, 7, length, 123.5f));
		// Neighbouring drops don't move in step.
		long other = Drip.seed(10, 70, -4, Edges.NORTH, 2);
		int differ = 0;
		for (float t = 0; t < 2000; t += 1) {
			if (Math.abs(Drip.level(seed, 10, length, t) - Drip.level(other, 10, length, t)) > 0.2f) differ++;
		}
		assertTrue(differ > 20, "drops differ " + differ);
	}

	@Test
	void cableIsWireOnly() {
		LightsData cable = new LightsData(LightsData.withEdge(0, Edges.of(Edges.UP, Edges.NORTH), LightKind.CABLE.id), 0);
		LightGeometry.Layout l = LightGeometry.layout(cable, 1, 2, 3);
		assertEquals(0, l.bulbCount());
		assertTrue(l.bulbs().isEmpty());
		assertEquals(1, l.wire().size());
		assertEquals(1, cable.itemCount(LightKind.CABLE));
		assertFalse(LightKind.CABLE.hanging || LightKind.CABLE.bulbs());
		assertEquals(LightKind.CABLE, LightKind.byId(LightKind.CABLE.id));
		// Mixed with string lights, only the lights count toward the chase order.
		LightsData mixed = cable.withEdge(Edges.of(Edges.DOWN, Edges.SOUTH), LightKind.MULTI.id);
		assertEquals(LightGeometry.BULBS_PER_EDGE, LightGeometry.layout(mixed, 1, 2, 3).bulbCount());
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
		assertEquals(0xFFFFFF, dim & 0xFFFFFF); // see-through, not black (owner, 2026-12-24)
		assertTrue((dim >>> 24) < 40);
	}

	@Test
	void iciclesDripOnlyWhileThePatternIsSteady() {
		assertTrue(Pattern.STEADY.drips() && Pattern.RAINBOW.drips());
		assertTrue(!Pattern.FADE.drips() && !Pattern.CHASE.drips() && !Pattern.TWINKLE.drips()); // they need the full range
		assertTrue(Pattern.CHASE.switches() && Pattern.TWINKLE.switches() && !Pattern.FADE.switches());
		assertEquals(3, LightGeometry.along(2 * LightGeometry.DROPS + 3));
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

	/** Owner, 2026-12-29: tinsel in every dye colour, and garland with more berries. More kinds than 4 bits hold. */
	@Test
	void everyGarlandAndTinselIsKept() {
		for (int i = 0; i < LightKind.values().length; i++) {
			assertEquals(i, LightKind.values()[i].id, "saved by id");
			assertEquals(LightKind.values()[i], LightKind.byId(i));
		}
		for (net.minecraft.world.item.DyeColor dye : net.minecraft.world.item.DyeColor.values()) {
			String name = dye.getSerializedName() + "_tinsel";
			assertEquals(1, java.util.Arrays.stream(LightKind.values()).filter(k -> k.trim() && !k.garland() && k.itemName.equals(name)).count(), name);
		}
		LightsData all = LightsData.EMPTY;
		LightKind[] on = new LightKind[Edges.COUNT];
		for (LightKind k : LightKind.values()) {
			if (!k.trim()) {
				continue;
			}
			LightsData one = LightsData.EMPTY.withTrim(11, k.id); // the last edge
			assertEquals(k.id, one.trimKind(11));
			assertEquals(1 << 11, one.trimMask());
			assertTrue(one.hasTrim() && !one.isEmpty() && !one.hasLights() && one.taken(11, true));
			assertEquals(1, one.itemCount(k));
			assertEquals(LightsData.EMPTY, one.withTrim(11, 0), "taken off again");
			all = all.withTrim(k.id % Edges.COUNT, k.id);
			on[k.id % Edges.COUNT] = k;
			for (LightKind other : new LightKind[] {LightKind.NONE, LightKind.GARLAND, LightKind.PINK_BERRY_GARLAND}) {
				int saved = Garlands.pair(k, other);
				assertEquals(k, Garlands.ofPair(saved, 0, Garlands.FORMAT));
				assertEquals(other, Garlands.ofPair(saved, 1, Garlands.FORMAT));
			}
		}
		LightsData lit = all.withEdge(0, LightKind.MULTI.id).withDrape(Edges.NORTH, LightKind.ICICLE.id, LightsData.Piece.SINGLE, 0).withIcing(0, 3);
		for (int e = 0; e < Edges.COUNT; e++) {
			assertEquals(on[e].id, lit.trimKind(e), "every edge keeps its own");
		}
	}

	/** Owner, 2026-12-29: garlands already placed move to the new format. As saved up to 0.30.2: 4 bits each. */
	@Test
	void oldGarlandsAreConverted() {
		long old = 0;
		for (int e = 0; e < Edges.COUNT; e++) {
			old = LightsData.withEdge(old, e, e % 5 == 0 ? 0 : 5 + e % 5); // garland, gold, silver, red, and gaps
		}
		Garlands g = Garlands.fromFormat1(old);
		for (int e = 0; e < Edges.COUNT; e++) {
			assertEquals(e % 5 == 0 ? 0 : 5 + e % 5, g.kind(e), "edge " + e);
		}
		assertEquals(Garlands.NONE, Garlands.fromFormat1(0));
		int tree = LightKind.GOLD_TINSEL.id | LightKind.GARLAND.id << 4;
		assertEquals(LightKind.GOLD_TINSEL, Garlands.ofPair(tree, 0, 1));
		assertEquals(LightKind.GARLAND, Garlands.ofPair(tree, 1, 1));
		assertEquals(LightKind.NONE, Garlands.ofPair(LightKind.RED_TINSEL.id, 1, 1));
	}

	/** An item, a name, a recipe and pictures for each; tinsel moves, garland doesn't. */
	@Test
	void everyGarlandAndTinselIsMade() throws Exception {
		String lang = new String(LightsLogicTest.class.getResourceAsStream("/assets/xmas/lang/en_us.json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		for (LightKind k : LightKind.values()) {
			if (k.trim()) {
				assertTrue(lang.contains("\"item.xmas." + k.itemName + "\""), k.itemName);
				for (String path : new String[] {"/assets/xmas/items/%s.json", "/assets/xmas/textures/item/%s.png", "/assets/xmas/textures/block/%s.png", "/data/xmas/recipe/%s.json"}) {
					assertTrue(LightsLogicTest.class.getResource(path.formatted(k.itemName)) != null, path.formatted(k.itemName));
				}
				assertEquals(!k.garland(), LightsLogicTest.class.getResource("/assets/xmas/textures/block/" + k.itemName + ".png.mcmeta") != null, k.itemName);
			}
		}
	}

	@Test
	void garlandAndLightsShareAnEdgeButNotAStrand() {
		int top = Edges.of(Edges.UP, Edges.NORTH), floor = Edges.of(Edges.DOWN, Edges.NORTH);
		LightsData garland = LightsData.EMPTY.withTrim(top, LightKind.GARLAND.id);
		assertFalse(garland.isEmpty());
		assertFalse(garland.hasLights(), "garland alone carries no controller link");
		assertTrue(garland.taken(top, true));
		assertFalse(garland.taken(top, false), "lights can still go there");
		LightsData both = garland.withEdge(top, LightKind.MULTI.id).withEdge(floor, LightKind.MULTI.id);
		assertTrue(both.hasLights());
		assertEquals(LightKind.GARLAND.id, both.trimKind(top), "adding lights keeps the garland");
		assertEquals(LightKind.GARLAND.id, both.withDrape(Edges.NORTH, LightKind.ICICLE.id, LightsData.Piece.SINGLE, 0).trimKind(top));
		assertEquals(1, both.itemCount(LightKind.GARLAND));
		assertEquals(2, both.itemCount(LightKind.MULTI));
		assertEquals(0, both.itemCount(LightKind.GOLD_TINSEL));
		LightGeometry.Layout l = LightGeometry.layout(both, 0, 0, 0);
		assertEquals(1, l.ropes().size());
		assertEquals(8, l.bulbCount(), "every bulb is still there");
		assertEquals(1, l.wire().size(), "the garland hides its wire");
		for (LightGeometry.Bulb b : l.bulbs()) {
			LightGeometry.Box x = b.box();
			assertTrue(x.x0() >= 0 && x.y0() >= 0 && x.z0() >= 0 && x.x1() <= 1 && x.y1() <= 1 && x.z1() <= 1);
		}
	}

	@Test
	void garlandSwagsMeetAtTheBlockEdges() {
		for (int e = 0; e < Edges.COUNT; e++) {
			float[] from = LightGeometry.rope(e, 0), mid = LightGeometry.rope(e, 0.5f), to = LightGeometry.rope(e, 1);
			int axis = Edges.axis(e);
			assertEquals(16, to[axis] - from[axis], 1e-4);
			for (int a = 0; a < 3; a++) {
				if (a != axis) {
					assertEquals(from[a], to[a], 1e-4, "both ends at the same height, so runs join up");
				}
			}
			assertEquals(LightGeometry.sags(e) ? LightGeometry.SAG : 0, axis == Edges.Y ? 0 : from[1] - mid[1], 1e-4);
		}
	}
}
