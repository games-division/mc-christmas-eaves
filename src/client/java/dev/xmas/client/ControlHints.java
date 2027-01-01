// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;

/**
 * Item tooltips that teach the controls: "Hold Shift for controls", and with Shift held, how to use the item.
 * Text lives in the lang file as xmas.hint.&lt;key&gt;.1, .2, ... (lines are shown until one is missing).
 */
public final class ControlHints {
	private ControlHints() {}

	public static void register() {
		Map<Item, String> keys = new java.util.HashMap<>(Map.of(
				ModItems.STRING_LIGHTS, "string_lights",
				ModItems.WARM_WHITE_STRING_LIGHTS, "string_lights",
				ModItems.ICICLE_LIGHTS, "hanging_lights",
				ModItems.STAR_LIGHTS, "hanging_lights",
				ModItems.POWER_CABLE, "power_cable",
				ModBlocks.LIGHT_CONTROLLER_ITEM, "light_controller",
				ModBlocks.SMALL_PRESENT_ITEM, "present",
				ModBlocks.MEDIUM_PRESENT_ITEM, "present",
				ModBlocks.LARGE_PRESENT_ITEM, "present",
				ModBlocks.STOCKING_ITEM, "stocking"));
		keys.put(ModBlocks.RADIATA_NEEDLES_ITEM, "needles");
		keys.put(ModItems.CHRISTMAS_TREE, "christmas_tree");
		for (Item cane : ModItems.CANDY_CANES) {
			keys.put(cane, cane == ModItems.GLOW_CANDY_CANE ? "glow_candy_cane" : "candy_cane");
		}
		for (dev.xmas.lights.LightKind kind : dev.xmas.lights.LightKind.values()) {
			if (kind.trim()) {
				keys.put(ModItems.lightItem(kind), "garland");
			}
		}
		keys.put(ModBlocks.INFLATABLE_ITEM, "inflatable");
		keys.put(ModItems.SANTA_HAT, "santa_hat");
		ModItems.JUMPERS.forEach(jumper -> keys.put(jumper, "jumper"));
		keys.put(ModItems.TOP_HAT, "snow_hat");
		keys.put(ModItems.BONNET, "snow_hat");
		keys.put(ModItems.MARSHMALLOW, "marshmallow");
		ModItems.ICING.values().forEach(icing -> keys.put(icing, "icing"));
		keys.put(ModItems.GINGERBREAD_DOUGH, "gingerbread_dough");
		keys.put(ModItems.GINGERBREAD, "gingerbread");
		keys.put(ModItems.GINGERBREAD_MAN, "gingerbread_man");
		keys.put(ModItems.GINGERBREAD_WOMAN, "gingerbread_man");
		keys.put(ModBlocks.WITCH_OVEN.asItem(), "witch_oven");
		keys.put(ModBlocks.GINGERBREAD_BLOCK.asItem(), "gingerbread_block");
		keys.put(ModBlocks.GINGERBREAD_TILES.asItem(), "gingerbread_block");
		keys.put(ModBlocks.PLATE_ITEM, "plate");
		keys.put(ModBlocks.GRAND_DOOR_ITEM, "grand_door");
		keys.put(ModBlocks.ARCHED_DOOR_ITEM, "arched_door");
		keys.put(ModBlocks.SUGAR_BLOCK_ITEM, "sugar_block");
		ModItems.COLOURED_SUGAR.values().forEach(sugar -> keys.put(sugar, "coloured_sugar"));
		keys.put(ModBlocks.MAYPOLE_ITEM, "maypole");
		ModItems.ROPES.values().forEach(rope -> keys.put(rope, "rope"));
		ModBlocks.FEAST.forEach(food -> keys.put(food.asItem(), "feast"));
		ModItems.MUGS.values().forEach(mug -> keys.put(mug, "mug"));
		ModItems.HOT_CHOCOLATES.values().forEach(drink -> keys.put(drink, "hot_chocolate"));
		for (Item bauble : ModItems.BAUBLES.values()) {
			keys.put(bauble, "bauble");
		}
		ModItems.STARS.values().forEach(star -> keys.put(star, "star"));
		keys.put(ModItems.CHRISTMAS_LIST, "christmas_list");
		keys.put(ModBlocks.TOWN_LIGHT_SWITCH_ITEM, "town_light_switch");
		keys.put(ModBlocks.LETTERBOX_ITEM, "north_pole_letterbox");
		keys.put(ModItems.HOLLY_WREATH, "holly_wreath");
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			String key = keys.get(stack.getItem());
			if (key == null) {
				return;
			}
			addPowers(stack, lines);
			if (!Minecraft.getInstance().hasShiftDown()) {
				lines.add(Component.translatable("xmas.hint.shift").withStyle(ChatFormatting.DARK_GRAY));
				return;
			}
			Language lang = Language.getInstance();
			for (int i = 1; lang.has("xmas.hint." + key + "." + i); i++) {
				lines.add(Component.translatable("xmas.hint." + key + "." + i).withStyle(ChatFormatting.GRAY));
			}
		});
	}

	/** What eating a candy cane gives, and for how long, as on a potion: "Speed (01:00)". */
	private static void addPowers(ItemStack stack, List<Component> lines) {
		if (stack.getItem() instanceof dev.xmas.star.StarItem star && star.power() != null) {
			lines.add(Component.translatable("xmas.star.power", Component.translatable(star.power().effect.value().getDescriptionId()),
					(int) dev.xmas.star.StarPower.RANGE).withStyle(ChatFormatting.BLUE));
			if (star.power().strikes) {
				lines.add(Component.translatable("xmas.star.strikes", (int) dev.xmas.star.StarPower.STRIKE_RANGE).withStyle(ChatFormatting.BLUE));
			}
		}
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		if (consumable == null) {
			return;
		}
		for (ConsumeEffect effect : consumable.onConsumeEffects()) {
			if (effect instanceof ApplyStatusEffectsConsumeEffect powers) {
				for (MobEffectInstance power : powers.effects()) {
					lines.add(Component.translatable("potion.withDuration", Component.translatable(power.getDescriptionId()),
							MobEffectUtil.formatDuration(power, 1, 20)).withStyle(ChatFormatting.BLUE));
				}
			}
		}
	}
}
