// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jspecify.annotations.Nullable;

/** The breadcrumbs Hansel and Gretel dropped on their way from the nearest village (owner, 2026-12-25), up to where the {@link CrumbTrailPiece} starts. */
public class VillageTrailPiece extends StructurePiece {
	/** A structure can't build further than 8 chunks out, so a village counts as near if we can get within this many blocks of its middle: among its streets. */
	private static final int STREETS = 64;
	/** As far as it goes from the house, and how far short of the middle of the village it stops, in blocks. */
	private static final int REACH = 118, SHORT = 36;
	private static final int WANDER = 5, UP_AND_DOWN = 48;
	private final BlockPos from;
	private final BlockPos to;
	private final Direction away;
	private final int wiggle;

	VillageTrailPiece(BlockPos from, Direction away, BlockPos to, int wiggle) {
		super(WitchHouses.VILLAGE_TRAIL_PIECE, 0, box(from, away, to, wiggle));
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
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("From", from.asLong());
		tag.putLong("To", to.asLong());
		tag.putInt("Away", away.get2DDataValue());
		tag.putInt("Wiggle", wiggle);
	}

	/** The middle of the nearest village the trail can get to (up to 11 chunks away), worked out just as the game does when it makes one. */
	static @Nullable BlockPos nearestVillage(Structure.GenerationContext context) {
		StructureSet villages = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(BuiltinStructureSets.VILLAGES);
		if (villages == null || !(villages.placement() instanceof RandomSpreadStructurePlacement spread)) {
			return null;
		}
		ChunkPos here = context.chunkPos();
		BlockPos nearest = null;
		double best = Double.MAX_VALUE;
		for (int i = 0; i < 9; i++) {
			ChunkPos there = spread.getPotentialStructureChunk(context.seed(), here.x() + (i % 3 - 1) * spread.spacing(), here.z() + (i / 3 - 1) * spread.spacing());
			int dx = there.x() - here.x(), dz = there.z() - here.z();
			double far = Math.sqrt(dx * dx + dz * dz);
			if (far >= best || !near(here.getMiddleBlockPosition(0), new BlockPos(there.getMinBlockX(), 0, there.getMinBlockZ()))) {
				continue;
			}
			for (StructureSet.StructureSelectionEntry entry : villages.structures()) {
				Structure village = entry.structure().value();
				if (village.findValidGenerationPoint(new Structure.GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(),
						context.climateSampler(), context.randomState(), context.structureTemplateManager(), context.seed(), there, context.heightAccessor(),
						village.biomes()::contains)).isPresent()) {
					nearest = new BlockPos(there.getMinBlockX(), 0, there.getMinBlockZ());
					best = far;
					break;
				}
			}
		}
		return nearest;
	}

	static boolean near(BlockPos house, BlockPos village) {
		return end(house, village).distSqr(village.atY(house.getY())) <= STREETS * STREETS;
	}

	/** Where the trail starts: at the near side of the village, or as far towards it as we can build. */
	static BlockPos end(BlockPos house, BlockPos village) {
		int dx = village.getX() - house.getX(), dz = village.getZ() - house.getZ();
		double far = Math.sqrt(dx * dx + dz * dz);
		double part = Math.max(0, Math.min(1 - SHORT / far, REACH / (double) Math.max(Math.abs(dx), Math.abs(dz))));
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

	private static BoundingBox box(BlockPos from, Direction away, BlockPos to, int wiggle) {
		BlockPos.MutableBlockPos low = from.mutable(), high = from.mutable();
		for (BlockPos p : path(from, away, to, wiggle)) {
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
		for (BlockPos p : path(from, away, to, wiggle)) {
			// Two in five, and never so far apart that you'd lose it.
			if (dice.nextFloat() >= 0.4F && ++since < 4) {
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
