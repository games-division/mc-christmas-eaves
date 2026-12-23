// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BaubleTest {
	@BeforeAll
	static void start() {
		CandyCaneTest.start();
	}

	/** Owner, 2026-12-23: four glass round a torch make four, and the glass sets the colour. */
	@Test
	void everyGlassColourMakesFourOfItsBauble() throws Exception {
		assertEquals(16, ModItems.BAUBLES.size());
		for (DyeColor c : DyeColor.values()) {
			String name = c.getName() + "_bauble";
			try (var in = BaubleTest.class.getResourceAsStream("/data/xmas/recipe/" + name + ".json")) {
				JsonObject r = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				assertEquals("[\" G \",\"GTG\",\" G \"]", r.get("pattern").toString());
				assertEquals("minecraft:" + c.getName() + "_stained_glass", r.getAsJsonObject("key").get("G").getAsString());
				assertEquals("minecraft:torch", r.getAsJsonObject("key").get("T").getAsString());
				assertEquals(4, r.getAsJsonObject("result").get("count").getAsInt());
				assertEquals(ModItems.BAUBLES.get(c).toString(), r.getAsJsonObject("result").get("id").getAsString());
			}
		}
	}

	@Test
	void baublesAndTheGlowBerryCaneLightTheTree() {
		ModItems.BAUBLES.values().forEach(b -> assertEquals(14, ModItems.treeLight(new ItemStack(b))));
		assertEquals(10, ModItems.treeLight(new ItemStack(ModItems.GLOW_CANDY_CANE)));
		assertEquals(0, ModItems.treeLight(new ItemStack(ModItems.CANDY_CANE)));
		assertEquals(0, ModItems.treeLight(new ItemStack(Items.DIAMOND)));
		assertEquals(0, ModItems.treeLight(ItemStack.EMPTY));
	}
}
