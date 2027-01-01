// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xmas.Xmas;
import dev.xmas.registry.ModEntities;
import dev.xmas.reindeer.Reindeer;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.animal.equine.EquineSaddleModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractHorseRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SimpleEquipmentLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;

/** Reindeer, wild and Santa's, and the light of Rudolph's nose. */
final class ReindeerRenderer extends AbstractHorseRenderer<Reindeer, ReindeerModel.State, ReindeerModel> {
	private static final List<Identifier> COATS = IntStream.range(0, Reindeer.COATS).mapToObj(i -> Xmas.id("textures/entity/reindeer/coat_" + i + ".png")).toList();
	private static final Identifier NOSE = Xmas.id("textures/entity/reindeer/nose.png");
	private static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(Xmas.id("textures/entity/reindeer/glow.png"));
	/** Half the width of the glow round his nose, and how far it's brought towards you so that his face doesn't cut into it, in blocks. */
	private static final float HALO = 0.42F, NEARER = 0.3F;
	/** Bigger than a horse (owner, 2026-12-31: "on the larger side"). */
	private static final float SIZE = 1.15F;

	private ReindeerRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new ReindeerModel(ctx.bakeLayer(ReindeerModel.LAYER)), new ReindeerModel(ctx.bakeLayer(ReindeerModel.CALF)));
		addLayer(new SimpleEquipmentLayer<>(this, ctx.getEquipmentRenderer(), EquipmentClientInfo.LayerType.HORSE_SADDLE, s -> s.saddle,
				new EquineSaddleModel(ctx.bakeLayer(ModelLayers.HORSE_SADDLE)), null, 2));
		ReindeerModel nose = new ReindeerModel(ctx.bakeLayer(ReindeerModel.NOSE));
		addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector collector, int light, ReindeerModel.State s, float yRot, float xRot) {
				if (!s.rudolph || s.isInvisible) return;
				int full = LightCoordsUtil.FULL_BRIGHT, plain = OverlayTexture.NO_OVERLAY, rgb = s.nose & 0xFFFFFF;
				collector.order(1).submitModel(nose, s, pose, RenderTypes.entityCutout(NOSE), full, plain, s.nose, null, s.outlineColor);
				// A soft round glow that always faces you.
				nose.setupAnim(s);
				pose.pushPose();
				nose.toNose(pose);
				Vector3f at = pose.last().pose().getTranslation(new Vector3f());
				pose.last().setIdentity();
				pose.translate(at.x, at.y, at.z);
				pose.last().rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
				pose.translate(0, 0, NEARER);
				collector.order(2).submitCustomGeometry(pose, GLOW, (p, vc) -> {
					for (int i = 0; i < 4; i++) {
						int u = i == 1 || i == 2 ? 1 : 0, v = i / 2;
						vc.addVertex(p, HALO * (2 * u - 1), HALO * (2 * v - 1), 0).setColor(0xFF000000 | rgb).setUv(u, v).setOverlay(plain).setLight(full).setNormal(p, 0, 1, 0);
					}
				});
				pose.popPose();
			}
		});
	}

	static void register() {
		ModelLayerRegistry.registerModelLayer(ReindeerModel.LAYER, ReindeerModel::adult);
		ModelLayerRegistry.registerModelLayer(ReindeerModel.CALF, ReindeerModel::calf);
		ModelLayerRegistry.registerModelLayer(ReindeerModel.NOSE, ReindeerModel::nose);
		EntityRendererRegistry.register(ModEntities.REINDEER, ReindeerRenderer::new);
	}

	@Override
	public Identifier getTextureLocation(ReindeerModel.State s) {
		return COATS.get(s.coat);
	}

	@Override
	protected void scale(ReindeerModel.State s, PoseStack pose) {
		pose.scale(SIZE, SIZE, SIZE);
	}

	@Override
	public ReindeerModel.State createRenderState() {
		return new ReindeerModel.State();
	}

	@Override
	public void extractRenderState(Reindeer e, ReindeerModel.State s, float partialTick) {
		super.extractRenderState(e, s, partialTick);
		s.coat = e.coat();
		s.santas = e.santas();
		s.rudolph = e.rudolph();
		s.nose = e.noseColour(partialTick);
	}
}
