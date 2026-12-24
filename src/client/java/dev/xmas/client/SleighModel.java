// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.xmas.Xmas;
import dev.xmas.inflatable.Inflatable;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/**
 * Draws Santa, his sleigh and nine reindeer out of coloured boxes, facing +Z. Measured in pixels (sixteenths of a
 * block); full-bright, so he shows against the night sky.
 */
final class SleighModel {
	private SleighModel() {}

	private static final RenderType SOLID = RenderTypes.entityCutout(Xmas.id("textures/entity/felt.png"));
	private static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(Xmas.id("textures/entity/felt.png"));

	private static final int RED = 0xFFC8202A, DARK_RED = 0xFF8E141C, GOLD = 0xFFF0C040, WHITE = 0xFFF6F4F0, SKIN = 0xFFE8B48C,
			BLACK = 0xFF26222A, SACK = 0xFF7A5230, FUR = 0xFF8C5E38, DARK_FUR = 0xFF5E3C22, PALE_FUR = 0xFFC49A6C, ANTLER = 0xFFD8BE94,
			NOSE = 0xFFFF2A1E, REIN = 0xFF5A3018, GREEN = 0xFF2E8C3C, BLUE = 0xFF3A66C8;

	/** Pairs of reindeer, then Rudolph alone in front; the pixels from one row to the next. */
	private static final int PAIRS = 4, ROW = 34, FIRST_ROW = 44;

	/** One flight's look at time {@code t} (ticks). */
	static void submit(PoseStack pose, SubmitNodeCollector collector, float t) {
		pose.pushPose();
		pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
		pose.pushPose();
		pose.rotateDegrees(Axis.XP, 2.5F * (float) Math.sin(t * 0.09F));
		pose.rotateDegrees(Axis.ZP, 3.0F * (float) Math.sin(t * 0.06F));
		collector.submitCustomGeometry(pose, SOLID, (p, vc) -> {
			Boxes b = new Boxes(p, vc);
			sleigh(b);
			b.at(0, 4, 0);
			santa(b, t);
			b.at(0, 0, 0);
		});
		pose.popPose();
		collector.submitCustomGeometry(pose, SOLID, (p, vc) -> {
			Boxes b = new Boxes(p, vc);
			for (int row = 0; row <= PAIRS; row++) {
				float z = FIRST_ROW + row * ROW;
				if (row == PAIRS) {
					reindeer(b, 0, bob(t, row, 0), z, t + row * 5, true);
				} else {
					reindeer(b, -11, bob(t, row, 0), z, t + row * 5, false);
					reindeer(b, 11, bob(t, row, 1), z, t + row * 5 + 3, false);
				}
			}
			// The reins, from Santa's hands to the front pair, and the pole between them.
			float end = FIRST_ROW + (PAIRS - 1) * ROW + 8;
			b.box(-5.4F, 20.5F, 10, -4.6F, 21.3F, end, REIN);
			b.box(4.6F, 20.5F, 10, 5.4F, 21.3F, end, REIN);
			b.box(-0.6F, 10, 22, 0.6F, 11.2F, end + ROW - 14, REIN);
		});
		// Rudolph's nose, with a soft glow round it.
		float nz = FIRST_ROW + PAIRS * ROW + 19.5F, ny = bob(t, PAIRS, 0) + 24;
		float pulse = 1 + 0.15F * (float) Math.sin(t * 0.3F);
		collector.submitCustomGeometry(pose, GLOW, (p, vc) -> {
			Boxes b = new Boxes(p, vc);
			for (int i = 1; i <= 3; i++) {
				float r = (1.4F + i * 0.6F) * pulse;
				b.box(-r, ny - r, nz - r, r, ny + r, nz + r, 0x30FF4030);
			}
		});
		pose.popPose();
	}

	/** Santa, a reindeer or the sleigh as a lawn ornament: standing on the ground at the origin, in blocks. */
	static void submitOrnament(Identifier shape, PoseStack pose, SubmitNodeCollector collector, int light) {
		pose.pushPose();
		pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
		collector.submitCustomGeometry(pose, SOLID, (p, vc) -> {
			Boxes b = new Boxes(p, vc);
			b.light = light;
			if (shape.equals(Inflatable.SLEIGH)) {
				b.at(0, 2, -1);
				sleigh(b);
			} else if (shape.equals(Inflatable.SANTA)) {
				santaStanding(b);
			} else {
				reindeer(b, 0, 0, -4, 0, true);
			}
		});
		pose.popPose();
	}

	private static float bob(float t, int row, int side) {
		return 2.2F * (float) Math.sin(t * 0.12F - row * 0.8F + side * 0.5F);
	}

	private static void sleigh(Boxes b) {
		for (int side = -1; side <= 1; side += 2) { // runners, curling up at the front, and their struts
			float x = side * 9;
			b.box(x - 1, -2, -22, x + 1, 0, 20, GOLD);
			b.box(x - 1, -1, 20, x + 1, 3, 23, GOLD);
			b.box(x - 1, 3, 22, x + 1, 9, 24.5F, GOLD);
			b.box(x - 1, 8, 19, x + 1, 10, 23, GOLD);
			b.box(x - 0.7F, 0, -15, x + 0.7F, 4, -13, GOLD);
			b.box(x - 0.7F, 0, 9, x + 0.7F, 4, 11, GOLD);
			float in = side * 10, out = side * 11.5F; // the sides: low in the middle, high at the back
			b.box(Math.min(in, out), 5, -20, Math.max(in, out), 14, 14, RED);
			b.box(Math.min(in, out), 14, -20, Math.max(in, out), 20, -8, RED);
			b.box(Math.min(in, out), 14, 9, Math.max(in, out), 17, 16, RED);
			float o2 = side * 12.1F;
			b.box(Math.min(in, o2), 14, -8, Math.max(in, o2), 15.4F, 9, GOLD);
			b.box(Math.min(in, o2), 20, -21, Math.max(in, o2), 21.4F, -8, GOLD);
			b.box(Math.min(out, o2), 8, -14, Math.max(out, o2), 10, 8, GOLD);
		}
		b.box(-11, 4, -20, 11, 6, 15, DARK_RED);
		b.box(-11.5F, 5, -22, 11.5F, 23, -20, RED);
		b.box(-12, 23, -22.5F, 12, 24.5F, -19.5F, GOLD);
		b.box(-11, 5, 14, 11, 17, 16, RED);
		b.box(-11.5F, 17, 13.5F, 11.5F, 18.4F, 16.5F, GOLD);
		b.box(-9.5F, 6, -5, 9.5F, 15, 2, DARK_RED); // seat
		// The sack, full of presents.
		b.box(-9, 6, -19.5F, 9, 21, -6, SACK);
		b.box(-7, 21, -18, 7, 26, -8, SACK);
		b.box(-6, 25, -16, 0, 31, -10, GREEN);
		b.box(-3.6F, 25, -16.2F, -2.4F, 31.2F, -9.8F, GOLD);
		b.box(1, 25, -17, 6, 29.5F, -12, BLUE);
		b.box(3, 25, -17.2F, 4, 29.7F, -11.8F, WHITE);
		b.box(2, 25, -11.5F, 6.5F, 28, -8, RED);
	}

	private static void santaStanding(Boxes b) {
		b.box(-5, 4, -3, -0.5F, 14, 3, RED);
		b.box(0.5F, 4, -3, 5, 14, 3, RED);
		b.box(-5.3F, 0, -3.3F, -0.4F, 5, 5, BLACK);
		b.box(0.4F, 0, -3.3F, 5.3F, 5, 5, BLACK);
		b.box(-9, 16, -2, -6, 25, 2, RED); // left arm, by his side
		b.box(-9.2F, 15, -2.2F, -5.8F, 16.5F, 2.2F, WHITE);
		b.box(-9, 12, -2, -6, 15, 2, BLACK);
		santaBody(b, 0);
	}

	/** Sitting, driving. */
	private static void santa(Boxes b, float t) {
		b.box(-5, 11, -4, -0.5F, 15, 6, RED); // legs, then boots
		b.box(0.5F, 11, -4, 5, 15, 6, RED);
		b.box(-5, 7, 4, -0.5F, 14, 8, BLACK);
		b.box(0.5F, 7, 4, 5, 14, 8, BLACK);
		b.box(-9, 19, -2, -6, 25, 2, RED); // left arm, holding the reins
		b.box(-8.7F, 18.5F, 1, -5.5F, 21.5F, 9, RED);
		b.box(-8.5F, 18.3F, 8, -5, 21.7F, 11, BLACK);
		santaBody(b, t);
	}

	private static void santaBody(Boxes b, float t) {
		b.box(-6, 14, -5, 6, 26, 4, RED);
		b.box(-6.3F, 17, -5.3F, 6.3F, 19, 4.3F, BLACK);
		b.box(-1.5F, 16.6F, 4, 1.5F, 19.4F, 4.7F, GOLD);
		b.box(-6.3F, 14, -5.3F, 6.3F, 15.5F, 4.3F, WHITE);
		// Right arm: up, waving.
		float wave = 0.35F * (float) Math.sin(t * 0.35F);
		b.turned(24, 0, wave, () -> {
			b.box(6, 22, -2, 9, 32, 2, RED);
			b.box(5.8F, 31, -2.2F, 9.2F, 32.5F, 2.2F, WHITE);
			b.box(6, 32, -2, 9, 35.5F, 2, BLACK);
		});
		b.box(-4, 26, -4, 4, 34, 4, SKIN);
		b.box(-4.3F, 25, 2.5F, 4.3F, 29.5F, 5.2F, WHITE); // beard and moustache
		b.box(-3, 22.5F, 3, 3, 25, 5, WHITE);
		b.box(-3, 29.3F, 4, 3, 30.3F, 5.4F, WHITE);
		b.box(-0.8F, 30, 4, 0.8F, 31.6F, 5.2F, 0xFFD88870);
		b.box(-2.6F, 31, 3.8F, -1.4F, 32.2F, 4.2F, BLACK);
		b.box(1.4F, 31, 3.8F, 2.6F, 32.2F, 4.2F, BLACK);
		b.box(-4.6F, 33, -4.6F, 4.6F, 35.4F, 4.6F, WHITE); // hat, its tip blown back
		b.box(-4, 35.4F, -4, 4, 38, 4, RED);
		b.box(-3, 38, -5, 3, 40.5F, 2, RED);
		b.box(-2, 39, -8, 2, 41.5F, -2, RED);
		b.box(-1.6F, 38, -11, 1.6F, 41.2F, -7.8F, WHITE);
	}

	/** A reindeer standing 12 pixels at the belly, galloping, centred on x with its chest towards +Z. */
	private static void reindeer(Boxes b, float x, float y, float z, float t, boolean rudolph) {
		b.at(x, y, z);
		float swing = 0.75F * (float) Math.sin(t * 0.45F);
		for (int side = -1; side <= 1; side += 2) {
			float lx = side * 2.6F, lag = side * 0.15F;
			b.turned(10, -6, swing + lag, () -> leg(b, lx, -6));
			b.turned(10, 6, -swing + lag, () -> leg(b, lx, 6));
		}
		b.box(-4, 9, -9, 4, 17, 9, FUR);
		b.box(-3.4F, 8.5F, -8, 3.4F, 9, 8, PALE_FUR);
		b.box(-1.5F, 14, -10.5F, 1.5F, 18, -9, WHITE); // tail
		b.box(-4.3F, 8.6F, 4, 4.3F, 17.4F, 6, RED); // harness and bells
		b.box(-4.8F, 12, 4.3F, -4.2F, 13.4F, 5.7F, GOLD);
		b.box(4.2F, 12, 4.3F, 4.8F, 13.4F, 5.7F, GOLD);
		b.box(-2.4F, 14, 6, 2.4F, 24, 11, FUR); // neck and collar
		b.box(-2.8F, 18, 5.7F, 2.8F, 19.6F, 11.3F, RED);
		b.box(-0.8F, 16.8F, 11, 0.8F, 18.4F, 12.2F, GOLD);
		b.box(-2.8F, 21.5F, 8, 2.8F, 27, 14, FUR); // head and muzzle
		b.box(-1.9F, 21.5F, 14, 1.9F, 25, 18.5F, PALE_FUR);
		b.box(-3, 24.6F, 11.4F, -2.7F, 25.8F, 12.6F, BLACK);
		b.box(2.7F, 24.6F, 11.4F, 3, 25.8F, 12.6F, BLACK);
		float n = rudolph ? 1.4F : 0.8F;
		b.box(-n, 24 - n, 18.2F, n, 24 + n, 18.2F + 2 * n, rudolph ? NOSE : BLACK);
		for (int side = -1; side <= 1; side += 2) {
			b.box(Math.min(side * 2.6F, side * 5), 25, 8.5F, Math.max(side * 2.6F, side * 5), 26.4F, 10, DARK_FUR); // ear
			b.box(Math.min(side * 1.2F, side * 2.2F), 27, 9, Math.max(side * 1.2F, side * 2.2F), 31, 10, ANTLER);
			b.box(Math.min(side * 1.8F, side * 5.5F), 30, 9, Math.max(side * 1.8F, side * 5.5F), 31, 10, ANTLER);
			b.box(Math.min(side * 4.6F, side * 5.6F), 31, 9, Math.max(side * 4.6F, side * 5.6F), 36, 10, ANTLER);
			b.box(Math.min(side * 2.4F, side * 3.3F), 31, 9, Math.max(side * 2.4F, side * 3.3F), 34, 10, ANTLER);
			b.box(Math.min(side * 4.6F, side * 5.6F), 33, 10, Math.max(side * 4.6F, side * 5.6F), 34, 12.5F, ANTLER);
		}
		b.at(0, 0, 0);
	}

	private static void leg(Boxes b, float x, float z) {
		b.box(x - 1.2F, 2, z - 1.2F, x + 1.2F, 10, z + 1.2F, FUR);
		b.box(x - 1.3F, 0, z - 1.3F, x + 1.3F, 2, z + 1.3F, DARK_FUR);
	}

	/** Gold and white stars left in the air behind the sleigh, drifting down and going out. {@code speed} is blocks a tick. */
	static void submitTrail(PoseStack pose, SubmitNodeCollector collector, float t, float speed) {
		collector.submitCustomGeometry(pose, SOLID, (p, vc) -> {
			Boxes b = new Boxes(p, vc);
			for (int born = (int) t; born > t - 70 && born >= 0; born--) {
				for (int i = 0; i < 2; i++) {
					java.util.Random r = new java.util.Random(born * 31L + i * 7919L);
					r.nextInt();
					float age = t - born;
					float twinkle = 0.65F + 0.35F * (float) Math.sin(age * 0.6F + i * 2 + born);
					float s = 0.13F * (1 - age / 70) * twinkle;
					float x = (r.nextFloat() - 0.5F) * 2.2F, y = r.nextFloat() - 0.2F - age * 0.025F, z = -1.6F - age * speed;
					int colour = r.nextInt(3) == 0 ? 0xFFFFFFFF : 0xFFFFD860;
					b.box(x - s, y - s * 0.3F, z - s * 0.3F, x + s, y + s * 0.3F, z + s * 0.3F, colour);
					b.box(x - s * 0.3F, y - s, z - s * 0.3F, x + s * 0.3F, y + s, z + s * 0.3F, colour);
					b.box(x - s * 0.3F, y - s * 0.3F, z - s, x + s * 0.3F, y + s * 0.3F, z + s, colour);
				}
			}
		});
	}

	/** Coloured boxes, moved to {@link #at} and turned about an X axis. */
	private static final class Boxes {
		private final PoseStack.Pose pose;
		private final VertexConsumer vc;
		private int light = LightCoordsUtil.FULL_BRIGHT;
		private float ox, oy, oz, py, pz, sin, cos = 1;

		Boxes(PoseStack.Pose pose, VertexConsumer vc) {
			this.pose = pose;
			this.vc = vc;
		}

		void at(float x, float y, float z) {
			ox = x;
			oy = y;
			oz = z;
		}

		/** Draw {@code parts} turned by {@code angle} (radians) about the X axis through (pivotY, pivotZ). */
		void turned(float pivotY, float pivotZ, float angle, Runnable parts) {
			py = pivotY;
			pz = pivotZ;
			sin = (float) Math.sin(angle);
			cos = (float) Math.cos(angle);
			parts.run();
			py = pz = sin = 0;
			cos = 1;
		}

		void box(float x0, float y0, float z0, float x1, float y1, float z1, int c) {
			float w = x1 - x0, h = y1 - y0, d = z1 - z0;
			quad(c, 0, 0, -1, w, h, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
			quad(c, 0, 0, 1, w, h, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
			quad(c, -1, 0, 0, d, h, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
			quad(c, 1, 0, 0, d, h, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
			quad(c, 0, 1, 0, w, d, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
			quad(c, 0, -1, 0, w, d, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
		}

		private void quad(int c, float nx, float ny, float nz, float w, float h, float ax, float ay, float az, float bx, float by, float bz,
				float cx, float cy, float cz, float dx, float dy, float dz) {
			float u = Math.min(1, w / 16), v = Math.min(1, h / 16);
			vertex(c, nx, ny, nz, ax, ay, az, 0, 0);
			vertex(c, nx, ny, nz, bx, by, bz, 0, v);
			vertex(c, nx, ny, nz, cx, cy, cz, u, v);
			vertex(c, nx, ny, nz, dx, dy, dz, u, 0);
		}

		private void vertex(int c, float nx, float ny, float nz, float x, float y, float z, float u, float v) {
			float ry = y - py, rz = z - pz;
			vc.addVertex(pose, ox + x, oy + py + ry * cos - rz * sin, oz + pz + ry * sin + rz * cos).setColor(c).setUv(u, v)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
					.setNormal(pose, nx, ny * cos - nz * sin, ny * sin + nz * cos);
		}
	}
}
