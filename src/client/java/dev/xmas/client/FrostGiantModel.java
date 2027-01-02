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

/** A Frost Giant, 72 high. The boxes are laid out as in tools/build_textures.py. y runs down, 24 is the ground. */
final class FrostGiantModel extends EntityModel<FrostGiantModel.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Xmas.id("frost_giant"), "main");

	static final class State extends LivingEntityRenderState {
		int look;
		boolean sitting, angry;
		/** From 1 down to 0, as in FrostGiant. */
		float slam, toss;
	}

	private final ModelPart torso, head, rightArm, leftArm, rightLeg, leftLeg, club, ice, beard, plaits, rightShin, leftShin;

	FrostGiantModel(ModelPart root) {
		super(root);
		torso = root.getChild("torso");
		head = torso.getChild("head");
		rightArm = torso.getChild("right_arm");
		leftArm = torso.getChild("left_arm");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
		rightShin = rightLeg.getChild("shin");
		leftShin = leftLeg.getChild("shin");
		club = rightArm.getChild("club");
		ice = leftArm.getChild("ice");
		beard = head.getChild("beard");
		plaits = head.getChild("plaits");
	}

	private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d) {
		return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// Everything above the hips turns about them.
		PartDefinition torso = root.addOrReplaceChild("torso", box(104, 30, -14, -13, -8, 28, 14, 16).texOffs(0, 30).addBox(-16, -33, -9, 32, 20, 18), PartPose.ZERO);
		torso.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 70).addBox(-15, 0, -9, 30, 11, 18, new CubeDeformation(0.3F)), PartPose.ZERO);
		PartDefinition head = torso.addOrReplaceChild("head", box(0, 0, -7, -14, -9, 14, 14, 14), PartPose.offset(0, -32, -4));
		head.addOrReplaceChild("hair", CubeListBuilder.create().texOffs(60, 0).addBox(-7.5F, -14, 3, 15, 16, 4, new CubeDeformation(0.3F)), PartPose.ZERO);
		head.addOrReplaceChild("brow", box(140, 0, -7.5F, -11.5F, -10.5F, 15, 3, 3), PartPose.ZERO);
		head.addOrReplaceChild("nose", box(140, 8, -2, -9, -11.5F, 4, 5, 3), PartPose.ZERO);
		PartDefinition beard = head.addOrReplaceChild("beard", box(100, 0, -7, -4, -10.5F, 14, 11, 4), PartPose.ZERO);
		for (int i = 0; i < 4; i++) beard.addOrReplaceChild("icicle_" + i, box(160, 8, -1, 0, -1, 2, 8, 2), PartPose.offsetAndRotation(-5 + i * 3.3F, i % 3 == 0 ? 4.5F : 6, -8.6F, 0, 0, (1.5F - i) * 0.05F));
		head.addOrReplaceChild("plaits", box(170, 8, -9.5F, -5, -5, 4, 16, 4).texOffs(170, 8).mirror().addBox(5.5F, -5, -5, 4, 16, 4), PartPose.ZERO);
		for (int s : new int[] {-1, 1}) {
			CubeListBuilder arm = CubeListBuilder.create().texOffs(196, 30).mirror(s > 0).addBox(s < 0 ? -9 : -2, -3, -5.5F, 11, 34, 11);
			PartDefinition limb = torso.addOrReplaceChild(s < 0 ? "right_arm" : "left_arm", arm, PartPose.offset(s * 17.5F, -28, 0));
			PartDefinition shoulder = limb.addOrReplaceChild("shoulder", box(104, 62, s < 0 ? -12 : -4, -6, -7.5F, 16, 9, 15), PartPose.ZERO);
			for (int i = 0; i < 3; i++) shoulder.addOrReplaceChild("shard_" + i, box(190, 8, -1.5F, -7, -1.5F, 3, 8, 3), PartPose.offsetAndRotation(s * (2 + i * 3), -5, (i - 1) * 4.5F, (1 - i) * 0.35F, 0, s * (0.2F + i * 0.15F)));
			if (s < 0) { // held out in front of the fist
				limb.addOrReplaceChild("club", box(100, 100, -2, -24, -2, 4, 30, 4).texOffs(120, 100).addBox(-6, -38, -6, 12, 16, 12), PartPose.offsetAndRotation(-3.5F, 27, 0, 1.75F, 0, 0));
			} else {
				limb.addOrReplaceChild("ice", box(170, 100, -7, -7, -7, 14, 14, 14), PartPose.offset(3.5F, 36, 0));
			}
			PartDefinition leg = root.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg", CubeListBuilder.create().texOffs(0, 100).mirror(s > 0).addBox(-5, 0, -5.5F, 10, 12, 11), PartPose.offset(s * 7.2F, 0, 0));
			PartDefinition shin = leg.addOrReplaceChild("shin", CubeListBuilder.create().texOffs(0, 112).mirror(s > 0).addBox(-5, 0, -5.5F, 10, 12, 11, new CubeDeformation(-0.1F)), PartPose.offset(0, 12, 0));
			shin.addOrReplaceChild("boot", CubeListBuilder.create().texOffs(44, 100).mirror(s > 0).addBox(-6, 1, -8, 12, 11, 14, new CubeDeformation(-0.05F)), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		float t = s.ageInTicks, breath = Mth.sin(t * 0.05F);
		plaits.visible = s.look >= 3;
		beard.visible = s.look < 3;
		ice.visible = s.toss > 0.46F;
		club.visible = !s.sitting;
		head.yRot = s.yRot * Mth.DEG_TO_RAD;
		head.xRot = s.xRot * Mth.DEG_TO_RAD;
		if (s.sitting) { // on a log behind them, elbows on their knees
			root.y += 9.5F;
			root.z += 21;
			rightLeg.xRot = leftLeg.xRot = -1.4F;
			rightShin.xRot = leftShin.xRot = 1.4F;
			rightLeg.yRot = 0.15F;
			leftLeg.yRot = -0.15F;
			torso.xRot = 0.28F + breath * 0.015F;
			head.xRot -= 0.2F;
			rightArm.xRot = leftArm.xRot = -0.85F;
			rightArm.zRot = -0.12F;
			leftArm.zRot = 0.12F;
			return;
		}
		// Slow, long strides: their legs are three times as long as yours.
		float step = s.walkAnimationPos * 0.28F, big = Math.min(1, s.walkAnimationSpeed * 1.4F);
		rightLeg.xRot = Mth.cos(step) * 0.75F * big;
		leftLeg.xRot = -Mth.cos(step) * 0.75F * big;
		rightShin.xRot = Math.max(0, -Mth.sin(step)) * 0.8F * big;
		leftShin.xRot = Math.max(0, Mth.sin(step)) * 0.8F * big;
		torso.zRot = Mth.sin(step) * 0.05F * big;
		torso.xRot = 0.06F + (s.angry ? 0.12F : 0) + breath * 0.01F;
		head.xRot -= torso.xRot;
		rightArm.xRot = -0.25F - Mth.cos(step) * 0.3F * big;
		leftArm.xRot = Mth.cos(step) * 0.5F * big;
		rightArm.zRot = 0.08F + breath * 0.02F;
		leftArm.zRot = -0.08F - breath * 0.02F;
		if (s.slam > 0) { // up over the head, then down
			float done = 1 - s.slam, up = done < 0.4F ? Mth.sin(done / 0.4F * Mth.HALF_PI) : done < 0.5F ? 1 - (done - 0.4F) * 10 : 0;
			float down = done < 0.4F ? 0 : done < 0.5F ? (done - 0.4F) * 10 : 1 - (done - 0.5F) * 2;
			rightArm.xRot = -0.25F - up * 2.5F - down * 0.55F;
			torso.xRot += down * 0.55F - up * 0.2F;
			head.xRot -= down * 0.4F;
		}
		if (s.toss > 0) {
			float done = 1 - s.toss, back = done < 0.54F ? Mth.sin(done / 0.54F * Mth.HALF_PI) : Math.max(0, 1 - (done - 0.54F) * 8);
			float through = done < 0.54F ? 0 : 1 - (done - 0.54F) / 0.46F;
			leftArm.xRot = -back * 3.1F - through * 1.1F;
			torso.xRot += through * 0.3F - back * 0.2F;
			torso.yRot = back * 0.35F - through * 0.3F;
		}
	}
}
