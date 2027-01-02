// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.Xmas;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/** Snow leopards and snow tigers: the same big cat, drawn in two sizes. Laid out as in tools/build_textures.py. */
final class SnowCatModel extends EntityModel<SnowCatModel.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Xmas.id("snow_cat"), "main");

	static final class State extends LivingEntityRenderState {
		boolean creeping, leaping;
	}

	private final ModelPart body, head, tail, tip;
	private final ModelPart[] legs = new ModelPart[4];

	SnowCatModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		tail = body.getChild("tail");
		tip = tail.getChild("tip");
		for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg_" + i);
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// Deeper in the chest than behind.
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4.5F, -8, 8, 9, 8).texOffs(0, 17).addBox(-3.5F, -4, 0, 7, 7, 9), PartPose.offset(0, 11.5F, 0));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(32, 0).addBox(-3.5F, -3.5F, -5, 7, 6, 6).texOffs(32, 12).addBox(-2, -0.5F, -7, 4, 3, 3), PartPose.offset(0, -3.5F, -8));
		head.addOrReplaceChild("ears", CubeListBuilder.create().texOffs(46, 12).addBox(-3.5F, -5, -1.5F, 2, 2, 1).mirror().addBox(1.5F, -5, -1.5F, 2, 2, 1), PartPose.ZERO);
		PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(32, 18).addBox(-1, -1, 0, 2, 2, 8), PartPose.offset(0, -2.5F, 8.5F));
		tail.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(32, 28).addBox(-1.5F, -1.5F, 0, 3, 3, 7), PartPose.offset(0, 0, 7.5F));
		for (int i = 0; i < 4; i++) {
			boolean left = i % 2 == 0;
			root.addOrReplaceChild("leg_" + i, CubeListBuilder.create().texOffs(0, 33).mirror(left).addBox(-1.5F, 0, -1.5F, 3, 10, 3).texOffs(12, 33).mirror(left).addBox(-2, 8.1F, -2.8F, 4, 2, 4),
					PartPose.offset(left ? 2.3F : -2.3F, 13.9F, i < 2 ? -5.5F : 6.5F));
		}
		return LayerDefinition.create(mesh, 64, 48);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		float t = s.ageInTicks, step = s.walkAnimationPos * 0.6F, by = Math.min(1, s.walkAnimationSpeed * 1.3F);
		head.yRot = Mth.clamp(s.yRot, -60, 60) * Mth.DEG_TO_RAD;
		head.xRot = s.xRot * Mth.DEG_TO_RAD;
		tail.xRot = -0.75F + by * 0.45F;
		tip.xRot = 0.55F - by * 0.2F + Mth.sin(t * 0.06F) * 0.12F;
		tail.yRot = Mth.sin(t * 0.07F) * 0.18F;
		tip.yRot = Mth.sin(t * 0.07F - 0.9F) * 0.35F;
		for (int i = 0; i < 4; i++) legs[i].xRot = Mth.cos(step + (i == 0 || i == 3 ? 0 : Mth.PI)) * 0.85F * by;
		if (s.leaping) {
			legs[0].xRot = legs[1].xRot = -1.15F;
			legs[2].xRot = legs[3].xRot = 1.05F;
			body.xRot = -0.15F;
			tail.xRot = -0.1F;
			tip.xRot = 0.1F;
		} else if (s.creeping) { // its belly on the snow, its elbows up
			body.y += 4;
			body.xRot = 0.06F;
			head.y += 1;
			tail.xRot = -0.25F;
			for (ModelPart leg : legs) {
				leg.y += 3.2F;
				leg.yScale = 0.68F;
				leg.xRot *= 0.6F;
			}
		}
	}
}
