// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Owner, 2026-12-29: ham, turkey, chocolate cake, fruit cake, pavlova and fruit mince pies. */
class FeastTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	private static JsonObject json(String path) throws Exception {
		try (var in = FeastTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			return JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
		}
	}

	/** Every mod's part of a shared tag: Fabric API has a file of the same name. */
	private static String sharedTag(String tag) throws Exception {
		var all = new StringBuilder();
		for (var file : java.util.Collections.list(FeastTest.class.getClassLoader().getResources("data/c/tags/item/" + tag + ".json"))) {
			try (var in = file.openStream()) {
				all.append(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
			}
		}
		return all.toString();
	}

	private static String name(Block food) {
		return BuiltInRegistries.BLOCK.getKey(food).getPath();
	}

	@Test
	void eachIsCutPieceByPiece() {
		assertEquals(5, ModBlocks.FEAST.size());
		for (Block block : ModBlocks.FEAST) {
			var food = (FeastBlock) block;
			boolean roast = food instanceof FeastBlock.Roast;
			assertEquals(roast ? 4 : 7, food.servings());
			assertEquals(roast ? 16 : 7, food.getStateDefinition().getPossibleStates().size());
			var state = food.defaultBlockState();
			for (int gone = 0; gone < food.servings(); gone++) {
				assertEquals(gone, state.getValue(food.eaten()));
				var piece = food.piece(state);
				assertTrue(piece.components().has(DataComponents.FOOD), piece.toString());
				String whole = food == ModBlocks.TURKEY && gone < 2 ? "turkey_leg" : name(food) + "_slice"; // two legs, then the breast
				assertEquals("xmas:" + whole, piece.toString());
				state = food.afterServing(state);
			}
			assertTrue(state.isAir(), name(food));
		}
	}

	/** A look for every state, and a recipe, name and item picture for each food. */
	@Test
	void nothingIsMissing() throws Exception {
		var names = new HashSet<>(Set.of("fruit_mince_pie"));
		var lang = json("/assets/xmas/lang/en_us.json");
		for (Block food : ModBlocks.FEAST) {
			names.add(name(food));
			var looks = json("/assets/xmas/blockstates/" + name(food) + ".json").getAsJsonObject("variants");
			assertEquals(food.getStateDefinition().getPossibleStates().size(), looks.size(), name(food));
			for (var look : looks.entrySet()) {
				String model = look.getValue().getAsJsonObject().get("model").getAsString().replace("xmas:", "");
				for (var texture : json("/assets/xmas/models/" + model + ".json").getAsJsonObject("textures").entrySet()) {
					assertNotNull(FeastTest.class.getResource("/assets/xmas/textures/" + texture.getValue().getAsString().replace("xmas:", "") + ".png"), texture.toString());
				}
			}
			assertTrue(lang.has("block.xmas." + name(food)));
			assertTrue(json("/data/xmas/tags/item/santa_treats.json").toString().contains("\"xmas:" + name(food) + '"'), name(food)); // whole, on the plate
			assertEquals(1, food.asItem().components().get(DataComponents.MAX_STACK_SIZE));
			assertTrue(food.asItem() instanceof dev.xmas.item.FeastItem, name(food)); // pushes icing aside
		}
		for (String n : names) {
			assertEquals("xmas:" + n, json("/data/xmas/recipe/" + n + ".json").getAsJsonObject("result").get("id").getAsString());
			assertNotNull(FeastTest.class.getResource("/assets/xmas/textures/item/" + n + ".png"), n);
		}
		for (String piece : List.of("ham_slice", "turkey_leg", "turkey_slice", "chocolate_cake_slice", "fruit_cake_slice", "pavlova_slice")) {
			assertTrue(lang.has("item.xmas." + piece), piece);
			assertNotNull(FeastTest.class.getResource("/assets/xmas/textures/item/" + piece + ".png"), piece);
			json("/assets/xmas/items/" + piece + ".json");
		}
		assertTrue(lang.has("item.xmas.fruit_mince_pie"));
		assertTrue(sharedTag("foods/pie").contains("\"xmas:fruit_mince_pie\""));
		assertEquals(4, ModItems.FRUIT_MINCE_PIE.components().get(DataComponents.FOOD).nutrition());
	}
}
