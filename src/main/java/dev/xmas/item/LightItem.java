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
		return use(ctx.getLevel(), ctx.getPlayer(), ctx.getItemInHand(), kind, ctx.getClickedPos(), ctx.getClickedFace(),
				ctx.getClickLocation());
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
			t = kind.hanging ? extendDown(level, player, clicked, be, kind) : extendAlong(level, clicked, be, local);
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
			if (t.edge >= 0 ? d.edgeKind(t.edge) != 0 : d.hasDrape()) {
				return InteractionResult.FAIL; // already taken
			}
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!there.is(ModBlocks.LIGHTS)) {
			level.setBlock(t.pos, ModBlocks.LIGHTS.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
		}
		if (!(level.getBlockEntity(t.pos) instanceof LightsBlockEntity be)) {
			return InteractionResult.FAIL;
		}
		if (t.edge >= 0) {
			be.setEdge(t.edge, kind.id);
		} else {
			be.setDrape(t.face, kind.id, t.piece, t.attach);
		}
		if (t.above != null && level.getBlockEntity(t.above) instanceof LightsBlockEntity a) {
			a.setPiece(a.data().piece() == LightsData.Piece.SINGLE.ordinal() ? LightsData.Piece.TOP : LightsData.Piece.MIDDLE);
		}
		Strand.lightChanged(level, t.pos, null);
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

	/** String lights on lights: continue the clicked run into the next free space along its edge, toward the click. */
	private static @Nullable Target extendAlong(Level level, BlockPos clicked, LightsBlockEntity be, Vec3 local) {
		int edge = Edges.nearest(be.data().edgeMask(), local.x, local.y, local.z);
		if (edge < 0) {
			return null;
		}
		int axis = Edges.axis(edge);
		double along = axis == Edges.X ? local.x : axis == Edges.Y ? local.y : local.z;
		Direction step = Direction.from3DDataValue(Edges.face(axis, along >= 0.5));
		BlockPos p = clicked.relative(step);
		for (int i = 0; i < 64; i++) {
			if (level.getBlockEntity(p) instanceof LightsBlockEntity o && o.data().edgeKind(edge) != 0) {
				p = p.relative(step);
				continue;
			}
			return Target.edge(p, edge);
		}
		return null;
	}

	/** Hanging lights on a hanging strand: one more cell at the bottom (same kind; at most {@link LightsBlock#MAX_DROP}). */
	private static @Nullable Target extendDown(Level level, @Nullable Player player, BlockPos clicked, LightsBlockEntity be,
			LightKind kind) {
		LightsData d = be.data();
		if (!d.hasDrape()) {
			return null;
		}
		if (d.drapeKind() != kind.id) {
			if (player != null) player.sendOverlayMessage(Component.translatable("message.xmas.same_kind"));
			return null;
		}
		BlockPos bottom = clicked;
		int length = 1;
		for (BlockPos p = clicked.above(); length < LightsBlock.MAX_DROP * 2
				&& level.getBlockEntity(p) instanceof LightsBlockEntity o && same(o.data(), d); p = p.above()) {
			length++;
		}
		while (level.getBlockEntity(bottom.below()) instanceof LightsBlockEntity o && same(o.data(), d)) {
			bottom = bottom.below();
			length++;
		}
		if (length >= LightsBlock.MAX_DROP) {
			if (player != null) player.sendOverlayMessage(Component.translatable("message.xmas.too_long"));
			return null;
		}
		LightsBlockEntity b = (LightsBlockEntity) level.getBlockEntity(bottom);
		return new Target(bottom.below(), -1, d.drapeFace(), LightsData.Piece.BOTTOM, b == null ? 0 : b.attach(), bottom);
	}

	private static boolean same(LightsData a, LightsData b) {
		return a.hasDrape() && a.drapeFace() == b.drapeFace() && a.drapeKind() == b.drapeKind();
	}
}
