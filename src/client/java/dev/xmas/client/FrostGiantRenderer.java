// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xmas.Xmas;
import dev.xmas.giant.FrostGiant;
import dev.xmas.registry.ModEntities;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Frost Giants, and the ice they throw. */
final class FrostGiantRenderer extends MobRenderer<FrostGiant, FrostGiantModel.State, FrostGiantModel> {
	private static final List<Identifier> SKINS = IntStream.range(0, 3).mapToObj(i -> Xmas.id("textures/entity/frost_giant/giant_" + i + ".png")).toList();
	private static final RenderType ANGRY_EYES = RenderTypes.eyes(Xmas.id("textures/entity/frost_giant/angry_eyes.png"));
	/** The model's 72 high, and they're seven blocks. */
	private static final float SIZE = 7 * 16 / 72F;

	private FrostGiantRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new FrostGiantModel(ctx.bakeLayer(FrostGiantModel.LAYER)), 1.6F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector collector, int light, FrostGiantModel.State s, float yRot, float xRot) {
				if (s.angry && !s.isInvisible) super.submit(pose, collector, light, s, yRot, xRot);
			}

			@Override
			public RenderType renderType() {
				return ANGRY_EYES;
			}
		});
	}

	static void register() {
		ModelLayerRegistry.registerModelLayer(FrostGiantModel.LAYER, FrostGiantModel::create);
		EntityRendererRegistry.register(ModEntities.FROST_GIANT, FrostGiantRenderer::new);
		EntityRendererRegistry.register(ModEntities.ICE_BOULDER, ctx -> new ThrownItemRenderer<>(ctx, 3.2F, false));
	}

	@Override
	protected void scale(FrostGiantModel.State s, PoseStack pose) {
		pose.scale(SIZE, SIZE, SIZE);
	}

	@Override
	public Identifier getTextureLocation(FrostGiantModel.State s) {
		return SKINS.get(s.look % SKINS.size());
	}

	@Override
	public FrostGiantModel.State createRenderState() {
		return new FrostGiantModel.State();
	}

	@Override
	public void extractRenderState(FrostGiant e, FrostGiantModel.State s, float partialTick) {
		super.extractRenderState(e, s, partialTick);
		s.look = e.look();
		s.sitting = e.sitting();
		s.angry = e.angry();
		s.slam = e.slam(partialTick);
		s.toss = e.toss(partialTick);
	}
}
