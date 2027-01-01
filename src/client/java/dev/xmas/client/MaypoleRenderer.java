// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xmas.maypole.MaypoleBlock;
import dev.xmas.maypole.MaypoleBlockEntity;
import dev.xmas.registry.ModBlocks;
import dev.xmas.village.Dance;
import dev.xmas.village.Doing;
import dev.xmas.village.Townsperson;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A maypole's coloured ropes, from its crown to the hands of whoever's dancing with them, or hanging down it. */
final class MaypoleRenderer implements BlockEntityRenderer<MaypoleBlockEntity, MaypoleRenderer.State> {
	private static final int STEPS = 24, TALLEST = 16;
	private static final float THICK = 0.05F, SLACK = 0.35F, CROWN = 0.72F;

	static final class State extends BlockEntityRenderState {
		List<DyeColor> ribbons = List.of();
		/** The other end of each, from the middle of the block; null for one that's hanging. */
		final @Nullable Vec3[] ends = new Vec3[Dance.DANCERS];
		int tall, low;
		float time;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(MaypoleBlockEntity be, State s, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(be, s, crumbling);
		s.ribbons = be.getBlockState().getValue(MaypoleBlock.TOP) ? be.ribbons() : List.of();
		if (s.ribbons.isEmpty() || be.getLevel() == null) return;
		BlockPos pos = be.getBlockPos();
		s.tall = 1;
		while (s.tall < TALLEST && be.getLevel().getBlockState(pos.below(s.tall)).is(ModBlocks.MAYPOLE)) s.tall++;
		s.time = be.getLevel().getGameTime() % 24_000 + partialTick;
		s.lightCoords = LightCoordsUtil.getLightCoords(be.getLevel(), pos.above());
		s.low = LightCoordsUtil.getLightCoords(be.getLevel(), pos.below(s.tall - 1).north());
		java.util.Arrays.fill(s.ends, null);
		for (Townsperson t : be.getLevel().getEntitiesOfClass(Townsperson.class, new AABB(pos.below(s.tall - 1)).inflate(6.5, 2, 6.5), t -> t.doing() == Doing.DANCE)) {
			boolean right = Dance.clockwise(t.ribbon());
			float turn = Mth.rotLerp(partialTick, t.yBodyRotO, t.yBodyRot) * Mth.DEG_TO_RAD, side = right ? -0.3F : 0.3F;
			Vec3 at = t.getPosition(partialTick);
			s.ends[t.ribbon() & 7] = at.add(Mth.cos(turn) * side - Mth.sin(turn) * 0.1, 1.05, Mth.sin(turn) * side + Mth.cos(turn) * 0.1).subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		}
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (s.ribbons.isEmpty()) return;
		pose.pushPose();
		pose.translate(0.5F, 0, 0.5F);
		collector.submitCustomGeometry(pose, RenderTypes.leash(), (p, vc) -> {
			for (int i = 0; i < s.ribbons.size(); i++) {
				double a = Math.PI / 4 * i;
				Vec3 end = s.ends[i];
				boolean hangs = end == null;
				if (hangs) {
					double sway = 0.06 * Math.sin(s.time * 0.05 + i);
					end = new Vec3(Math.cos(a) * 0.55 + sway, CROWN - Math.min(s.tall - 0.6, 5), Math.sin(a) * 0.55 - sway);
				}
				double b = hangs ? a : Math.atan2(end.z, end.x);
				rope(p, vc, s, new Vec3(Math.cos(b) * 0.4, CROWN, Math.sin(b) * 0.4), end, 0xFF000000 | s.ribbons.get(i).getTextureDiffuseColor());
			}
		});
		pose.popPose();
	}

	/** An ordinary rope: just as the game draws a lead (LeashFeatureRenderer), but in the dye's colour. */
	private static void rope(PoseStack.Pose p, VertexConsumer vc, State s, Vec3 from, Vec3 to, int colour) {
		Vec3 along = to.subtract(from);
		double wide = THICK / 2 / Math.max(0.01, along.horizontalDistance()), ax = along.z * wide, az = along.x * wide;
		// Twice over at each end, as they're all one strip: that hides the way from one rope to the next.
		vertex(p, vc, s, from.add(-ax, THICK, az), 0, colour);
		for (int i = 0; i <= STEPS; i++) pair(p, vc, s, from, along, i, ax, az, THICK, i % 2 == 0, colour);
		for (int i = STEPS; i >= 0; i--) pair(p, vc, s, from, along, i, ax, az, 0, i % 2 == 1, colour);
		vertex(p, vc, s, from.add(ax, THICK, -az), 0, colour);
	}

	private static void pair(PoseStack.Pose p, VertexConsumer vc, State s, Vec3 from, Vec3 along, int i, double ax, double az, double high, boolean dark, int colour) {
		float t = (float) i / STEPS;
		Vec3 at = from.add(along.scale(t)).add(0, -SLACK * 4 * t * (1 - t) * Math.min(1, along.horizontalDistance()), 0);
		int shade = dark ? ARGB.scaleRGB(colour, 0.7F) : colour;
		vertex(p, vc, s, at.add(-ax, high, az), t, shade);
		vertex(p, vc, s, at.add(ax, THICK - high, -az), t, shade);
	}

	private static void vertex(PoseStack.Pose p, VertexConsumer vc, State s, Vec3 at, float t, int colour) {
		int light = LightCoordsUtil.pack(Math.round(Mth.lerp(t, LightCoordsUtil.block(s.lightCoords), LightCoordsUtil.block(s.low))), Math.round(Mth.lerp(t, LightCoordsUtil.sky(s.lightCoords), LightCoordsUtil.sky(s.low))));
		vc.addVertex(p, (float) at.x, (float) at.y, (float) at.z).setColor(colour).setLight(light);
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}
}
