// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.block.LightsBlock;
import dev.xmas.block.entity.LightsBlockEntity;
import dev.xmas.lights.Edges;
import dev.xmas.lights.LightKind;
import dev.xmas.lights.LightsData;
import dev.xmas.lights.Strand;
import dev.xmas.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A light item (string, icicle or star lights). Used on a block face near an edge, it puts lights along that edge in
 * the open space on that side; hanging kinds hang down from the edge. Used on existing lights, it carries the run on
 * into the next space along the edge, or one further down for hanging kinds.
 */
public class LightItem extends Item {
	public final LightKind kind;

	public LightItem(LightKind kind, Properties props) {
		super(props);
		this.kind = kind;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (kind.trim() && ctx.getPlayer() != null) {
			double before = ctx.getClickLocation().distanceTo(ctx.getPlayer().getEyePosition());
			BlockPos tree = dev.xmas.ornament.Hanging.aimedTree(ctx.getPlayer(), ctx.getLevel(), before + 0.1);
			if (tree != null) {
				return wind(ctx.getLevel(), ctx.getPlayer(), ctx.getItemInHand(), kind, tree);
			}
		}
		return use(ctx.getLevel(), ctx.getPlayer(), ctx.getItemInHand(), kind, ctx.getClickedPos(), ctx.getClickedFace(),
				ctx.getClickLocation());
	}

	/** Garland and tinsel used at a small Christmas tree, on it or just aimed at its branches, wind round it. */
	@Override
	public InteractionResult use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
		BlockPos tree = kind.trim() ? dev.xmas.ornament.Hanging.aimedTree(player, level, Double.MAX_VALUE) : null;
		return tree == null ? InteractionResult.PASS : wind(level, player, player.getItemInHand(hand), kind, tree);
	}

	private static InteractionResult wind(Level level, Player player, ItemStack stack, LightKind kind, BlockPos tree) {
		if (!(level.getBlockEntity(tree) instanceof dev.xmas.block.entity.ChristmasTreeBlockEntity be) || !be.canWind(kind)) {
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide() && dev.xmas.Claims.mayBuild(player, level, tree)) {
			ItemStack old = be.wind(kind);
			stack.consume(1, player);
			if (!old.isEmpty() && !player.hasInfiniteMaterials()) {
				player.getInventory().placeItemBackInInventory(old, net.minecraft.util.Prediction.SERVER_ONLY);
			}
			SoundType sound = ModBlocks.LIGHTS.defaultBlockState().getSoundType();
			level.playSound(null, tree, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
		}
		return InteractionResult.SUCCESS;
	}

	/** The placing rules, without a {@link UseOnContext} so they can be driven directly. */
	public static InteractionResult use(Level level, @Nullable Player player, ItemStack stack, LightKind kind,
			BlockPos clicked, Direction face, Vec3 hit) {
		BlockState cs = level.getBlockState(clicked);
		Vec3 local = hit.subtract(clicked.getX(), clicked.getY(), clicked.getZ());
		Target t;
		if (cs.is(ModBlocks.LIGHTS)) {
			if (!(level.getBlockEntity(clicked) instanceof LightsBlockEntity be)) {
				return InteractionResult.PASS;
			}
			t = onLights(level, player, clicked, be.data(), kind, local);
		} else if (!LightsBlock.isHost(cs)) {
			return InteractionResult.PASS;
		} else {
			t = kind.hanging ? hangFrom(clicked, face, local) : edgeOf(clicked, face, local);
		}
		if (t == null) {
			return InteractionResult.FAIL;
		}
		BlockState there = level.getBlockState(t.pos);
		if (!LightsBlock.isFree(there)) {
			return InteractionResult.FAIL;
		}
		if (there.is(ModBlocks.LIGHTS) && level.getBlockEntity(t.pos) instanceof LightsBlockEntity be) {
			LightsData d = be.data();
			if (t.edge >= 0 ? d.taken(t.edge, kind.trim()) : d.hasDrape(t.face)) {
				return InteractionResult.FAIL; // already taken
			}
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player != null && !dev.xmas.Claims.mayBuild(player, level, t.pos)) {
			return InteractionResult.FAIL;
		}
		if (!there.is(ModBlocks.LIGHTS)) {
			level.setBlock(t.pos, ModBlocks.LIGHTS.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
		}
		if (!(level.getBlockEntity(t.pos) instanceof LightsBlockEntity be)) {
			return InteractionResult.FAIL;
		}
		if (t.edge >= 0 && kind.trim()) {
			be.setTrim(t.edge, kind.id);
		} else if (t.edge >= 0) {
			be.setEdge(t.edge, kind.id);
		} else {
			be.setDrape(t.face, kind.id, t.piece, t.attach);
		}
		if (t.above != null && level.getBlockEntity(t.above) instanceof LightsBlockEntity a) {
			a.setPiece(t.face, a.data().piece(t.face) == LightsData.Piece.SINGLE ? LightsData.Piece.TOP : LightsData.Piece.MIDDLE);
		}
		if (!kind.trim()) {
			Strand.lightChanged(level, t.pos, null);
		}
		SoundType sound = ModBlocks.LIGHTS.defaultBlockState().getSoundType();
		level.playSound(null, t.pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
		if (player == null || !player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Where to put lights: an edge ({@code edge >= 0}) or a hanging piece on {@code face}; {@code above} is the cell it extends. */
	private record Target(BlockPos pos, int edge, int face, LightsData.Piece piece, int attach, @Nullable BlockPos above) {
		static Target edge(BlockPos pos, int edge) {
			return new Target(pos, edge, -1, LightsData.Piece.SINGLE, 0, null);
		}
	}

	/** String lights on a block face: along the face's edge nearest the click, in the space in front of the face. */
	private static @Nullable Target edgeOf(BlockPos clicked, Direction face, Vec3 local) {
		Direction toward = nearestEdge(face, local, false);
		return Target.edge(clicked.relative(face), Edges.of(face.getOpposite().get3DDataValue(), toward.get3DDataValue()));
	}

	/**
	 * Hanging lights on a block. From a lower edge (the underside, or the lower half of a side): they hang into the
	 * open space below the block. From an upper edge (the top, or the upper half of a side): they hang down across the
	 * face, in the space in front of it.
	 */
	private static @Nullable Target hangFrom(BlockPos clicked, Direction face, Vec3 local) {
		if (face == Direction.DOWN) {
			Direction side = nearestEdge(face, local, false);
			return new Target(clicked.below(), -1, side.get3DDataValue(), LightsData.Piece.SINGLE, LightsBlockEntity.ATTACH_LOWER, null);
		}
		if (face == Direction.UP) {
			Direction side = nearestEdge(face, local, false);
			return new Target(clicked.relative(side), -1, side.getOpposite().get3DDataValue(), LightsData.Piece.SINGLE,
					LightsBlockEntity.ATTACH_UPPER, null);
		}
		if (nearestEdge(face, local, true) == Direction.UP) {
			return new Target(clicked.relative(face), -1, face.getOpposite().get3DDataValue(), LightsData.Piece.SINGLE,
					LightsBlockEntity.ATTACH_UPPER, null);
		}
		return new Target(clicked.below(), -1, face.get3DDataValue(), LightsData.Piece.SINGLE, LightsBlockEntity.ATTACH_LOWER, null);
	}

	/** The direction (in the plane of {@code face}) of the face's edge nearest the click; vertical edges only if asked. */
	static Direction nearestEdge(Direction face, Vec3 local, boolean verticalOnly) {
		Direction best = null;
		double bestD = Double.MAX_VALUE;
		for (Direction d : Direction.values()) {
			if (d.getAxis() == face.getAxis() || (verticalOnly && d.getAxis() != Direction.Axis.Y)) {
				continue;
			}
			double c = local.get(d.getAxis());
			double dist = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - c : c;
			if (dist < bestD) {
				bestD = dist;
				best = d;
			}
		}
		return best;
	}

	/**
	 * A light item used on lights, of any kind (kinds mix freely). The part clicked is the string edge or the hanging
	 * strip nearest the click.
	 * <ul>
	 * <li>String item on an edge: carry the run on along it (round the host block's corner when the block ends).</li>
	 * <li>Garland on lights, string lights on garland, or either on icing: put them on that same edge first.</li>
	 * <li>String item on a strip: carry a run on along the strip's top edge.</li>
	 * <li>Hanging item on an edge: hang a strip from that edge.</li>
	 * <li>Hanging item on a strip: in the top half of the strip's top cell, near a side with no strip, add a strip on
	 * that side of the cell (round the corner); anywhere else, hang the clicked strip one cell lower.</li>
	 * </ul>
	 */
	private static @Nullable Target onLights(Level level, @Nullable Player player, BlockPos clicked, LightsData d,
			LightKind kind, Vec3 local) {
		int edge = Edges.nearest(d.edgeMask() | d.trimMask() | d.icing().edgeMask(), local.x, local.y, local.z);
		double edgeDist = edge < 0 ? Double.MAX_VALUE : edgeDistance(edge, local);
		int strip = -1;
		double stripDist = Double.MAX_VALUE;
		for (int f = 2; f <= 5; f++) {
			double dist = faceDistance(f, local);
			if (d.hasDrape(f) && dist < stripDist) {
				strip = f;
				stripDist = dist;
			}
		}
		if (strip >= 0 && stripDist <= edgeDist) {
			if (!kind.hanging) {
				BlockPos top = stripTop(level, clicked, strip);
				int e = Edges.of(Edges.UP, strip);
				if (level.getBlockEntity(top) instanceof LightsBlockEntity o && !o.data().taken(e, kind.trim())) {
					return Target.edge(top, e); // garland over the top of a strip
				}
				int axis = Edges.axis(e);
				double along = axis == Edges.X ? local.x : local.z;
				return extendAlong(level, kind.trim(), top, e, Direction.from3DDataValue(Edges.face(axis, along >= 0.5)));
			}
			if (d.piece(strip).top() && local.y >= 0.5) {
				int side = nearestSide(local);
				if (!d.hasDrape(side)) {
					int attach = d.attach(strip);
					if (!LightsBlock.drapeHeld(level, clicked, side, attach)) {
						attach = 1 - attach;
						if (!LightsBlock.drapeHeld(level, clicked, side, attach)) {
							return null;
						}
					}
					return new Target(clicked, -1, side, LightsData.Piece.SINGLE, attach, null);
				}
				strip = side;
			}
			return extendDown(level, player, clicked, strip);
		}
		if (edge < 0) {
			return null;
		}
		if (kind.hanging) {
			return hangFromEdge(level, clicked, edge);
		}
		if (!d.taken(edge, kind.trim())) {
			return Target.edge(clicked, edge); // lights woven through garland, or garland over lights
		}
		int axis = Edges.axis(edge);
		double along = axis == Edges.X ? local.x : axis == Edges.Y ? local.y : local.z;
		return extendAlong(level, kind.trim(), clicked, edge, Direction.from3DDataValue(Edges.face(axis, along >= 0.5)));
	}

	/** How far a point in the cell is from an edge (across the edge's line). */
	private static double edgeDistance(int edge, Vec3 local) {
		double[] p = {local.x, local.y, local.z};
		double da = p[Edges.axisA(edge)] - Edges.coord(edge, Edges.axisA(edge));
		double db = p[Edges.axisB(edge)] - Edges.coord(edge, Edges.axisB(edge));
		return Math.sqrt(da * da + db * db);
	}

	/** How far a point in the cell is from one of its side faces. */
	private static double faceDistance(int face, Vec3 local) {
		double c = local.get(Direction.from3DDataValue(face).getAxis());
		return Edges.positive(face) ? 1 - c : c;
	}

	/** The side face (2..5) nearest a point in the cell. */
	private static int nearestSide(Vec3 local) {
		int best = 2;
		for (int f = 3; f <= 5; f++) {
			if (faceDistance(f, local) < faceDistance(best, local)) {
				best = f;
			}
		}
		return best;
	}

	/** The top cell of the hanging strip on {@code face} that {@code pos} is part of. */
	private static BlockPos stripTop(Level level, BlockPos pos, int face) {
		for (int i = 0; i < LightsBlock.MAX_DROP; i++) {
			if (!(level.getBlockEntity(pos) instanceof LightsBlockEntity be) || be.data().piece(face).top()
					|| !LightsBlock.sameDrape(level, pos.above(), face)) {
				break;
			}
			pos = pos.above();
		}
		return pos;
	}

	/**
	 * Hanging lights on a string-light edge: from a top edge, hang in the same cell down that side (held by the block
	 * above, or the block beside); from a bottom edge against a block beside, hang into the space below that block.
	 */
	private static @Nullable Target hangFromEdge(Level level, BlockPos pos, int edge) {
		if (Edges.axis(edge) == Edges.Y) {
			return null;
		}
		int fa = Edges.faceA(edge), fb = Edges.faceB(edge);
		int vertical = Edges.axisOfFace(fa) == Edges.Y ? fa : fb;
		int side = vertical == fa ? fb : fa;
		if (vertical == Edges.UP) {
			for (int attach : new int[] {LightsBlockEntity.ATTACH_LOWER, LightsBlockEntity.ATTACH_UPPER}) {
				if (LightsBlock.drapeHeld(level, pos, side, attach)) {
					return new Target(pos, -1, side, LightsData.Piece.SINGLE, attach, null);
				}
			}
			return null;
		}
		Direction s = Direction.from3DDataValue(side);
		if (!LightsBlock.isHost(level.getBlockState(pos.relative(s)))) {
			return null;
		}
		return new Target(pos.relative(s).below(), -1, s.getOpposite().get3DDataValue(), LightsData.Piece.SINGLE,
				LightsBlockEntity.ATTACH_LOWER, null);
	}

	/** One step of a string run: the cell, the edge in it, and the direction the run carries on in. */
	record Run(BlockPos pos, int edge, Direction dir) {}

	/**
	 * String lights on lights: from the run's cell, step to the next free place along the run (skipping places that
	 * already have lights), turning round the host block's corners where the block ends.
	 */
	private static @Nullable Target extendAlong(Level level, boolean trim, BlockPos from, int edge, Direction dir) {
		Run r = new Run(from, edge, dir);
		for (int i = 0; i < 64; i++) {
			r = step(level, r);
			if (r == null) {
				return null;
			}
			if (level.getBlockEntity(r.pos) instanceof LightsBlockEntity o && o.data().taken(r.edge, trim)) {
				continue;
			}
			return Target.edge(r.pos, r.edge);
		}
		return null;
	}

	/**
	 * The next place along a run. Straight on if the next cell carries the run already or a block holds the edge there.
	 * Otherwise the host block ends: follow its next edge round the corner, keeping to the same side of it (a run along
	 * a block's bottom or top keeps to the bottom or top; an upright run turns onto the top or bottom edge of the face
	 * it's on). Failing that, straight on into open air (held by the run), as before.
	 */
	static @Nullable Run step(Level level, Run r) {
		BlockPos n = r.pos.relative(r.dir);
		BlockState ns = level.getBlockState(n);
		if (level.getBlockEntity(n) instanceof LightsBlockEntity o && (o.data().taken(r.edge, false) || o.data().taken(r.edge, true))) {
			return new Run(n, r.edge, r.dir);
		}
		if (LightsBlock.isFree(ns) && hostHeld(level, n, r.edge)) {
			return new Run(n, r.edge, r.dir);
		}
		int fa = Edges.faceA(r.edge), fb = Edges.faceB(r.edge);
		// Prefer turning round a block beside (a wall) over one above or below.
		int[] order = Edges.axisOfFace(fa) == Edges.Y ? new int[] {fb, fa} : new int[] {fa, fb};
		for (int h : order) {
			Direction toHost = Direction.from3DDataValue(h);
			BlockPos host = r.pos.relative(toHost);
			if (!LightsBlock.isHost(level.getBlockState(host))) {
				continue;
			}
			int c = toHost.getOpposite().get3DDataValue(); // the host's face this cell is on
			int o = h == fa ? fb : fa; // the edge's other face (the host's too)
			int k, rep; // the host face kept round the corner, and the one replaced by the step direction
			if (Edges.axis(r.edge) == Edges.Y) {
				k = c;
				rep = o;
			} else {
				k = Edges.axisOfFace(c) == Edges.Y ? c : o;
				rep = k == c ? o : c;
			}
			int s = r.dir.get3DDataValue();
			BlockPos cell;
			int edge;
			if (c == k) {
				cell = r.pos;
				edge = Edges.of(h, s);
			} else {
				cell = host.relative(r.dir);
				edge = Edges.of(r.dir.getOpposite().get3DDataValue(), k);
			}
			if (LightsBlock.isFree(level.getBlockState(cell)) && hostHeld(level, cell, edge)) {
				return new Run(cell, edge, Direction.from3DDataValue(rep).getOpposite());
			}
		}
		return LightsBlock.isFree(ns) ? new Run(n, r.edge, r.dir) : null;
	}

	/** Is a block on either face beside this edge? */
	private static boolean hostHeld(Level level, BlockPos pos, int edge) {
		return LightsBlock.isHost(level.getBlockState(pos.relative(Direction.from3DDataValue(Edges.faceA(edge)))))
				|| LightsBlock.isHost(level.getBlockState(pos.relative(Direction.from3DDataValue(Edges.faceB(edge)))));
	}

	/** Hanging lights on a hanging strip: one more cell at the bottom, any kind (at most {@link LightsBlock#MAX_DROP}). */
	private static @Nullable Target extendDown(Level level, @Nullable Player player, BlockPos clicked, int face) {
		BlockPos bottom = clicked;
		int length = 1;
		for (BlockPos p = clicked.above(); length < LightsBlock.MAX_DROP * 2 && LightsBlock.sameDrape(level, p, face); p = p.above()) {
			length++;
		}
		while (length < LightsBlock.MAX_DROP * 2 && LightsBlock.sameDrape(level, bottom.below(), face)) {
			bottom = bottom.below();
			length++;
		}
		if (length >= LightsBlock.MAX_DROP) {
			if (player != null) player.sendOverlayMessage(Component.translatable("message.xmas.too_long"));
			return null;
		}
		return new Target(bottom.below(), -1, face, LightsData.Piece.BOTTOM, LightsBlockEntity.ATTACH_LOWER, bottom);
	}
}
