// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import dev.xmas.registry.ModBlocks;
import dev.xmas.sugar.SugarBlock;
import dev.xmas.sugar.SugarPattern;
import dev.xmas.sugar.SugarPicture;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** Draws a block of sugar from its {@link SugarPattern}: into the chunk when it's placed, and by {@link AsItem} in the hand. */
public final class SugarModel implements BlockStateModel {
	public static final Identifier TYPE = Xmas.id("sugar");

	public record Unbaked() implements CustomUnbakedBlockStateModel {
		public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

		@Override
		public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
			return CODEC;
		}

		@Override
		public void resolveDependencies(ResolvableModel.Resolver resolver) {}

		@Override
		public BlockStateModel bake(ModelBaker baker) {
			return new SugarModel(baker.materials().get(new Material(Xmas.id("block/sugar")), () -> "xmas:sugar"));
		}
	}

	/** One piece of a face: its corners from the top left, anticlockwise as you look at it, and where it is on that face. */
	private interface Pen {
		void quad(Direction face, float[][] corners, float u0, float v0, float u1, float v1, int argb);
	}

	/** {@code l} runs from the front's left to its right, {@code y} up, {@code d} from the back to the front. */
	private static float[] at(Direction front, float l, float y, float d) {
		Direction right = front.getCounterClockWise();
		return new float[] {0.5F + right.getStepX() * (l - 0.5F) + front.getStepX() * (d - 0.5F), y,
				0.5F + right.getStepZ() * (l - 0.5F) + front.getStepZ() * (d - 0.5F)};
	}

	private static void draw(SugarPicture pattern, Direction f, Pen pen) {
		Direction right = f.getCounterClockWise(), left = f.getClockWise();
		int n = SugarPicture.PIXELS;
		for (SugarPicture.Patch p : pattern.patches()) {
			float l0 = p.x0() / 16F, l1 = p.x1() / 16F, y1 = 1 - p.y0() / 16F, y0 = 1 - p.y1() / 16F;
			int c = SugarPattern.tint(p.colour());
			pen.quad(f, new float[][] {at(f, l0, y1, 1), at(f, l0, y0, 1), at(f, l1, y0, 1), at(f, l1, y1, 1)}, l0, 1 - y1, l1, 1 - y0, c);
			pen.quad(f.getOpposite(), new float[][] {at(f, l1, y1, 0), at(f, l1, y0, 0), at(f, l0, y0, 0), at(f, l0, y1, 0)}, 1 - l1, 1 - y1, 1 - l0, 1 - y0, c);
		}
		for (int from = 0, to; from < n; from = to) { // down the sides
			for (to = from + 1; to < n && pattern.pixel(n - 1, to) == pattern.pixel(n - 1, from);) to++;
			float y1 = 1 - from / 16F, y0 = 1 - to / 16F;
			pen.quad(right, new float[][] {at(f, 1, y1, 1), at(f, 1, y0, 1), at(f, 1, y0, 0), at(f, 1, y1, 0)}, 0, 1 - y1, 1, 1 - y0, SugarPattern.tint(pattern.pixel(n - 1, from)));
		}
		for (int from = 0, to; from < n; from = to) {
			for (to = from + 1; to < n && pattern.pixel(0, to) == pattern.pixel(0, from);) to++;
			float y1 = 1 - from / 16F, y0 = 1 - to / 16F;
			pen.quad(left, new float[][] {at(f, 0, y1, 0), at(f, 0, y0, 0), at(f, 0, y0, 1), at(f, 0, y1, 1)}, 0, 1 - y1, 1, 1 - y0, SugarPattern.tint(pattern.pixel(0, from)));
		}
		for (int from = 0, to; from < n; from = to) { // along the top and bottom
			for (to = from + 1; to < n && pattern.pixel(to, 0) == pattern.pixel(from, 0);) to++;
			float l0 = from / 16F, l1 = to / 16F;
			pen.quad(Direction.UP, new float[][] {at(f, l0, 1, 0), at(f, l0, 1, 1), at(f, l1, 1, 1), at(f, l1, 1, 0)}, l0, 0, l1, 1, SugarPattern.tint(pattern.pixel(from, 0)));
		}
		for (int from = 0, to; from < n; from = to) {
			for (to = from + 1; to < n && pattern.pixel(to, n - 1) == pattern.pixel(from, n - 1);) to++;
			float l0 = from / 16F, l1 = to / 16F;
			pen.quad(Direction.DOWN, new float[][] {at(f, l0, 0, 1), at(f, l0, 0, 0), at(f, l1, 0, 0), at(f, l1, 0, 1)}, l0, 0, l1, 1, SugarPattern.tint(pattern.pixel(from, n - 1)));
		}
	}

	private final Material.Baked grain;

	private SugarModel(Material.Baked grain) {
		this.grain = grain;
	}

	@Override
	public void emitQuads(QuadEmitter e, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> cullTest) {
		SugarPattern pattern = level.getBlockEntityRenderData(pos) instanceof SugarPattern p ? p : SugarPattern.ALL_PLAIN;
		Direction front = state.getValue(SugarBlock.FACING), right = front.getCounterClockWise();
		SugarPicture picture = SugarPicture.of(pattern, (dx, dy) -> beside(level, pos.relative(right, dx).below(dy), front));
		draw(picture, front, (face, c, u0, v0, u1, v1, argb) -> {
			if (cullTest.test(face)) return;
			for (int i = 0; i < 4; i++) e.pos(i, c[i][0], c[i][1], c[i][2]).uv(i, i < 2 ? u0 : u1, i == 0 || i == 3 ? v0 : v1).color(i, argb);
			e.nominalFace(face);
			e.cullFace(face);
			e.materialBake(grain, MutableQuadView.BAKE_NORMALIZED);
			e.emit();
		});
	}

	/** The sugar there as it looks from this side; none if it's turned side-on. */
	private static @Nullable SugarPattern beside(BlockAndTintGetter level, BlockPos pos, Direction front) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(ModBlocks.SUGAR_BLOCK) || !(level.getBlockEntityRenderData(pos) instanceof SugarPattern p)) return null;
		Direction facing = state.getValue(SugarBlock.FACING);
		return facing == front ? p : facing == front.getOpposite() ? p.mirrored() : null;
	}

	@Override
	public void collectParts(RandomSource random, List<BlockStateModelPart> out) {}

	@Override
	public Material.Baked particleMaterial() {
		return grain;
	}

	@Override
	public int materialFlags() {
		return 0;
	}

	/** The block in the hand and the inventory. */
	static final class AsItem implements SpecialModelRenderer<SugarPattern> {
		private static final RenderType GRAIN = RenderTypes.entityCutout(Xmas.id("textures/block/sugar.png"));

		record Unbaked() implements SpecialModelRenderer.Unbaked<SugarPattern> {
			static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

			@Override
			public SpecialModelRenderer<SugarPattern> bake(BakingContext ctx) {
				return new AsItem();
			}

			@Override
			public MapCodec<Unbaked> type() {
				return CODEC;
			}
		}

		static void register() {
			dev.xmas.client.mixin.SpecialModelRenderersAccessor.xmas$idMapper().put(TYPE, Unbaked.CODEC);
		}

		@Override
		public @Nullable SugarPattern extractArgument(ItemStack stack) {
			return stack.get(SugarPattern.TYPE);
		}

		@Override
		public void submit(@Nullable SugarPattern pattern, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
			SugarPicture shown = SugarPicture.alone(pattern == null ? SugarPattern.ALL_PLAIN : pattern);
			collector.submitCustomGeometry(pose, GRAIN, (p, vc) -> draw(shown, Direction.NORTH, (face, c, u0, v0, u1, v1, argb) -> {
				for (int i = 0; i < 4; i++) {
					vc.addVertex(p, c[i][0], c[i][1], c[i][2]).setColor(argb).setUv(i < 2 ? u0 : u1, i == 0 || i == 3 ? v0 : v1).setOverlay(overlay).setLight(light)
							.setNormal(p, face.getStepX(), face.getStepY(), face.getStepZ());
				}
			}));
		}

		@Override
		public void getExtents(Consumer<Vector3fc> out) {
			for (int i = 0; i < 8; i++) out.accept(new Vector3f(i & 1, i >> 1 & 1, i >> 2));
		}
	}
}
