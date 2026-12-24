// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import net.minecraft.world.item.Items;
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

	/** Owner, 2026-12-24: marshmallows are part of the hot chocolate recipe. One craft of them is one batch's worth. */
	@Test
	void hotChocolateIsMadeWithMarshmallows() throws Exception {
		JsonObject r = recipe("hot_chocolate");
		assertEquals("[\"MMM\",\"CLC\",\"BBB\"]", r.get("pattern").toString());
		assertEquals(ModItems.MARSHMALLOW.toString(), r.getAsJsonObject("key").get("M").getAsString());
		assertEquals(3, r.getAsJsonObject("result").get("count").getAsInt());
		assertEquals(ModItems.HOT_CHOCOLATE.toString(), r.getAsJsonObject("result").get("id").getAsString());
		assertEquals(3, recipe("marshmallow").getAsJsonObject("result").get("count").getAsInt());
	}

	@Test
	void hotChocolateGivesExtraHeartsAndTheBottleBack() {
		var parts = ModItems.HOT_CHOCOLATE.components();
		assertEquals(List.of(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400))),
				parts.get(DataComponents.CONSUMABLE).onConsumeEffects());
		assertTrue(parts.get(DataComponents.FOOD).canAlwaysEat());
		assertEquals(Items.GLASS_BOTTLE, parts.get(DataComponents.USE_REMAINDER).convertInto().item().value());
		assertTrue(ModItems.MARSHMALLOW.components().get(DataComponents.CONSUMABLE).onConsumeEffects().isEmpty());
	}
}
