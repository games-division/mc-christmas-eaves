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

/** The yeti: all shoulders and arms, its head low between them. Laid out as in tools/build_textures.py. */
final class YetiModel extends EntityModel<YetiModel.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Xmas.id("yeti"), "main");

	static final class State extends LivingEntityRenderState {
		boolean asleep, angry;
		/** From 1 down to 0, as in Yeti. */
		float swipe, toss;
	}

	private final ModelPart torso, head, jaw, rightArm, leftArm, rightFore, leftFore, rightLeg, leftLeg, snow;

	YetiModel(ModelPart root) {
		super(root);
		torso = root.getChild("torso");
		head = torso.getChild("head");
		jaw = head.getChild("jaw");
		rightArm = torso.getChild("right_arm");
		leftArm = torso.getChild("left_arm");
		rightFore = rightArm.getChild("fore");
		leftFore = leftArm.getChild("fore");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
		snow = leftFore.getChild("snow");
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition torso = root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0, 0).addBox(-12, -25, -8, 24, 16, 15).texOffs(0, 31).addBox(-10, -10, -7, 20, 11, 13), PartPose.offset(0, 11, 0));
		torso.addOrReplaceChild("ruff", CubeListBuilder.create().texOffs(0, 55).addBox(-9, -4, -5, 18, 8, 9, new CubeDeformation(0.4F)), PartPose.offsetAndRotation(0, -24, -2, 0.25F, 0, 0));
		PartDefinition head = torso.addOrReplaceChild("head", CubeListBuilder.create().texOffs(78, 0).addBox(-6, -9, -9, 12, 10, 11), PartPose.offset(0, -23, -6));
		head.addOrReplaceChild("brow", CubeListBuilder.create().texOffs(66, 31).addBox(-6.5F, -8, -10.5F, 13, 3, 3), PartPose.ZERO);
		head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(66, 37).addBox(-5, -1, -8, 10, 4, 8).texOffs(98, 31).addBox(-4.5F, -3, -7.9F, 1, 2, 1).addBox(3.5F, -3, -7.9F, 1, 2, 1), PartPose.offset(0, 0, -2));
		for (int s : new int[] {-1, 1}) {
			PartDefinition arm = torso.addOrReplaceChild(s < 0 ? "right_arm" : "left_arm", CubeListBuilder.create().texOffs(0, 72).mirror(s > 0).addBox(s < 0 ? -7 : -1, -3, -4.5F, 8, 16, 9), PartPose.offset(s * 12.5F, -21, -1));
			PartDefinition fore = arm.addOrReplaceChild("fore", CubeListBuilder.create().texOffs(34, 72).mirror(s > 0).addBox(-4.5F, 0, -5, 9, 15, 10, new CubeDeformation(0.1F)).texOffs(72, 72).mirror(s > 0).addBox(-4, 14, -4.5F, 8, 5, 8), PartPose.offset(s * 3, 12, 0));
			if (s > 0) fore.addOrReplaceChild("snow", CubeListBuilder.create().texOffs(72, 100).addBox(-6, -6, -6, 12, 12, 12), PartPose.offset(0, 24, 0));
			root.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg", CubeListBuilder.create().texOffs(0, 100).mirror(s > 0).addBox(-4.5F, 0, -4.5F, 9, 13, 9).texOffs(36, 100).mirror(s > 0).addBox(-4.5F, 10, -8, 9, 3, 5), PartPose.offset(s * 5.3F, 11, 0.5F));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		float t = s.ageInTicks, breath = Mth.sin(t * (s.asleep ? 0.045F : 0.07F));
		snow.visible = s.toss > 0.45F;
		if (s.asleep) { // sat in its nest, chin on its chest
			root.y += 9;
			rightLeg.xRot = leftLeg.xRot = -1.45F;
			rightLeg.yRot = 0.3F;
			leftLeg.yRot = -0.3F;
			torso.xRot = 0.38F + breath * 0.03F;
			head.xRot = 0.55F + breath * 0.03F;
			head.zRot = 0.12F;
			rightArm.xRot = leftArm.xRot = -0.55F - breath * 0.03F;
			rightFore.xRot = leftFore.xRot = -0.55F;
			rightArm.zRot = 0.1F;
			leftArm.zRot = -0.1F;
			return;
		}
		head.yRot = Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD;
		float step = s.walkAnimationPos * 0.42F, big = Math.min(1, s.walkAnimationSpeed * 1.4F);
		rightLeg.xRot = Mth.cos(step) * 0.8F * big;
		leftLeg.xRot = -Mth.cos(step) * 0.8F * big;
		torso.xRot = 0.24F + breath * 0.015F + (s.angry ? 0.1F : 0);
		torso.zRot = Mth.sin(step) * 0.07F * big;
		head.xRot = s.xRot * Mth.DEG_TO_RAD - torso.xRot;
		jaw.xRot = s.angry ? 0.35F + breath * 0.08F : 0.03F;
		rightArm.xRot = -torso.xRot - Mth.cos(step) * 0.6F * big;
		leftArm.xRot = -torso.xRot + Mth.cos(step) * 0.6F * big;
		rightFore.xRot = leftFore.xRot = -0.25F;
		rightArm.zRot = 0.12F + breath * 0.02F;
		leftArm.zRot = -rightArm.zRot;
		if (s.swipe > 0) { // one arm and then the other, down and across
			float done = 1 - s.swipe;
			swing(rightArm, Mth.clamp(done / 0.75F, 0, 1), 1);
			swing(leftArm, Mth.clamp((done - 0.25F) / 0.75F, 0, 1), -1);
			torso.xRot += Mth.sin(done * Mth.PI) * 0.3F;
			jaw.xRot = 0.6F;
		}
		if (s.toss > 0) {
			float done = 1 - s.toss, back = done < 0.55F ? Mth.sin(done / 0.55F * Mth.HALF_PI) : Math.max(0, 1 - (done - 0.55F) * 8), through = done < 0.55F ? 0 : 1 - (done - 0.55F) / 0.45F;
			leftArm.xRot = -back * 3 - through * 1.2F;
			leftFore.xRot = 0;
			torso.xRot += through * 0.3F - back * 0.25F;
		}
	}

	private static void swing(ModelPart arm, float done, int side) {
		float up = Mth.sin(Math.min(1, done / 0.45F) * Mth.HALF_PI), down = Mth.clamp((done - 0.45F) / 0.2F, 0, 1), rest = Mth.clamp((done - 0.65F) / 0.35F, 0, 1);
		arm.xRot = Mth.lerp(rest, -2.5F * up + 1.7F * down, arm.xRot);
		arm.zRot = Mth.lerp(rest, side * (0.35F * up - 0.75F * down), arm.zRot);
	}
}
