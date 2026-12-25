// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The breadcrumbs Hansel and Gretel dropped on their way from the nearest village (owner, 2026-12-25), up to where the {@link CrumbTrailPiece} starts. */
public class VillageTrailPiece extends StructurePiece {
	static final int SECTIONS = 2;
	/** How far short of the middle of the village it stops, in blocks. */
	private static final int SHORT = 24;
	/** This much of it nearest the village has no gaps, to be noticed. */
	private static final int UNBROKEN = 24;
	private static final int WANDER = 5, UP_AND_DOWN = 48;
	/** The widest water you could be expected to pick it up again on the other side of, in blocks. */
	private static final int RIVER = 24;
	private final BlockPos from;
	private final BlockPos to;
	private final Direction away;
	private final int wiggle;
	/** Which half this is, from the house, or -1 for all of it (as made by 0.26.3). */
	private final int section;

	VillageTrailPiece(BlockPos from, Direction away, BlockPos to, int wiggle, int section) {
		super(WitchHouses.VILLAGE_TRAIL_PIECE, 0, box(from, away, to, wiggle, section));
		this.section = section;
		this.from = from;
		this.away = away;
		this.to = to;
		this.wiggle = wiggle;
	}

	public VillageTrailPiece(CompoundTag tag) {
		super(WitchHouses.VILLAGE_TRAIL_PIECE, tag);
		from = BlockPos.of(tag.getLongOr("From", 0));
		to = BlockPos.of(tag.getLongOr("To", 0));
		away = Direction.from2DDataValue(tag.getIntOr("Away", 0));
		wiggle = tag.getIntOr("Wiggle", 0);
		section = tag.getIntOr("Section", -1);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("From", from.asLong());
		tag.putLong("To", to.asLong());
		tag.putInt("Away", away.get2DDataValue());
		tag.putInt("Wiggle", wiggle);
		tag.putInt("Section", section);
	}

	/** Where the trail starts: among the houses on the near side of the village. */
	static BlockPos end(BlockPos house, BlockPos village) {
		int dx = village.getX() - house.getX(), dz = village.getZ() - house.getZ();
		double part = Math.max(0, 1 - SHORT / Math.sqrt(dx * dx + dz * dz));
		return new BlockPos(house.getX() + (int) Math.round(dx * part), house.getY(), house.getZ() + (int) Math.round(dz * part));
	}

	/** Every column it goes through: straight on from the door, then bending round to the village, wandering as it goes. */
	static List<BlockPos> path(BlockPos from, Direction away, BlockPos to, int wiggle) {
		double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ(), far = Math.sqrt(dx * dx + dz * dz);
		List<BlockPos> path = new ArrayList<>();
		if (far < 4) {
			return path;
		}
		double midX = from.getX() + away.getStepX() * far / 3, midZ = from.getZ() + away.getStepZ() * far / 3;
		int steps = (int) (far * 1.5);
		for (int i = 1; i <= steps; i++) {
			double t = i / (double) steps, u = 1 - t;
			double sway = Mth.sin((float) (t * far / 9 + (wiggle & 0xFF))) * WANDER * Math.min(1, Math.min(t, u) * 6);
			BlockPos at = BlockPos.containing(u * u * from.getX() + 2 * u * t * midX + t * t * to.getX() - dz / far * sway + 0.5, from.getY(),
					u * u * from.getZ() + 2 * u * t * midZ + t * t * to.getZ() + dx / far * sway + 0.5);
			if (path.isEmpty() || !path.getLast().equals(at)) {
				path.add(at);
			}
		}
		return path;
	}

	/** Not up a mountain or over a lake, and not with more than a sixth of it under water, where there can't be any crumbs. */
	static boolean walkable(Structure.GenerationContext context, BlockPos from, Direction away, BlockPos to, int wiggle) {
		List<BlockPos> path = path(from, away, to, wiggle);
		int looks = 0, wet = 0, width = 0;
		for (int i = 0; i < path.size(); i += 6, looks++) {
			int x = path.get(i).getX(), z = path.get(i).getZ();
			int ground = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
			if (Math.abs(ground + 1 - from.getY()) > UP_AND_DOWN) {
				return false;
			}
			if (context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()) < ground) {
				wet++;
				if (++width > RIVER / 6) {
					return false;
				}
			} else {
				width = 0;
			}
		}
		return wet * 6 <= looks;
	}

	/** The part of the path in this section. */
	static List<BlockPos> part(List<BlockPos> path, int section) {
		return section < 0 ? path : path.subList(path.size() * section / SECTIONS, path.size() * (section + 1) / SECTIONS);
	}

	private static BoundingBox box(BlockPos from, Direction away, BlockPos to, int wiggle, int section) {
		List<BlockPos> path = part(path(from, away, to, wiggle), section);
		BlockPos.MutableBlockPos low = (path.isEmpty() ? from : path.getFirst().atY(from.getY())).mutable(), high = low.immutable().mutable();
		for (BlockPos p : path) {
			low.set(Math.min(low.getX(), p.getX()), low.getY(), Math.min(low.getZ(), p.getZ()));
			high.set(Math.max(high.getX(), p.getX()), high.getY(), Math.max(high.getZ(), p.getZ()));
		}
		return BoundingBox.fromCorners(low.below(UP_AND_DOWN), high.above(UP_AND_DOWN));
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk,
			ChunkPos chunkPos, BlockPos reference) {
		RandomSource dice = RandomSource.create(from.asLong() ^ wiggle); // the same in every chunk
		int since = 0;
		BlockState crumbs = ModBlocks.GINGERBREAD_CRUMBS.defaultBlockState();
		List<BlockPos> path = path(from, away, to, wiggle);
		for (int i = 0; i < path.size(); i++) {
			BlockPos p = path.get(i);
			// Easy to find by the village, then fewer and fewer (the birds have been at them), but never so far apart that you'd lose it.
			float eaten = Mth.clamp((path.size() - UNBROKEN - i) / (float) path.size(), 0, 1);
			if (dice.nextFloat() >= 0.7F - eaten * 0.45F && i < path.size() - UNBROKEN && ++since < 2 + Math.round(eaten * 3)) {
				continue;
			}
			since = 0;
			if (chunk.isInside(new BlockPos(p.getX(), chunk.minY(), p.getZ()))) {
				BlockPos pos = new BlockPos(p.getX(), level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, p.getX(), p.getZ()), p.getZ());
				if (Math.abs(pos.getY() - from.getY()) <= UP_AND_DOWN && level.getBlockState(pos).canBeReplaced() && level.getFluidState(pos).isEmpty()
						&& level.getFluidState(pos.below()).isEmpty() && crumbs.canSurvive(level, pos)) {
					level.setBlock(pos, crumbs, 2);
				}
			}
		}
	}
}
