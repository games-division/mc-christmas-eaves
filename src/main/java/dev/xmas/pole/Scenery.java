// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.pole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/** The shapes that fill the open land at the North Pole (owner, 2026-12-30: it looked bare). None reaches more than 15 blocks from where it starts. */
public final class Scenery {
	private Scenery() {}

	static void init() {
		register("dwarf_spruce", DwarfSpruce.CODEC);
		register("frozen_pond", FrozenPond.CODEC);
		register("ice_arch", IceArch.CODEC);
		register("ice_ridge", IceRidge.CODEC);
		register("snow_dune", SnowDune.CODEC);
		register("crag", Crag.CODEC);
		register("frozen_fall", FrozenFall.CODEC);
	}

	private static void register(String name, MapCodec<? extends Feature> codec) {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Xmas.id(name), codec);
	}

	/** The first space above the ground in this column. */
	private static BlockPos ground(WorldGenLevel level, int x, int z) {
		return new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
	}

	/** Is this space dry, on natural ground: not water, thin ice, or a tree? */
	private static boolean firm(WorldGenLevel level, BlockPos pos) {
		BlockState floor = level.getBlockState(pos.below());
		return floor.isSolid() && !floor.is(Blocks.ICE) && !floor.is(BlockTags.LOGS) && !floor.is(BlockTags.LEAVES) && FireplaceTravel.free(level.getBlockState(pos));
	}

	/** Mostly packed ice, with streaks of blue. */
	private static BlockState ice(RandomSource random) {
		return (random.nextInt(6) == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState();
	}

	/** A spruce stunted by the wind, one to three blocks of trunk, with its branches all swept the same way. */
	public record DwarfSpruce() implements Feature {
		public static final MapCodec<DwarfSpruce> CODEC = MapCodec.unit(DwarfSpruce::new);

		@Override
		public MapCodec<DwarfSpruce> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			if (!level.getBlockState(origin.below()).is(BlockTags.DIRT) && !level.getBlockState(origin.below()).is(Blocks.GRASS_BLOCK)) return false;
			int height = 1 + random.nextInt(3);
			for (int y = 0; y <= height + 1; y++) {
				if (!FireplaceTravel.free(level.getBlockState(origin.above(y)))) return false;
			}
			for (int y = 0; y < height; y++) CandyCaneTreeFeature.set(level, origin.above(y), Blocks.SPRUCE_LOG.defaultBlockState());
			// The wind is from the west everywhere.
			BlockPos top = origin.above(height - 1);
			leaf(level, top.above(), 1);
			leaf(level, top.east(), 1);
			leaf(level, top.east(2), 2);
			if (random.nextBoolean()) leaf(level, top.north(), 1);
			if (random.nextBoolean()) leaf(level, top.south(), 1);
			if (height > 1) {
				leaf(level, top.above().east(), 2);
				leaf(level, top.east().north(), 2);
				leaf(level, top.east().south(), 2);
			}
			return true;
		}

		/** Leaves know how far they are from a log, or they'd fall. */
		private static void leaf(WorldGenLevel level, BlockPos pos, int far) {
			CandyCaneTreeFeature.set(level, pos, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, far));
		}
	}

	/** A round pool sunk in level ground, iced over; {@code open} is how much of the middle is still water. */
	public record FrozenPond(float open) implements Feature {
		public static final MapCodec<FrozenPond> CODEC = Codec.floatRange(0, 1).fieldOf("open").xmap(FrozenPond::new, FrozenPond::open);

		@Override
		public MapCodec<FrozenPond> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			for (int size = 4 + random.nextInt(4); size >= 2; size--) {
				float wide = size;
				float deep = size * (0.6f + random.nextFloat() * 0.4f);
				if (!level(level, origin, wide + 1, deep + 1)) continue;
				for (BlockPos p : BlockPos.betweenClosed(origin.offset(-size, -1, -size), origin.offset(size, -1, size))) {
					float out = out(origin, p, wide, deep);
					if (out > 1) continue;
					boolean water = open > 0 && out < 0.5f && random.nextFloat() < open;
					if (out < 0.45f && level.getBlockState(p.below(2)).isSolid()) level.setBlock(p.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
					level.setBlock(p, (water ? Blocks.WATER : Blocks.ICE).defaultBlockState(), Block.UPDATE_CLIENTS);
				}
				return true;
			}
			return false;
		}

		private static float out(BlockPos centre, BlockPos p, float wide, float deep) {
			return Mth.square((p.getX() - centre.getX()) / wide) + Mth.square((p.getZ() - centre.getZ()) / deep);
		}

		/** Flat right to the rim, so nothing spills. */
		private static boolean level(WorldGenLevel level, BlockPos origin, float wide, float deep) {
			int size = Mth.ceil(wide);
			for (BlockPos p : BlockPos.betweenClosed(origin.offset(-size, 0, -size), origin.offset(size, 0, size))) {
				if (out(origin, p, wide, deep) <= 1.2f && (!firm(level, p) || !level.getBlockState(p.below(2)).isSolid())) return false;
			}
			return true;
		}
	}

	/** An arch of old ice, thick at its feet. */
	public record IceArch() implements Feature {
		public static final MapCodec<IceArch> CODEC = MapCodec.unit(IceArch::new);

		@Override
		public MapCodec<IceArch> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			double angle = random.nextDouble() * Math.PI;
			double half = 5 + random.nextInt(5);
			double dx = Math.cos(angle) * half;
			double dz = Math.sin(angle) * half;
			BlockPos one = ground(level, Mth.floor(origin.getX() - dx), Mth.floor(origin.getZ() - dz));
			BlockPos two = ground(level, Mth.floor(origin.getX() + dx), Mth.floor(origin.getZ() + dz));
			if (!firm(level, one) || !firm(level, two) || Math.abs(one.getY() - two.getY()) > 4) return false;
			double rise = half * (0.8 + random.nextDouble() * 0.5);
			for (double t = 0; t <= 1; t += 0.02) {
				double along = -Math.cos(t * Math.PI);
				double thick = 1.1 + 1.1 * Math.abs(along);
				double y = Mth.lerp(t, one.getY(), two.getY()) - 2 + (rise + 2) * Math.sin(t * Math.PI);
				ball(level, random, origin.getX() + 0.5 + dx * along, y, origin.getZ() + 0.5 + dz * along, thick);
			}
			return true;
		}
	}

	private static void ball(WorldGenLevel level, RandomSource random, double x, double y, double z, double radius) {
		for (BlockPos p : BlockPos.betweenClosed(Mth.floor(x - radius), Mth.floor(y - radius), Mth.floor(z - radius),
				Mth.floor(x + radius), Mth.floor(y + radius), Mth.floor(z + radius))) {
			if (p.distToCenterSqr(x, y, z) <= radius * radius) CandyCaneTreeFeature.set(level, p, ice(random));
		}
	}

	/** Slabs of ice pushed up in a jagged line, as where floes meet. */
	public record IceRidge() implements Feature {
		public static final MapCodec<IceRidge> CODEC = MapCodec.unit(IceRidge::new);

		@Override
		public MapCodec<IceRidge> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			double angle = random.nextDouble() * Math.PI;
			int half = 5 + random.nextInt(7);
			int high = 3 + random.nextInt(3);
			boolean any = false;
			for (int i = -half; i <= half; i += 1 + random.nextInt(2)) {
				double x = origin.getX() + Math.cos(angle) * i + random.nextInt(3) - 1;
				double z = origin.getZ() + Math.sin(angle) * i + random.nextInt(3) - 1;
				BlockPos foot = ground(level, Mth.floor(x), Mth.floor(z));
				if (!level.getBlockState(foot.below()).isSolid() || Math.abs(foot.getY() - origin.getY()) > 5) continue;
				int tall = 1 + random.nextInt(Math.max(1, Math.round(high * (1 - Math.abs(i) / (half + 1f))) + 1));
				// Each slab leans across the line.
				Direction lean = Math.abs(Math.cos(angle)) > 0.7 ? Direction.SOUTH : Direction.EAST;
				if (random.nextInt(4) == 0) lean = lean.getOpposite();
				Direction side = lean.getClockWise();
				for (int y = -1; y < tall; y++) {
					BlockPos p = foot.above(y).relative(lean, Math.max(0, y) / 2);
					CandyCaneTreeFeature.set(level, p, ice(random));
					if (y < tall - 1) CandyCaneTreeFeature.set(level, p.relative(side), ice(random));
				}
				any = true;
			}
			return any;
		}
	}

	/** A long, low drift, smoothed with layers of snow. They all lie across the west wind. */
	public record SnowDune() implements Feature {
		public static final MapCodec<SnowDune> CODEC = MapCodec.unit(SnowDune::new);

		@Override
		public MapCodec<SnowDune> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			double wide = 3 + random.nextDouble() * 2;
			double half = 7 + random.nextDouble() * 6;
			double high = 1.2 + random.nextDouble() * 1.4;
			double bend = random.nextDouble() * 4 - 2;
			boolean any = false;
			for (int z = -(int) half; z <= half; z++) {
				double along = z / half;
				for (int x = -8; x <= 8; x++) {
					double across = (x - bend * along * along) / wide;
					double rise = high * (1 - along * along) * (1 - across * across);
					if (Math.abs(across) >= 1 || rise < 0.125) continue;
					BlockPos foot = ground(level, origin.getX() + x, origin.getZ() + z);
					// The top stays level, so dips in the ground fill up.
					double top = origin.getY() + rise - foot.getY();
					if (!firm(level, foot) || top < 0.125 || top > 4) continue;
					int full = (int) top;
					for (int y = 0; y < full; y++) CandyCaneTreeFeature.set(level, foot.above(y), Blocks.SNOW_BLOCK.defaultBlockState());
					int layers = (int) ((top - full) * 8);
					if (layers > 0) CandyCaneTreeFeature.set(level, foot.above(full), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
					any = true;
				}
			}
			return any;
		}
	}

	/** A leaning fang of rock (or old ice), {@code low} to {@code high} blocks tall. */
	public record Crag(BlockState rock, BlockState streak, int low, int high) implements Feature {
		public static final MapCodec<Crag> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BlockState.CODEC.fieldOf("rock").forGetter(Crag::rock),
				BlockState.CODEC.fieldOf("streak").forGetter(Crag::streak), Codec.intRange(1, 16).fieldOf("low").forGetter(Crag::low),
				Codec.intRange(1, 16).fieldOf("high").forGetter(Crag::high)).apply(i, Crag::new));

		@Override
		public MapCodec<Crag> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			if (!firm(level, origin)) return false;
			int teeth = 1 + random.nextInt(3);
			double angle = random.nextDouble() * Math.PI * 2;
			for (int n = 0; n < teeth; n++) {
				int tall = Math.max(2, Mth.nextInt(random, low, Math.max(low, high)) - n * 2);
				BlockPos foot = n == 0 ? origin : ground(level, origin.getX() + random.nextInt(9) - 4, origin.getZ() + random.nextInt(9) - 4);
				if (!firm(level, foot)) continue;
				double wide = 1 + tall * 0.17;
				for (int y = -3; y < tall; y++) {
					double size = wide * (1 - Math.max(0, y) / (double) tall) + 0.35;
					double cx = foot.getX() + Math.cos(angle) * Math.max(0, y) * 0.3;
					double cz = foot.getZ() + Math.sin(angle) * Math.max(0, y) * 0.3;
					for (int x = Mth.floor(cx - size); x <= Mth.ceil(cx + size); x++) for (int z = Mth.floor(cz - size); z <= Mth.ceil(cz + size); z++) {
						if (Mth.square(x - cx) + Mth.square(z - cz) > size * size) continue;
						CandyCaneTreeFeature.set(level, new BlockPos(x, foot.getY() + y, z), random.nextInt(5) == 0 ? streak : rock);
					}
				}
			}
			return true;
		}
	}

	/** A waterfall frozen to the face of a cliff at least five blocks high, with a skirt of ice at its foot. */
	public record FrozenFall() implements Feature {
		public static final MapCodec<FrozenFall> CODEC = MapCodec.unit(FrozenFall::new);
		private static final int LEAST = 5;

		@Override
		public MapCodec<FrozenFall> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			List<Direction> ways = new ArrayList<>(Direction.Plane.HORIZONTAL.shuffledCopy(random));
			// The edge may be a few steps away.
			for (Direction out : ways) for (int step = 0; step < 6; step++) {
				BlockPos lip = ground(level, origin.getX() + out.getStepX() * step, origin.getZ() + out.getStepZ() * step);
				if (!firm(level, lip) || drop(level, lip.relative(out)) < LEAST) continue;
				int half = 1 + random.nextInt(2);
				for (int w = -half; w <= half; w++) {
					BlockPos side = lip.relative(out.getClockWise(), w);
					BlockPos edge = ground(level, side.getX(), side.getZ());
					BlockPos face = edge.relative(out);
					int far = drop(level, face);
					if (!firm(level, edge) || far < 3) continue;
					int fall = w == 0 || random.nextBoolean() ? far : 2 + random.nextInt(far - 1);
					level.setBlock(edge.below(), ice(random), Block.UPDATE_CLIENTS);
					for (int y = 0; y <= fall; y++) CandyCaneTreeFeature.set(level, face.below(y), ice(random));
					if (fall == far) {
						CandyCaneTreeFeature.set(level, face.below(far - 1).relative(out), ice(random));
						if (w == 0 && far > 7) CandyCaneTreeFeature.set(level, face.below(far - 2).relative(out), ice(random));
					}
				}
				return true;
			}
			return false;
		}

		/** How many blocks of open air there are from here down, up to 20. */
		private static int drop(WorldGenLevel level, BlockPos pos) {
			int n = 0;
			while (n < 20 && FireplaceTravel.free(level.getBlockState(pos.below(n)))) n++;
			return n;
		}
	}
}
