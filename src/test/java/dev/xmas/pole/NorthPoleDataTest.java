// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.pole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The North Pole's world data: that the six biomes are all there, and fit together. */
class NorthPoleDataTest {
	private static final Set<String> BIOMES = Set.of("ice_fields", "tundra", "candy_forest", "snowy_pine_forest", "frozen_sea", "ice_mountains");

	private static JsonObject read(String path) throws Exception {
		try (var in = NorthPoleDataTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			return JsonParser.parseReader(new InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static JsonArray climate() throws Exception {
		return read("/data/xmas/dimension/north_pole.json").getAsJsonObject("generator").getAsJsonObject("biome_source").getAsJsonArray("biomes");
	}

	/** Owner, 2026-12-30: 1 block there is 1 chunk here. */
	@Test
	void oneBlockIsAChunk() throws Exception {
		assertEquals(16, read("/data/xmas/dimension_type/north_pole.json").get("coordinate_scale").getAsDouble());
	}

	@Test
	void sixNamedBiomes() throws Exception {
		Set<String> used = new TreeSet<>();
		for (JsonElement e : climate()) used.add(e.getAsJsonObject().get("biome").getAsString());
		assertEquals(new TreeSet<>(BIOMES.stream().map(b -> "xmas:" + b).toList()), used);
		JsonObject lang = read("/assets/xmas/lang/en_us.json");
		for (String b : BIOMES) assertTrue(lang.has("biome.xmas." + b), b);
	}

	/** Every kind of place belongs to exactly one biome: no gaps, no overlaps. */
	@Test
	void theClimateIsCoveredOnce() throws Exception {
		String[] axes = {"temperature", "humidity", "continentalness", "erosion"};
		double[] steps = {-1.05, -0.55, -0.3, -0.15, -0.1, -0.04, 0.05, 0.12, 0.2, 0.5, 1.05};
		for (double t : steps) for (double h : steps) for (double c : steps) for (double e : steps) {
			double[] at = {t, h, c, e};
			List<String> here = new ArrayList<>();
			for (JsonElement place : climate()) {
				JsonObject p = place.getAsJsonObject().getAsJsonObject("parameters");
				boolean in = true;
				for (int i = 0; i < 4; i++) {
					JsonArray range = p.getAsJsonArray(axes[i]);
					in &= at[i] >= range.get(0).getAsDouble() && at[i] <= range.get(1).getAsDouble();
				}
				if (in) here.add(place.getAsJsonObject().get("biome").getAsString());
			}
			assertEquals(1, here.size(), t + " " + h + " " + c + " " + e + ": " + here);
		}
	}

	/** The sea biome stops where the ground comes up out of the water. */
	@Test
	void theCoastIsWhereTheLandRises() throws Exception {
		double coast = 9;
		for (JsonElement place : climate()) {
			if (place.getAsJsonObject().get("biome").getAsString().equals("xmas:frozen_sea")) {
				coast = place.getAsJsonObject().getAsJsonObject("parameters").getAsJsonArray("continentalness").get(1).getAsDouble();
			}
		}
		JsonArray points = read("/data/xmas/worldgen/density_function/north_pole/offset.json").getAsJsonObject("input").getAsJsonObject("right")
				.getAsJsonObject("left").getAsJsonObject("spline").getAsJsonArray("points");
		double seaLevel = 63 / 128.0 - 1;
		JsonObject deep = points.get(0).getAsJsonObject();
		JsonObject dry = points.get(1).getAsJsonObject();
		assertTrue(deep.get("value").getAsDouble() < seaLevel && dry.get("value").getAsDouble() > seaLevel);
		assertTrue(deep.get("location").getAsDouble() < coast && coast < dry.get("location").getAsDouble(), "coast at " + coast);
	}

	/** The game won't load a world whose biomes list the same features in different orders. */
	@Test
	void sharedFeaturesAreInTheSameOrder() throws Exception {
		for (int step = 0; step < 11; step++) {
			Map<String, Set<String>> after = new HashMap<>();
			for (String b : BIOMES) {
				List<String> list = new ArrayList<>();
				read("/data/xmas/worldgen/biome/" + b + ".json").getAsJsonArray("features").get(step).getAsJsonArray().forEach(f -> list.add(f.getAsString()));
				for (int i = 0; i < list.size(); i++) {
					after.computeIfAbsent(list.get(i), k -> new TreeSet<>()).addAll(list.subList(i + 1, list.size()));
				}
			}
			for (var e : after.entrySet()) {
				for (String later : e.getValue()) {
					assertTrue(!after.getOrDefault(later, Set.of()).contains(e.getKey()), e.getKey() + " and " + later + " at step " + step);
				}
			}
		}
	}
}
