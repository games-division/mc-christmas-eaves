// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.Xmas;
import dev.xmas.snow.SnowPart;
import dev.xmas.snow.SnowPerson;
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
import org.jspecify.annotations.Nullable;

/** Three balls of snow, coal, a carrot and stick arms; the scarf and hat come with being alive. y runs down, 24 is the ground. */
final class SnowPersonModel extends EntityModel<SnowPersonModel.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Xmas.id("snow_person"), "main");

	static final class State extends LivingEntityRenderState {
		int parts = SnowPart.ALL;
		/** Null while it's only being built. */
		SnowPerson.@Nullable Hat hat;
		/** Ticks left of a wave or a swipe. */
		float wave, attack;
	}

	private final ModelPart body, head, coalFace, coalButtons, nose, rightArm, leftArm, scarf, topHat, bonnet;

	SnowPersonModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		coalFace = head.getChild("coal");
		nose = head.getChild("nose");
		topHat = head.getChild("top_hat");
		bonnet = head.getChild("bonnet");
		coalButtons = body.getChild("buttons");
		rightArm = body.getChild("right_arm");
		leftArm = body.getChild("left_arm");
		scarf = body.getChild("scarf");
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-7, -11, -7, 14, 11, 14)
				.texOffs(0, 25).addBox(-5.5F, -20, -5.5F, 11, 9, 11), PartPose.offset(0, 24, 0));
		body.addOrReplaceChild("buttons", CubeListBuilder.create()
				.texOffs(60, 0).addBox(-0.5F, -18, -6, 1, 1, 1).addBox(-0.5F, -15.5F, -6, 1, 1, 1).addBox(-0.5F, -13, -6, 1, 1, 1), PartPose.ZERO);
		body.addOrReplaceChild("scarf", CubeListBuilder.create()
				.texOffs(60, 16).addBox(-6, -21, -6, 12, 3, 12)
				.texOffs(110, 16).addBox(2, -19, -6.8F, 2, 7, 1), PartPose.ZERO);
		body.addOrReplaceChild("right_arm", CubeListBuilder.create()
				.texOffs(60, 12).addBox(-9, -0.5F, -0.5F, 9, 1, 1)
				.texOffs(84, 12).addBox(-7.5F, -2.5F, -0.5F, 1, 2, 1), PartPose.offset(-5, -17, 0));
		body.addOrReplaceChild("left_arm", CubeListBuilder.create()
				.texOffs(60, 12).addBox(0, -0.5F, -0.5F, 9, 1, 1)
				.texOffs(84, 12).addBox(6.5F, -2.5F, -0.5F, 1, 2, 1), PartPose.offset(5, -17, 0));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 45).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, -20, 0));
		head.addOrReplaceChild("coal", CubeListBuilder.create().texOffs(60, 0)
				.addBox(-2.5F, -6, -4.4F, 1, 1, 1).addBox(1.5F, -6, -4.4F, 1, 1, 1)
				.addBox(-2.5F, -2.6F, -4.3F, 1, 1, 1).addBox(-1.2F, -2, -4.3F, 1, 1, 1).addBox(0.2F, -2, -4.3F, 1, 1, 1)
				.addBox(1.5F, -2.6F, -4.3F, 1, 1, 1), PartPose.ZERO);
		head.addOrReplaceChild("nose", CubeListBuilder.create()
				.texOffs(60, 4).addBox(-0.75F, -4.6F, -6, 1.5F, 1.5F, 2)
				.texOffs(70, 4).addBox(-0.4F, -4.25F, -8, 0.8F, 0.8F, 2), PartPose.ZERO);
		head.addOrReplaceChild("top_hat", CubeListBuilder.create()
				.texOffs(60, 32).addBox(-6, -9, -6, 12, 1, 12)
				.texOffs(60, 46).addBox(-4, -16, -4, 8, 7, 8), PartPose.rotation(0, 0, 0.06F));
		head.addOrReplaceChild("bonnet", CubeListBuilder.create()
				.texOffs(60, 32).addBox(-6, -9, -6, 12, 1, 12)
				.texOffs(60, 46).addBox(-4, -12, -4, 8, 3, 8)
				.texOffs(108, 0).addBox(2, -12.2F, -4.8F, 3, 3, 1), PartPose.rotation(-0.1F, 0, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		coalFace.visible = coalButtons.visible = (s.parts & SnowPart.COAL.bit()) != 0;
		nose.visible = (s.parts & SnowPart.CARROT.bit()) != 0;
		rightArm.visible = (s.parts & SnowPart.RIGHT_ARM.bit()) != 0;
		leftArm.visible = (s.parts & SnowPart.LEFT_ARM.bit()) != 0;
		scarf.visible = s.hat != null;
		topHat.visible = s.hat == SnowPerson.Hat.TOP_HAT;
		bonnet.visible = s.hat == SnowPerson.Hat.BONNET;

		head.yRot = s.yRot * Mth.DEG_TO_RAD;
		head.xRot = s.xRot * Mth.DEG_TO_RAD;
		// No legs: it rocks from side to side as it goes.
		float step = Math.min(1, s.walkAnimationSpeed);
		body.zRot = Mth.sin(s.walkAnimationPos * 0.8F) * 0.12F * step;
		body.y = 24 - Math.abs(Mth.cos(s.walkAnimationPos * 0.8F)) * 1.5F * step;
		rightArm.zRot = 0.35F;
		leftArm.zRot = -0.35F;
		if (s.wave > 0) {
			float in = Math.min(1, Math.min(s.wave, SnowPerson.WAVE_TICKS - s.wave) / 6);
			rightArm.zRot = Mth.lerp(in, 0.35F, 1.05F + 0.4F * Mth.sin(s.wave * 0.7F));
		}
		if (s.attack > 0) {
			float swing = Mth.sin(s.attack / SnowPerson.ATTACK_TICKS * Mth.PI) * 1.3F;
			rightArm.yRot = -swing;
			leftArm.yRot = swing;
		}
	}
}
