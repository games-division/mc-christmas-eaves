// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import dev.xmas.registry.ModBlocks;
import dev.xmas.village.Village;
import dev.xmas.village.VillageGuard;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Going through a fireplace: to the one it's paired with, or to a new one built for it at the other end. */
public final class FireplaceTravel {
	private FireplaceTravel() {}

	/** How far from the exact spot to look for a level place to build. */
	private static final int SEARCH = 16;
	/** As far down Santa's village's plan as its gates. */
	private static final int GATES = 100;
	private static final int WIDTH = Hearth.MIN_WIDTH;
	private static final int HEIGHT = Hearth.MIN_HEIGHT;

	static TeleportTransition destination(ServerLevel from, Entity entity, BlockPos inside) {
		ResourceKey<Level> other = Frostheim.otherEnd(from.dimension());
		ServerLevel to = other == null ? null : from.getServer().getLevel(other);
		BlockState fire = from.getBlockState(inside);
		if (to == null || !fire.is(ModBlocks.FIREPLACE_PORTAL)) return null;
		if (VillageGuard.holds(from, inside)) return home(from, entity);
		Direction.Axis axis = fire.getValue(FireplacePortalBlock.AXIS);
		GlobalPos here = GlobalPos.of(from.dimension(), opening(from, inside).minCorner);
		FireplaceLinks links = FireplaceLinks.get(from.getServer());
		GlobalPos there = links.partner(here);
		if (there == null || !to.getBlockState(there.pos()).is(ModBlocks.FIREPLACE_PORTAL)) {
			if (entity.isSpectator()) return null;
			double scale = DimensionType.getTeleportationScale(from.dimensionType(), to.dimensionType());
			BlockPos near = there != null ? there.pos() : outside(to, to.getWorldBorder().clampToBounds(entity.getX() * scale, entity.getY(), entity.getZ() * scale));
			there = GlobalPos.of(to.dimension(), build(to, near, axis));
			links.link(here, there);
		}
		return arriveAt(to, there.pos(), axis, entity);
	}

	/** The fireplace in Santa's village only goes one way (owner): home to your bed, or wherever you'd wake up without one. */
	private static @Nullable TeleportTransition home(ServerLevel from, Entity entity) {
		return entity instanceof ServerPlayer player && !player.isSpectator() ? home(player, TeleportTransition.PLAY_PORTAL_SOUND) : null;
	}

	/** If their bed is in Frostheim, then the Overworld's spawn. */
	public static TeleportTransition home(ServerPlayer p, TeleportTransition.PostTeleportTransition then) {
		TeleportTransition bed = p.findRespawnPositionAndUseSpawnBlock(false, then);
		if (bed.newLevel().dimension() != Frostheim.LEVEL) return bed;
		ServerLevel overworld = p.level().getServer().overworld();
		BlockPos at = landing(overworld, overworld.getRespawnData().pos());
		return new TeleportTransition(overworld, Vec3.atBottomCenterOf(at), Vec3.ZERO, p.getYRot(), p.getXRot(), Set.of(), then);
	}

	/** Nobody comes out in the middle of Santa's village: outside its gates, on the way to it, instead. */
	static BlockPos outside(ServerLevel level, BlockPos near) {
		Village.Site site = level.dimension() == Frostheim.LEVEL ? Village.site(level) : null;
		if (site == null || !VillageGuard.holds(level, near)) return near;
		for (int out = GATES; ; out += 4) {
			BlockPos at = site.onPlan(4, 1, out);
			if (!VillageGuard.holds(level, at)) return site.onPlan(4, 1, out + SEARCH + 8).atY(near.getY());
		}
	}

	private static BlockUtil.FoundRectangle opening(ServerLevel level, BlockPos inside) {
		BlockState fire = level.getBlockState(inside);
		return BlockUtil.getLargestRectangleAround(inside, fire.getValue(FireplacePortalBlock.AXIS), Hearth.MAX, Direction.Axis.Y, Hearth.MAX,
				p -> level.getBlockState(p) == fire);
	}

	private static TeleportTransition arriveAt(ServerLevel to, BlockPos corner, Direction.Axis leftAlong, Entity entity) {
		Direction.Axis axis = to.getBlockState(corner).getValue(FireplacePortalBlock.AXIS);
		BlockUtil.FoundRectangle opening = opening(to, corner);
		double middle = opening.axis1Size / 2.0;
		BlockPos low = opening.minCorner;
		Vec3 feet = axis == Direction.Axis.X ? new Vec3(low.getX() + middle, low.getY(), low.getZ() + 0.5) : new Vec3(low.getX() + 0.5, low.getY(), low.getZ() + middle);
		feet = PortalShape.findCollisionFreePosition(feet, to, entity, entity.getDimensions(entity.getPose()));
		return new TeleportTransition(to, feet, Vec3.ZERO, entity.getYRot() + (axis == leftAlong ? 0 : 90), entity.getXRot(), Set.of(),
				TeleportTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(corner)));
	}

	/** Somewhere to stand near here, under the sky: dry ground if there's any close by. */
	public static BlockPos landing(ServerLevel level, BlockPos near) {
		loadRound(level, near);
		for (BlockPos.MutableBlockPos column : BlockPos.spiralAround(near, SEARCH, Direction.EAST, Direction.SOUTH)) {
			BlockPos feet = ground(level, column);
			BlockState floor = level.getBlockState(feet.below());
			if (floor.isSolid() && !floor.is(Blocks.ICE) && free(level.getBlockState(feet)) && free(level.getBlockState(feet.above()))) return feet;
		}
		return near.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING, near.getX(), near.getZ()));
	}

	/** Heights are only known where the land is loaded. */
	private static void loadRound(ServerLevel level, BlockPos near) {
		for (int x = near.getX() - SEARCH - 4 >> 4; x <= near.getX() + SEARCH + 4 >> 4; x++) {
			for (int z = near.getZ() - SEARCH - 4 >> 4; z <= near.getZ() + SEARCH + 4 >> 4; z++) {
				level.getChunk(x, z);
			}
		}
	}

	/** Builds a lit fireplace on the ground near {@code near}, always out in the open. Returns the corner of its hearth. */
	static BlockPos build(ServerLevel level, BlockPos near, Direction.Axis axis) {
		Direction right = Direction.get(Direction.AxisDirection.POSITIVE, axis);
		Direction front = right.getClockWise();
		loadRound(level, near);
		BlockPos best = null;
		BlockPos passable = null;
		for (BlockPos.MutableBlockPos column : BlockPos.spiralAround(near, SEARCH, Direction.EAST, Direction.SOUTH)) {
			if (!level.getWorldBorder().isWithinBounds(column)) continue;
			BlockPos corner = ground(level, column);
			if (!fits(level, corner, right, front, 0)) continue;
			if (fits(level, corner, right, front, 1) && fits(level, corner, right, front, -1)) {
				best = corner;
				break;
			}
			if (passable == null) passable = corner;
		}
		if (best == null) best = passable != null ? passable : platform(level, near, right, front);
		put(level, best, right, front);
		return best;
	}

	/** The first space above the ground, treating snow as nothing. */
	private static BlockPos ground(ServerLevel level, BlockPos column) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(column.getX(),
				level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()), column.getZ());
		while (pos.getY() > level.getMinY() && free(level.getBlockState(pos.below()))) {
			pos.move(Direction.DOWN);
		}
		return pos.immutable();
	}

	static boolean free(BlockState state) {
		return state.getFluidState().isEmpty() && (state.canBeReplaced() || state.is(Blocks.SNOW));
	}

	/** Is there room for the fireplace (frame and all) on solid ground, {@code out} blocks in front of its line? */
	private static boolean fits(ServerLevel level, BlockPos corner, Direction right, Direction front, int out) {
		if (corner.getY() + HEIGHT + 5 > level.getMaxY()) return false;
		for (int w = -1; w <= WIDTH; w++) {
			BlockPos foot = corner.relative(right, w).relative(front, out);
			BlockState floor = level.getBlockState(foot.below());
			// Not on frozen water: the fire would melt it, and whoever comes through would fall in.
			if (!floor.isSolid() || floor.is(Blocks.ICE)) return false;
			for (int h = 0; h <= HEIGHT; h++) {
				if (!free(level.getBlockState(foot.above(h)))) return false;
			}
		}
		return true;
	}

	/** Nowhere level (steep hills, water, thin ice): a brick floor above whatever's there, so nothing is destroyed. */
	private static BlockPos platform(ServerLevel level, BlockPos near, Direction right, Direction front) {
		int y = level.getSeaLevel();
		for (int w = -1; w <= WIDTH; w++) {
			for (int out = -1; out <= 1; out++) {
				BlockPos p = near.relative(right, w).relative(front, out);
				y = Math.max(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()));
			}
		}
		BlockPos corner = near.atY(Math.min(y + 1, level.getMaxY() - HEIGHT - 6));
		for (int w = -1; w <= WIDTH; w++) {
			for (int out = -1; out <= 1; out++) {
				level.setBlockAndUpdate(corner.relative(right, w).relative(front, out).below(), Blocks.BRICKS.defaultBlockState());
			}
		}
		return corner;
	}

	/** The hearth, a mantelpiece front and back, and a chimney. */
	private static void put(ServerLevel level, BlockPos corner, Direction right, Direction front) {
		BlockState bricks = Blocks.BRICKS.defaultBlockState();
		for (int w = -1; w <= WIDTH; w++) {
			for (int h = -1; h <= HEIGHT; h++) {
				if (w == -1 || w == WIDTH || h == -1 || h == HEIGHT) level.setBlockAndUpdate(corner.relative(right, w).above(h), bricks);
			}
			for (Direction side : new Direction[] {front, front.getOpposite()}) {
				trim(level, corner.relative(right, w).above(HEIGHT).relative(side),
						Blocks.BRICK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, side.getOpposite()));
			}
		}
		if (level.dimension() == Frostheim.LEVEL) chimney(level, corner, right, front);
		else for (int w = 0; w < WIDTH; w++) {
			for (int h = 1; h <= 3; h++) {
				trim(level, corner.relative(right, w).above(HEIGHT + h), bricks);
			}
			trim(level, corner.relative(right, w).above(HEIGHT + 4), Blocks.BRICK_WALL.defaultBlockState());
		}
		BlockState fire = ModBlocks.FIREPLACE_PORTAL.defaultBlockState().setValue(FireplacePortalBlock.AXIS, right.getAxis());
		for (BlockPos cell : new Hearth(right.getAxis(), corner, WIDTH, HEIGHT).cells()) {
			level.setBlock(cell, fire, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	/** In Frostheim the chimney's open, with a ladder up the back: climb up and drop in to go home (owner). Two across and one deep inside. */
	private static void chimney(ServerLevel level, BlockPos corner, Direction right, Direction front) {
		BlockState bricks = Blocks.BRICKS.defaultBlockState();
		Direction back = front.getOpposite();
		for (int h = HEIGHT + 1; h <= HEIGHT + 4; h++) {
			for (int w = -1; w <= WIDTH; w++) {
				for (int out = -1; out <= 1; out++) {
					BlockPos pos = corner.relative(right, w).relative(front, out).above(h);
					boolean flue = out == 0 && w >= 0 && w < WIDTH;
					if (flue) level.setBlockAndUpdate(pos, h == HEIGHT + 1 ? ModBlocks.CHIMNEY_PORTAL.defaultBlockState() : Blocks.AIR.defaultBlockState());
					else trim(level, pos, bricks);
				}
			}
		}
		// From the ground behind, past the mantelpiece: a brick pier to hold the ladder.
		BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, back);
		for (int h = 0; h <= HEIGHT; h++) {
			BlockPos pier = corner.relative(right, -1).relative(back).above(h);
			if (h == HEIGHT || free(level.getBlockState(pier))) level.setBlockAndUpdate(pier, bricks);
		}
		for (int h = 0; h <= HEIGHT + 4; h++) trim(level, corner.relative(right, -1).relative(back, 2).above(h), ladder);
	}

	private static void trim(ServerLevel level, BlockPos pos, BlockState state) {
		if (free(level.getBlockState(pos))) level.setBlockAndUpdate(pos, state);
	}
}
