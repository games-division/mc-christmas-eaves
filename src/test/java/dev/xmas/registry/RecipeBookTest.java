// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Owner, 2026-12-29: searching the recipe book found none of our recipes, as nothing unlocked them. */
class RecipeBookTest {
	private static final Path DATA = Path.of("src/main/resources/data/xmas");

	@Test
	void everyRecipeIsUnlockedByItsIngredients() throws Exception {
		List<Path> recipes;
		try (var files = Files.list(DATA.resolve("recipe"))) {
			recipes = files.toList();
		}
		assertTrue(recipes.size() > 200);
		for (Path file : recipes) {
			String name = file.getFileName().toString().replace(".json", "");
			if (name.equals("speckled_star") || name.equals("sugar")) {
				continue; // worked out in code, so the book can't show it
			}
			Path unlock = DATA.resolve("advancement/recipes/" + name + ".json");
			assertTrue(Files.exists(unlock), name + " is never unlocked");
			JsonObject a = JsonParser.parseString(Files.readString(unlock)).getAsJsonObject();
			assertEquals("[\"xmas:" + name + "\"]", a.getAsJsonObject("rewards").get("recipes").toString());
			assertTrue(a.getAsJsonObject("criteria").size() >= 2, name + " needs an ingredient to unlock it");
			assertEquals(1, a.getAsJsonArray("requirements").size(), name + ": any one of them is enough");
			assertEquals(a.getAsJsonObject("criteria").size(), a.getAsJsonArray("requirements").get(0).getAsJsonArray().size());
		}
	}
}
