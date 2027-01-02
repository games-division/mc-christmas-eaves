// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xmas.frost.Frozen;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/** The ice round somebody who's {@link Frozen}, drawn as blocks of it. There are none really, so there's nothing to clear up. */
public final class FrozenIce {
	private FrozenIce() {}

	private static final RenderStateDataKey<Boolean> FROZEN = RenderStateDataKey.create(() -> "xmas:frozen");
	private static final RenderType ICE = RenderTypes.entityTranslucent(Identifier.withDefaultNamespace("textures/block/ice.png"));
	private static final float ROUND = 0.14F;

	public static void extract(LivingEntity entity, LivingEntityRenderState state) {
		state.setData(FROZEN, entity.isAlive() && Frozen.inIce(entity));
	}

	public static void submit(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		if (!state.getDataOrDefault(FROZEN, false)) return;
		float wide = state.boundingBoxWidth + ROUND * 2, high = state.boundingBoxHeight + ROUND;
		int light = state.lightCoords;
		collector.submitCustomGeometry(pose, ICE, (p, vc) -> {
			for (Direction d : Direction.values()) face(p, vc, d, wide, d.getAxis().isVertical() ? wide : high, high, light);
		});
	}

	/** One side, a block's worth at a time. */
	private static void face(PoseStack.Pose p, VertexConsumer vc, Direction d, float wide, float tall, float high, int light) {
		for (float a = 0; a < wide; a++) {
			for (float b = 0; b < tall; b++) {
				float a1 = Math.min(wide, a + 1), b1 = Math.min(tall, b + 1);
				corner(p, vc, d, a, b, a, b, wide, high, light);
				corner(p, vc, d, a1, b, a, b, wide, high, light);
				corner(p, vc, d, a1, b1, a, b, wide, high, light);
				corner(p, vc, d, a, b1, a, b, wide, high, light);
			}
		}
	}

	private static void corner(PoseStack.Pose p, VertexConsumer vc, Direction d, float a, float b, float fromA, float fromB, float wide, float high, int light) {
		float half = wide / 2, x, y, z;
		switch (d) {
			case UP -> { x = a - half; y = high; z = half - b; }
			case DOWN -> { x = a - half; y = 0.01F; z = b - half; }
			case NORTH -> { x = half - a; y = b; z = -half; }
			case SOUTH -> { x = a - half; y = b; z = half; }
			case WEST -> { x = -half; y = b; z = a - half; }
			default -> { x = half; y = b; z = half - a; }
		}
		vc.addVertex(p, x, y, z).setColor(0xF0FFFFFF).setUv(a - fromA, 1 - (b - fromB)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, d.getStepX(), d.getStepY(), d.getStepZ());
	}
}
