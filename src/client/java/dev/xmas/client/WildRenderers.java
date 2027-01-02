// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xmas.Xmas;
import dev.xmas.cat.SnowCat;
import dev.xmas.registry.ModEntities;
import dev.xmas.yeti.Yeti;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Snow leopards, snow tigers and the yeti. */
final class WildRenderers {
	private WildRenderers() {}

	static void register() {
		ModelLayerRegistry.registerModelLayer(SnowCatModel.LAYER, SnowCatModel::create);
		ModelLayerRegistry.registerModelLayer(YetiModel.LAYER, YetiModel::create);
		EntityRendererRegistry.register(ModEntities.SNOW_LEOPARD, ctx -> new OfCat<>(ctx, "snow_leopard", 0.5F, 0.85F));
		EntityRendererRegistry.register(ModEntities.SNOW_TIGER, ctx -> new OfCat<>(ctx, "snow_tiger", 0.75F, 1.22F));
		EntityRendererRegistry.register(ModEntities.YETI, OfYeti::new);
	}

	private static final class OfCat<T extends SnowCat> extends MobRenderer<T, SnowCatModel.State, SnowCatModel> {
		private final Identifier skin;
		private final float size;

		OfCat(EntityRendererProvider.Context ctx, String name, float shadow, float size) {
			super(ctx, new SnowCatModel(ctx.bakeLayer(SnowCatModel.LAYER)), shadow);
			skin = Xmas.id("textures/entity/" + name + ".png");
			this.size = size;
		}

		@Override
		public Identifier getTextureLocation(SnowCatModel.State s) {
			return skin;
		}

		@Override
		protected void scale(SnowCatModel.State s, PoseStack pose) {
			pose.scale(size * s.ageScale, size * s.ageScale, size * s.ageScale);
		}

		@Override
		public SnowCatModel.State createRenderState() {
			return new SnowCatModel.State();
		}

		@Override
		public void extractRenderState(T e, SnowCatModel.State s, float partialTick) {
			super.extractRenderState(e, s, partialTick);
			s.creeping = e.creeping();
			s.leaping = !e.onGround() && !e.isInWater() && e.getDeltaMovement().horizontalDistanceSqr() > 0.04;
		}
	}

	private static final class OfYeti extends MobRenderer<Yeti, YetiModel.State, YetiModel> {
		private static final Identifier SKIN = Xmas.id("textures/entity/yeti.png"), ASLEEP = Xmas.id("textures/entity/yeti_asleep.png");
		/** The model's 47 high, and it's three and a half blocks. */
		private static final float SIZE = 3.5F * 16 / 47;

		OfYeti(EntityRendererProvider.Context ctx) {
			super(ctx, new YetiModel(ctx.bakeLayer(YetiModel.LAYER)), 1.1F);
		}

		@Override
		public Identifier getTextureLocation(YetiModel.State s) {
			return s.asleep ? ASLEEP : SKIN;
		}

		@Override
		protected void scale(YetiModel.State s, PoseStack pose) {
			pose.scale(SIZE, SIZE, SIZE);
		}

		@Override
		public YetiModel.State createRenderState() {
			return new YetiModel.State();
		}

		@Override
		public void extractRenderState(Yeti e, YetiModel.State s, float partialTick) {
			super.extractRenderState(e, s, partialTick);
			s.asleep = e.asleep();
			s.angry = e.angry();
			s.swipe = e.swipe(partialTick);
			s.toss = e.toss(partialTick);
		}
	}
}
