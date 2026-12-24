// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.function.BiConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;

/**
 * Finds how much room something takes up as drawn. A mob's hitbox won't do: a dolphin's is under a block wide, a ghast's
 * leaves out its tentacles. So let it draw itself, into a collector that only notes where the corners land.
 */
final class Measure {
	/** The box round what was drawn. */
	record Box(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
		float longest() {
			return Math.max(maxY - minY, Math.max(maxX - minX, maxZ - minZ));
		}

		float height() {
			return maxY - minY;
		}
	}

	private static final int WHITE = -1;

	private Measure() {}

	/** The box round whatever {@code drawing} draws, or {@code fallback} if that's nothing we can measure. */
	static Box of(BiConsumer<PoseStack, SubmitNodeCollector> drawing, Box fallback) {
		Corners corners = new Corners();
		drawing.accept(new PoseStack(), collector(corners));
		return corners.any() ? corners.box() : fallback;
	}

	private static SubmitNodeCollector collector(Corners corners) {
		InvocationHandler handler = (self, method, args) -> {
			if (method.isDefault()) {
				return InvocationHandler.invokeDefault(self, method, args);
			}
			switch (method.getName()) {
				case "order" -> {
					return self;
				}
				case "submitModel" -> model((Model<?>) args[0], args[1], (PoseStack) args[2], corners);
				case "submitCustomGeometry" ->
						((SubmitNodeCollector.CustomGeometryRenderer) args[2]).render(((PoseStack) args[0]).last(), corners);
				case "hashCode" -> {
					return System.identityHashCode(self);
				}
				case "equals" -> {
					return self == args[0];
				}
				case "toString" -> {
					return "Measure";
				}
				default -> { } // shadows, name tags, held items: not part of its size
			}
			return null;
		};
		return (SubmitNodeCollector) Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(), new Class<?>[] {SubmitNodeCollector.class}, handler);
	}

	@SuppressWarnings("unchecked")
	private static <S> void model(Model<?> model, Object state, PoseStack pose, Corners corners) {
		((Model<S>) model).setupAnim((S) state);
		model.renderToBuffer(pose, corners, 0, 0, WHITE);
	}

	private static final class Corners implements VertexConsumer {
		private float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE,
				maxZ = -Float.MAX_VALUE;

		boolean any() {
			return maxX - minX > 0.01F && maxY - minY > 0.01F;
		}

		Box box() {
			return new Box(minX, minY, minZ, maxX, maxY, maxZ);
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			minX = Math.min(minX, x);
			minY = Math.min(minY, y);
			minZ = Math.min(minZ, z);
			maxX = Math.max(maxX, x);
			maxY = Math.max(maxY, y);
			maxZ = Math.max(maxZ, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int a, int b, int c, int d) {
			return this;
		}

		@Override
		public VertexConsumer setColor(int a) {
			return this;
		}

		@Override
		public VertexConsumer setUv(float a, float b) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int a, int b) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int a, int b) {
			return this;
		}

		@Override
		public VertexConsumer setUv3(float a, float b) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float a, float b, float c) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float a) {
			return this;
		}
	}
}
