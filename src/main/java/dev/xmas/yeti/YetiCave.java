// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.yeti;

import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import dev.xmas.village.Village;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/** A yeti's cave: a hall inside an ice mountain, and a way in from the nearest bit of hillside. */
public class YetiCave extends Structure {
	public static final MapCodec<YetiCave> CODEC = simpleCodec(YetiCave::new);
	public static final StructureType<YetiCave> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Xmas.id("yeti_cave"), () -> CODEC);
	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Xmas.id("yeti_cave"), (StructurePieceType) (context, tag) -> new Piece(tag));
	public static final ResourceKey<LootTable> HOARD = ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("chests/yeti_hoard"));
	/** How big the hall is: across from the middle, and up. */
	private static final int WIDE = 10, HIGH = 8;
	private static final int LONGEST = 42;

	public YetiCave(StructureSettings settings) {
		super(settings);
	}

	public static void init() {
		Yetis.init();
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (!context.couldValidBiomeExistOnTopOfChunkCenter()) return Optional.empty();
		int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
		int roof = top(context, x, z);
		for (Direction d : Direction.Plane.HORIZONTAL) roof = Math.min(roof, top(context, x + d.getStepX() * (WIDE - 1), z + d.getStepZ() * (WIDE - 1)));
		int floor = roof - HIGH - 2;
		if (floor < context.chunkGenerator().getSeaLevel() + 3) return Optional.empty();
		// The shortest way out.
		int way = -1, far = LONGEST + 1;
		for (int i = 0; i < 8; i++) {
			for (int d = WIDE + 2; d < far; d += 3) {
				if (top(context, x + along(i, d)[0], z + along(i, d)[1]) >= floor) continue;
				int edge = d;
				while (edge > WIDE && top(context, x + along(i, edge - 1)[0], z + along(i, edge - 1)[1]) < floor) edge--;
				if (edge >= far || top(context, x + along(i, edge)[0], z + along(i, edge)[1]) < floor - 5) break;
				way = i;
				far = edge;
				break;
			}
		}
		if (way < 0) return Optional.empty();
		int out = way, length = far;
		BlockPos middle = new BlockPos(x, floor, z);
		return Optional.of(new GenerationStub(middle, pieces -> pieces.addPiece(new Piece(middle, out, length))));
	}

	/** The topmost block there. */
	private static int top(GenerationContext context, int x, int z) {
		return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
	}

	/** This far from the middle, one of eight ways. */
	static int[] along(int way, double far) {
		double a = way * Math.PI / 4;
		return new int[] {(int) Math.round(Math.cos(a) * far), (int) Math.round(Math.sin(a) * far)};
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	/** All of it, made a chunk at a time, each block worked out from where it is. */
	public static final class Piece extends StructurePiece {
		private final BlockPos middle;
		private final int way, length;

		Piece(BlockPos middle, int way, int length) {
			super(PIECE, 0, box(middle, way, length));
			this.middle = middle;
			this.way = way;
			this.length = length;
		}

		Piece(CompoundTag tag) {
			super(PIECE, tag);
			middle = tag.read("Middle", BlockPos.CODEC).orElse(BlockPos.ZERO);
			way = tag.getIntOr("Way", 0);
			length = tag.getIntOr("Length", 20);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
			tag.store("Middle", BlockPos.CODEC, middle);
			tag.putInt("Way", way);
			tag.putInt("Length", length);
		}

		private static BoundingBox box(BlockPos m, int way, int length) {
			int[] end = along(way, length + 8);
			int r = WIDE + 2;
			return new BoundingBox(m.getX() + Math.min(-r, end[0] - 4), m.getY() - 10, m.getZ() + Math.min(-r, end[1] - 4), m.getX() + Math.max(r, end[0] + 4), m.getY() + HIGH + 4, m.getZ() + Math.max(r, end[1] + 4));
		}

		/** Outside, where the way in comes out. */
		public BlockPos mouth() {
			int[] at = along(way, length + 5);
			return middle.offset(at[0], 0, at[1]);
		}

		public BlockPos middle() {
			return middle;
		}

		/** How high the cave is over this column, and how far its floor is below the hall's: nothing if it's all rock. */
		private int[] hollow(int dx, int dz) {
			double a = Math.atan2(dz, dx), r = Math.hypot(dx, dz) / (WIDE - 1 + Math.sin(a * 3 + middle.getX()) * 0.9 + Math.sin(a * 5 + middle.getZ()) * 0.6);
			int high = r < 1 ? (int) Math.round(2 + (HIGH - 2) * Math.sqrt(1 - r * r) + rough(dx, dz) * 0.8) : 0;
			double out = way * Math.PI / 4, on = dx * Math.cos(out) + dz * Math.sin(out), off = -dx * Math.sin(out) + dz * Math.cos(out);
			off += Math.sin(on * 0.28) * 1.2 * Mth.clamp((length - on) / 6, 0, 1);
			int down = 0;
			if (on > 0 && on < length + 7 && Math.abs(off) < 2.7) {
				high = Math.max(high, Math.abs(off) < 1.7 ? 5 : 4);
				down = Math.max(0, (int) on - length);
			}
			return new int[] {high, down};
		}

		private static double rough(int x, int z) {
			return Mth.frac(Math.sin(x * 12.9898 + z * 78.233) * 43758.5453);
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos at) {
			if (Village.near(level.getLevel(), middle, 3)) return;
			BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
			for (int x = Math.max(box.minX(), boundingBox.minX()); x <= Math.min(box.maxX(), boundingBox.maxX()); x++) {
				for (int z = Math.max(box.minZ(), boundingBox.minZ()); z <= Math.min(box.maxZ(), boundingBox.maxZ()); z++) {
					int dx = x - middle.getX(), dz = z - middle.getZ();
					int[] in = hollow(dx, dz);
					if (in[0] == 0) {
						dam(level, p, x, z, dx, dz);
						continue;
					}
					int floor = middle.getY() - in[1];
					boolean outside = in[1] > 0;
					for (int y = floor; y < floor + in[0] + in[1]; y++) level.setBlock(p.set(x, y, z), Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					// Something to stand on, down to the hillside.
					for (int y = floor - 1, n = 0; n < (outside ? 7 : 2); y--, n++) {
						BlockState was = level.getBlockState(p.set(x, y, z));
						if (n > 0 && was.isCollisionShapeFullBlock(level, p)) break;
						double r = rough(x, z);
						level.setBlock(p, (outside ? Blocks.SNOW_BLOCK : r < 0.35 ? Blocks.SNOW_BLOCK : r < 0.7 ? Blocks.PACKED_ICE : r < 0.85 ? Blocks.GRAVEL : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
					}
					if (outside) continue;
					ceiling(level, p.set(x, floor + in[0], z), rough(z, x), in[0] >= 6);
					// The roof may be higher next to this, and open on to whatever's above it here.
					for (int y = floor + in[0]; y <= floor + HIGH + 1; y++) if (!level.getFluidState(p.set(x, y, z)).isEmpty()) level.setBlock(p, Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
			furnish(level, box, random);
		}

		/** Springs are there before the cave is: none of them may pour into it. */
		private void dam(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int z, int dx, int dz) {
			if (hollow(dx + 1, dz)[0] == 0 && hollow(dx - 1, dz)[0] == 0 && hollow(dx, dz + 1)[0] == 0 && hollow(dx, dz - 1)[0] == 0) return;
			boolean hall = Math.hypot(dx, dz) < WIDE + 1.5; // and no other cave opens into it
			for (int y = middle.getY(); y <= middle.getY() + HIGH + 1; y++) if (!level.getFluidState(p.set(x, y, z)).isEmpty() || hall && level.isEmptyBlock(p)) level.setBlock(p, Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
		}

		/** Icicles, and now and then a light in the ice: never the kind that melts beside one. */
		private static void ceiling(WorldGenLevel level, BlockPos.MutableBlockPos p, double r, boolean icicles) {
			if (level.isEmptyBlock(p)) return;
			level.setBlock(p, (r > 0.965 ? Blocks.SEA_LANTERN : r > 0.5 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState(), Block.UPDATE_CLIENTS);
			if (icicles && r < 0.12) {
				level.setBlock(p.move(0, -1, 0), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
				if (r < 0.05) level.setBlock(p.move(0, -1, 0), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}

		/** Forward is towards the back of the hall, away from the way in; right is right. */
		private BlockPos place(double forward, double right, int up) {
			double out = way * Math.PI / 4;
			return middle.offset((int) Math.round(-Math.cos(out) * forward + Math.sin(out) * right), up, (int) Math.round(-Math.sin(out) * forward - Math.cos(out) * right));
		}

		List<BlockPos> hoard() {
			return List.of(place(7, 0, 0), place(5, -5, 0), place(5, 5, 0));
		}

		private void furnish(WorldGenLevel level, BoundingBox box, RandomSource random) {
			BlockPos bed = place(3, 0, 0);
			// A nest of wool and hay, with what it's had for dinner round it.
			for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (dx * dx + dz * dz < 7) put(level, box, bed.offset(dx, -1, dz), (rough(dx + 9, dz) < 0.6 ? Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE) : Blocks.HAY_BLOCK).defaultBlockState());
			double[][] bones = {{-2, 4}, {0, -6}, {-4, -3}, {1, 7}};
			for (double[] b : bones) put(level, box, place(b[0], b[1], 0), Blocks.BONE_BLOCK.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, rough((int) b[0], (int) b[1]) < 0.5 ? Direction.Axis.X : Direction.Axis.Z));
			put(level, box, place(-3, 5, 0), Blocks.SKELETON_SKULL.defaultBlockState());
			// Piles of it, round the chests: what shines, and what was somebody's Christmas.
			Object[][] piles = {{6, -2, 0, Blocks.GOLD_BLOCK}, {7, 2, 0, Blocks.RAW_GOLD_BLOCK}, {6, 3, 0, Blocks.RAW_IRON_BLOCK}, {7, -2, 0, Blocks.RAW_IRON_BLOCK}, {7, -2, 1, Blocks.LANTERN}, {3, 6, 0, Blocks.BARREL},
					{3, -6, 0, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.RED)}, {4, -6, 0, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.GREEN)}, {3, -7, 0, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE)}, {4, 6, 0, Blocks.RAW_COPPER_BLOCK}, {4, 6, 1, Blocks.BELL}, {6, -4, 0, Blocks.SPRUCE_PLANKS}, {6, -4, 1, Blocks.LANTERN}};
			for (Object[] p : piles) {
				BlockPos at = place((int) p[0], (int) p[1], (int) p[2]);
				if ((int) p[2] == 0 || hollow(at.getX() - middle.getX(), at.getZ() - middle.getZ())[0] > 2) put(level, box, at, ((Block) p[3]).defaultBlockState());
			}
			for (BlockPos at : hoard()) createChest(level, box, random, at, HOARD, null);
			if (box.isInside(bed)) Yeti.moveIn(level, bed, (float) (way * 45 - 90), hoard());
		}

		private void put(WorldGenLevel level, BoundingBox box, BlockPos at, BlockState state) {
			if (box.isInside(at) && hollow(at.getX() - middle.getX(), at.getZ() - middle.getZ())[0] > 0) level.setBlock(at, state, Block.UPDATE_CLIENTS);
		}
	}
}
