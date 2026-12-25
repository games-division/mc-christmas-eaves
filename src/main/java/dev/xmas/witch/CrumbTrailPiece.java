// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.registry.ModBlocks;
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
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The trail of crumbs winding away from the door, with a gumdrop here and there near the house. */
public class CrumbTrailPiece extends StructurePiece {
	static final int LENGTH = 26, WIDE = 6;
	private final BlockPos start;
	private final Direction away;
	private final int wiggle;

	CrumbTrailPiece(BlockPos start, Direction away, int wiggle) {
		super(WitchHouses.TRAIL_PIECE, 0, box(start, away));
		this.start = start;
		this.away = away;
		this.wiggle = wiggle;
	}

	public CrumbTrailPiece(CompoundTag tag) {
		super(WitchHouses.TRAIL_PIECE, tag);
		start = BlockPos.of(tag.getLongOr("Start", 0));
		away = Direction.from2DDataValue(tag.getIntOr("Away", 0));
		wiggle = tag.getIntOr("Wiggle", 0);
	}

	private static BoundingBox box(BlockPos start, Direction away) {
		Direction right = away.getClockWise();
		BlockPos end = start.relative(away, LENGTH);
		return BoundingBox.fromCorners(start.relative(right, WIDE).below(8), end.relative(right, -WIDE).above(8));
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Start", start.asLong());
		tag.putInt("Away", away.get2DDataValue());
		tag.putInt("Wiggle", wiggle);
	}

	/** How far to the right the trail is, this many blocks out: a slow wander that starts at the door. */
	static int aside(int out, int wiggle) {
		float phase = (wiggle & 0xFF) / 256F * Mth.TWO_PI, size = 2 + (wiggle >> 8 & 3);
		return Math.round((Mth.sin(out * 0.27F + phase) - Mth.sin(phase)) * size * Math.min(1, out / 8F) * 0.6F);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk,
			ChunkPos chunkPos, BlockPos reference) {
		Direction right = away.getClockWise();
		// Its own dice, the same in every chunk.
		RandomSource dice = RandomSource.create(start.asLong() ^ wiggle);
		for (int out = 0; out <= LENGTH; out++) {
			BlockPos at = start.relative(away, out).relative(right, aside(out, wiggle));
			// Thinner as it goes: the birds have been at it.
			boolean crumb = dice.nextFloat() < 1 - out * 0.022F, sweet = out > 0 && out < 8 && out % 3 == 1;
			int colour = dice.nextInt(4);
			if (crumb) {
				put(level, at, chunk, ModBlocks.GINGERBREAD_CRUMBS.defaultBlockState());
			}
			if (sweet) {
				for (int side : new int[] {-2, 2}) {
					put(level, at.relative(right, side), chunk, ModBlocks.GUMDROP.defaultBlockState()
							.setValue(GumdropBlock.COLOUR, GumdropBlock.Colour.values()[(colour + side + 2) % 4]));
				}
			}
		}
	}

	private void put(WorldGenLevel level, BlockPos column, BoundingBox chunk, BlockState state) {
		if (!chunk.isInside(new BlockPos(column.getX(), chunk.minY(), column.getZ()))) {
			return;
		}
		BlockPos pos = new BlockPos(column.getX(), level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, column.getX(), column.getZ()), column.getZ());
		if (Math.abs(pos.getY() - start.getY()) <= 8 && level.getBlockState(pos).canBeReplaced() && level.getFluidState(pos.below()).isEmpty()
				&& level.getFluidState(pos).isEmpty() && state.canSurvive(level, pos)) {
			level.setBlock(pos, state, 2);
		}
	}
}
