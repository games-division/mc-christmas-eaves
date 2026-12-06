// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xmas.Xmas;
import dev.xmas.block.entity.ChristmasTreeBlockEntity;
import dev.xmas.tree.FirTree;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the potted Christmas tree (the fir, {@link FirTree}): a bark trunk, a thin needle leader at the top, and every
 * branch as three tapering needle boughs from the trunk out to its tip, drooping a little. Static, so it's cheap;
 * it only changes when the tree is replaced.
 */
public final class ChristmasTreeRenderer implements BlockEntityRenderer<ChristmasTreeBlockEntity, ChristmasTreeRenderer.State> {
	private static final RenderType NEEDLES = RenderTypes.entityCutout(Xmas.id("textures/block/radiata_needles.png"));
	private static final RenderType BARK = RenderTypes.entitySolid(Xmas.id("textures/block/radiata_log.png"));
	/** Along each branch: where its three boughs start and end (fractions of the branch). */
	private static final float[] SEGMENTS = {0.0F, 0.4F, 0.75F, 1.0F};

	public static final class State extends BlockEntityRenderState {
		FirTree.@Nullable Design design;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ChristmasTreeBlockEntity be, State s, float partialTick, Vec3 camera,
			ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(be, s, crumbling);
		s.design = be.design();
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		FirTree.Design d = s.design;
		if (d == null) {
			return;
		}
		int light = s.lightCoords;
		pose.pushPose();
		pose.translate(0.5F, 0.0F, 0.5F);
		collector.submitCustomGeometry(pose, BARK, (p, vc) -> {
			box(p, vc, light, new Vec3(0, 0, 0), new Vec3(0, d.trunkTop(), 0), 0.06, 0.06, 0.05, 0.05);
		});
		collector.submitCustomGeometry(pose, NEEDLES, (p, vc) -> {
			box(p, vc, light, new Vec3(0, d.trunkTop() - 0.1, 0), new Vec3(0, d.leaderTop(), 0), 0.06, 0.06, 0.015, 0.015);
			for (FirTree.Branch b : d.branches()) {
				Vec3 a = b.root(), z = b.tip();
				double t = b.thickness();
				for (int i = 0; i < 3; i++) {
					float f0 = SEGMENTS[i], f1 = SEGMENTS[i + 1];
					Vec3 s0 = a.lerp(z, f0), s1 = a.lerp(z, f1);
					double w0 = lerp(0.16 + t, 0.05, f0), w1 = lerp(0.16 + t, 0.05, f1);
					double h0 = lerp(t, 0.035, f0), h1 = lerp(t, 0.035, f1);
					box(p, vc, light, s0, s1, w0, h0, w1, h1);
				}
			}
		});
		pose.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // it reaches well outside its block
	}

	@Override
	public int getViewDistance() {
		return 96;
	}

	private static double lerp(double a, double b, double f) {
		return a + (b - a) * f;
	}

	/**
	 * A tapering box from {@code a} to {@code b}: half-width {@code w} across (horizontal) and half-height {@code h},
	 * at each end. For a vertical run the "across" is X.
	 */
	private static void box(PoseStack.Pose p, VertexConsumer vc, int light, Vec3 a, Vec3 b, double w0, double h0, double w1, double h1) {
		Vec3 f = b.subtract(a).normalize();
		Vec3 side = Math.abs(f.y) > 0.99 ? new Vec3(1, 0, 0) : f.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = side.cross(f).normalize();
		// Corners: 0..3 at a, 4..7 at b; order (-side,-up), (+side,-up), (+side,+up), (-side,+up).
		Vec3[] c = new Vec3[8];
		for (int end = 0; end < 2; end++) {
			Vec3 o = end == 0 ? a : b;
			double w = end == 0 ? w0 : w1, h = end == 0 ? h0 : h1;
			c[end * 4] = o.add(side.scale(-w)).add(up.scale(-h));
			c[end * 4 + 1] = o.add(side.scale(w)).add(up.scale(-h));
			c[end * 4 + 2] = o.add(side.scale(w)).add(up.scale(h));
			c[end * 4 + 3] = o.add(side.scale(-w)).add(up.scale(h));
		}
		quad(p, vc, light, up.scale(-1), c[0], c[1], c[5], c[4]);   // under
		quad(p, vc, light, up, c[3], c[7], c[6], c[2]);             // top
		quad(p, vc, light, side.scale(-1), c[0], c[4], c[7], c[3]); // left
		quad(p, vc, light, side, c[1], c[2], c[6], c[5]);           // right
		quad(p, vc, light, f.scale(-1), c[0], c[3], c[2], c[1]);    // root end
		quad(p, vc, light, f, c[4], c[5], c[6], c[7]);              // tip end
	}

	private static void quad(PoseStack.Pose p, VertexConsumer vc, int light, Vec3 n, Vec3 v0, Vec3 v1, Vec3 v2, Vec3 v3) {
		vertex(p, vc, light, n, v0, 0, 1);
		vertex(p, vc, light, n, v1, 1, 1);
		vertex(p, vc, light, n, v2, 1, 0);
		vertex(p, vc, light, n, v3, 0, 0);
	}

	private static void vertex(PoseStack.Pose p, VertexConsumer vc, int light, Vec3 n, Vec3 v, float u, float w) {
		vc.addVertex(p, (float) v.x, (float) v.y, (float) v.z).setColor(0xFFFFFFFF).setUv(u, w)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, (float) n.x, (float) n.y, (float) n.z);
	}
}
