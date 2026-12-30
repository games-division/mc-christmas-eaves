// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.block.entity.LightsBlockEntity;
import dev.xmas.item.FeastItem;
import dev.xmas.lights.Edges;
import dev.xmas.lights.Icing;
import dev.xmas.lights.IcingLines;
import dev.xmas.lights.LightGeometry;
import dev.xmas.lights.LightKind;
import dev.xmas.lights.LightsData;
import dev.xmas.lights.Strand;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of Christmas lights, in the air beside the block (or light) it hangs from. Two block states: {@code lit}
 * (real light, set by its controller). Everything else (edges, kinds, hanging piece, controller link) is in the
 * {@link LightsBlockEntity}. No collision: players and mobs walk through, but the thin outline can be clicked.
 */
public class LightsBlock extends Block implements EntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** Light level when on (a redstone lamp gives 15). */
	public static final int LIGHT_LEVEL = 14;
	/** A hanging strand is at most this many cells long. */
	public static final int MAX_DROP = 16;

	private static final VoxelShape FALLBACK = Block.box(6, 6, 6, 10, 10, 10);
	private static final ConcurrentHashMap<Integer, VoxelShape> SHAPES = new ConcurrentHashMap<>();

	public LightsBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LightsBlockEntity(pos, state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		if (!(level.getBlockEntity(pos) instanceof LightsBlockEntity be) || be.data().isEmpty()) {
			return FALLBACK;
		}
		LightsData d = be.data();
		int key = d.edgeMask() | d.drapeMask() << 12 | d.trimMask() << 16;
		VoxelShape lights = SHAPES.computeIfAbsent(key, k -> {
			VoxelShape s = Shapes.empty();
			for (float[] b : LightGeometry.outline(k & 0xFFF, k >> 12 & 0xF, k >> 16)) {
				s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
			}
			return s.optimize();
		});
		return d.icing().isEmpty() ? lights : Shapes.or(lights, icingShape(level, pos, d.icing()));
	}

	/** Icing follows the blocks round it, so its outline depends on what they are now. */
	private static VoxelShape icingShape(BlockGetter level, BlockPos pos, Icing icing) {
		VoxelShape s = Shapes.empty();
		double grow = 0.6; // easier to point at
		for (int p = 0; p < Icing.PLACES; p++) {
			if (icing.colour(p) < 0) {
				continue;
			}
			for (Icing.Bead b : IcingLines.beads(level, pos, p)) {
				if (!b.blob()) {
					s = Shapes.or(s, Block.box(b.x0() - grow, b.y0() - grow, b.z0() - grow, b.x1() + grow, b.y1() + grow, b.z1() + grow));
				}
			}
		}
		return s;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return true;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	/** Christmas dinner can take the place of icing, which {@link FeastItem} gives back; lights and garland stay put. */
	@Override
	protected boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
		return ctx.getItemInHand().getItem() instanceof FeastItem
				&& ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof LightsBlockEntity be && be.data().onlyIcing();
	}

	/** One item back per lit edge, garlanded edge and hanging strip piece. */
	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
		return be instanceof LightsBlockEntity lights ? drops(lights.data()) : List.of();
	}

	public static List<ItemStack> drops(LightsData d) {
		List<ItemStack> out = new ArrayList<>();
		int[] icing = new int[DyeColor.values().length];
		for (int p = 0; p < Icing.PLACES; p++) {
			if (d.icing().colour(p) >= 0) {
				icing[d.icing().colour(p)]++;
			}
		}
		for (DyeColor c : DyeColor.values()) {
			if (icing[c.getId()] > 0) {
				out.add(new ItemStack(ModItems.ICING.get(c), icing[c.getId()]));
			}
		}
		for (LightKind k : LightKind.values()) {
			int n = k == LightKind.NONE ? 0 : d.itemCount(k);
			if (n > 0) {
				out.add(new ItemStack(ModItems.lightItem(k), n));
			}
		}
		return out;
	}

	/** Removed (by a player, or a command, which skips block entity side effects): its strand's controllers re-link. */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		Strand.lightChanged(level, pos, null);
	}

	/** A neighbour changed: re-check what still holds next tick. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		ticks.scheduleTick(pos, this, 1);
		return state;
	}

	/**
	 * Drops the parts that lost their hold (giving their items back), fixes the hanging piece, checks the controller
	 * link, and removes the cell when nothing is left.
	 */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!(level.getBlockEntity(pos) instanceof LightsBlockEntity be)) {
			return;
		}
		LightsData d = be.data();
		boolean changed = false;
		for (int e = 0; e < Edges.COUNT; e++) {
			int kind = d.edgeKind(e);
			if (kind != 0 && !edgeHeld(level, pos, e, false)) {
				be.setEdge(e, 0);
				Block.popResource(level, pos, new ItemStack(ModItems.lightItem(LightKind.byId(kind))));
				changed = true;
			}
			int trim = d.trimKind(e);
			if (trim != 0 && !edgeHeld(level, pos, e, true)) {
				be.setTrim(e, 0);
				Block.popResource(level, pos, new ItemStack(ModItems.lightItem(LightKind.byId(trim))));
			}
		}
		for (int p = 0; p < Icing.PLACES; p++) {
			int colour = d.icing().colour(p);
			if (colour >= 0 && !IcingLines.canIce(level, pos.relative(Direction.from3DDataValue(Icing.host(p))))) {
				be.setIcing(p, -1);
				Block.popResource(level, pos, new ItemStack(ModItems.ICING.get(DyeColor.byId(colour))));
			}
		}
		// Each hanging strip holds (or drops) on its own.
		for (int f = 2; f <= 5; f++) {
			d = be.data();
			if (!d.hasDrape(f)) {
				continue;
			}
			LightsData.Piece piece = d.piece(f);
			boolean belowSame = sameDrape(level, pos.below(), f);
			boolean held;
			LightsData.Piece fixed;
			if (piece.top()) {
				held = drapeHeld(level, pos, f, d.attach(f));
				fixed = belowSame ? LightsData.Piece.TOP : LightsData.Piece.SINGLE;
			} else {
				held = sameDrape(level, pos.above(), f);
				fixed = belowSame ? LightsData.Piece.MIDDLE : LightsData.Piece.BOTTOM;
			}
			if (!held) {
				be.clearDrape(f);
				Block.popResource(level, pos, new ItemStack(ModItems.lightItem(LightKind.byId(d.drapeKind(f)))));
				changed = true;
			} else if (fixed != piece) {
				be.setPiece(f, fixed);
			}
		}
		if (be.data().isEmpty()) {
			level.removeBlock(pos, false);
			return;
		}
		BlockPos ctrl = be.controller();
		if (ctrl != null && !Strand.drivenBy(level, ctrl, pos)) {
			be.link(null, 0);
			Strand.setLit(level, pos, false);
			changed = true;
		} else if (ctrl == null && state.getValue(LIT) && !be.alwaysLit()) {
			Strand.setLit(level, pos, false);
		}
		if (changed) {
			Strand.lightChanged(level, pos, null);
		}
	}

	/** An edge holds if a solid block is on either face beside it, or the run carries on into the next cell along it. */
	public static boolean edgeHeld(LevelReader level, BlockPos pos, int edge, boolean trim) {
		if (isHost(level.getBlockState(pos.relative(Direction.from3DDataValue(Edges.faceA(edge)))))
				|| isHost(level.getBlockState(pos.relative(Direction.from3DDataValue(Edges.faceB(edge)))))) {
			return true;
		}
		int axis = Edges.axis(edge);
		for (boolean positive : new boolean[] {false, true}) {
			BlockPos n = pos.relative(Direction.from3DDataValue(Edges.face(axis, positive)));
			if (level.getBlockEntity(n) instanceof LightsBlockEntity other && (trim ? other.data().trimKind(edge) : other.data().edgeKind(edge)) != 0) {
				return true;
			}
		}
		return false;
	}

	/** Is there a hanging strip on side {@code face} at {@code p}? Cells of one strip can differ in kind. */
	public static boolean sameDrape(LevelReader level, BlockPos p, int face) {
		return level.getBlockEntity(p) instanceof LightsBlockEntity o && o.data().hasDrape(face);
	}

	/** Would a strip's top piece on side {@code face} at {@code pos} hold, attached as given? */
	public static boolean drapeHeld(LevelReader level, BlockPos pos, int face, int attach) {
		return attach == LightsBlockEntity.ATTACH_UPPER
				? isHost(level.getBlockState(pos.relative(Direction.from3DDataValue(face))))
				: isHost(level.getBlockState(pos.above()));
	}

	/** Lights hang from any real block: not air, not something replaceable like grass or water, not other lights. */
	public static boolean isHost(BlockState s) {
		return !s.isAir() && !s.canBeReplaced() && !s.is(ModBlocks.LIGHTS);
	}

	/** Can a light go in this space? (Air, or a light cell.) */
	public static boolean isFree(BlockState s) {
		return s.isAir() || s.is(ModBlocks.LIGHTS);
	}
}
