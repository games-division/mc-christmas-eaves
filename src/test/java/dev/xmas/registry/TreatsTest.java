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
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TreatsTest {
	@BeforeAll
	static void start() {
		CandyCaneTest.start();
	}

	private static JsonObject recipe(String name) throws Exception {
		try (var in = TreatsTest.class.getResourceAsStream("/data/xmas/recipe/" + name + ".json")) {
			assertNotNull(in, name);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	/** Owner, 2026-12-24: marshmallows are part of the hot chocolate recipe, which goes in mugs. */
	@Test
	void hotChocolateIsMadeWithMarshmallows() throws Exception {
		JsonObject r = recipe("hot_chocolate");
		assertEquals("[\"MMM\",\"CLC\",\"BBB\"]", r.get("pattern").toString());
		assertEquals(ModItems.MARSHMALLOW.toString(), r.getAsJsonObject("key").get("M").getAsString());
		assertEquals(ModItems.MUGS.get("mug").toString(), r.getAsJsonObject("key").get("B").getAsString());
		assertEquals(3, r.getAsJsonObject("result").get("count").getAsInt());
		assertEquals(ModItems.HOT_CHOCOLATE.toString(), r.getAsJsonObject("result").get("id").getAsString());
		assertEquals(3, recipe("marshmallow").getAsJsonObject("result").get("count").getAsInt());
	}

	@Test
	void hotChocolateGivesExtraHearts() {
		var parts = ModItems.HOT_CHOCOLATE.components();
		assertEquals(List.of(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400))),
				parts.get(DataComponents.CONSUMABLE).onConsumeEffects());
		assertTrue(parts.get(DataComponents.FOOD).canAlwaysEat());
		assertTrue(ModItems.MARSHMALLOW.components().get(DataComponents.CONSUMABLE).onConsumeEffects().isEmpty());
	}

	/** Owner, 2026-12-24: the designs, and clay and dye for every colour. Each mug can be filled, and comes back when it's drunk. */
	@Test
	void everyMugCanBeMadeFilledAndKept() throws Exception {
		assertEquals(22, ModItems.MUGS.size());
		for (var entry : ModItems.MUGS.entrySet()) {
			var drink = ModItems.HOT_CHOCOLATES.get(entry.getKey());
			String mug = entry.getValue().toString();
			assertEquals(entry.getValue(), ((dev.xmas.item.HotChocolateItem) drink).mug());
			assertFalse(drink.components().has(DataComponents.USE_REMAINDER)); // it would give a mug for setting one down too
			assertEquals(mug, recipe(entry.getKey()).getAsJsonObject("result").get("id").getAsString());
			String full = entry.getKey().replace("mug", "hot_chocolate");
			assertEquals(mug, recipe(full).getAsJsonObject("key").get("B").getAsString());
			assertTrue(recipe(full + "_single").get("ingredients").toString().contains('"' + mug + '"'), full);
			assertEquals(drink.toString(), recipe(full + "_single").getAsJsonObject("result").get("id").getAsString());
		}
		for (DyeColor colour : DyeColor.values()) {
			assertEquals("{\"C\":\"minecraft:clay_ball\",\"D\":\"minecraft:" + colour.getName() + "_dye\"}",
					recipe(colour.getName() + "_mug").get("key").toString());
		}
	}
}
