// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xmas.Xmas;
import dev.xmas.registry.ModEntities;
import dev.xmas.village.Townsperson;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Santa, Mrs Claus and the elves. An elf's face and hair are one picture and the clothes another on top, so there are far more kinds of elf than pictures. */
final class TownspersonRenderer extends HumanoidMobRenderer<Townsperson, TownspersonModel.State, TownspersonModel> {
	/** As drawn by tools/build_textures.py: skins, hair colours and sets of clothes. */
	private static final int SKINS = 4, HAIRS = 5, CLOTHES = 10;
	private static final List<Identifier> FACES = new ArrayList<>(), OUTFITS = new ArrayList<>();

	static {
		for (int hair = 0; hair < HAIRS; hair++) for (int skin = 0; skin < SKINS; skin++) FACES.add(Xmas.id("textures/entity/elf/face_" + skin + "_" + hair + ".png"));
		for (int i = 0; i < CLOTHES; i++) OUTFITS.add(Xmas.id("textures/entity/elf/clothes_" + i + ".png"));
	}

	private static final RenderType ANGRY_EYES = RenderTypes.eyes(Xmas.id("textures/entity/elf/angry_eyes.png"));

	private final Identifier texture;
	private final boolean elf;

	private TownspersonRenderer(EntityRendererProvider.Context ctx, ModelLayerLocation layer, String name, float shadow, float shortArms) {
		super(ctx, new TownspersonModel(ctx.bakeLayer(layer), shortArms), shadow);
		texture = Xmas.id("textures/entity/" + name + ".png");
		elf = name.equals("elf");
		if (!elf) return;
		addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector collector, int light, TownspersonModel.State s, float yRot, float xRot) {
				coloredCutoutModelCopyLayerRender(getParentModel(), OUTFITS.get((s.look >> 5 & 15) % CLOTHES), pose, collector, light, s, -1, 1);
			}
		});
		addLayer(new EyesLayer<>(this) { // red, and they glow in the dark
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector collector, int light, TownspersonModel.State s, float yRot, float xRot) {
				if (s.angry && !s.isInvisible) super.submit(pose, collector, light, s, yRot, xRot);
			}

			@Override
			public RenderType renderType() {
				return ANGRY_EYES;
			}
		});
	}

	static void register() {
		ModelLayerRegistry.registerModelLayer(TownspersonModel.ELF, TownspersonModel::elf);
		ModelLayerRegistry.registerModelLayer(TownspersonModel.SANTA, TownspersonModel::santa);
		ModelLayerRegistry.registerModelLayer(TownspersonModel.MRS_CLAUS, TownspersonModel::mrsClaus);
		EntityRendererRegistry.register(ModEntities.ELF, ctx -> new TownspersonRenderer(ctx, TownspersonModel.ELF, "elf", 0.3F, 5));
		EntityRendererRegistry.register(ModEntities.SANTA, ctx -> new TownspersonRenderer(ctx, TownspersonModel.SANTA, "santa", 0.5F, 0));
		EntityRendererRegistry.register(ModEntities.MRS_CLAUS, ctx -> new TownspersonRenderer(ctx, TownspersonModel.MRS_CLAUS, "mrs_claus", 0.45F, 0));
	}

	@Override
	public Identifier getTextureLocation(TownspersonModel.State s) {
		return elf ? FACES.get((s.look & 3) + (s.look >> 2 & 7) % HAIRS * SKINS) : texture;
	}

	@Override
	public TownspersonModel.State createRenderState() {
		return new TownspersonModel.State();
	}

	@Override
	public void extractRenderState(Townsperson e, TownspersonModel.State s, float partialTick) {
		super.extractRenderState(e, s, partialTick);
		s.doing = e.doing();
		s.look = e.look();
		s.ribbon = e.ribbon();
		s.angry = e.angry();
		s.wave = e.waveLeft(partialTick);
	}
}
