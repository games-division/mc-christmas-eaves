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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * A Freeze: a frosted head crowned with icicles over a hanging icicle of a body, with two rings of ice shards turning opposite ways about it.
 * Gathering itself to throw, the upper ring lifts, draws in and points outwards. The boxes are laid out as in tools/build_textures.py.
 */
final class FreezeModel extends EntityModel<FreezeModel.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Xmas.id("freeze"), "main");
	private static final int UPPER = 6, LOWER = 5;

	static final class State extends LivingEntityRenderState {
		float whirl, gathers;
	}

	private final ModelPart head, tail, tip;
	private final ModelPart[] upper = new ModelPart[UPPER], lower = new ModelPart[LOWER];

	FreezeModel(ModelPart root) {
		super(root, RenderTypes::entityTranslucent);
		head = root.getChild("head");
		tail = root.getChild("tail");
		tip = tail.getChild("middle").getChild("tip");
		for (int i = 0; i < UPPER; i++) upper[i] = root.getChild("upper_" + i);
		for (int i = 0; i < LOWER; i++) lower[i] = root.getChild("lower_" + i);
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8), PartPose.ZERO);
		for (int i = 0; i < 8; i++) {
			float a = i * Mth.TWO_PI / 8 + 0.39F;
			boolean tall = i % 2 == 0;
			CubeListBuilder spike = CubeListBuilder.create().texOffs(20, 16).addBox(-1, tall ? -4 : -3, -1, 2, 4, 2).texOffs(28, 16).addBox(-0.5F, tall ? -7 : -5, -0.5F, 1, 3, 1);
			head.addOrReplaceChild("spike_" + i, spike, PartPose.offsetAndRotation(Mth.cos(a) * 3.2F, -3.4F, Mth.sin(a) * 3.2F, -Mth.sin(a) * 0.45F, 0, Mth.cos(a) * 0.45F));
		}
		for (int i = -1; i <= 1; i++) head.addOrReplaceChild("chin_" + (i + 1), CubeListBuilder.create().texOffs(28, 16).addBox(-0.5F, 0, -0.5F, 1, 3, 1), PartPose.offset(i * 2.2F, 3.8F, -3.2F));
		PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(32, 0).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(0, 5, 0));
		PartDefinition middle = tail.addOrReplaceChild("middle", CubeListBuilder.create().texOffs(48, 0).addBox(-1.5F, 0, -1.5F, 3, 6, 3), PartPose.offset(0, 6, 0));
		middle.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 28).addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(0, 6, 0));
		CubeListBuilder shard = CubeListBuilder.create().texOffs(0, 16).addBox(-1.5F, -4, -1.5F, 3, 8, 3).texOffs(12, 16).addBox(-1, 4, -1, 2, 4, 2);
		for (int i = 0; i < UPPER; i++) root.addOrReplaceChild("upper_" + i, shard, PartPose.ZERO);
		CubeListBuilder small = CubeListBuilder.create().texOffs(20, 16).addBox(-1, -2, -1, 2, 4, 2).texOffs(28, 16).addBox(-0.5F, 2, -0.5F, 1, 3, 1);
		for (int i = 0; i < LOWER; i++) root.addOrReplaceChild("lower_" + i, small, PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		head.yRot = s.yRot * Mth.DEG_TO_RAD;
		head.xRot = s.xRot * Mth.DEG_TO_RAD;
		float t = s.ageInTicks;
		tail.xRot = Mth.sin(t * 0.08F) * 0.12F;
		tail.zRot = Mth.cos(t * 0.06F) * 0.12F;
		tip.xRot = Mth.sin(t * 0.08F - 1) * 0.25F;
		ring(upper, s.whirl * 0.09F, Mth.lerp(s.gathers, 9.5F, 7), Mth.lerp(s.gathers, 6, -1), Mth.lerp(s.gathers, 0.35F, -Mth.HALF_PI), t, 1);
		ring(lower, -s.whirl * 0.14F, Mth.lerp(s.gathers, 6.5F, 5), 14, -0.3F, t, 2);
	}

	private static void ring(ModelPart[] shards, float turned, float out, float y, float lean, float t, float phase) {
		for (int i = 0; i < shards.length; i++) {
			float a = turned + i * Mth.TWO_PI / shards.length;
			ModelPart p = shards[i];
			p.x = Mth.cos(a) * out;
			p.z = Mth.sin(a) * out;
			p.y = y + Mth.sin(t * 0.15F + i * phase) * 0.8F;
			p.yRot = -a + Mth.HALF_PI;
			p.xRot = lean;
		}
	}
}
