// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xmas.ornament.DoorFace;
import dev.xmas.ornament.Wreath;
import dev.xmas.registry.ModItems;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws a wreath flat on its door, placed from the door's state each frame so it never lags behind the door. */
public class WreathRenderer extends EntityRenderer<Wreath, WreathRenderer.State> {
	private static final float SCALE = 0.85F, DEPTH = 1.8F;

	private final ItemModelResolver itemModelResolver;

	public WreathRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public float facing;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Wreath wreath, State state, float partialTicks) {
		super.extractRenderState(wreath, state, partialTicks);
		itemModelResolver.updateForNonLiving(state.item, new ItemStack(ModItems.HOLLY_WREATH), ItemDisplayContext.FIXED, wreath);
		BlockState door = wreath.door();
		if (door != null) {
			Vec3 at = DoorFace.point(door, wreath.getPos(), wreath.front(), Wreath.OUT);
			state.x = at.x;
			state.y = at.y;
			state.z = at.z;
			state.facing = 180.0F - DoorFace.normal(door, wreath.front()).toYRot();
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, pose, collector, camera);
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, state.facing);
		pose.scale(SCALE, SCALE, DEPTH);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}
}
