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
import net.minecraft.util.Mth;

/** A penguin, a block high: on its feet, or flat on its belly to slide and swim. Laid out as in tools/build_textures.py. */
final class PenguinModel extends EntityModel<PinnipedModel.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Xmas.id("penguin"), "main");
	private final ModelPart all, head, leftWing, rightWing, leftFoot, rightFoot;

	PenguinModel(ModelPart root) {
		super(root);
		all = root.getChild("all");
		head = all.getChild("head");
		leftWing = all.getChild("left_wing");
		rightWing = all.getChild("right_wing");
		leftFoot = all.getChild("left_foot");
		rightFoot = all.getChild("right_foot");
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition all = mesh.getRoot().addOrReplaceChild("all", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -10, -3, 8, 9, 6), PartPose.offset(0, 24, 0));
		all.addOrReplaceChild("head", CubeListBuilder.create().texOffs(28, 0).addBox(-3, -5, -3, 6, 5, 6).texOffs(52, 0).addBox(-1, -2.5F, -6, 2, 1, 3), PartPose.offset(0, -10, 0));
		all.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 15).addBox(0, 0, -2, 1, 7, 4), PartPose.offset(4, -9.5F, 0));
		all.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 15).mirror().addBox(-1, 0, -2, 1, 7, 4), PartPose.offset(-4, -9.5F, 0));
		all.addOrReplaceChild("left_foot", CubeListBuilder.create().texOffs(10, 15).addBox(-1.5F, 0, -4, 3, 1, 5), PartPose.offset(2, -1, 0));
		all.addOrReplaceChild("right_foot", CubeListBuilder.create().texOffs(10, 15).addBox(-1.5F, 0, -4, 3, 1, 5), PartPose.offset(-2, -1, 0));
		all.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(26, 15).addBox(-2, 0, 0, 4, 1, 3), PartPose.offsetAndRotation(0, -2, 2.5F, -0.5F, 0, 0));
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public void setupAnim(PinnipedModel.State s) {
		super.setupAnim(s);
		float step = s.walkAnimationPos * 1.2F, by = Math.min(1, s.walkAnimationSpeed * 1.5F);
		head.yRot = Mth.clamp(s.yRot, -60, 60) * Mth.DEG_TO_RAD;
		if (s.swims || s.slides) {
			all.xRot = Mth.HALF_PI + (s.swims ? s.xRot * Mth.DEG_TO_RAD : 0);
			all.y = s.swims ? 18 : 21;
			all.z = 8;
			head.xRot = -Mth.HALF_PI;
			head.yRot = 0;
			head.zRot = -Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD;
			leftFoot.xRot = rightFoot.xRot = 1.3F;
			float flap = s.swims ? 0.5F + Mth.sin(s.ageInTicks * 0.5F) * 0.5F * (0.3F + by) : 0.35F;
			leftWing.zRot = -flap;
			rightWing.zRot = flap;
			return;
		}
		head.xRot = s.xRot * Mth.DEG_TO_RAD;
		all.zRot = Mth.cos(step) * 0.2F * by;
		leftFoot.xRot = Math.min(0, Mth.cos(step)) * 0.7F * by;
		rightFoot.xRot = Math.min(0, -Mth.cos(step)) * 0.7F * by;
		float wings = 0.08F + 0.45F * by + Mth.sin(s.ageInTicks * 0.05F) * 0.03F;
		leftWing.zRot = -wings;
		rightWing.zRot = wings;
	}
}
