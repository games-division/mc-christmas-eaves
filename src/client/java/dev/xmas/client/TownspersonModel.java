// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xmas.Xmas;
import dev.xmas.village.Doing;
import dev.xmas.village.Townsperson;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** Elves, Santa and Mrs Claus: people of three builds that move alike. The boxes are laid out as in tools/build_textures.py. y runs down, 24 is the ground. */
final class TownspersonModel extends HumanoidModel<TownspersonModel.State> {
	static final ModelLayerLocation ELF = layer("elf"), SANTA = layer("santa"), MRS_CLAUS = layer("mrs_claus");

	private static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(Xmas.id(name), "main");
	}

	static final class State extends HumanoidRenderState {
		Doing doing = Doing.NOTHING;
		int look, ribbon;
		float wave;
		boolean angry;
	}

	/** How much shorter their arms are than the usual twelve, for what they hold. */
	private final float shortArms;

	TownspersonModel(ModelPart root, float shortArms) {
		super(root);
		this.shortArms = shortArms;
	}

	private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d, float grow) {
		return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
	}

	private static CubeListBuilder mirrored(int u, int v, float x, float y, float z, int w, int h, int d) {
		return CubeListBuilder.create().texOffs(u, v).mirror().addBox(x, y, z, w, h, d);
	}

	static LayerDefinition elf() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", box(0, 0, -4, -7, -3.5F, 8, 7, 7, 0), PartPose.offset(0, 12, 0));
		PartDefinition hat = head.addOrReplaceChild("hat", box(30, 0, -4.5F, -8.2F, -4, 9, 2, 8, 0.1F), PartPose.rotation(-0.08F, 0, 0));
		PartDefinition cone = hat.addOrReplaceChild("cone", box(64, 0, -3.5F, -3, -3, 7, 3, 6, 0.2F), PartPose.offsetAndRotation(0, -8, 0, -0.12F, 0, 0.06F));
		PartDefinition tip = cone.addOrReplaceChild("tip", box(90, 0, -2, -4, -2, 4, 4, 4, 0.1F), PartPose.offsetAndRotation(0, -2.6F, 0.6F, -0.55F, 0, 0.25F));
		tip.addOrReplaceChild("bell", box(106, 0, -1, -2, -1, 2, 2, 2, 0), PartPose.offset(0, -3.8F, 0.5F));
		head.addOrReplaceChild("right_ear", box(0, 14, -3, -1, -0.5F, 3, 2, 1, 0), PartPose.offsetAndRotation(-3.8F, -3.2F, 0, 0, 0.45F, 0.35F));
		head.addOrReplaceChild("left_ear", mirrored(0, 14, 0, -1, -0.5F, 3, 2, 1), PartPose.offsetAndRotation(3.8F, -3.2F, 0, 0, -0.45F, -0.35F));
		head.addOrReplaceChild("long_hair", box(0, 32, -4, -5, 2.6F, 8, 7, 2, 0.05F), PartPose.ZERO);
		head.addOrReplaceChild("bunches", box(20, 32, -5.6F, -2.5F, 0.4F, 2, 5, 2, 0).texOffs(20, 32).mirror().addBox(3.6F, -2.5F, 0.4F, 2, 5, 2), PartPose.ZERO);
		head.addOrReplaceChild("beard", box(28, 32, -3, -1.6F, -4.1F, 6, 5, 1, 0), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", box(0, 20, -3.5F, 0, -2, 7, 7, 4, 0), PartPose.offset(0, 12, 0));
		body.addOrReplaceChild("skirt", box(22, 20, -4, 5.4F, -2.5F, 8, 3, 5, 0.15F), PartPose.ZERO);
		root.addOrReplaceChild("right_arm", box(48, 20, -2.5F, -1, -1.5F, 3, 7, 3, 0), PartPose.offset(-4, 13.2F, 0));
		root.addOrReplaceChild("left_arm", mirrored(48, 20, -0.5F, -1, -1.5F, 3, 7, 3), PartPose.offset(4, 13.2F, 0));
		for (int s : new int[] {-1, 1}) {
			PartDefinition leg = root.addOrReplaceChild(s < 0 ? "right_leg" : "left_leg", box(60, 20, -1.5F, 0, -1.5F, 3, 5, 3, 0), PartPose.offset(s * 1.75F, 19, 0));
			PartDefinition shoe = leg.addOrReplaceChild("shoe", box(72, 20, -1.5F, 3.1F, -3.2F, 3, 2, 5, 0.12F), PartPose.ZERO);
			shoe.addOrReplaceChild("toe", box(88, 20, -0.5F, -1.6F, -0.5F, 1, 2, 1, 0.1F), PartPose.offsetAndRotation(0, 3.6F, -3.4F, 0.3F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	static LayerDefinition santa() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", box(0, 0, -4, -8, -4, 8, 8, 8, 0), PartPose.offset(0, 1, 0));
		PartDefinition hat = head.addOrReplaceChild("hat", box(32, 0, -5, -8.4F, -5, 10, 2, 10, -0.2F), PartPose.rotation(-0.06F, 0, 0));
		PartDefinition cone = hat.addOrReplaceChild("cone", box(72, 0, -4, -4, -4, 8, 4, 8, 0.1F), PartPose.offsetAndRotation(0, -8, 0, 0, 0, 0.1F));
		PartDefinition tip = cone.addOrReplaceChild("tip", box(104, 0, -2.5F, -4, -2.5F, 5, 4, 5, 0), PartPose.offsetAndRotation(1, -3.4F, 0.5F, -0.35F, 0, 0.95F));
		tip.addOrReplaceChild("pom", box(104, 9, -1.5F, -2.6F, -1.5F, 3, 3, 3, 0.1F), PartPose.offset(0, -3.8F, 0));
		head.addOrReplaceChild("beard", box(16, 36, -4, -2.6F, -5, 8, 6, 2, 0.1F).texOffs(50, 36).addBox(-3, 3, -4.8F, 6, 3, 2), PartPose.ZERO);
		head.addOrReplaceChild("moustache", box(36, 36, -3, -3.2F, -5.6F, 6, 2, 1, 0), PartPose.ZERO);
		head.addOrReplaceChild("nose", box(66, 36, -1, -4.4F, -5.2F, 2, 2, 2, -0.15F), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", box(0, 16, -5, 0, -3, 10, 12, 6, 0), PartPose.offset(0, 1.5F, 0));
		body.addOrReplaceChild("belly", box(32, 16, -5, 3.5F, -5, 10, 8, 3, 0.2F), PartPose.ZERO);
		body.addOrReplaceChild("coat", box(58, 16, -6, 10.8F, -5.2F, 12, 4, 9, 0), PartPose.ZERO);
		root.addOrReplaceChild("right_arm", box(100, 16, -3, -2, -2, 4, 12, 4, 0), PartPose.offset(-6, 3.7F, 0));
		root.addOrReplaceChild("left_arm", mirrored(100, 16, -1, -2, -2, 4, 12, 4), PartPose.offset(6, 3.7F, 0));
		root.addOrReplaceChild("right_leg", box(0, 36, -2, 0, -2, 4, 10, 4, 0.1F), PartPose.offset(-2.4F, 14, 0));
		root.addOrReplaceChild("left_leg", mirrored(0, 36, -2, 0, -2, 4, 10, 4), PartPose.offset(2.4F, 14, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}

	static LayerDefinition mrsClaus() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", box(0, 0, -4, -8, -4, 8, 8, 8, 0), PartPose.offset(0, 3, 0));
		head.addOrReplaceChild("hat", box(46, 0, -4.5F, -8.8F, -4.2F, 9, 3, 9, 0), PartPose.rotation(-0.12F, 0, 0));
		head.addOrReplaceChild("bun", box(32, 0, -2, -5.5F, 3.6F, 4, 4, 3, 0.2F), PartPose.ZERO);
		root.addOrReplaceChild("body", box(0, 16, -4, 0, -2.5F, 8, 10, 5, 0), PartPose.offset(0, 3, 0));
		root.addOrReplaceChild("right_arm", box(106, 16, -2.5F, -1.5F, -1.5F, 3, 11, 3, 0), PartPose.offset(-4.5F, 5, 0));
		root.addOrReplaceChild("left_arm", mirrored(106, 16, -0.5F, -1.5F, -1.5F, 3, 11, 3), PartPose.offset(4.5F, 5, 0));
		PartDefinition skirt = root.addOrReplaceChild("skirt", box(26, 16, -5, 0, -4, 10, 5, 8, 0), PartPose.offset(0, 12, 0));
		skirt.addOrReplaceChild("hem", box(62, 16, -6, 4.6F, -5, 12, 6, 10, 0), PartPose.ZERO);
		root.addOrReplaceChild("right_leg", box(0, 36, -1.5F, 0, -2, 3, 4, 4, 0), PartPose.offset(-2, 20, 0));
		root.addOrReplaceChild("left_leg", mirrored(0, 36, -1.5F, 0, -2, 3, 4, 4), PartPose.offset(2, 20, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		float t = s.ageInTicks;
		if (head.hasChild("bunches")) { // an elf's: long hair, bunches, a beard, or none of them
			int style = s.look >> 9 & 3;
			head.getChild("long_hair").visible = style == 1;
			head.getChild("bunches").visible = style == 2;
			head.getChild("beard").visible = style == 3;
		}
		if (s.bedOrientation != null) {
			head.yRot = 0.15F;
			head.xRot = 0;
			return;
		}
		boolean moving = s.walkAnimationSpeed > 0.15F;
		switch (s.doing) {
			case HAMMER -> {
				float beat = t % 200 < 120 ? Math.max(0, Mth.sin(t / 20 * Mth.TWO_PI)) : 0;
				rightArm.xRot = -0.9F - beat * 1.1F;
				leftArm.xRot = -0.75F;
				leftArm.yRot = 0.35F;
				head.xRot += 0.3F;
			}
			case MAKE, SEW, TEND, DECORATE -> {
				rightArm.xRot = -1.05F + Mth.sin(t * 0.35F) * 0.14F;
				leftArm.xRot = -1.05F + Mth.cos(t * 0.35F) * 0.14F;
				rightArm.yRot = -0.35F;
				leftArm.yRot = 0.35F;
				head.xRot += 0.35F;
			}
			case PAINT -> {
				rightArm.xRot = -1.35F + Mth.sin(t * 0.18F) * 0.3F;
				rightArm.yRot = Mth.cos(t * 0.09F) * 0.3F;
			}
			case BAKE -> {
				rightArm.xRot = -1.0F + Mth.sin(t * 0.3F) * 0.18F;
				rightArm.yRot = -0.3F + Mth.cos(t * 0.3F) * 0.25F;
				leftArm.xRot = -0.9F;
				leftArm.yRot = 0.4F;
				head.xRot += 0.25F;
			}
			case READ, SING, LEAD, PLAY -> {
				rightArm.xRot = leftArm.xRot = -1.1F;
				rightArm.yRot = -0.3F;
				leftArm.yRot = 0.3F;
				if (s.doing == Doing.READ) head.xRot += 0.35F;
				else {
					head.zRot = Mth.sin(t * 0.16F) * 0.12F;
					head.xRot -= 0.12F;
				}
			}
			case STACK, WRAP -> {
				float lift = s.doing == Doing.STACK ? Math.max(0, Mth.sin(t * 0.05F)) * 0.9F : Mth.sin(t * 0.25F) * 0.1F;
				rightArm.xRot = -0.9F - lift;
				leftArm.xRot = -0.9F - lift;
				rightArm.yRot = -0.25F;
				leftArm.yRot = 0.25F;
			}
			case FEED -> { // held out over the gate
				rightArm.xRot = -1.45F + Mth.sin(t * 0.2F) * 0.08F;
				leftArm.xRot = -0.3F;
				head.xRot -= 0.15F;
			}
			case DANCE -> { // skipping, with the ribbon held up to the pole
				float skip = Math.abs(Mth.sin(t * 0.3F));
				boolean right = dev.xmas.village.Dance.clockwise(s.ribbon);
				(right ? rightArm : leftArm).xRot = -2.5F;
				(right ? rightArm : leftArm).zRot = right ? 0.35F : -0.35F;
				(right ? leftArm : rightArm).xRot = -0.3F;
				(right ? leftArm : rightArm).zRot = right ? -0.9F : 0.9F;
				head.zRot = Mth.sin(t * 0.3F) * 0.12F;
				root.y = -skip * 1.6F;
			}
			case SWEEP -> {
				float swing = Mth.sin(t / 24 * Mth.TWO_PI);
				rightArm.xRot = -0.75F + swing * 0.35F;
				leftArm.xRot = -0.95F + swing * 0.35F;
				rightArm.yRot = -0.4F;
				leftArm.yRot = 0.5F;
				body.yRot = swing * 0.12F;
			}
			case DELIVER -> {
				rightArm.xRot = -0.9F;
				leftArm.xRot = -1.5F - Math.max(0, Mth.sin(t * 0.8F)) * 0.25F;
			}
			case TALK -> {
				rightArm.xRot = -0.5F - Math.max(0, Mth.sin(t * 0.13F)) * 0.6F;
				leftArm.xRot = -0.4F - Math.max(0, Mth.sin(t * 0.11F + 2)) * 0.6F;
				head.xRot += Mth.sin(t * 0.2F) * 0.06F;
			}
			case SKATE -> {
				if (moving) { // long slow glides, leaning
					float glide = Mth.sin(t * 0.22F);
					rightLeg.xRot = glide * 0.6F;
					leftLeg.xRot = -glide * 0.6F;
					rightArm.xRot = -glide * 0.5F;
					leftArm.xRot = glide * 0.5F;
					rightArm.zRot = 0.6F;
					leftArm.zRot = -0.6F;
				}
			}
			case SIT -> {
				rightLeg.xRot = leftLeg.xRot = -1.45F;
				rightLeg.yRot = 0.12F;
				leftLeg.yRot = -0.12F;
				float sip = Mth.clamp(Mth.sin(t * 0.02F + s.look) * 6 - 4.6F, 0, 1);
				rightArm.xRot = -0.9F - sip * 0.75F;
				rightArm.yRot = -sip * 0.45F;
				leftArm.xRot = -0.6F;
				if (root.hasChild("skirt")) { // her skirt makes a lap, with her feet below it
					ModelPart skirt = root.getChild("skirt");
					skirt.xRot = -1.5F;
					skirt.yScale = 0.8F;
					skirt.zScale = 0.5F;
					rightLeg.xRot = leftLeg.xRot = -0.1F;
					rightLeg.z = leftLeg.z = -7;
					rightLeg.y = leftLeg.y = 14;
				}
				if (body.hasChild("coat")) { // the front of Santa's coat lies over his knees
					ModelPart coat = body.getChild("coat");
					coat.y = -2.6F;
					coat.zScale = 0.72F;
				}
			}
			default -> { }
		}
		if (s.wave > 0) {
			float in = Math.min(1, Math.min(s.wave, Townsperson.WAVE_TICKS - s.wave) / 6);
			leftArm.xRot = Mth.lerp(in, leftArm.xRot, 0);
			leftArm.yRot = Mth.lerp(in, leftArm.yRot, 0);
			leftArm.zRot = Mth.lerp(in, leftArm.zRot, -2.5F + 0.35F * Mth.sin(s.wave * 0.7F));
		}
	}

	@Override
	public void translateToHand(HumanoidRenderState state, HumanoidArm arm, PoseStack pose) {
		super.translateToHand(state, arm, pose);
		if (shortArms > 0) {
			pose.translate(0, -(shortArms - 2) / 16, 0);
			pose.scale(0.8F, 0.8F, 0.8F);
		}
	}
}
