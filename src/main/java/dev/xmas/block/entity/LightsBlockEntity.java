// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block.entity;

import dev.xmas.block.LightsBlock;
import dev.xmas.lights.Garlands;
import dev.xmas.lights.Icing;
import dev.xmas.lights.LightGeometry;
import dev.xmas.lights.LightsData;
import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * One cell of lights: which of its 12 edges carry string lights (and of which kind), an optional hanging piece, and
 * the controller it's linked to with the index of its first bulb along the strand. Only {@code lit} is a block state.
 */
public class LightsBlockEntity extends BlockEntity {
	/** How a hanging strip's top cell is held: from the lower edge of the block above, or the upper edge of the block beside. */
	public static final int ATTACH_LOWER = LightsData.ATTACH_LOWER, ATTACH_UPPER = LightsData.ATTACH_UPPER;

	private LightsData data = LightsData.EMPTY;
	private @Nullable BlockPos controller;
	private int firstBulb;
	/** Worked out from the data when first needed (server: bulb counts; client: the renderer). */
	private LightGeometry.@Nullable Layout layout;

	public LightsBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LIGHTS, pos, state);
	}

	/** Stays lit with no controller: the lights Santa's village comes with. */
	private boolean alwaysLit;

	public boolean alwaysLit() {
		return alwaysLit;
	}

	/** Turn everything in the cell, as when the village is put down facing another way. */
	public void turn(net.minecraft.world.level.block.Rotation rotation) {
		data = data.turned(f -> rotation.rotate(net.minecraft.core.Direction.from3DDataValue(f)).get3DDataValue());
		synced();
	}

	/** A copy to save with the village, turned: what's lit now stays lit there, as its controller may be anywhere. */
	public LightsBlockEntity forVillage(net.minecraft.world.level.block.Rotation rotation) {
		LightsBlockEntity copy = new LightsBlockEntity(worldPosition, getBlockState());
		copy.data = data;
		copy.alwaysLit = isLit();
		copy.turn(rotation);
		return copy;
	}

	public LightsData data() {
		return data;
	}

	public @Nullable BlockPos controller() {
		return controller;
	}

	public int firstBulb() {
		return firstBulb;
	}

	public LightGeometry.Layout layout() {
		LightGeometry.Layout l = layout;
		if (l == null) {
			l = LightGeometry.layout(data, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
			layout = l;
		}
		return l;
	}

	public void setEdge(int edge, int kind) {
		data = data.withEdge(edge, kind);
		synced();
	}

	public void setTrim(int edge, int kind) {
		data = data.withTrim(edge, kind);
		synced();
	}

	public void setIcing(int place, int colour) {
		data = data.withIcing(place, colour);
		synced();
	}

	/** Put a hanging strip piece on side {@code face} (each side face holds its own). */
	public void setDrape(int face, int kind, LightsData.Piece piece, int attach) {
		data = data.withDrape(face, kind, piece, attach);
		synced();
	}

	public void setPiece(int face, LightsData.Piece piece) {
		data = data.withPiece(face, piece);
		synced();
	}

	public void clearDrape(int face) {
		data = data.withoutDrape(face);
		synced();
	}

	/** Client: per side face, the y of its strip's top and bottom cells, walked now and then for the icicle drip. */
	private final int[] stripTop = new int[4], stripBottom = new int[4];
	private final LightsData[] stripBottomData = new LightsData[4];
	private long stripsAt = Long.MIN_VALUE;
	/** How often (ticks) the client re-walks a strip, so a strip lengthened or cut shows in the drip soon after. */
	private static final int STRIP_WALK_EVERY = 10;

	private void walkStrips(long now) {
		if (level == null || (stripsAt != Long.MIN_VALUE && now >= stripsAt && now - stripsAt < STRIP_WALK_EVERY)) {
			return;
		}
		stripsAt = now;
		for (int f = 2; f <= 5; f++) {
			int top = worldPosition.getY(), bottom = top;
			LightsData bd = data;
			if (data.hasDrape(f)) {
				BlockPos.MutableBlockPos p = worldPosition.mutable();
				LightsData cur = data;
				for (int i = 0; i < LightsBlock.MAX_DROP && !cur.piece(f).top(); i++) {
					p.move(0, 1, 0);
					if (!(level.getBlockEntity(p) instanceof LightsBlockEntity o) || !o.data.hasDrape(f)) {
						break;
					}
					cur = o.data;
					top = p.getY();
				}
				p.set(worldPosition);
				cur = data;
				for (int i = 0; i < LightsBlock.MAX_DROP && !cur.piece(f).end(); i++) {
					p.move(0, -1, 0);
					if (!(level.getBlockEntity(p) instanceof LightsBlockEntity o) || !o.data.hasDrape(f)) {
						break;
					}
					cur = o.data;
					bottom = p.getY();
				}
				bd = cur;
			}
			stripTop[f - 2] = top;
			stripBottom[f - 2] = bottom;
			stripBottomData[f - 2] = bd;
		}
	}

	/** Client: the y of the top cell of the strip on side {@code face} this cell is part of. */
	public int stripTop(int face, long now) {
		walkStrips(now);
		return stripTop[face - 2];
	}

	/** Client: the y of the bottom cell of the strip on side {@code face} this cell is part of. */
	public int stripBottom(int face, long now) {
		walkStrips(now);
		return stripBottom[face - 2];
	}

	/** Client: the data of the bottom cell of the strip on side {@code face} (for where its drops end). */
	public LightsData stripBottomData(int face, long now) {
		walkStrips(now);
		return stripBottomData[face - 2];
	}

	/** Link to a controller (or unlink with null). Returns whether anything changed. */
	public boolean link(@Nullable BlockPos controller, int firstBulb) {
		if (java.util.Objects.equals(this.controller, controller) && this.firstBulb == firstBulb) {
			return false;
		}
		this.controller = controller == null ? null : controller.immutable();
		this.firstBulb = firstBulb;
		synced();
		return true;
	}

	/** Save and send to clients (they draw the data). */
	private void synced() {
		layout = null;
		moving = null;
		stripsAt = Long.MIN_VALUE;
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** A light that's removed asks its controller to re-link what's left (next tick, so changes batch). */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null && !level.isClientSide() && controller != null
				&& level.getBlockState(controller).is(ModBlocks.LIGHT_CONTROLLER)) {
			level.scheduleTick(controller, ModBlocks.LIGHT_CONTROLLER, 1);
		}
	}

	@Override
	public Object getRenderData() {
		return steady() ? new LightsData.Steady(data) : data;
	}

	/** Always lit, and nothing to change them: the bulbs can be part of the chunk, so thousands of them cost nothing each frame. */
	private boolean steady() {
		return alwaysLit && controller == null && isLit();
	}

	private @Nullable List<LightGeometry.Bulb> moving;

	/** The bulbs that have to be drawn every frame: all of them, or only the dripping icicles if the rest are {@link #steady}. */
	public List<LightGeometry.Bulb> moving() {
		if (!steady()) return layout().bulbs();
		if (moving == null) moving = layout().bulbs().stream().filter(b -> b.drop() >= 0).toList();
		return moving;
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		write(out);
	}

	private void write(ValueOutput out) {
		out.putLong("edges", data.edgeKinds());
		out.putInt("drapes", data.drapes());
		if (data.hasTrim()) {
			out.putInt("garland_format", Garlands.FORMAT);
			out.putLong("garland_low", data.garlands().low());
			out.putLong("garland_high", data.garlands().high());
		}
		if (!data.icing().isEmpty()) {
			out.putLong("icing_low", data.icing().low());
			out.putLong("icing_high", data.icing().high());
		}
		if (controller != null) {
			out.putLong("controller", controller.asLong());
		}
		out.putInt("first_bulb", firstBulb);
		if (alwaysLit) {
			out.putBoolean("always_lit", true);
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		Object before = getRenderData();
		data = LightsData.read(in.getLongOr("edges", 0L), in.getInt("drapes").orElse(null), in.getIntOr("drape_face", -1),
				in.getIntOr("drape_kind", 0), in.getIntOr("piece", 0), in.getIntOr("attach", ATTACH_LOWER));
		Garlands garlands = in.getIntOr("garland_format", 1) < Garlands.FORMAT ? Garlands.fromFormat1(in.getLongOr("trims", 0L))
				: new Garlands(in.getLongOr("garland_low", 0L), in.getLongOr("garland_high", 0L));
		data = new LightsData(data.edgeKinds(), data.drapes(), garlands,
				new Icing(in.getLongOr("icing_low", 0L), in.getLongOr("icing_high", 0L)));
		controller = in.getLong("controller").map(BlockPos::of).orElse(null);
		firstBulb = in.getIntOr("first_bulb", 0);
		alwaysLit = in.getBooleanOr("always_lit", false);
		layout = null;
		moving = null;
		stripsAt = Long.MIN_VALUE;
		if (level != null && level.isClientSide() && !before.equals(getRenderData())) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE); // re-mesh now
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	public boolean isLit() {
		return getBlockState().hasProperty(LightsBlock.LIT) && getBlockState().getValue(LightsBlock.LIT);
	}
}
