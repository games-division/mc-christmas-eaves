// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.reindeer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Owner, 2026-12-31: feed Rudolph different foods and his nose changes colour for a while. */
class NoseTest {
	/** Every colour has food of its own, no food has two, and every food named is a real one. */
	@Test
	void everyColourHasItsFood() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		Map<String, Nose> foods = new HashMap<>();
		for (Nose nose : Nose.values()) {
			String path = "/data/xmas/tags/item/rudolph_nose/" + nose.name().toLowerCase(Locale.ROOT) + ".json";
			try (var in = NoseTest.class.getResourceAsStream(path)) {
				assertNotNull(in, path);
				var values = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("values");
				assertTrue(values.size() > 0, path);
				for (var food : values) {
					String id = food.getAsString();
					Nose before = foods.put(id, nose);
					assertEquals(null, before, id + " is both");
					if (id.startsWith("minecraft:")) assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.parse(id)), id);
				}
			}
		}
	}

	/** Every flower in the game has been given a colour. */
	@Test
	void everyFlower() throws Exception {
		Set<String> given = new java.util.HashSet<>(), flowers = new java.util.TreeSet<>();
		for (Nose nose : Nose.values()) read("/data/xmas/tags/item/rudolph_nose/" + nose.name().toLowerCase(Locale.ROOT) + ".json", given);
		read("/data/minecraft/tags/item/flowers.json", flowers);
		read("/data/minecraft/tags/item/small_flowers.json", flowers);
		flowers.removeIf(f -> f.startsWith("#") || given.contains(f));
		assertEquals(Set.of(), flowers);
	}

	private static void read(String path, Set<String> into) throws Exception {
		try (var in = net.minecraft.world.item.Item.class.getResourceAsStream(path) != null ? net.minecraft.world.item.Item.class.getResourceAsStream(path) : NoseTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("values").forEach(v -> into.add(v.getAsString()));
		}
	}

	/** Food from other mods has a colour too: always the same one, never red, and not the same for everything. */
	@Test
	void anyFood() {
		Set<Nose> seen = EnumSet.noneOf(Nose.class);
		for (int i = 0; i < 200; i++) {
			Nose nose = Nose.any("somemod:food_" + i);
			assertEquals(nose, Nose.any("somemod:food_" + i));
			assertNotEquals(Nose.RED, nose);
			seen.add(nose);
		}
		assertEquals(8, seen.size());
	}

	@Test
	void coloursAreOpaqueAndDiffer() {
		Set<Integer> seen = new java.util.HashSet<>();
		for (Nose nose : Nose.values()) {
			for (int t = 0; t < 200; t++) assertEquals(255, nose.colour(t) >>> 24, nose + " at " + t);
			if (nose != Nose.CANDY && nose != Nose.RAINBOW) assertTrue(seen.add(nose.colour(0)), nose.name());
			assertEquals(nose, Nose.of(nose.ordinal()));
		}
		assertNotEquals(Nose.RAINBOW.colour(0), Nose.RAINBOW.colour(30));
		assertNotEquals(Nose.CANDY.colour(8), Nose.CANDY.colour(24));
	}

	@Test
	void nineOfThem() {
		assertEquals(9, Reindeer.SANTAS.size());
		assertEquals("Rudolph", Reindeer.SANTAS.getLast());
	}
}
