// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.xmas.Xmas;
import dev.xmas.door.GrandDoorBlock;
import dev.xmas.door.GrandDoorBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws a whole grand or arched door from the foot of its hinge, wherever it is in its swing. In pixels: x out from the hinge, y up, z the way it opens. */
final class GrandDoorRenderer implements BlockEntityRenderer<GrandDoorBlockEntity, GrandDoorRenderer.State> {
	private static final RenderType LOOK = RenderTypes.entityCutout(Xmas.id("textures/entity/grand_door.png")), ARCHED = RenderTypes.entityCutout(Xmas.id("textures/entity/arched_door.png"));
	/** An arched leaf: where its curve starts and how high that rises, and how wide each step of the curve is drawn. */
	private static final int SPRING = 62, RISE = 34, STEP = 2;
	/** The frame in the corner over the curve stands out from the leaf on both sides. */
	private static final float FRAME = 3;
	private static final float HALF = GrandDoorBlock.THICK / 2F;

	static final class State extends BlockEntityRenderState {
		boolean whole, right, joined;
		GrandDoorBlock.Leaf leaf = GrandDoorBlock.GRAND;
		float swing, turn;
		/** One for each block up, from the brighter side. */
		int[] light = new int[0];
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(GrandDoorBlockEntity be, State s, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(be, s, crumbling);
		s.whole = be.out() == 0 && be.up() == 0;
		if (!s.whole) return;
		s.right = be.right();
		s.joined = be.joined();
		s.leaf = ((GrandDoorBlock) be.getBlockState().getBlock()).leaf();
		if (s.light.length != s.leaf.high()) s.light = new int[s.leaf.high()];
		s.swing = be.swing(partialTick);
		Direction away = GrandDoorBlock.away(be.getBlockState().getValue(GrandDoorBlock.SIDE), be.right(), be.open());
		s.turn = -away.toYRot();
		if (be.getLevel() == null) {
			java.util.Arrays.fill(s.light, s.lightCoords);
			return;
		}
		// Light from the middle of the leaf, or either side of it: posts and walls may be dark inside.
		Direction runs = be.open() ? away : be.right() ? away.getClockWise() : away.getCounterClockWise();
		Direction through = be.open() ? runs.getClockWise() : away;
		BlockPos middle = be.getBlockPos().relative(runs, s.leaf.wide() / 2);
		for (int up = 0; up < s.light.length; up++) {
			BlockPos at = middle.above(up);
			s.light[up] = LightCoordsUtil.max(LightCoordsUtil.getLightCoords(be.getLevel(), at), LightCoordsUtil.max(
					LightCoordsUtil.getLightCoords(be.getLevel(), at.relative(through)), LightCoordsUtil.getLightCoords(be.getLevel(), at.relative(through.getOpposite()))));
		}
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!s.whole) return;
		float hinge = 8 - GrandDoorBlock.INSET - HALF;
		int way = s.right ? -1 : 1; // looking the way it opens, right is -x
		pose.pushPose();
		pose.translate(0.5F, 0, 0.5F);
		pose.rotateDegrees(Axis.YP, s.turn);
		pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
		pose.translate(-way * hinge, 0, -hinge);
		boolean arched = s.leaf.byHand();
		int wide = s.leaf.wide() * 16 + (s.joined ? 8 : 0), high = s.leaf.high() * 16;
		if (arched) collector.submitCustomGeometry(pose, ARCHED, (p, vc) -> corner(new Pen(p, vc, way, s.light, wide, high, s.joined ? 64 : 0, FRAME)));
		pose.rotateDegrees(Axis.YP, -way * 90 * s.swing);
		if (arched) collector.submitCustomGeometry(pose, ARCHED, (p, vc) -> curved(new Pen(p, vc, way, s.light, wide, high, s.joined ? 64 : 0, HALF)));
		else collector.submitCustomGeometry(pose, LOOK, (p, vc) -> leaf(new Pen(p, vc, way, s.light, wide, high, 0, HALF), s.leaf));
		pose.popPose();
	}

	private static void leaf(Pen pen, GrandDoorBlock.Leaf leaf) {
		// A block at a time, for the light.
		for (int up = 0; up < leaf.high(); up++) {
			int in = leaf.inset(up) * 16;
			pen.slab(in, pen.wide - in, up * 16, up * 16 + 16, up == 0, up == leaf.high() - 1 || leaf.inset(up + 1) * 16 > in);
		}
	}

	/** How high an arched leaf is, this far out from its hinge, in whole pixels. */
	private static int top(float x, int wide) {
		float far = (wide - x) / wide;
		return SPRING + Math.round(RISE * (float) Math.sqrt(Math.max(0, 1 - far * far)));
	}

	private static void curved(Pen pen) {
		for (int up = 0; up * 16 < SPRING - 14; up++) pen.slab(0, pen.wide, up * 16, up * 16 + 16, up == 0, false);
		int from = (SPRING - 14 + 15) / 16 * 16;
		for (int x = 0; x < pen.wide; x += STEP) { // a strip at a time: each one's side is hidden by the next, but for the step up
			int top = top(x + STEP / 2F, pen.wide);
			for (int y = from; y < top; y = (y / 16 + 1) * 16) pen.slab(x, x + STEP, y, Math.min(top, (y / 16 + 1) * 16), false, top <= (y / 16 + 1) * 16);
		}
	}

	/** What fills the doorway's corner over the curve. It doesn't swing. */
	private static void corner(Pen pen) {
		for (int x = 0; x < pen.wide; x += STEP) {
			int low = top(x + STEP / 2F, pen.wide);
			for (int y = low; y < pen.high; y = (y / 16 + 1) * 16) pen.at(96).slab(x, x + STEP, y, Math.min(pen.high, (y / 16 + 1) * 16), y == low, false);
		}
	}

	/** Draws slabs of the leaf; {@code way} is 1 or -1, whether x runs with the leaf or against it. */
	private record Pen(PoseStack.Pose p, VertexConsumer vc, int way, int[] light, int wide, int high, int left, float half, int down) {
		Pen(PoseStack.Pose p, VertexConsumer vc, int way, int[] light, int wide, int high, int left, float half) {
			this(p, vc, way, light, wide, high, left, half, 0);
		}

		/** Takes its picture from this much further down the texture. */
		Pen at(int down) {
			return new Pen(p, vc, way, light, wide, high, left, half, down);
		}

		private static final float[] SHEET = {128, 256};
		/** The leaf's own hinge edge is a little outside the pivot. */
		private static final float EDGE = GrandDoorBlock.INSET + HALF;

		private void v(float x, float y, float z, float u, float v, float nx, float ny, float nz) {
			int row = Math.clamp((int) (y / 16), 0, light.length - 1);
			vc.addVertex(p, way * (x - EDGE), y, z).setColor(-1).setUv((u + left) / 128, (down > 0 ? down + Math.min(v, 31) : v) / SHEET[high > 96 ? 1 : 0]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light[row]).setNormal(p, way * nx, ny, nz);
		}

		private void quad(float[][] c, float nx, float ny, float nz) {
			for (int i = 0; i < 4; i++) { // the other way round when mirrored, so it still faces out
				float[] a = c[way > 0 ? i : 3 - i];
				v(a[0], a[1], a[2], a[3], a[4], nx, ny, nz);
			}
		}

		void slab(float x0, float x1, float y0, float y1, boolean foot, boolean top) {
			float a = high - y1, b = high - y0, h = half;
			quad(new float[][] {{x0, y1, h, x0, a}, {x0, y0, h, x0, b}, {x1, y0, h, x1, b}, {x1, y1, h, x1, a}}, 0, 0, 1);
			quad(new float[][] {{x1, y1, -h, x1, a}, {x1, y0, -h, x1, b}, {x0, y0, -h, x0, b}, {x0, y1, -h, x0, a}}, 0, 0, -1);
			// Edges come from a strip beside the leaf on the texture.
			quad(new float[][] {{x0, y1, -h, wide, a}, {x0, y0, -h, wide, b}, {x0, y0, h, wide + 4, b}, {x0, y1, h, wide + 4, a}}, -1, 0, 0);
			quad(new float[][] {{x1, y1, h, wide, a}, {x1, y0, h, wide, b}, {x1, y0, -h, wide + 4, b}, {x1, y1, -h, wide + 4, a}}, 1, 0, 0);
			if (top) quad(new float[][] {{x0, y1, -h, wide, x0}, {x0, y1, h, wide + 4, x0}, {x1, y1, h, wide + 4, x1}, {x1, y1, -h, wide, x1}}, 0, 1, 0);
			if (foot) quad(new float[][] {{x0, y0, h, wide, x0}, {x0, y0, -h, wide + 4, x0}, {x1, y0, -h, wide + 4, x1}, {x1, y0, h, wide, x1}}, 0, -1, 0);
		}
	}

	/** It's far bigger than its block. */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 192;
	}
}
