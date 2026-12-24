// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.star;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.xmas.registry.CandyCaneTest;
import dev.xmas.registry.ModItems;
import dev.xmas.tree.FirTree;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StarTest {
	@BeforeAll
	static void start() {
		CandyCaneTest.start();
	}

	private static JsonObject json(String path) throws Exception {
		try (var in = StarTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static CraftingInput grid(Item point, Item centre, Item bottom) {
		List<ItemStack> squares = new ArrayList<>();
		for (Item i : new Item[] {null, point, null, point, centre, point, point, bottom, point}) {
			squares.add(i == null ? ItemStack.EMPTY : new ItemStack(i));
		}
		return CraftingInput.of(3, 3, squares);
	}

	/** Owner, 2026-12-24: every star has the same layout, from its own material. */
	@Test
	void everyStarHasTheSameLayoutItsPictureAndItsName() throws Exception {
		assertEquals(44, ModItems.STARS.size());
		JsonObject lang = json("/assets/xmas/lang/en_us.json");
		for (StarItem star : ModItems.STARS.values()) {
			String id = star.material() + "_star";
			JsonObject r = json("/data/xmas/recipe/" + id + ".json");
			assertEquals("[\" M \",\"MGM\",\"M M\"]", r.get("pattern").toString());
			assertEquals(BuiltInRegistries.ITEM.getKey(star.points()).toString(), r.getAsJsonObject("key").get("M").getAsString());
			assertEquals(BuiltInRegistries.ITEM.getKey(star.centre()).toString(), r.getAsJsonObject("key").get("G").getAsString());
			assertEquals("xmas:" + id, r.getAsJsonObject("result").get("id").getAsString());
			assertEquals(1, r.getAsJsonObject("result").get("count").getAsInt());
			assertTrue(lang.has("item.xmas." + id), id);
			json("/assets/xmas/items/" + id + ".json");
			json("/assets/xmas/models/item/" + id + ".json");
			assertNotNull(StarTest.class.getResource("/assets/xmas/textures/item/" + id + ".png"), id);
			assertTrue(ModItems.treeLight(new ItemStack(star)) >= 12, id);
		}
	}

	@Test
	void anySpeckleGoesOnAnyOtherMaterial() throws Exception {
		JsonObject lang = json("/assets/xmas/lang/en_us.json");
		int made = 0;
		for (Speckle s : Speckle.values()) {
			assertTrue(lang.has("xmas.speckle." + s.getSerializedName()));
			json("/assets/xmas/models/item/star_speckle_" + s.getSerializedName() + ".json");
			for (StarItem star : ModItems.STARS.values()) {
				ItemStack out = SpeckledStarRecipe.INSTANCE.assemble(grid(star.points(), star.centre(), s.item()));
				if (star.material().equals(s.getSerializedName())) {
					assertTrue(out.isEmpty(), "invisible flecks: " + star);
					continue;
				}
				assertTrue(out.is(star), s + " on " + star);
				assertEquals(s, out.get(ModItems.SPECKLE));
				assertEquals(1, out.getCount());
				made++;
			}
		}
		assertEquals(44 * 8 - 8, made);
	}

	@Test
	void otherLayoutsMakeNoSpeckledStar() {
		assertTrue(SpeckledStarRecipe.INSTANCE.assemble(grid(Items.DIAMOND, Items.GLOWSTONE_DUST, null)).isEmpty(), "the plain star's own recipe");
		assertTrue(SpeckledStarRecipe.INSTANCE.assemble(grid(Items.DIAMOND, Items.GLOWSTONE_DUST, Items.DIRT)).isEmpty());
		assertTrue(SpeckledStarRecipe.INSTANCE.assemble(grid(Items.DIAMOND, Items.NETHER_STAR, Items.GOLD_NUGGET)).isEmpty());
		assertTrue(SpeckledStarRecipe.INSTANCE.assemble(grid(Items.DIRT, Items.GLOWSTONE_DUST, Items.GOLD_NUGGET)).isEmpty());
		assertTrue(SpeckledStarRecipe.INSTANCE.assemble(CraftingInput.EMPTY).isEmpty());
		List<ItemStack> mixed = new ArrayList<>(grid(Items.DIAMOND, Items.GLOWSTONE_DUST, Items.GOLD_NUGGET).items());
		mixed.set(8, new ItemStack(Items.EMERALD));
		assertTrue(SpeckledStarRecipe.INSTANCE.assemble(CraftingInput.of(3, 3, mixed)).isEmpty(), "one odd point");
	}

	@Test
	void onlyThePreciousStarsHavePowers() {
		List<String> powered = ModItems.STARS.values().stream().filter(s -> s.power() != null).map(StarItem::material).toList();
		assertEquals(List.of("emerald", "diamond", "netherite", "radiant"), powered);
		for (StarPower p : StarPower.values()) {
			assertEquals(p == StarPower.RADIANT, p.strikes);
		}
	}

	/** The star fits inside the tree's three blocks, so a low ceiling doesn't cut it off, and isn't mistaken for a branch. */
	@Test
	void theTopIsInsideTheTreesHeight() {
		assertTrue(FirTree.STAR_Y + 0.3 <= FirTree.BLOCKS);
		assertFalse(FirTree.design(5).hooks() >= FirTree.TOP);
	}
}
