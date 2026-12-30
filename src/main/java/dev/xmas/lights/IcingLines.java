// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

import dev.xmas.block.LightsBlock;
import dev.xmas.block.entity.LightsBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Icing against the blocks really there: what can be iced, where the lines run, and where a line carries on to. */
public final class IcingLines {
	private IcingLines() {}

	/** Any real block with an outline, but not doors, trapdoors and gates, which move. */
	public static boolean canIce(BlockGetter level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		return LightsBlock.isHost(s) && !s.hasProperty(BlockStateProperties.OPEN) && !s.getShape(level, pos).isEmpty();
	}

	/** The line at a place of the cell, along the shape of the block there now; empty if there's nothing to ice. */
	public static List<Icing.Bead> beads(BlockGetter level, BlockPos cell, int place) {
		BlockPos host = cell.relative(Direction.from3DDataValue(Icing.host(place)));
		if (!canIce(level, host)) {
			return List.of();
		}
		List<float[]> boxes = new ArrayList<>();
		for (AABB b : level.getBlockState(host).getShape(level, host).toAabbs()) {
			boxes.add(new float[] {px(b.minX), px(b.minY), px(b.minZ), px(b.maxX), px(b.maxY), px(b.maxZ)});
		}
		int side = Icing.side(place);
		LightsData d = LightsData.of(level.getBlockEntityRenderData(cell.relative(Direction.from3DDataValue(side))));
		boolean beside = d != null && d.icing().colour(Icing.place(Icing.host(place), side ^ 1)) >= 0;
		return Icing.beads(boxes, Icing.host(place), side, beside);
	}

	private static float px(double v) {
		return (float) Math.clamp(v * 16, 0, 16);
	}

	/** The place in the cell whose line is nearest a point (blocks); on the block towards {@code host} only, or any if -1. */
	public static int nearest(BlockGetter level, BlockPos cell, int host, double x, double y, double z) {
		int best = -1;
		double bestD = Double.MAX_VALUE;
		for (int p = 0; p < Icing.PLACES; p++) {
			if (host >= 0 && Icing.host(p) != host) {
				continue;
			}
			for (Icing.Bead b : beads(level, cell, p)) {
				double d = b.blob() ? Double.MAX_VALUE : b.distanceSqr(x * 16, y * 16, z * 16);
				if (d < bestD) {
					bestD = d;
					best = p;
				}
			}
		}
		return best;
	}

	/** A place in a cell, and the way its line is going. */
	public record Step(BlockPos cell, int place, Direction dir) {}

	/** The next place along a line that hasn't any icing; null if it has nowhere to go. */
	public static @Nullable Step carryOn(Level level, Step from) {
		Step s = from;
		for (int i = 0; i < 64; i++) {
			s = next(level, s);
			if (s == null) {
				return null;
			}
			if (!(level.getBlockEntity(s.cell) instanceof LightsBlockEntity be) || be.data().icing().colour(s.place) < 0) {
				return s;
			}
		}
		return null;
	}

	/**
	 * One step along a line. If the block carries on higher (a stair or step on the next one, when this line is along
	 * the outside of the wall), up onto it; else straight on; else down a flight of stairs; else round the block's
	 * corner: a level line along a wall keeps its height, any other turns onto the next side of the same face.
	 */
	public static @Nullable Step next(Level level, Step s) {
		int host = Icing.host(s.place), side = Icing.side(s.place);
		Direction toHost = Direction.from3DDataValue(host), out = Direction.from3DDataValue(side);
		BlockPos ahead = s.cell.relative(s.dir);
		boolean alongWall = out.getAxis() == Direction.Axis.Y; // along the top or bottom of a wall: these climb stairs
		if (alongWall && !canIce(level, s.cell.relative(toHost).relative(out)) && free(level, ahead.relative(out), toHost)) {
			return new Step(ahead.relative(out), s.place, s.dir);
		}
		if (free(level, ahead, toHost)) {
			return new Step(ahead, s.place, s.dir);
		}
		BlockPos down = ahead.relative(out.getOpposite());
		if (alongWall && level.getBlockState(down.relative(toHost)).getBlock() instanceof StairBlock && free(level, down, toHost)) {
			return new Step(down, s.place, s.dir);
		}
		if (!alongWall) {
			return new Step(s.cell, Icing.place(host, s.dir.get3DDataValue()), out.getOpposite());
		}
		BlockPos round = s.cell.relative(toHost).relative(s.dir);
		return free(level, round, s.dir.getOpposite())
				? new Step(round, Icing.place(s.dir.getOpposite().get3DDataValue(), side), toHost) : null;
	}

	/** Is there room in this cell for icing on the block that way? */
	private static boolean free(Level level, BlockPos cell, Direction toHost) {
		return level.isLoaded(cell) && LightsBlock.isFree(level.getBlockState(cell)) && canIce(level, cell.relative(toHost));
	}
}
