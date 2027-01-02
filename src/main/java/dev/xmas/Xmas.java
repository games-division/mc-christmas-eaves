// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas;

import dev.xmas.item.XmasAxe;
import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModContent;
import dev.xmas.registry.ModCreativeTab;
import dev.xmas.registry.ModItems;
import dev.xmas.registry.ModWorldgen;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** XMAS: Christmas lights, radiata pines, decorations, presents and a visit from Santa. Design: DESIGN.md. */
public class Xmas implements ModInitializer {
	public static final String MOD_ID = "xmas";
	public static final Logger LOG = LoggerFactory.getLogger("XMAS");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		dev.xmas.net.VersionCheck.init();
		ModBlocks.init();
		ModBlockEntities.init();
		ModItems.init();
		dev.xmas.star.SpeckledStarRecipe.init();
		dev.xmas.sugar.SugarRecipe.init();
		dev.xmas.registry.ModEntities.init();
		dev.xmas.ornament.Hanging.init();
		ModContent.init();
		XmasAxe.init();
		ModWorldgen.init();
		dev.xmas.witch.WitchHouses.init();
		dev.xmas.frostheim.Frostheim.init();
		dev.xmas.village.Village.init();
		dev.xmas.village.VillageGuard.init();
		dev.xmas.giant.GiantVillage.init();
		dev.xmas.frost.WinterPiglin.init();
		dev.xmas.frostheim.GingerbreadMan.init();
		dev.xmas.frost.Frozen.init();
		dev.xmas.yeti.YetiCave.init();
		net.minecraft.world.level.block.DispenserBlock.registerProjectileBehavior(dev.xmas.registry.ModItems.FROST_CHARGE);
		dev.xmas.village.Townsfolk.init();
		dev.xmas.frostheim.VillageWay.init();
		ModCreativeTab.init();
		dev.xmas.gift.Gifts.init();
		dev.xmas.command.XmasCommand.init();
		dev.xmas.command.FrostheimCommand.init();
		dev.xmas.registry.ModSounds.init();
		dev.xmas.santa.Santa.init();
		dev.xmas.santa.WildPines.init();
		dev.xmas.wish.ChristmasListItem.init();
		dev.xmas.santa.SantaFlight.init();
		dev.xmas.town.TownLights.init();
		dev.xmas.snow.SnowmanBlock.init();
		dev.xmas.inflatable.InflatableItem.init();
		LOG.info("XMAS loaded");
	}
}
