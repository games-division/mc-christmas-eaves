// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.Xmas;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/** A gingerbread man: a flat biscuit with his arms out, two blocks tall. An arm and then a leg come off. Laid out as in tools/build_textures.py. */
final class GingerbreadManModel extends EntityModel<GingerbreadManModel.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Xmas.id("gingerbread_man"), "main");
	private static final float ARMS_OUT = 0.7F, LEGS_OUT = 0.14F;

	static final class State extends LivingEntityRenderState {
		boolean awake, soggy, leftFirst;
		int look, lost;
		float hits;
	}

	private final ModelPart all, head, leftArm, rightArm, leftLeg, rightLeg;

	GingerbreadManModel(ModelPart root) {
		super(root);
		all = root.getChild("all");
		head = all.getChild("head");
		leftArm = all.getChild("left_arm");
		rightArm = all.getChild("right_arm");
		leftLeg = all.getChild("left_leg");
		rightLeg = all.getChild("right_leg");
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition all = mesh.getRoot().addOrReplaceChild("all", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
		// The boxes that cross others are a hair thinner, so their faces don't fight.
		CubeDeformation thinner = new CubeDeformation(0, 0, -0.03F);
		all.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -10, -2, 8, 10, 4).texOffs(24, 0).addBox(-6, -8, -2, 12, 6, 4, thinner), PartPose.offset(0, -22, 0));
		all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 14).addBox(-5, 0, -2, 10, 12, 4)
				.texOffs(0, 32).addBox(-1, 3, -2.8F, 2, 2, 1).texOffs(8, 32).addBox(-1, 7, -2.8F, 2, 2, 1), PartPose.offset(0, -22, 0));
		CubeDeformation limb = new CubeDeformation(0, 0, -0.06F);
		all.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(28, 14).addBox(-2, -1, -2, 4, 11, 4, limb), PartPose.offset(-4, -20, 0));
		all.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(28, 14).mirror().addBox(-2, -1, -2, 4, 11, 4, limb), PartPose.offset(4, -20, 0));
		all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(44, 14).addBox(-2.5F, 0, -2, 5, 10, 4, limb), PartPose.offset(-2.5F, -10, 0));
		all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(44, 14).mirror().addBox(-2.5F, 0, -2, 5, 10, 4, limb), PartPose.offset(2.5F, -10, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		leftArm.visible = s.lost < 1 || !s.leftFirst;
		rightArm.visible = s.lost < 1 || s.leftFirst;
		leftLeg.visible = s.lost < 2 || !s.leftFirst;
		rightLeg.visible = s.lost < 2 || s.leftFirst;
		leftArm.zRot = -ARMS_OUT;
		rightArm.zRot = ARMS_OUT;
		leftLeg.zRot = -LEGS_OUT;
		rightLeg.zRot = LEGS_OUT;
		if (!s.awake) return;
		head.yRot = Mth.clamp(s.yRot, -40, 40) * Mth.DEG_TO_RAD;
		head.zRot = Mth.sin(s.ageInTicks * 0.09F) * 0.06F;
		float step = s.walkAnimationPos * 0.6662F, by = Math.min(1, s.walkAnimationSpeed);
		boolean hops = s.lost == 2;
		// Biscuit doesn't bend: he rocks from side to side as he comes, arms stretched out in front.
		all.zRot = hops ? (s.leftFirst ? 0.14F : -0.14F) : Mth.cos(step) * 0.13F * by;
		leftLeg.xRot = hops ? 0 : Mth.cos(step) * 1.1F * by;
		rightLeg.xRot = hops ? 0 : -Mth.cos(step) * 1.1F * by;
		if (hops) leftLeg.zRot = rightLeg.zRot = 0;
		float blow = Mth.sin(s.hits * Mth.PI) * 1.1F;
		leftArm.xRot = -1.25F * Math.max(by, s.hits > 0 ? 1 : 0) - blow + Mth.cos(step) * 0.15F;
		rightArm.xRot = -1.25F * Math.max(by, s.hits > 0 ? 1 : 0) - blow - Mth.cos(step) * 0.15F;
		float out = 1 - 0.75F * by;
		leftArm.zRot *= out;
		rightArm.zRot *= out;
	}
}
