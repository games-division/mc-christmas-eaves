// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xmas.tree.FirTree;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/**
 * The small Christmas tree's foliage (owner, 2026-12-23: a thick, full cone, no trunk showing). Three layers: a dark
 * solid core so nothing shows through, closely packed boughs with side twigs over it, and the hook branches
 * ({@link FirTree.Branch}), whose tips stick out a little further so hung items stay in view. Worked out once per tree
 * and kept, so drawing only copies vertices.
 */
final class ChristmasTreeMesh {
	/** Per vertex: x, y, z, u, v, nx, ny, nz, brightness. */
	private static final int STRIDE = 9;
	private static final double TIER_GAP = 0.19, LOWEST = 0.2, BOUGH_SPACING = 0.2;
	/** How far short of the hook tips the boughs stop. */
	private static final double INSET = 0.17;
	/** With a star on top, the tree stops here, inside the bottom of the star. */
	private static final double STAR_CUT = 2.5;

	final float[] core, needles;

	private record Key(long seed, boolean star) {}

	private static final Map<Key, ChristmasTreeMesh> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, ChristmasTreeMesh> e) {
			return size() > 128; // fewer than are in view would mean making them again every frame
		}
	};

	/** Render thread only. */
	static ChristmasTreeMesh of(FirTree.Design d, boolean star) {
		return CACHE.computeIfAbsent(new Key(d.seed(), star), k -> new ChristmasTreeMesh(d, star));
	}

	private float[] out = new float[1 << 15];
	private int n;
	private final Random rnd;
	private final FirTree.Design design;

	private ChristmasTreeMesh(FirTree.Design d, boolean star) {
		design = d;
		rnd = new Random(d.seed() ^ 0x1EAF5L);
		double top = star ? STAR_CUT : d.leaderTop();
		core(top);
		core = take();
		for (int t = 0; LOWEST + t * TIER_GAP < top - 0.12; t++) {
			double y = LOWEST + t * TIER_GAP;
			double r = reach(y);
			int count = (int) Math.max(5, Math.round(2 * Math.PI * r / BOUGH_SPACING));
			double turn = rnd.nextDouble() * Math.PI * 2;
			for (int b = 0; b < count; b++) {
				double a = turn + (b + (rnd.nextDouble() - 0.5) * 0.6) * 2 * Math.PI / count;
				double len = r * (0.88 + rnd.nextDouble() * 0.2);
				double rise = y + (rnd.nextDouble() - 0.5) * 0.08;
				bough(a, len * 0.3, rise + 0.1, len, Math.max(0.03, rise - 0.12 * len), 0.72F + rnd.nextFloat() * 0.28F);
			}
		}
		for (FirTree.Branch b : d.branches()) {
			double len = Math.hypot(b.tip().x, b.tip().z);
			bough(Math.atan2(b.tip().z, b.tip().x), len * 0.3, b.root().y, len, b.tip().y, 1.0F);
		}
		// The leader: a slim spike at the very top.
		if (!star) {
			box(new Vec3(0, top - 0.3, 0), new Vec3(0, top, 0), 0.05, 0.05, 0.015, 0.9F, 1.0F, true);
		}
		needles = take();
		out = null;
	}

	/** How far the boughs reach at this height: just inside the hook tips, closing in to them near the top. */
	private double reach(double y) {
		return Math.max(0.05, FirTree.outline(design, y) - INSET * Math.clamp(design.leaderTop() - y, 0, 1));
	}

	/** Stacked, slightly flared skirts, dark: what you see between the boughs. */
	private void core(double top) {
		int sides = 10;
		double step = 0.3;
		for (double y = 0.14; y < top - 0.2; y += step) {
			double y1 = Math.min(y + step * 1.3, top - 0.1);
			double r0 = reach(y) * 0.72, r1 = reach(y1) * 0.5;
			double turn = rnd.nextDouble();
			for (int i = 0; i < sides; i++) {
				double a0 = turn + i * 2 * Math.PI / sides, a1 = turn + (i + 1) * 2 * Math.PI / sides;
				Vec3 p0 = at(a0, r0, y), p1 = at(a1, r0, y), q0 = at(a0, r1, y1), q1 = at(a1, r1, y1);
				Vec3 normal = at((a0 + a1) / 2, 0.9, 0.4).normalize();
				quad(normal, p1, p0, q0, q1, 0, 0, 1, 1, 0.38F, 0.38F);
				Vec3 mid = new Vec3(0, y, 0);
				quad(new Vec3(0, -1, 0), mid, p0, p1, mid, 0, 0, 1, 1, 0.3F, 0.3F);
			}
		}
	}

	/** One bough from the core out to its tip, sagging then lifting at the end, with a twig to each side. */
	private void bough(double a, double r0, double y0, double r1, double y1, float light) {
		double len = r1 - r0;
		double w = 0.04 + 0.04 * Math.min(1, len / 0.7);
		Vec3 root = at(a, r0, y0), tip = at(a, r1, y1);
		Vec3 elbow = root.lerp(tip, 0.6).add(0, -0.035 * len, 0);
		box(root, elbow, w, w * 0.55, w * 0.9, light * 0.45F, light * 0.75F, false);
		box(elbow, tip, w * 0.9, w * 0.5, w * 0.35, light * 0.75F, light, true);
		double twig = len * 0.38;
		if (twig > 0.05) {
			for (int side = -1; side <= 1; side += 2) {
				double ta = a + side * (0.55 + rnd.nextDouble() * 0.25);
				Vec3 from = root.lerp(tip, 0.45 + rnd.nextDouble() * 0.15);
				Vec3 to = from.add(Math.cos(ta) * twig, (y1 - y0) / len * twig * 0.8 - 0.01, Math.sin(ta) * twig);
				box(from, to, w * 0.75, w * 0.4, w * 0.3, light * 0.6F, light * 0.95F, false);
			}
		}
	}

	private static Vec3 at(double a, double r, double y) {
		return new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
	}

	/** A bough piece: half-width {@code w0} and half-height {@code h0} at {@code a}, narrowing to {@code w1} square at {@code b}. */
	private void box(Vec3 a, Vec3 b, double w0, double h0, double w1, float dark, float bright, boolean cap) {
		Vec3 f = b.subtract(a);
		double len = f.length();
		f = f.scale(1 / len);
		Vec3 side = Math.abs(f.y) > 0.99 ? new Vec3(1, 0, 0) : f.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = side.cross(f).normalize();
		double h1 = Math.min(w1, h0);
		Vec3 a0 = a.add(side.scale(-w0)).add(up.scale(-h0)), a1 = a.add(side.scale(w0)).add(up.scale(-h0));
		Vec3 a2 = a.add(side.scale(w0)).add(up.scale(h0)), a3 = a.add(side.scale(-w0)).add(up.scale(h0));
		Vec3 b0 = b.add(side.scale(-w1)).add(up.scale(-h1)), b1 = b.add(side.scale(w1)).add(up.scale(-h1));
		Vec3 b2 = b.add(side.scale(w1)).add(up.scale(h1)), b3 = b.add(side.scale(-w1)).add(up.scale(h1));
		// Needles at twice the block texture's fineness, from a random spot on it.
		float du = (float) Math.min(1, w0 * 4), dv = (float) Math.min(1, len * 2);
		float u = rnd.nextFloat() * (1 - du), v = rnd.nextFloat() * (1 - dv);
		// Lit mostly from above, like leaves, so the sides don't go dark.
		quad(up.scale(-1), a0, a1, b1, b0, u, v, u + du, v + dv, dark * 0.8F, bright * 0.8F);
		quad(leafy(up), a2, a3, b3, b2, u, v, u + du, v + dv, dark, bright);
		quad(leafy(side.scale(-1)), a3, a0, b0, b3, u, v, u + du, v + dv, dark, bright);
		quad(leafy(side), a1, a2, b2, b1, u, v, u + du, v + dv, dark, bright);
		if (cap) { // the outer end; the others are hidden or tiny
			quad(leafy(f), b0, b1, b2, b3, u, v, u + du, v + du, bright, bright);
		}
	}

	private static Vec3 leafy(Vec3 normal) {
		return normal.scale(0.7).add(0, 0.7, 0).normalize();
	}

	/** The first two corners take {@code lightA}, the last two {@code lightB}. */
	private void quad(Vec3 normal, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float v0, float u1, float v1, float lightA, float lightB) {
		vertex(normal, a, u0, v0, lightA);
		vertex(normal, b, u1, v0, lightA);
		vertex(normal, c, u1, v1, lightB);
		vertex(normal, d, u0, v1, lightB);
	}

	private void vertex(Vec3 normal, Vec3 p, float u, float v, float light) {
		if (n + STRIDE > out.length) {
			out = Arrays.copyOf(out, out.length * 2);
		}
		out[n++] = (float) p.x;
		out[n++] = (float) p.y;
		out[n++] = (float) p.z;
		out[n++] = u;
		out[n++] = v;
		out[n++] = (float) normal.x;
		out[n++] = (float) normal.y;
		out[n++] = (float) normal.z;
		out[n++] = light;
	}

	private float[] take() {
		float[] r = Arrays.copyOf(out, n);
		n = 0;
		return r;
	}

	static void draw(float[] mesh, PoseStack.Pose p, VertexConsumer vc, int light) {
		for (int i = 0; i < mesh.length; i += STRIDE) {
			int c = (int) (Math.min(1, mesh[i + 8]) * 255);
			vc.addVertex(p, mesh[i], mesh[i + 1], mesh[i + 2]).setColor(0xFF000000 | c << 16 | c << 8 | c).setUv(mesh[i + 3], mesh[i + 4])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, mesh[i + 5], mesh[i + 6], mesh[i + 7]);
		}
	}
}
