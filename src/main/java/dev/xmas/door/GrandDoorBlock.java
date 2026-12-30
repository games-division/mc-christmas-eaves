// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.door;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * One tall leaf of a great pair of doors (owner, 2026-12-30), swinging on one edge. It only follows redstone, as an iron
 * door does: power anywhere up its hinge side opens it. Two on the same wire open and close together.
 *
 * <p>4 states: which side of its blocks the leaf stands against. Everything else is in {@link GrandDoorBlockEntity}. The
 * hinge column never moves, so the power that opened it is still felt once it's open.
 */
public class GrandDoorBlock extends Block implements EntityBlock {
	/** The owner's measurements (2026-12-30): 7 wide and 11 high, stepping in to 5 and then 3 at the top. */
	public static final int WIDE = 7;
	public static final int HIGH = 11;
	public static final EnumProperty<Direction> SIDE = BlockStateProperties.HORIZONTAL_FACING;
	/** In pixels from the side it stands against. */
	public static final int INSET = 1, THICK = 4;
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.NORTH, Block.box(0, 0, INSET, 16, 16, INSET + THICK), Direction.SOUTH, Block.box(0, 0, 16 - INSET - THICK, 16, 16, 16 - INSET),
			Direction.WEST, Block.box(INSET, 0, 0, INSET + THICK, 16, 16), Direction.EAST, Block.box(16 - INSET - THICK, 0, 0, 16 - INSET, 16, 16));
	/** Moving the leaf isn't breaking it. */
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
	/** Ticks until it tries again, if something stood in its way. */
	private static final int RETRY = 20;

	/** A block of the leaf, counted from the foot of the hinge. */
	public record Part(int out, int up) {}

	public static final List<Part> PARTS = parts();

	/** How many blocks narrower the leaf is on each side at this height. */
	public static int inset(int up) {
		return Math.max(0, up - (HIGH - 3));
	}

	private static List<Part> parts() {
		List<Part> all = new ArrayList<>();
		for (int up = 0; up < HIGH; up++) {
			for (int out = inset(up); out < WIDE - inset(up); out++) {
				all.add(new Part(out, up));
			}
		}
		return List.copyOf(all);
	}

	public GrandDoorBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(SIDE, Direction.SOUTH));
	}

	/** Which way a leaf runs from its hinge when shut, for someone who sees it swing away in direction {@code away}. */
	static Direction across(Direction away, boolean right) {
		return right ? away.getClockWise() : away.getCounterClockWise();
	}

	/** Which way it swings, whether it's open or shut now. */
	public static Direction away(Direction side, boolean right, boolean open) {
		Direction runs = side.getOpposite();
		return !open ? runs : right ? runs.getCounterClockWise() : runs.getClockWise();
	}

	/** Which way the leaf runs from its hinge now. */
	static Direction runs(Direction away, boolean right, boolean open) {
		return open ? away : across(away, right);
	}

	static Direction side(Direction away, boolean right, boolean open) {
		return (open ? across(away, right) : away).getOpposite();
	}

	/** Is there room for a shut leaf with its hinge here? */
	static boolean fits(Level level, BlockPos hinge, Direction across) {
		return PARTS.stream().map(p -> hinge.relative(across, p.out).above(p.up))
				.allMatch(p -> level.isInsideBuildHeight(p) && level.getWorldBorder().isWithinBounds(p) && level.getBlockState(p).canBeReplaced());
	}

	/** The rest of a door whose hinge foot has just been placed, shut. */
	static void build(Level level, BlockPos hinge, Direction away, boolean right) {
		put(level, hinge, away, right, false, Block.UPDATE_ALL);
		if (level instanceof ServerLevel server) update(server, hinge);
	}

	private static void put(Level level, BlockPos hinge, Direction away, boolean right, boolean open, int flags) {
		BlockState state = dev.xmas.registry.ModBlocks.GRAND_DOOR.defaultBlockState().setValue(SIDE, side(away, right, open));
		Direction runs = runs(away, right, open);
		for (Part part : PARTS) {
			BlockPos pos = hinge.relative(runs, part.out).above(part.up);
			// Whatever was replaced here (snow, grass) goes first.
			level.setBlock(pos, state, QUIETLY);
			if (level.getBlockEntity(pos) instanceof GrandDoorBlockEntity be) be.set(part.out, part.up, right, open);
			if ((flags & Block.UPDATE_NEIGHBORS) != 0) level.updateNeighborsAt(pos, state.getBlock());
		}
	}

	/** Open or shut it, if that's not how its power has it already and nothing's in the way. */
	static void update(ServerLevel level, BlockPos hinge) {
		if (!(level.getBlockEntity(hinge) instanceof GrandDoorBlockEntity be) || be.out() != 0 || be.up() != 0) return;
		boolean open = false;
		for (int up = 0; inset(up) == 0 && !open; up++) open = level.hasNeighborSignal(hinge.above(up));
		if (open == be.open()) return;
		boolean right = be.right();
		Direction away = away(level.getBlockState(hinge).getValue(SIDE), right, be.open());
		Direction from = runs(away, right, be.open()), to = runs(away, right, open);
		for (Part part : PARTS) {
			BlockPos pos = hinge.relative(to, part.out).above(part.up);
			if (part.out > 0 && !(level.isInsideBuildHeight(pos) && level.isLoaded(pos) && level.getBlockState(pos).canBeReplaced())) {
				level.scheduleTick(hinge, level.getBlockState(hinge).getBlock(), RETRY);
				return;
			}
		}
		for (Part part : PARTS) {
			if (part.out > 0) level.setBlock(hinge.relative(from, part.out).above(part.up), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIETLY);
		}
		put(level, hinge, away, right, open, Block.UPDATE_CLIENTS);
		level.playSound(null, hinge.above(2), open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1.6F, 0.5F);
		level.gameEvent(null, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, hinge);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block by, @Nullable Orientation orientation, boolean moved) {
		if (level instanceof ServerLevel server && by != this && level.getBlockEntity(pos) instanceof GrandDoorBlockEntity be && be.out() == 0) {
			update(server, pos.below(be.up()));
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		update(level, pos);
	}

	/** Every other block of the same door is taken away with this one; only the one that was broken drops it. */
	static void gone(Level level, BlockPos pos, BlockState state, GrandDoorBlockEntity be) {
		Direction runs = runs(away(state.getValue(SIDE), be.right(), be.open()), be.right(), be.open());
		BlockPos hinge = pos.relative(runs, -be.out()).below(be.up());
		for (Part part : PARTS) {
			BlockPos other = hinge.relative(runs, part.out).above(part.up);
			if (!other.equals(pos) && level.getBlockEntity(other) instanceof GrandDoorBlockEntity it && it.out() == part.out && it.up() == part.up
					&& it.right() == be.right() && it.open() == be.open() && level.getBlockState(other).getValue(SIDE) == state.getValue(SIDE)) {
				level.setBlock(other, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIETLY);
			}
		}
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new GrandDoorBlockEntity(pos, state);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SIDE);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES.get(state.getValue(SIDE));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(SIDE, rotation.rotate(state.getValue(SIDE)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(SIDE, mirror.mirror(state.getValue(SIDE)));
	}
}
