// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.xmas.Xmas;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

/**
 * The star on top of a Christmas tree (owner, 2026-12-24): thick, upright and glowing, with a touch of its own for some
 * materials. Gems and ice glint, netherite gives off embers, redstone pulses, and the radiant star has slowly turning
 * rays of light.
 */
final class TreeStar {
	private TreeStar() {}

	private static final RenderType GLINT = RenderTypes.entityCutout(Xmas.id("textures/entity/felt.png"));
	/** See-through light that doesn't hide what's behind it (the dragon's rays cut holes in clouds). Its shapes fade by vertex. */
	private static final RenderType GLOW = RenderTypes.eyes(Xmas.id("textures/entity/glow.png"));
	private static final float SCALE = 0.68F, DEPTH = 2.6F;
	/** Half the star's thickness, for things on its face (the item is a sixteenth thick). */
	private static final float FACE = DEPTH / 32;
	private static final int RAYS = 11, HALO_ALPHA = 0x60;
	private static final float HALO = 0.62F;

	/** The colour each star glows; the wooden ones and the rest are warm, from the glowstone inside. */
	private static final int WARM = 0xFFE0A0;
	private static final java.util.Map<String, Integer> HALOS = halos();

	private static java.util.Map<String, Integer> halos() {
		java.util.Map<String, Integer> all = new java.util.HashMap<>(java.util.Map.of("iron", 0xE8F0FF, "copper", 0xFFA070, "gold", 0xFFD040,
				"lapis", 0x4880FF, "redstone", 0xFF3020, "amethyst", 0xB880FF, "prismarine", 0x70E0C8, "ice", 0xB0DCFF, "emerald", 0x40FF90,
				"diamond", 0x80FFF8));
		all.put("quartz", 0xFFF4E8);
		all.put("glass", 0xFFFFFF);
		all.put("netherite", 0xFF6018);
		all.put("radiant", 0xFFE890);
		for (net.minecraft.world.item.DyeColor c : net.minecraft.world.item.DyeColor.values()) {
			all.put(c.getName() + "_glass", c == net.minecraft.world.item.DyeColor.BLACK ? 0x9080B0 : c.getTextureDiffuseColor() & 0xFFFFFF);
		}
		return all;
	}

	static void submit(HungItemRenderer.State state, PoseStack pose, SubmitNodeCollector collector) {
		float t = state.ageInTicks;
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, state.facing);
		int light = LightCoordsUtil.FULL_BRIGHT;
		if (state.star.equals("redstone")) {
			light = LightCoordsUtil.pack(Math.round(10.5F + 4.5F * (float) Math.sin(t * 0.08F)), 0);
		}
		pose.pushPose();
		pose.scale(SCALE, SCALE, DEPTH);
		state.item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		float glow = state.star.equals("redstone") ? 0.6F + 0.4F * (float) Math.sin(t * 0.08F) : 0.9F + 0.1F * (float) Math.sin(t * 0.05F);
		halo(pose, collector, HALOS.getOrDefault(state.star, WARM), glow);
		switch (state.star) {
			case "diamond" -> glints(pose, collector, t, state.seed, 0xFFFFFFFF, 14);
			case "emerald" -> glints(pose, collector, t, state.seed, 0xFFC8FFD8, 22);
			case "amethyst" -> glints(pose, collector, t, state.seed, 0xFFF4DCFF, 30);
			case "ice" -> glints(pose, collector, t, state.seed, 0xFFFFFFFF, 30);
			case "netherite" -> embers(pose, collector, t, state.seed);
			case "radiant" -> {
				glints(pose, collector, t, state.seed, 0xFFFFFFFF, 12);
				rays(pose, collector, t);
			}
			default -> { }
		}
		pose.popPose();
	}

	/** A soft round glow on both faces, fading out past the points, over the star too, which brightens it. */
	private static void halo(PoseStack pose, SubmitNodeCollector collector, int colour, float strength) {
		int middle = (int) (HALO_ALPHA * strength) << 24 | colour;
		collector.submitCustomGeometry(pose, GLOW, (p, vc) -> {
			for (int side = -1; side <= 1; side += 2) {
				float z = side * (FACE + 0.006F);
				for (int i = 0; i < 24; i++) {
					double a = side * i * Math.PI / 12, b = side * (i + 1) * Math.PI / 12;
					float bx = HALO * (float) Math.cos(b), by = HALO * (float) Math.sin(b);
					glow(p, vc, 0, 0, z, middle);
					glow(p, vc, HALO * (float) Math.cos(a), HALO * (float) Math.sin(a), z, colour);
					glow(p, vc, bx, by, z, colour);
					glow(p, vc, bx, by, z, colour); // a triangle, as a quad with two corners together
				}
			}
		});
	}

	/** A little four-pointed sparkle on one face of the star, then another somewhere else, {@code every} ticks apart. */
	private static void glints(PoseStack pose, SubmitNodeCollector collector, float t, int seed, int colour, int every) {
		collector.submitCustomGeometry(pose, GLINT, (p, vc) -> {
			for (int side = -1; side <= 1; side += 2) {
				float at = t / every + (side > 0 ? 0.5F : 0);
				int n = (int) Math.floor(at);
				float age = (at - n) * every / 10; // a glint lasts half a second
				if (age >= 1) {
					continue;
				}
				java.util.Random r = new java.util.Random((seed * 31L + n) * 7919L + side);
				r.nextInt();
				double a = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * 0.17;
				float x = (float) (Math.cos(a) * d), y = (float) (Math.sin(a) * d) - 0.02F, z = side * (FACE + 0.012F);
				float s = 0.075F * (float) Math.sin(age * Math.PI), w = 0.011F;
				box(p, vc, x - s, y - w, z - 0.004F, x + s, y + w, z + 0.004F, colour);
				box(p, vc, x - w, y - s, z - 0.005F, x + w, y + s, z + 0.005F, colour);
			}
		});
	}

	/** Sparks drifting up off a netherite star, going from yellow to dark red. */
	private static void embers(PoseStack pose, SubmitNodeCollector collector, float t, int seed) {
		collector.submitCustomGeometry(pose, GLINT, (p, vc) -> {
			for (int i = 0; i < 5; i++) {
				float at = t / 45 + i * 0.2F;
				int n = (int) Math.floor(at);
				float age = at - n;
				java.util.Random r = new java.util.Random((seed * 31L + n) * 7919L + i);
				r.nextInt();
				float x = (r.nextFloat() - 0.5F) * 0.4F + 0.03F * (float) Math.sin(t * 0.1F + i), y = r.nextFloat() * 0.2F - 0.1F + age * 0.45F;
				float z = (r.nextBoolean() ? 1 : -1) * (FACE + 0.03F), s = 0.013F * (1 - age);
				box(p, vc, x - s, y - s, z - s, x + s, y + s, z + s, age < 0.3F ? 0xFFFFD060 : age < 0.65F ? 0xFFFF8020 : 0xFFB03010);
			}
		});
	}

	/** Long soft beams from the middle of the star, turning slowly: one set about the upright axis, tipping as it goes. */
	private static void rays(PoseStack pose, SubmitNodeCollector collector, float t) {
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, t * 0.5F);
		pose.rotateDegrees(Axis.ZP, t * 0.17F);
		collector.submitCustomGeometry(pose, GLOW, (p, vc) -> {
			for (int i = 0; i < RAYS; i++) {
				// Spread evenly over a sphere, each breathing in and out in its own time.
				double y = 1 - 2 * (i + 0.5) / RAYS, a = i * 2.399963, flat = Math.sqrt(1 - y * y);
				float dx = (float) (Math.cos(a) * flat), dy = (float) y, dz = (float) (Math.sin(a) * flat);
				float length = 1.25F + 0.3F * (float) Math.sin(t * 0.03F + i * 1.9F), w = 0.13F;
				// Two directions across the ray.
				float ux = -dz, uz = dx, n = (float) Math.sqrt(ux * ux + uz * uz);
				ux /= n;
				uz /= n;
				float vx = dy * uz, vy = dz * ux - dx * uz, vz = -dy * ux;
				for (int side = 0; side < 3; side++) {
					double b = side * Math.PI * 2 / 3, c = (side + 1) * Math.PI * 2 / 3;
					glow(p, vc, 0, 0, 0, 0x80FFF0B8);
					end(p, vc, dx, dy, dz, ux, uz, vx, vy, vz, length, w, b);
					end(p, vc, dx, dy, dz, ux, uz, vx, vy, vz, length, w, c);
					end(p, vc, dx, dy, dz, ux, uz, vx, vy, vz, length, w, c);
				}
			}
		});
		pose.popPose();
	}

	private static void end(PoseStack.Pose p, VertexConsumer vc, float dx, float dy, float dz, float ux, float uz, float vx, float vy, float vz,
			float length, float w, double a) {
		float c = (float) Math.cos(a) * w, s = (float) Math.sin(a) * w;
		glow(p, vc, dx * length + ux * c + vx * s, dy * length + vy * s, dz * length + uz * c + vz * s, 0x00FFC850);
	}

	private static void glow(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, int c) {
		vertex(p, vc, c, 0, 1, 0, x, y, z, 0.5F, 0.5F);
	}

	private static void box(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
		quad(p, vc, c, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
		quad(p, vc, c, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
		quad(p, vc, c, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
		quad(p, vc, c, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
		quad(p, vc, c, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		quad(p, vc, c, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
	}

	private static void quad(PoseStack.Pose p, VertexConsumer vc, int c, float nx, float ny, float nz, float ax, float ay, float az,
			float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
		vertex(p, vc, c, nx, ny, nz, ax, ay, az, 0, 0);
		vertex(p, vc, c, nx, ny, nz, bx, by, bz, 0, 0.1F);
		vertex(p, vc, c, nx, ny, nz, cx, cy, cz, 0.1F, 0.1F);
		vertex(p, vc, c, nx, ny, nz, dx, dy, dz, 0.1F, 0);
	}

	private static void vertex(PoseStack.Pose p, VertexConsumer vc, int c, float nx, float ny, float nz, float x, float y, float z, float u, float v) {
		vc.addVertex(p, x, y, z).setColor(c).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, nx, ny, nz);
	}
}
