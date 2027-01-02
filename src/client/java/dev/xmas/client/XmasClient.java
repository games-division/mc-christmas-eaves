// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.registry.ModBlockEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

/** Client-only setup: the lights' chunk-mesh model and bulb renderer, and the control hints in tooltips. */
public class XmasClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking.registerGlobalReceiver(
				dev.xmas.net.VersionCheck.Payload.TYPE, (payload, ctx) -> { });
		CustomUnbakedBlockStateModel.register(LightsModel.TYPE, LightsModel.Unbaked.CODEC);
		CustomUnbakedBlockStateModel.register(StockingModel.TYPE, StockingModel.Unbaked.CODEC);
		CustomUnbakedBlockStateModel.register(SugarModel.TYPE, SugarModel.Unbaked.CODEC);
		CustomUnbakedBlockStateModel.register(StairSnowModel.TYPE, StairSnowModel.Unbaked.CODEC);
		SugarModel.AsItem.register();
		BlockEntityRendererRegistry.register(ModBlockEntities.LIGHTS, ctx -> new LightsRenderer());
		BlockEntityRendererRegistry.register(ModBlockEntities.CHRISTMAS_TREE, ctx -> new ChristmasTreeRenderer());
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.xmas.registry.ModEntities.HUNG_ITEM, HungItemRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.xmas.registry.ModEntities.WREATH, WreathRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.TREATS, TreatsRenderer::new);
		ControlHints.register();
		Aurora.init();
		GiftClient.register();
		SantaFlightClient.register();
		TownSwitchScreen.register();
		NaughtyNiceScreen.register();
		BlockEntityRendererRegistry.register(ModBlockEntities.MAYPOLE, ctx -> new MaypoleRenderer());
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(SnowPersonModel.LAYER, SnowPersonModel::create);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.xmas.registry.ModEntities.GINGERBREAD_WITCH, GingerbreadWitchRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.xmas.registry.ModEntities.ICING_BLOB, net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.xmas.registry.ModEntities.SNOW_PERSON, SnowPersonRenderer::new);
		TownspersonRenderer.register();
		ReindeerRenderer.register();
		FrostGiantRenderer.register();
		FrostRenderers.register();
		SeaRenderers.register();
		WildRenderers.register();
		BlockEntityRendererRegistry.register(ModBlockEntities.SNOWMAN, SnowPersonRenderer.Still::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.INFLATABLE, ctx -> new InflatableRenderer());
		BlockEntityRendererRegistry.register(ModBlockEntities.GRAND_DOOR, ctx -> new GrandDoorRenderer());
		InflatableRenderer.AsItem.register();
		dev.xmas.wish.ChristmasListItem.openScreen = ChristmasListScreen::open;
	}
}
