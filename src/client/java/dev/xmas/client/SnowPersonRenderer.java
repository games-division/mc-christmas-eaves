// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xmas.Xmas;
import dev.xmas.snow.SnowPerson;
import dev.xmas.snow.SnowmanBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws living snow people, and (in {@link Still}) the snowman block, with the same model. */
final class SnowPersonRenderer extends MobRenderer<SnowPerson, SnowPersonModel.State, SnowPersonModel> {
	private static final Identifier MAN = Xmas.id("textures/entity/snowman.png"), WOMAN = Xmas.id("textures/entity/snow_woman.png");

	SnowPersonRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new SnowPersonModel(ctx.bakeLayer(SnowPersonModel.LAYER)), 0.45F);
	}

	@Override
	public Identifier getTextureLocation(SnowPersonModel.State s) {
		return s.hat == SnowPerson.Hat.BONNET ? WOMAN : MAN;
	}

	@Override
	public SnowPersonModel.State createRenderState() {
		return new SnowPersonModel.State();
	}

	@Override
	public void extractRenderState(SnowPerson e, SnowPersonModel.State s, float partialTick) {
		super.extractRenderState(e, s, partialTick);
		s.hat = e.hat();
		s.wave = e.waveLeft(partialTick);
		s.attack = e.attackLeft(partialTick);
	}

	static final class Still implements BlockEntityRenderer<SnowmanBlockEntity, Still.State> {
		static final class State extends BlockEntityRenderState {
			final SnowPersonModel.State model = new SnowPersonModel.State();
			float yaw;
		}

		private final SnowPersonModel model;

		Still(BlockEntityRendererProvider.Context ctx) {
			model = new SnowPersonModel(ctx.bakeLayer(SnowPersonModel.LAYER));
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(SnowmanBlockEntity be, State s, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(be, s, crumbling);
			s.model.parts = be.parts();
			s.yaw = be.yaw();
		}

		@Override
		public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5F, 0, 0.5F);
			pose.rotateDegrees(Axis.YP, 180 - s.yaw);
			pose.scale(-1, -1, 1);
			pose.translate(0, -1.501F, 0);
			collector.submitModel(model, s.model, pose, MAN, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}
}
