// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import dev.xmas.treats.TreatsBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A mug set down, and the treats on a plate (the plate is a plain block model). The mug is a solid little model that
 * takes its colours and the picture on its front from its own 16x16 icon, so every mug works without art of its own.
 */
public final class TreatsRenderer implements BlockEntityRenderer<TreatsBlockEntity, TreatsRenderer.State> {
	private static final Identifier WHITE = Xmas.id("textures/entity/glow.png");
	/** Crumbs: x, z (pixels from the middle), size, colour (cookie, chocolate, carrot). */
	private static final float[][] CRUMBS = {{-2.5F, 1, 0.8F, 0xC88A4A}, {-1, -2.4F, 0.6F, 0xD79C5C}, {1.8F, 2.2F, 0.7F, 0xC88A4A},
			{0.4F, 0.6F, 0.5F, 0x6B3D20}, {2.9F, -1.2F, 0.6F, 0xF08A24}, {-3.4F, -1.3F, 0.5F, 0x6B3D20}, {-0.6F, 3.3F, 0.5F, 0xF08A24}};

	private final ItemModelResolver items;

	public TreatsRenderer(BlockEntityRendererProvider.Context ctx) {
		items = ctx.itemModelResolver();
	}

	public static final class State extends BlockEntityRenderState {
		@Nullable Identifier mug, drink;
		float yRot;
		boolean crumbs;
		final ItemStackRenderState[] treats = {new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState()};
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TreatsBlockEntity be, State s, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(be, s, crumbling);
		ItemStack mug = be.mug();
		s.mug = s.drink = null;
		s.yRot = 180 - be.turn() * 22.5F;
		s.crumbs = be.crumbs();
		if (!mug.isEmpty()) {
			ItemStack empty = ModItems.emptyMug(mug);
			s.mug = texture(empty.isEmpty() ? mug : empty);
			s.drink = empty.isEmpty() ? null : texture(mug);
		}
		for (int i = 0; i < s.treats.length; i++) {
			items.updateForTopItem(s.treats[i], mug.isEmpty() ? be.items().get(i) : ItemStack.EMPTY, ItemDisplayContext.FIXED, be.getLevel(), null, i);
		}
	}

	private static Identifier texture(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id.withPath("textures/item/" + id.getPath() + ".png");
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5F, 0, 0.5F);
		int light = s.lightCoords;
		if (s.mug != null) {
			pose.rotateDegrees(Axis.YP, s.yRot);
			pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
			boolean full = s.drink != null;
			collector.submitCustomGeometry(pose, RenderTypes.entityCutout(s.mug), (p, vc) -> mug(new Quads(p, vc, light), full));
			if (full) {
				collector.submitCustomGeometry(pose, RenderTypes.entityCutout(s.drink), (p, vc) -> drink(new Quads(p, vc, light)));
			}
		} else {
			for (int i = 0; i < s.treats.length; i++) {
				if (!s.treats[i].isEmpty()) {
					pose.pushPose();
					pose.translate((i % 2 == 0 ? -2.4F : 2.4F) / 16, (1.75F + i * 0.3F) / 16, (i < 2 ? -2.4F : 2.4F) / 16);
					pose.rotateDegrees(Axis.YP, 25 + i * 100);
					pose.rotateDegrees(Axis.XP, 90);
					pose.scale(0.4F, 0.4F, 0.4F);
					s.treats[i].submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
					pose.popPose();
				}
			}
			if (s.crumbs) {
				pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
				collector.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
					for (float[] c : CRUMBS) {
						Quads q = new Quads(p, vc, light);
						q.colour = 0xFF000000 | (int) c[3];
						q.box(c[0], 1.5F, c[1], c[0] + c[2], 1.5F + c[2] * 0.6F, c[1] + c[2], 8, 8);
					}
				});
			}
		}
		pose.popPose();
	}

	/** The pixels of a mug's icon that give its colours: glaze, base, lip and inside. The picture is x 3..11, y 6..14. */
	private static void mug(Quads q, boolean full) {
		float r = 3, in = 2.3F, top = 6.5F, floor = 1;
		q.box(-r, 0, -r, r, 0.5F, r, 5, 14); // the foot
		q.face(-r, 0.5F, r, r, top, r, 0, 0, 1, 3, 6, 11, 14); // front
		q.face(r, 0.5F, -r, -r, top, -r, 0, 0, -1, 3, 6, 11, 14); // back
		q.pixel = new float[] {13, 7};
		q.side(-r, 0.5F, -r, r, top, -1);
		q.side(r, 0.5F, r, -r, top, 1);
		q.box(r, 4.6F, -0.6F, 5, 5.6F, 0.6F, 13, 7); // the handle
		q.box(r, 1.6F, -0.6F, 5, 2.6F, 0.6F, 13, 7);
		q.box(4, 2.6F, -0.6F, 5, 4.6F, 0.6F, 13, 7);
		q.flat(-r, -r, r, -in, top, 4, 3); // the lip
		q.flat(-r, in, r, r, top, 4, 3);
		q.flat(-r, -in, -in, in, top, 4, 3);
		q.flat(in, -in, r, in, top, 4, 3);
		q.pixel = new float[] {4, 4};
		q.face(-in, floor, -in, in, top, -in, 0, 0, 1, 4.5F, 4.5F, 4.5F, 4.5F); // inside, looking in
		q.face(in, floor, in, -in, top, in, 0, 0, -1, 4.5F, 4.5F, 4.5F, 4.5F);
		q.side(in, floor, -in, in, top, -1);
		q.side(-in, floor, in, -in, top, 1);
		if (!full) {
			q.flat(-in, -in, in, in, floor, 4, 4);
		}
	}

	private static void drink(Quads q) {
		q.flat(-2.3F, -2.3F, 2.3F, 2.3F, 6.1F, 4, 5);
		// Marshmallows, heaped well above the rim so they show from the side (owner, 2026-12-24).
		q.box(-2.1F, 5.9F, -1.9F, 0, 8.1F, 0.2F, 4, 3);
		q.box(0.2F, 5.9F, -0.3F, 2.1F, 7.7F, 1.6F, 4, 3);
		q.box(-1.6F, 5.9F, 0.4F, 0, 7.4F, 2, 4, 3);
	}

	/** Quads in pixels, textured from one pixel of the icon or a stretch of it. */
	private static final class Quads {
		private final PoseStack.Pose p;
		private final VertexConsumer vc;
		private final int light;
		private int colour = -1;
		private float[] pixel = {0, 0};

		private Quads(PoseStack.Pose p, VertexConsumer vc, int light) {
			this.p = p;
			this.vc = vc;
			this.light = light;
		}

		private void v(float x, float y, float z, float u, float v, float nx, float ny, float nz) {
			vc.addVertex(p, x, y, z).setColor(colour).setUv(u / 16, v / 16).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		}

		/** An upright face across x at one z, from (x0, y0) at its left foot (seen from the front) to (x1, y1), icon area u0,v0..u1,v1. */
		private void face(float x0, float y0, float z, float x1, float y1, float z1, float nx, float ny, float nz, float u0, float v0, float u1, float v1) {
			v(x0, y1, z, u0, v0, nx, ny, nz);
			v(x0, y0, z, u0, v1, nx, ny, nz);
			v(x1, y0, z1, u1, v1, nx, ny, nz);
			v(x1, y1, z1, u1, v0, nx, ny, nz);
		}

		/** An upright face across z at one x, looking along {@code nx}; z0 is its left foot. */
		private void side(float x, float y0, float z0, float z1, float y1, float nx) {
			float u = pixel[0] + 0.5F, w = pixel[1] + 0.5F;
			v(x, y1, z0, u, w, nx, 0, 0);
			v(x, y0, z0, u, w, nx, 0, 0);
			v(x, y0, z1, u, w, nx, 0, 0);
			v(x, y1, z1, u, w, nx, 0, 0);
		}

		/** A level face looking up. */
		private void flat(float x0, float z0, float x1, float z1, float y, float px, float py) {
			float u = px + 0.5F, w = py + 0.5F;
			v(x0, y, z0, u, w, 0, 1, 0);
			v(x0, y, z1, u, w, 0, 1, 0);
			v(x1, y, z1, u, w, 0, 1, 0);
			v(x1, y, z0, u, w, 0, 1, 0);
		}

		private void box(float x0, float y0, float z0, float x1, float y1, float z1, float px, float py) {
			pixel = new float[] {px, py};
			float u = px + 0.5F, w = py + 0.5F;
			face(x0, y0, z1, x1, y1, z1, 0, 0, 1, u, w, u, w);
			face(x1, y0, z0, x0, y1, z0, 0, 0, -1, u, w, u, w);
			side(x0, y0, z0, z1, y1, -1F);
			side(x1, y0, z1, z0, y1, 1F);
			flat(x0, z0, x1, z1, y1, px, py);
		}
	}
}
