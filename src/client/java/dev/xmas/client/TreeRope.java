// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xmas.Xmas;
import dev.xmas.lights.LightKind;
import dev.xmas.tree.FirTree;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Garland or tinsel wound round the small Christmas tree: a spiral in little swags, just inside the branch tips. */
final class TreeRope {
	private TreeRope() {}

	private static final double TURNS = 4, BOTTOM = 0.42, TOP = 2.3, HALF = 0.1;
	private static final int STEPS = 30 * (int) TURNS, SWAGS = 6;
	/** Frames in the tinsel textures, one above the other, and ticks each shows (as their .mcmeta). */
	private static final int FRAMES = 8, FRAME_TICKS = 3;
	/** Per spiral (the second half a turn round from the first), per step: x, y, z and the outward direction's x, z. Every small tree has the same outline. */
	private static final float[][][] PATHS = new float[2][][];

	private static float[][] path(FirTree.Design d, int spiral) {
		if (PATHS[spiral] == null) {
			float[][] path = new float[STEPS + 1][];
			for (int i = 0; i <= STEPS; i++) {
				double t = (double) i / STEPS, a = 2 * Math.PI * TURNS * t + Math.PI * spiral;
				double y = BOTTOM + (TOP - BOTTOM) * t, r = FirTree.outline(d, y) * 0.97;
				y -= 0.08 * Math.abs(Math.sin(a * SWAGS / 2)) * (1 - 0.6 * t);
				path[i] = new float[] {(float) (Math.cos(a) * r), (float) y, (float) (Math.sin(a) * r), (float) Math.cos(a), (float) Math.sin(a)};
			}
			PATHS[spiral] = path;
		}
		return PATHS[spiral];
	}

	static void submit(LightKind kind, FirTree.Design d, int spiral, long time, PoseStack pose, SubmitNodeCollector collector, int light) {
		float[][] path = path(d, spiral);
		int frames = kind == LightKind.GARLAND ? 1 : FRAMES;
		float frame = time / FRAME_TICKS % frames;
		collector.submitCustomGeometry(pose, RenderTypes.entityCutout(Xmas.id("textures/block/" + kind.itemName + ".png")), (p, vc) -> {
			for (int plane = 0; plane < 3; plane++) {
				float out = (float) (Math.cos(Math.PI * plane / 3) * HALF), up = (float) (Math.sin(Math.PI * plane / 3) * HALF);
				float v = plane == 1 ? 0.5F : 0;
				for (int i = 0; i < STEPS; i++) {
					float u = (i % 4 + plane) % 4 / 4F;
					vertex(p, vc, light, path[i], out, up, u, (frame + v) / frames);
					vertex(p, vc, light, path[i], -out, -up, u, (frame + v + 0.5F) / frames);
					vertex(p, vc, light, path[i + 1], -out, -up, u + 0.25F, (frame + v + 0.5F) / frames);
					vertex(p, vc, light, path[i + 1], out, up, u + 0.25F, (frame + v) / frames);
				}
			}
		});
	}

	/** Lit mostly from above, like the needles, whichever way the strip faces. */
	private static void vertex(PoseStack.Pose p, VertexConsumer vc, int light, float[] at, float out, float up, float u, float v) {
		vc.addVertex(p, at[0] + at[3] * out, at[1] + up, at[2] + at[4] * out).setColor(0xFFFFFFFF).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, at[3] * 0.5F, 0.86F, at[4] * 0.5F);
	}
}
