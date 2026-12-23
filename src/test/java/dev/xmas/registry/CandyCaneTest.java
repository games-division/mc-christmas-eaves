// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class CandyCaneTest {
	@BeforeAll
	public static void start() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModItems.init();
		// Items get their components when a world loads; there's no world here.
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(c -> c.apply());
	}

	/** Owner, 2026-12-23: the power and time each colour gives. */
	@Test
	void eachColourGivesItsPower() {
		assertEquals(5, ModItems.CANDY_CANES.size());
		check(ModItems.CANDY_CANE, MobEffects.SPEED, 60);
		check(ModItems.GLOW_CANDY_CANE, MobEffects.NIGHT_VISION, 180);
		check(ModItems.CHORUS_CANDY_CANE, MobEffects.SLOW_FALLING, 60);
		check(ModItems.WATERMELON_CANDY_CANE, MobEffects.REGENERATION, 10);
		check(ModItems.SOUR_APPLE_CANDY_CANE, MobEffects.JUMP_BOOST, 60);
	}

	private static void check(Item cane, Holder<MobEffect> power, int seconds) {
		assertTrue(cane.components().get(DataComponents.FOOD).canAlwaysEat(), cane + " can't be eaten when full");
		var effects = cane.components().get(DataComponents.CONSUMABLE).onConsumeEffects();
		assertEquals(List.of(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(power, seconds * 20))), effects);
	}
}
