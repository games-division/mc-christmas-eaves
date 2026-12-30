// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xmas.Xmas;
import dev.xmas.block.entity.ChristmasTreeBlockEntity;
import dev.xmas.ornament.HungItem;
import dev.xmas.lights.LightKind;
import dev.xmas.tree.FirTree;
import net.minecraft.client.Minecraft;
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
 * Draws the small Christmas tree ({@link FirTree}): a bark trunk and the foliage ({@link ChristmasTreeMesh}). Static, so it's
 * cheap; it only changes when the tree is replaced.
 */
public final class ChristmasTreeRenderer implements BlockEntityRenderer<ChristmasTreeBlockEntity, ChristmasTreeRenderer.State> {
	private static final RenderType NEEDLES = RenderTypes.entityCutout(Xmas.id("textures/entity/fir_needles.png"));
	private static final RenderType BARK = RenderTypes.entitySolid(Xmas.id("textures/block/radiata_log.png"));
	/** The same needles with no gaps, for the inside of the tree. */
	private static final RenderType CORE = RenderTypes.entitySolid(Xmas.id("textures/entity/fir_needles.png"));

	public static final class State extends BlockEntityRenderState {
		FirTree.@Nullable Design design;
		boolean star;
		/** The garland and tinsel wound round it. */
		final LightKind[] trims = {LightKind.NONE, LightKind.NONE};
		long time;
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
		s.trims[0] = be.trim(0);
		s.trims[1] = be.trim(1);
		s.time = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
		Vec3 top = be.hookPoint(FirTree.TOP);
		s.star = top != null && be.getLevel() != null && !be.getLevel().getEntitiesOfClass(HungItem.class,
				net.minecraft.world.phys.AABB.ofSize(top, 0.1, 0.1, 0.1), HungItem::onTop).isEmpty();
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
		ChristmasTreeMesh mesh = ChristmasTreeMesh.of(d, s.star);
		collector.submitCustomGeometry(pose, CORE, (p, vc) -> ChristmasTreeMesh.draw(mesh.core, p, vc, light));
		collector.submitCustomGeometry(pose, NEEDLES, (p, vc) -> ChristmasTreeMesh.draw(mesh.needles, p, vc, light));
		for (int i = 0; i < 2; i++) {
			if (s.trims[i] != LightKind.NONE) {
				TreeRope.submit(s.trims[i], d, i, s.time, pose, collector, light);
			}
		}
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

	/** Being drawn off screen skips the game's own check for what's hidden, so leave out trees behind you, and ones with a roof over them from afar. */
	@Override
	public boolean shouldRender(ChristmasTreeBlockEntity be, Vec3 camera) {
		Vec3 to = Vec3.atCenterOf(be.getBlockPos()).subtract(camera);
		double far = to.length();
		if (far > getViewDistance()) {
			return false;
		}
		if (far > NEAR && to.dot(new Vec3(Minecraft.getInstance().gameRenderer.mainCamera().forwardVector())) < 0) {
			return false;
		}
		return far <= INDOORS || be.getLevel() == null || be.getLevel().canSeeSky(be.getBlockPos().above(3));
	}

	/** Always drawn this close, as its branches may be in view though its foot isn't. */
	private static final double NEAR = 16;
	/** How far off a tree under a roof can be seen. */
	private static final double INDOORS = 32;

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
