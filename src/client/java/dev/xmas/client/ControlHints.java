// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.Map;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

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
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			String key = keys.get(stack.getItem());
			if (key == null) {
				return;
			}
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
}
