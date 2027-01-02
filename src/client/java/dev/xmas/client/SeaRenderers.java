// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xmas.Xmas;
import dev.xmas.registry.ModEntities;
import dev.xmas.sea.Penguin;
import dev.xmas.sea.SeaAnimal;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Penguins, seals, sea lions and walruses. The young have coats of their own. */
final class SeaRenderers {
	private SeaRenderers() {}

	static void register() {
		ModelLayerRegistry.registerModelLayer(PenguinModel.LAYER, PenguinModel::create);
		ModelLayerRegistry.registerModelLayer(PinnipedModel.SEAL, PinnipedModel::seal);
		ModelLayerRegistry.registerModelLayer(PinnipedModel.SEA_LION, PinnipedModel::seaLion);
		ModelLayerRegistry.registerModelLayer(PinnipedModel.WALRUS, PinnipedModel::walrus);
		EntityRendererRegistry.register(ModEntities.PENGUIN, ctx -> new Of<>(ctx, new PenguinModel(ctx.bakeLayer(PenguinModel.LAYER)), "penguin", 0.3F, 1));
		EntityRendererRegistry.register(ModEntities.SEAL, ctx -> new Of<>(ctx, new PinnipedModel(ctx.bakeLayer(PinnipedModel.SEAL), 0.06F), "seal", 0.5F, 0.95F));
		EntityRendererRegistry.register(ModEntities.SEA_LION, ctx -> new Of<>(ctx, new PinnipedModel(ctx.bakeLayer(PinnipedModel.SEA_LION), 0.38F), "sea_lion", 0.55F, 1.1F));
		EntityRendererRegistry.register(ModEntities.WALRUS, ctx -> new Of<>(ctx, new PinnipedModel(ctx.bakeLayer(PinnipedModel.WALRUS), 0.1F), "walrus", 0.9F, 1.15F));
	}

	private static final class Of<T extends SeaAnimal, M extends EntityModel<PinnipedModel.State>> extends MobRenderer<T, PinnipedModel.State, M> {
		private final Identifier grown, young;
		private final float size;

		Of(EntityRendererProvider.Context ctx, M model, String name, float shadow, float size) {
			super(ctx, model, shadow);
			grown = Xmas.id("textures/entity/sea/" + name + ".png");
			young = Xmas.id("textures/entity/sea/" + name + "_young.png");
			this.size = size;
		}

		@Override
		public Identifier getTextureLocation(PinnipedModel.State s) {
			return s.isBaby ? young : grown;
		}

		@Override
		protected void scale(PinnipedModel.State s, PoseStack pose) {
			pose.scale(size * s.ageScale, size * s.ageScale, size * s.ageScale);
		}

		@Override
		public PinnipedModel.State createRenderState() {
			return new PinnipedModel.State();
		}

		@Override
		public void extractRenderState(T e, PinnipedModel.State s, float partialTick) {
			super.extractRenderState(e, s, partialTick);
			s.swims = e.isInWater();
			s.slides = e instanceof Penguin p && p.sliding();
		}
	}
}
