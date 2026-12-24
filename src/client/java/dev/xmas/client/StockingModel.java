// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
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
import dev.xmas.block.StockingBlock;
import dev.xmas.block.entity.GiftBlockEntity;
import dev.xmas.gift.StockingTilt;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant;

/** The hung stocking: its ordinary JSON model, turned about its loop by the block entity's tilt ({@link StockingTilt}). */
public final class StockingModel implements BlockStateModel {
	public static final Identifier TYPE = Xmas.id("stocking");

	/** In the blockstate file: an ordinary variant with {@code "fabric:type": "xmas:stocking"}. */
	public record Unbaked(Variant variant) implements CustomUnbakedBlockStateModel {
		public static final MapCodec<Unbaked> CODEC = Variant.MAP_CODEC.xmap(Unbaked::new, Unbaked::variant);

		@Override
		public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
			return CODEC;
		}

		@Override
		public void resolveDependencies(ResolvableModel.Resolver resolver) {
			variant.resolveDependencies(resolver);
		}

		@Override
		public BlockStateModel bake(ModelBaker baker) {
			return new StockingModel(new SingleVariant(variant.bake(baker)));
		}
	}

	private final BlockStateModel straight;

	private StockingModel(BlockStateModel straight) {
		this.straight = straight;
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			Predicate<Direction> cullTest) {
		int tilt = level.getBlockEntityRenderData(pos) instanceof GiftBlockEntity.Look look ? look.tilt() : 0;
		if (tilt == 0) {
			straight.emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}
		Direction facing = state.getValue(StockingBlock.FACING), across = facing.getClockWise();
		// A hair off the wall, by how far it's turned, so stockings that overlap don't flicker.
		float out = 0.002f * (tilt + StockingTilt.MOST + 1);
		emitter.pushTransform(quad -> {
			for (int i = 0; i < 4; i++) {
				float x = quad.x(i), z = quad.z(i);
				float u = 8 + 16 * ((x - 0.5f) * across.getStepX() + (z - 0.5f) * across.getStepZ());
				float[] to = StockingTilt.turn(tilt, u, quad.y(i) * 16);
				float move = (to[0] - u) / 16;
				quad.pos(i, x + across.getStepX() * move + facing.getStepX() * out, to[1] / 16, z + across.getStepZ() * move + facing.getStepZ() * out);
			}
			return true;
		});
		straight.emitQuads(emitter, level, pos, state, random, cullTest);
		emitter.popTransform();
	}

	@Override
	public void collectParts(RandomSource random, List<BlockStateModelPart> out) {
		straight.collectParts(random, out);
	}

	@Override
	public Material.Baked particleMaterial() {
		return straight.particleMaterial();
	}

	@Override
	public int materialFlags() {
		return straight.materialFlags();
	}
}
