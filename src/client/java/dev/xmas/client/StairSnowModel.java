// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import dev.xmas.snow.StairSnowBlock;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Draws {@link StairSnowBlock} to fit the stairs under it: a slip of snow on each quarter, the lower ones half a block down. */
public final class StairSnowModel implements BlockStateModel {
	public static final Identifier TYPE = Xmas.id("stair_snow");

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
			return new StairSnowModel(baker.materials().get(new Material(Identifier.withDefaultNamespace("block/snow")), () -> "xmas:stair_snow"));
		}
	}

	private final Material.Baked snow;

	private StairSnowModel(Material.Baked snow) {
		this.snow = snow;
	}

	@Override
	public void emitQuads(QuadEmitter e, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> cullTest) {
		int high = StairSnowBlock.high(level.getBlockState(pos.below()));
		for (boolean up : new boolean[] {true, false}) {
			int left = up ? high : ~high & 15;
			while (left != 0) { // the biggest pieces first
				int piece = 0;
				for (int p : PIECES) if (piece == 0 && (left & p) == p) piece = p;
				left &= ~piece;
				slip(e, level, pos, high, up, piece);
			}
		}
	}

	/** Quarters that make one flat piece between them: all four, two beside each other, or one. */
	private static final int[] PIECES = {15, 0b0011, 0b1100, 0b0101, 0b1010, 1, 2, 4, 8};

	private void slip(QuadEmitter e, BlockAndTintGetter level, BlockPos pos, int high, boolean up, int piece) {
		float thick = (float) StairSnowBlock.THICK, y = up ? 0 : -0.5F, y1 = y + thick;
		float x = (piece & 0b0101) != 0 ? 0 : 0.5F, x1 = (piece & 0b1010) != 0 ? 1 : 0.5F, z = (piece & 0b0011) != 0 ? 0 : 0.5F, z1 = (piece & 0b1100) != 0 ? 1 : 0.5F;
		quad(e, Direction.UP, new float[][] {{x, y1, z}, {x, y1, z1}, {x1, y1, z1}, {x1, y1, z}}, x, z, x1, z1);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (!shows(level, pos, high, up, piece, side)) continue;
			float[][] c = switch (side) {
				case NORTH -> new float[][] {{x1, y1, z}, {x1, y, z}, {x, y, z}, {x, y1, z}};
				case SOUTH -> new float[][] {{x, y1, z1}, {x, y, z1}, {x1, y, z1}, {x1, y1, z1}};
				case WEST -> new float[][] {{x, y1, z}, {x, y, z}, {x, y, z1}, {x, y1, z1}};
				default -> new float[][] {{x1, y1, z1}, {x1, y, z1}, {x1, y, z}, {x1, y1, z}};
			};
			boolean along = side.getAxis() == Direction.Axis.X;
			quad(e, side, c, along ? z : x, 1 - thick, along ? z1 : x1, 1);
		}
	}

	/** Is there anything to see of this edge? Not against more snow at the same height, or a block. */
	private static boolean shows(BlockAndTintGetter level, BlockPos pos, int high, boolean up, int piece, Direction side) {
		boolean along = side.getAxis() == Direction.Axis.X;
		int step = along ? 1 : 2;
		BlockPos next = pos.relative(side);
		BlockState beside = level.getBlockState(next);
		boolean snow = beside.getBlock() instanceof StairSnowBlock, wall = (up ? beside : level.getBlockState(next.below())).isSolidRender();
		int there = snow ? StairSnowBlock.high(level.getBlockState(next.below())) : 0;
		for (int q = 0; q < 4; q++) {
			if ((piece >> q & 1) == 0) continue;
			boolean last = along ? (q & 1) == 1 == (side == Direction.EAST) : q >> 1 == 1 == (side == Direction.SOUTH);
			int facing = q ^ step;
			if (!last) {
				if ((piece >> facing & 1) == 1) continue; // the middle of it
				if (up && (high >> facing & 1) == 0) return true; // the edge of the step, over the drop
			} else if (!wall && !(snow && (there >> facing & 1) == 1 == up)) return true;
		}
		return false;
	}

	private void quad(QuadEmitter e, Direction face, float[][] c, float u0, float v0, float u1, float v1) {
		for (int i = 0; i < 4; i++) e.pos(i, c[i][0], c[i][1], c[i][2]).uv(i, i < 2 ? u0 : u1, i == 0 || i == 3 ? v0 : v1).color(i, -1);
		e.nominalFace(face);
		e.cullFace(null);
		e.ambientOcclusion(TriState.FALSE); // half of it is outside its own block, where that comes out wrong
		e.materialBake(snow, MutableQuadView.BAKE_NORMALIZED);
		e.emit();
	}

	@Override
	public void collectParts(RandomSource random, List<BlockStateModelPart> out) {}

	@Override
	public Material.Baked particleMaterial() {
		return snow;
	}

	@Override
	public int materialFlags() {
		return 0;
	}
}
