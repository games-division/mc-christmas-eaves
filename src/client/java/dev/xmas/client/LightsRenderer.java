// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xmas.Xmas;
import dev.xmas.block.entity.LightControllerBlockEntity;
import dev.xmas.block.entity.LightsBlockEntity;
import dev.xmas.lights.Drip;
import dev.xmas.lights.LightGeometry;
import dev.xmas.lights.LightKind;
import dev.xmas.lights.LightsData;
import dev.xmas.lights.Pattern;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lit bulbs, drawn full-bright every frame in place of the clear glass bulbs the chunk mesh has while they're off. Each bulb's colour is worked out
 * here from the controller's pattern and seed, the bulb's index along the strand and the level's game time, so
 * nothing is sent per frame. Unlit cells submit nothing. One render type for every bulb, so they batch.
 */
public final class LightsRenderer implements BlockEntityRenderer<LightsBlockEntity, LightsRenderer.State> {
	/**
	 * Emissive and translucent: the colour isn't shaded by the world light or face direction, and the texture's soft
	 * rim shows. (The other candidate, {@code eyes}, is additive and washes out in daylight.)
	 */
	private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(Xmas.id("textures/entity/light_bulb.png"));
	/** Lit bulbs are drawn a little bigger than unlit ones. */
	static final float GROW = 0.15f / 16;
	/** Game time wraps here so the float keeps its precision (a jump every ~14 hours of play). */
	private static final long WRAP = 1_000_000L;

	public static final class State extends BlockEntityRenderState {
		List<LightGeometry.Bulb> bulbs = List.of();
		Pattern pattern = Pattern.STEADY;
		long seed;
		int firstBulb;
		float time;
		/** Per bulb: the icicle drip's brightness (1 = none), or null when the cell has no icicle drops. */
		float @Nullable [] drip;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(LightsBlockEntity be, State s, float partialTick, Vec3 camera,
			ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(be, s, crumbling);
		Level level = be.getLevel();
		if (!be.isLit() || level == null) {
			s.bulbs = List.of();
			return;
		}
		s.bulbs = be.moving();
		if (s.bulbs.isEmpty()) {
			return;
		}
		s.firstBulb = be.firstBulb();
		BlockPos c = be.controller();
		if (c != null && level.getBlockEntity(c) instanceof LightControllerBlockEntity ctrl) {
			s.pattern = ctrl.pattern();
			s.seed = ctrl.seed();
		} else {
			s.pattern = Pattern.STEADY;
			s.seed = 0;
		}
		s.time = (level.getGameTime() % WRAP) + partialTick;
		s.drip = drip(be, s.bulbs, s.drip, level.getGameTime(), s.time);
	}

	/**
	 * The icicle drip for each bulb of the cell (see {@link Drip}): its distance from the top of its whole strip
	 * (walked up and down by the block entity, cached) and its drop's length decide when the pulse passes it.
	 */
	private static float @Nullable [] drip(LightsBlockEntity be, List<LightGeometry.Bulb> bulbs, float @Nullable [] out,
			long now, float time) {
		boolean any = false;
		for (LightGeometry.Bulb b : bulbs) {
			if (b.drop() >= 0) {
				any = true;
				break;
			}
		}
		if (!any) {
			return null;
		}
		if (out == null || out.length != bulbs.size()) {
			out = new float[bulbs.size()];
		}
		BlockPos pos = be.getBlockPos();
		int x = pos.getX(), y = pos.getY(), z = pos.getZ();
		for (int n = 0; n < out.length; n++) {
			LightGeometry.Bulb b = bulbs.get(n);
			if (b.drop() < 0) {
				out[n] = 1;
				continue;
			}
			int face = 2 + b.drop() / LightGeometry.DROPS, i = b.drop() % LightGeometry.DROPS;
			int top = be.stripTop(face, now), bottom = be.stripBottom(face, now);
			LightsData bd = be.stripBottomData(face, now);
			float endPx = bd.drapeKind(face) == LightKind.ICICLE.id
					? LightGeometry.icicleBottom(x, bottom, z, face, i, bd.piece(face)) : 0;
			float d = (top - y) * 16 + LightGeometry.STRIP_TOP - (b.box().y0() + b.box().y1()) * 8;
			float length = (top - bottom) * 16 + LightGeometry.STRIP_TOP - endPx;
			out[n] = Drip.level(Drip.seed(x, top, z, face, i), d, length, time);
		}
		return out;
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		List<LightGeometry.Bulb> bulbs = s.bulbs;
		if (bulbs.isEmpty()) {
			return;
		}
		Pattern pattern = s.pattern;
		long seed = s.seed;
		int first = s.firstBulb;
		int row = (s.blockPos.getX() + s.blockPos.getZ()) * LightGeometry.DROPS;
		float time = s.time;
		float[] drip = s.drip == null ? null : s.drip.clone();
		collector.submitCustomGeometry(pose, TYPE, (p, vc) -> {
			for (int n = 0; n < bulbs.size(); n++) {
				LightGeometry.Bulb b = bulbs.get(n);
				boolean icicle = drip != null && b.drop() >= 0;
				// Chase and twinkle light whole icicles, side by side along the edge; the drip runs in the steady patterns.
				int argb = pattern.colour(b.box().rgb(), seed, icicle && pattern.switches() ? row + LightGeometry.along(b.drop()) : first + b.index(), time);
				if (icicle && pattern.drips()) {
					argb = Pattern.scale(argb, drip[n] * (argb >>> 24) / 255f);
				}
				cube(p, vc, b.box(), LightsModel.lit(argb));
			}
		});
	}

	/** Only those with something changing: there may be thousands that stay as they are, which are part of the chunk. */
	@Override
	public boolean shouldRender(LightsBlockEntity be, Vec3 camera) {
		return be.isLit() && !be.moving().isEmpty() && BlockEntityRenderer.super.shouldRender(be, camera);
	}

	@Override
	public int getViewDistance() {
		return 96;
	}

	private static void cube(PoseStack.Pose p, VertexConsumer vc, LightGeometry.Box b, int argb) {
		float x0 = b.x0() - GROW, y0 = b.y0() - GROW, z0 = b.z0() - GROW;
		float x1 = b.x1() + GROW, y1 = b.y1() + GROW, z1 = b.z1() + GROW;
		face(p, vc, argb, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
		face(p, vc, argb, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		face(p, vc, argb, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
		face(p, vc, argb, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
		face(p, vc, argb, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
		face(p, vc, argb, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
	}

	private static void face(PoseStack.Pose p, VertexConsumer vc, int argb, float nx, float ny, float nz,
			float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
		vertex(p, vc, argb, nx, ny, nz, ax, ay, az, 0, 0);
		vertex(p, vc, argb, nx, ny, nz, bx, by, bz, 0, 1);
		vertex(p, vc, argb, nx, ny, nz, cx, cy, cz, 1, 1);
		vertex(p, vc, argb, nx, ny, nz, dx, dy, dz, 1, 0);
	}

	private static void vertex(PoseStack.Pose p, VertexConsumer vc, int argb, float nx, float ny, float nz,
			float x, float y, float z, float u, float v) {
		vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, nx, ny, nz);
	}
}
