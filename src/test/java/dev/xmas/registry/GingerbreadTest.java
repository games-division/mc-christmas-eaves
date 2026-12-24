// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GingerbreadTest {
	@BeforeAll
	static void start() {
		CandyCaneTest.start();
	}

	private static JsonObject json(String path) throws Exception {
		try (var in = GingerbreadTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	/** Everything new has a recipe that makes it, a model and a name; blocks also have states and drops. */
	@Test
	void everythingCanBeMadeAndSeen() throws Exception {
		JsonObject lang = json("/assets/xmas/lang/en_us.json");
		List<Item> all = new ArrayList<>(ModItems.ICING.values());
		all.addAll(List.of(ModItems.GINGERBREAD_DOUGH, ModItems.GINGERBREAD, ModItems.GINGERBREAD_MAN, ModItems.GINGERBREAD_WOMAN));
		all.addAll(ModItems.JUMPERS);
		ModBlocks.GINGERBREAD.values().forEach(b -> all.add(b.asItem()));
		assertEquals(16 + 4 + 12 + 11, all.size());
		for (Item item : all) {
			String id = item.toString(), name = id.substring("xmas:".length());
			assertEquals(id, json("/data/xmas/recipe/" + name + ".json").getAsJsonObject("result").get("id").getAsString());
			json("/assets/xmas/items/" + name + ".json");
			assertTrue(lang.has(item.getDescriptionId()), item.getDescriptionId());
		}
		for (String block : ModBlocks.GINGERBREAD.keySet()) {
			json("/assets/xmas/blockstates/" + block + ".json");
			json("/data/xmas/loot_table/blocks/" + block + ".json");
		}
	}

	/** Shapes and ingredients differ, so no recipe hides another. */
	@Test
	void recipesDontClash() throws Exception {
		Set<String> seen = new HashSet<>();
		List<String> names = new ArrayList<>(ModBlocks.GINGERBREAD.keySet());
		ModItems.ICING.values().forEach(i -> names.add(i.toString().substring(5)));
		ModItems.JUMPERS.forEach(i -> names.add(i.toString().substring(5)));
		names.addAll(List.of("gingerbread_dough", "gingerbread_man", "gingerbread_woman"));
		for (String n : names) {
			JsonObject r = json("/data/xmas/recipe/" + n + ".json");
			assertTrue(seen.add(r.get("pattern") + " " + r.get("key") + " " + r.get("ingredients")), n);
		}
	}

	@Test
	void gingerbreadIsFoodAndDoughIsnt() throws Exception {
		assertFalse(ModItems.GINGERBREAD_DOUGH.components().has(DataComponents.FOOD));
		for (Item food : List.of(ModItems.GINGERBREAD, ModItems.GINGERBREAD_MAN, ModItems.GINGERBREAD_WOMAN)) {
			assertTrue(food.components().has(DataComponents.FOOD));
		}
		String plate = json("/data/xmas/tags/item/santa_treats.json").toString();
		assertTrue(plate.contains("\"xmas:gingerbread_man\"") && plate.contains("\"xmas:gingerbread_woman\""));
	}
}
