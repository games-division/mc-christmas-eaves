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
import org.jspecify.annotations.Nullable;

/**
 * Seals, sea lions and walruses: a long body, hindquarters and tail behind it, a head and two flippers in front. A seal lies flat; a sea lion
 * has a neck and ears and props itself up; a walrus has tusks and a great deal of everything. Laid out as in tools/build_textures.py.
 */
final class PinnipedModel extends EntityModel<PinnipedModel.State> {
	static final ModelLayerLocation SEAL = layer("seal"), SEA_LION = layer("sea_lion"), WALRUS = layer("walrus");

	static final class State extends LivingEntityRenderState {
		boolean swims, slides;
	}

	private final ModelPart body, hind, tail, head, left, right;
	private final @Nullable ModelPart neck;
	private final float props;

	private static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(Xmas.id(name), "main");
	}

	/** @param props how far the front is held up on land, in radians */
	PinnipedModel(ModelPart root, float props) {
		super(root);
		this.props = props;
		body = root.getChild("body");
		hind = body.getChild("hind");
		tail = hind.getChild("tail");
		head = body.getChild("head");
		neck = body.hasChild("neck") ? body.getChild("neck") : null;
		left = body.getChild("left");
		right = body.getChild("right");
	}

	static LayerDefinition seal() {
		return slim(false);
	}

	static LayerDefinition seaLion() {
		return slim(true);
	}

	private static LayerDefinition slim(boolean lion) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -3.5F, -6, 9, 7, 12), PartPose.offset(0, 20.5F, 0));
		PartDefinition hind = body.addOrReplaceChild("hind", CubeListBuilder.create().texOffs(0, 19).addBox(-3.5F, -2.5F, 0, 7, 6, 8), PartPose.offset(0, 0, 5.5F));
		hind.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 33).addBox(-3.5F, -0.5F, 0, 3, 1, 6).mirror().addBox(0.5F, -0.5F, 0, 3, 1, 6), PartPose.offset(0, 2.5F, 7.5F));
		CubeListBuilder head = CubeListBuilder.create().texOffs(30, 19).addBox(-3, -3, -6, 6, 6, 7).texOffs(18, 33).addBox(-2, 0, -8, 4, 3, 2);
		if (lion) {
			head.texOffs(30, 33).addBox(3, -1.5F, -1.5F, 1, 1, 2).mirror().addBox(-4, -1.5F, -1.5F, 1, 1, 2);
			body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(0, 42).addBox(-2.5F, -8, -3, 5, 8, 5), PartPose.offsetAndRotation(0, 0, -4.5F, 0.45F, 0, 0));
		}
		body.addOrReplaceChild("head", head, lion ? PartPose.offset(0, -8, -6.5F) : PartPose.offset(0, -1, -5.5F));
		body.addOrReplaceChild("left", CubeListBuilder.create().texOffs(36, 36).addBox(0, -0.5F, -2, 6, 1, 4), PartPose.offset(4, 2.5F, -3));
		body.addOrReplaceChild("right", CubeListBuilder.create().texOffs(36, 36).mirror().addBox(-6, -0.5F, -2, 6, 1, 4), PartPose.offset(-4, 2.5F, -3));
		return LayerDefinition.create(mesh, 64, 64);
	}

	static LayerDefinition walrus() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -7, -9, 16, 14, 18), PartPose.offset(0, 17, 0));
		PartDefinition hind = body.addOrReplaceChild("hind", CubeListBuilder.create().texOffs(0, 32).addBox(-6, -4, 0, 12, 10, 10), PartPose.offset(0, 1, 8));
		hind.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(44, 32).addBox(-5, -0.5F, 0, 4, 1, 7).mirror().addBox(1, -0.5F, 0, 4, 1, 7), PartPose.offset(0, 5, 9));
		body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(68, 0).addBox(-5, -5, -7, 10, 9, 8).texOffs(68, 17).addBox(-4.5F, -0.5F, -10, 9, 5, 3)
				.texOffs(92, 17).addBox(-3, 4, -9.5F, 1, 6, 1).addBox(2, 4, -9.5F, 1, 6, 1), PartPose.offset(0, -4, -8));
		body.addOrReplaceChild("left", CubeListBuilder.create().texOffs(44, 40).addBox(0, -1, -3, 9, 2, 6), PartPose.offset(6.5F, 5.5F, -4));
		body.addOrReplaceChild("right", CubeListBuilder.create().texOffs(44, 40).mirror().addBox(-9, -1, -3, 9, 2, 6), PartPose.offset(-6.5F, 5.5F, -4));
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		float by = Math.min(1, s.walkAnimationSpeed * 1.5F), t = s.ageInTicks;
		head.yRot = Mth.clamp(s.yRot, -45, 45) * Mth.DEG_TO_RAD;
		if (s.swims) {
			body.xRot = s.xRot * Mth.DEG_TO_RAD;
			if (neck != null) {
				// Stretched out in front.
				neck.xRot = 1.35F;
				head.y += 6;
				head.z -= 4.5F;
			}
			float beat = t * 0.3F, deep = 0.08F + 0.22F * by;
			hind.xRot = Mth.sin(beat) * deep;
			tail.xRot = Mth.sin(beat - 0.9F) * deep * 1.8F;
			left.zRot = 0.35F + Mth.sin(beat * 0.5F) * 0.3F;
			right.zRot = -left.zRot;
			left.yRot = -0.5F;
			right.yRot = 0.5F;
			return;
		}
		// On land they heave themselves along: up on the flippers, and the rest follows.
		float heave = Mth.sin(s.walkAnimationPos * 1.1F) * by;
		float up = props + Math.max(0, heave) * 0.14F;
		body.xRot = -up;
		body.y -= Mth.sin(up) * 5;
		hind.xRot = up * 0.9F - heave * 0.08F;
		tail.xRot = up * 0.1F;
		head.xRot = up + s.xRot * Mth.DEG_TO_RAD * 0.6F + Mth.sin(t * 0.04F) * 0.03F;
		float down = props > 0 ? props * 2.1F : 0.1F;
		left.zRot = down;
		right.zRot = -down;
		left.yRot = -0.35F + heave * 0.5F;
		right.yRot = 0.35F - heave * 0.5F;
		left.xRot = right.xRot = up;
	}
}
