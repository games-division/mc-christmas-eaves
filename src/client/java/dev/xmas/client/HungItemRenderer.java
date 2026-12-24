// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.xmas.Xmas;
import dev.xmas.ornament.HungItem;
import dev.xmas.registry.ModItems;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws an item hung on a branch: a short gold thread down from the hook, the item below it facing out from the tree
 * (under the block: turned to a random eighth), all swaying gently on its own timing. A candy cane has no thread: it
 * hangs by its crook straight from the hook.
 */
public class HungItemRenderer extends EntityRenderer<HungItem, HungItemRenderer.State> {
	private static final RenderType THREAD = RenderTypes.entityCutout(Xmas.id("textures/entity/ornament_thread.png"));
	private static final float THREAD_LENGTH = 0.12F, THREAD_HALF_WIDTH = 0.008F, SCALE = 0.42F;
	/** On the potted fir, whose tiers are 0.4 blocks apart: smaller, on a shorter thread. */
	private static final float TREE_THREAD_LENGTH = 0.07F, TREE_SCALE = 0.3F;
	private static final float TREE_OUT = 0.08F;

	private final ItemModelResolver itemModelResolver;

	public HungItemRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public Direction hook = Direction.DOWN;
		public boolean candyCane;
		/** Drawn full-bright (the glow berry cane and the baubles). */
		public boolean glow;
		public int seed;
		/** The item's turn about the thread (degrees), facing out from the tree. */
		public float facing;
		public boolean onTree;
		/** A star on top of a tree: what it's made of, or null. */
		public @org.jspecify.annotations.Nullable String star;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(HungItem entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		ItemStack stack = entity.getItem();
		itemModelResolver.updateForNonLiving(state.item, stack, ItemDisplayContext.FIXED, entity);
		state.hook = entity.hook();
		state.candyCane = ModItems.CANDY_CANES.contains(stack.getItem());
		state.glow = ModItems.treeLight(stack) > 0;
		state.seed = entity.getPos().hashCode() * 31 + (entity.onTree() ? 7 + entity.treeHook() : entity.hook().ordinal());
		state.onTree = entity.onTree();
		state.star = entity.onTop() && stack.getItem() instanceof dev.xmas.star.StarItem s ? s.material() : null;
		if (state.star != null) {
			state.facing = 180.0F - entity.getYRot();
			return;
		}
		if (entity.onTree()) {
			// Face out from the trunk: the yaw whose facing vector (-sin, cos) points from the trunk to the item.
			net.minecraft.core.BlockPos a = entity.anchor();
			double dx = entity.getX() - (a.getX() + 0.5), dz = entity.getZ() - (a.getZ() + 0.5);
			state.facing = 180.0F - (float) Math.toDegrees(Math.atan2(-dx, dz));
		} else {
			state.facing = entity.hook().getAxis().isHorizontal() ? 180.0F - entity.hook().toYRot() : Math.floorMod(state.seed, 8) * 45.0F;
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, pose, collector, camera);
		if (state.item.isEmpty()) {
			return;
		}
		if (state.star != null) {
			TreeStar.submit(state, pose, collector);
			return;
		}
		pose.pushPose();
		if (state.onTree) {
			// A little out from the branch tip, so the needles below don't cover it.
			double out = Math.toRadians(180.0F - state.facing);
			pose.translate((float) -Math.sin(out) * TREE_OUT, 0.0F, (float) Math.cos(out) * TREE_OUT);
		}
		// Sway about the hook: two slow swings on the item's own phase, a few degrees each way.
		float t = state.ageInTicks;
		float phase = (state.seed & 1023) / 1023.0F * (float) (Math.PI * 2);
		pose.rotateDegrees(Axis.XP, 5.0F * (float) Math.sin(t * 0.055F + phase));
		pose.rotateDegrees(Axis.ZP, 4.0F * (float) Math.sin(t * 0.041F + phase * 1.7F));
		float yRot = state.facing;
		float scale = state.onTree ? TREE_SCALE : SCALE;
		float thread = state.onTree ? TREE_THREAD_LENGTH : THREAD_LENGTH;
		if (state.candyCane) {
			// Hang by the crook: the hook point sits inside the crook (about pixel 7.5, 3.5 of the 16x16 icon).
			pose.rotateDegrees(Axis.YP, yRot);
			pose.scale(scale * 1.2F, scale * 1.2F, scale * 1.2F);
			pose.translate(0.03F, -0.28F, 0.0F);
		} else {
			float half = THREAD_HALF_WIDTH;
			collector.submitCustomGeometry(pose, THREAD, (p, vc) -> {
				box(p, vc, -half, -thread, -half, half, 0.0F, half, state.lightCoords);
			});
			pose.translate(0.0F, -thread - scale / 2, 0.0F);
			pose.rotateDegrees(Axis.YP, yRot);
			pose.scale(scale, scale, scale);
		}
		state.item.submit(pose, collector, state.glow ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}

	private static void box(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
		quad(p, vc, light, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
		quad(p, vc, light, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
		quad(p, vc, light, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
		quad(p, vc, light, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
	}

	private static void quad(PoseStack.Pose p, VertexConsumer vc, int light, float nx, float ny, float nz,
			float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
		vertex(p, vc, light, nx, ny, nz, ax, ay, az, 0, 0);
		vertex(p, vc, light, nx, ny, nz, bx, by, bz, 0, 1);
		vertex(p, vc, light, nx, ny, nz, cx, cy, cz, 1, 1);
		vertex(p, vc, light, nx, ny, nz, dx, dy, dz, 1, 0);
	}

	private static void vertex(PoseStack.Pose p, VertexConsumer vc, int light, float nx, float ny, float nz, float x, float y, float z, float u, float v) {
		vc.addVertex(p, x, y, z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}
}
