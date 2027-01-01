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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * One tall leaf of a great pair of doors (owner, 2026-12-30), swinging on one edge. It only follows redstone, as an iron
 * door does: power anywhere up its hinge side opens it. Two on the same wire open and close together.
 *
 * <p>A smaller one with a round top ({@link #ARCHED}) can be opened by hand as well, both leaves of a pair together.
 *
 * <p>4 states: which side of its blocks the leaf stands against. Everything else is in {@link GrandDoorBlockEntity}. The
 * hinge column never moves, so the power that opened it is still felt once it's open.
 */
public class GrandDoorBlock extends Block implements EntityBlock {
	/** A block of the leaf, counted from the foot of the hinge. */
	public record Part(int out, int up) {}

	/**
	 * A size of leaf: how many rows step in at the top, and whether a hand can move it. {@code middle} is for a pair with one
	 * block between them: the right-hand leaf looks after that column too, and each is drawn half a block wider.
	 */
	public record Leaf(int wide, int high, int steps, boolean byHand, List<Part> parts, List<Part> middle) {
		Leaf(int wide, int high, int steps, boolean byHand) {
			this(wide, high, steps, byHand, parts(wide, high, steps), parts(wide + 1, high, steps));
		}

		/** How many blocks narrower the leaf is on each side at this height. */
		public int inset(int up) {
			return Math.max(0, up - (high - steps - 1));
		}

		private static List<Part> parts(int wide, int high, int steps) {
			List<Part> all = new ArrayList<>();
			for (int up = 0; up < high; up++) {
				int in = Math.max(0, up - (high - steps - 1));
				for (int out = in; out < wide - in; out++) all.add(new Part(out, up));
			}
			return List.copyOf(all);
		}
	}

	/** The owner's measurements (2026-12-30): 7 wide and 11 high, stepping in to 5 and then 3 at the top. */
	public static final Leaf GRAND = new Leaf(7, 11, 2, false);
	/** Half of a round-topped doorway (owner, 2026-12-31). The curve is only drawn: see GrandDoorRenderer. */
	public static final Leaf ARCHED = new Leaf(3, 6, 0, true);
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

	private final Leaf leaf;

	public GrandDoorBlock(Leaf leaf, Properties props) {
		super(props);
		this.leaf = leaf;
		registerDefaultState(stateDefinition.any().setValue(SIDE, Direction.SOUTH));
	}

	public Leaf leaf() {
		return leaf;
	}

	/** What a leaf is made of: the right-hand one of a joined pair has the column between them, but only while it's shut. */
	private List<Part> parts(boolean right, boolean open, boolean joined) {
		return joined && right && !open ? leaf.middle : leaf.parts;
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
	boolean fits(Level level, BlockPos hinge, Direction across) {
		return leaf.parts.stream().map(p -> hinge.relative(across, p.out).above(p.up))
				.allMatch(p -> level.isInsideBuildHeight(p) && level.getWorldBorder().isWithinBounds(p) && level.getBlockState(p).canBeReplaced());
	}

	/** The rest of a door whose hinge foot has just been placed, shut. */
	void build(Level level, BlockPos hinge, Direction away, boolean right) {
		put(level, hinge, away, right, false, false, Block.UPDATE_ALL);
		if (!(level instanceof ServerLevel server)) return;
		if (leaf.byHand) join(server, hinge, away, right);
		update(server, hinge);
	}

	/** If the leaf it meets is one block short of it, the two close that gap between them. */
	private void join(ServerLevel level, BlockPos hinge, Direction away, boolean right) {
		Direction across = across(away, right);
		BlockPos other = hinge.relative(across, 2 * leaf.wide);
		if (!(foot(level, other, away, !right) instanceof GrandDoorBlockEntity be) || be.open() || be.joined()) return;
		for (int up = 0; up < leaf.high; up++) {
			if (!level.getBlockState(hinge.relative(across, leaf.wide).above(up)).canBeReplaced()) return;
		}
		put(level, hinge, away, right, false, true, Block.UPDATE_ALL);
		put(level, other, away, !right, false, true, Block.UPDATE_ALL);
	}

	/** The foot of a leaf's hinge, if there's one like this there that swings the same way. */
	private @Nullable GrandDoorBlockEntity foot(Level level, BlockPos hinge, Direction away, boolean right) {
		BlockState state = level.getBlockState(hinge);
		return state.is(this) && level.getBlockEntity(hinge) instanceof GrandDoorBlockEntity be && be.out() == 0 && be.up() == 0 && be.right() == right
				&& away(state.getValue(SIDE), right, be.open()) == away ? be : null;
	}

	/** The other leaf of a pair, if it has one. */
	private @Nullable GrandDoorBlockEntity partner(Level level, GrandDoorBlockEntity be, Direction away) {
		return foot(level, be.getBlockPos().relative(across(away, be.right()), 2 * leaf.wide - (be.joined() ? 0 : 1)), away, !be.right());
	}

	private void put(Level level, BlockPos hinge, Direction away, boolean right, boolean open, boolean joined, int flags) {
		BlockState state = defaultBlockState().setValue(SIDE, side(away, right, open));
		Direction runs = runs(away, right, open);
		for (Part part : parts(right, open, joined)) {
			BlockPos pos = hinge.relative(runs, part.out).above(part.up);
			// Whatever was replaced here (snow, grass) goes first.
			level.setBlock(pos, state, QUIETLY);
			if (level.getBlockEntity(pos) instanceof GrandDoorBlockEntity be) be.set(part.out, part.up, right, open, joined);
			if ((flags & Block.UPDATE_NEIGHBORS) != 0) level.updateNeighborsAt(pos, state.getBlock());
		}
	}

	/** Redstone: open or shut it, if that's not how its power has it already. One a hand can move only follows a change of power. */
	void update(ServerLevel level, BlockPos hinge) {
		if (!(level.getBlockEntity(hinge) instanceof GrandDoorBlockEntity be) || be.out() != 0 || be.up() != 0) return;
		boolean power = false;
		for (int up = 0; leaf.inset(up) == 0 && up < leaf.high && !power; up++) power = level.hasNeighborSignal(hinge.above(up));
		if (leaf.byHand) {
			if (power == be.powered()) return;
			be.power(power);
		}
		if (power != be.open() && !swing(level, be, power) && !leaf.byHand) level.scheduleTick(hinge, this, RETRY);
	}

	/** False if something's in the way. */
	private boolean swing(ServerLevel level, GrandDoorBlockEntity be, boolean open) {
		BlockPos hinge = be.getBlockPos();
		boolean right = be.right(), joined = be.joined(), powered = be.powered();
		Direction away = away(level.getBlockState(hinge).getValue(SIDE), right, be.open());
		Direction from = runs(away, right, be.open()), to = runs(away, right, open);
		for (Part part : parts(right, open, joined)) {
			BlockPos pos = hinge.relative(to, part.out).above(part.up);
			if (part.out > 0 && !(level.isInsideBuildHeight(pos) && level.isLoaded(pos) && level.getBlockState(pos).canBeReplaced())) return false;
		}
		for (Part part : parts(right, be.open(), joined)) {
			if (part.out > 0) level.setBlock(hinge.relative(from, part.out).above(part.up), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIETLY);
		}
		put(level, hinge, away, right, open, joined, Block.UPDATE_CLIENTS);
		if (powered && level.getBlockEntity(hinge) instanceof GrandDoorBlockEntity now) now.power(true);
		level.playSound(null, hinge.above(2), open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, leaf.byHand ? 1 : 1.6F, leaf.byHand ? 0.75F : 0.5F);
		level.gameEvent(null, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, hinge);
		return true;
	}

	/** A hand opens or shuts both leaves of a pair. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!leaf.byHand || !(level.getBlockEntity(pos) instanceof GrandDoorBlockEntity be)) return InteractionResult.PASS;
		if (level instanceof ServerLevel server) swing(server, pos, !be.open());
		return InteractionResult.SUCCESS;
	}

	/** Opens or shuts the leaf this is part of, and the other of the pair. Returns its hinge, which stays where it is, or null if it's like that already or can't be. */
	public @Nullable BlockPos swing(ServerLevel level, BlockPos pos, boolean open) {
		BlockState state = level.getBlockState(pos);
		if (!leaf.byHand || !state.is(this) || !(level.getBlockEntity(pos) instanceof GrandDoorBlockEntity be) || be.open() == open) return null;
		BlockPos hinge = hinge(state, pos, be);
		if (!(level.getBlockEntity(hinge) instanceof GrandDoorBlockEntity foot)) return null;
		GrandDoorBlockEntity other = partner(level, foot, away(state.getValue(SIDE), be.right(), be.open()));
		if (!swing(level, foot, open)) return null;
		if (other != null && other.open() != open) swing(level, other, open);
		return hinge;
	}

	private static BlockPos hinge(BlockState state, BlockPos pos, GrandDoorBlockEntity be) {
		return pos.relative(runs(away(state.getValue(SIDE), be.right(), be.open()), be.right(), be.open()), -be.out()).below(be.up());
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
	void gone(Level level, BlockPos pos, BlockState state, GrandDoorBlockEntity be) {
		Direction away = away(state.getValue(SIDE), be.right(), be.open()), runs = runs(away, be.right(), be.open());
		BlockPos hinge = hinge(state, pos, be);
		for (Part part : parts(be.right(), be.open(), be.joined())) {
			BlockPos other = hinge.relative(runs, part.out).above(part.up);
			if (!other.equals(pos) && level.getBlockEntity(other) instanceof GrandDoorBlockEntity it && it.out() == part.out && it.up() == part.up
					&& it.right() == be.right() && it.open() == be.open() && level.getBlockState(other).is(this) && level.getBlockState(other).getValue(SIDE) == state.getValue(SIDE)) {
				level.setBlock(other, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIETLY);
			}
		}
		if (!be.joined()) return;
		// The one left behind goes back to its own size.
		BlockPos far = hinge.relative(across(away, be.right()), 2 * leaf.wide);
		if (!(foot(level, far, away, !be.right()) instanceof GrandDoorBlockEntity left) || !left.joined()) return;
		boolean open = left.open(), powered = left.powered();
		if (left.right() && !open) {
			for (int up = 0; up < leaf.high; up++) {
				BlockPos middle = far.relative(across(away, true), leaf.wide).above(up);
				if (level.getBlockState(middle).is(this) && !middle.equals(pos)) {
					if (level.getBlockEntity(middle) instanceof GrandDoorBlockEntity m) m.set(m.out(), m.up(), m.right(), true, false); // not the leaf's own any more
					level.setBlock(middle, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIETLY);
				}
			}
		}
		put(level, far, away, !be.right(), open, false, Block.UPDATE_CLIENTS);
		if (powered && level.getBlockEntity(far) instanceof GrandDoorBlockEntity now) now.power(true);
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
