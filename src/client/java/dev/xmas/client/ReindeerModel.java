// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xmas.Xmas;
import net.minecraft.client.model.animal.equine.AbstractEquineModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.EquineRenderState;

/**
 * A reindeer, jointed as the game's horses are, so that it moves like one and a horse's saddle fits: slimmer legs, a pale ruff,
 * a stub of a tail and antlers. Santa's have a harness with bells.
 */
final class ReindeerModel extends AbstractEquineModel<ReindeerModel.State> {
	static final ModelLayerLocation LAYER = layer("main"), CALF = layer("calf"), NOSE = layer("nose");

	static final class State extends EquineRenderState {
		int coat, nose;
		boolean santas, rudolph;
	}

	private final ModelPart tail, collar, girth;

	ReindeerModel(ModelPart root) {
		super(root);
		tail = body.getChild("tail");
		collar = headParts.getChild("collar");
		girth = body.getChild("girth");
	}

	private static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(Xmas.id("reindeer"), name);
	}

	static LayerDefinition adult() {
		return LayerDefinition.create(mesh(true), 128, 64);
	}

	static LayerDefinition calf() {
		return LayerDefinition.create(mesh(false), 128, 64).apply(MeshTransformer.scaling(0.55F));
	}

	/** Only Rudolph's nose, on the same joints. */
	static LayerDefinition nose() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeListBuilder none = CubeListBuilder.create();
		PartDefinition body = root.addOrReplaceChild("body", none, PartPose.offset(0, 11, 5));
		for (String part : new String[] {"tail", "girth"}) body.addOrReplaceChild(part, none, PartPose.ZERO);
		for (String leg : new String[] {"left_hind_leg", "right_hind_leg", "left_front_leg", "right_front_leg"}) root.addOrReplaceChild(leg, none, PartPose.ZERO);
		PartDefinition head = root.addOrReplaceChild("head_parts", none, PartPose.offset(0, 4, -12));
		head.addOrReplaceChild("collar", none, PartPose.ZERO);
		head.addOrReplaceChild("nose", CubeListBuilder.create().addBox(-1.5F, -11.9F, -8.9F, 3, 3, 3), PartPose.ZERO);
		return LayerDefinition.create(mesh, 16, 16);
	}

	private static MeshDefinition mesh(boolean grown) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8, -16, 9, 9, 20), PartPose.offset(0, 11, 5));
		body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(80, 19).addBox(-1.5F, 0, -1, 3, 4, 2), PartPose.offset(0, -7, 4));
		body.addOrReplaceChild("girth", CubeListBuilder.create().texOffs(0, 40).addBox(-5, -8.5F, -13, 10, 10, 2)
				.texOffs(30, 29).addBox(-5.8F, -4, -13.5F, 2, 2, 2).texOffs(30, 29).addBox(3.8F, -4, -13.5F, 2, 2, 2), PartPose.ZERO);
		PartDefinition head = root.addOrReplaceChild("head_parts", CubeListBuilder.create()
				.texOffs(58, 0).addBox(-2, -6, -2, 4, 12, 7)
				.texOffs(80, 0).addBox(-2.5F, -4, -4, 5, 9, 3)
				.texOffs(96, 0).addBox(-3, -11, -2, 6, 5, 7)
				.texOffs(58, 19).addBox(-2, -10.8F, -7, 4, 5, 5), PartPose.offset(0, 4, -12));
		head.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(0, 29).addBox(-3, 0.5F, -4.5F, 6, 2, 10)
				.texOffs(38, 29).addBox(-1, 2, -6, 2, 2, 2), PartPose.ZERO);
		for (int side = -1; side <= 1; side += 2) {
			String name = side < 0 ? "right" : "left";
			for (boolean front : new boolean[] {true, false}) {
				root.addOrReplaceChild(name + (front ? "_front_leg" : "_hind_leg"), CubeListBuilder.create().texOffs(58, 29).addBox(-1.5F, -3, -1.5F, 3, 13, 3),
						PartPose.offset(side * 2.9F, 14, front ? -9 : 7));
			}
			head.addOrReplaceChild(name + "_ear", CubeListBuilder.create().texOffs(80, 15).addBox(side < 0 ? -3.5F : 0.5F, -1, -0.5F, 3, 2, 1),
					PartPose.offsetAndRotation(side * 2.6F, -10, 3.6F, 0, side * -0.3F, side * -0.2F));
			if (!grown) continue;
			// Up and out, then forwards again at the top, with four tines each.
			PartDefinition beam = head.addOrReplaceChild(name + "_antler", CubeListBuilder.create().texOffs(100, 14)
					.addBox(-0.5F, -8, -0.5F, 1, 8, 1).addBox(-0.5F, -2, -4.5F, 1, 1, 4).addBox(-0.5F, -4, -5.5F, 1, 2, 1).addBox(-0.5F, -6, 0.5F, 1, 1, 3),
					PartPose.offsetAndRotation(side * 1.8F, -10.8F, 3, -0.75F, 0, side * 0.55F));
			beam.addOrReplaceChild(name + "_top", CubeListBuilder.create().texOffs(100, 14)
					.addBox(-0.5F, -8, -0.5F, 1, 8, 1).addBox(-0.5F, -4, 0.5F, 1, 1, 3).addBox(-0.5F, -7, 0.5F, 1, 1, 2).addBox(side < 0 ? 0.5F : -2.5F, -6, -0.5F, 2, 1, 1),
					PartPose.offsetAndRotation(0, -7.5F, 0, 0.75F, 0, side * -0.55F));
		}
		return mesh;
	}

	/** Moves to the middle of his nose, as he's holding his head now. */
	void toNose(PoseStack pose) {
		root().translateAndRotate(pose);
		headParts.translateAndRotate(pose);
		pose.translate(0, -10.4F / 16, -7.4F / 16);
	}

	@Override
	public void setupAnim(State s) {
		super.setupAnim(s);
		collar.visible = girth.visible = s.santas;
		tail.resetPose(); // a horse's streams out behind
		tail.xRot = 0.35F;
	}
}
