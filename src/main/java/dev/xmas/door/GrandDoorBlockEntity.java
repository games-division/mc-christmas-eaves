// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.door;

import dev.xmas.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Which block of a grand door this is, which edge the hinge is on, and whether it's open. The foot of the hinge draws the whole leaf. */
public class GrandDoorBlockEntity extends BlockEntity {
	/** Ticks to swing. */
	public static final int SWING = 30;

	private int out, up;
	private boolean right, open, joined, powered;
	/** On the client: when it started to swing (game time). */
	private long moved = Long.MIN_VALUE / 2;
	private boolean known;

	public GrandDoorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.GRAND_DOOR, pos, state);
	}

	void set(int out, int up, boolean right, boolean open, boolean joined) {
		this.out = out;
		this.up = up;
		this.right = right;
		this.open = open;
		this.joined = joined;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
	}

	/** Blocks from the hinge column. */
	public int out() {
		return out;
	}

	/** Blocks from the bottom. */
	public int up() {
		return up;
	}

	/** Shut, does it run to the right of its hinge, for someone it swings away from? */
	public boolean right() {
		return right;
	}

	public boolean open() {
		return open;
	}

	/** Does it meet another leaf in the middle of the block between them? */
	public boolean joined() {
		return joined;
	}

	/** Had it power when that last changed? Only kept at the foot of the hinge, for doors a hand can move. */
	boolean powered() {
		return powered;
	}

	void power(boolean on) {
		powered = on;
		setChanged();
	}

	/** How far open it looks: 0 shut, 1 open. */
	public float swing(float partialTick) {
		float t = level == null ? 1 : Math.clamp((level.getGameTime() - moved + partialTick) / SWING, 0F, 1F);
		t = t * t * (3 - 2 * t);
		return open ? t : 1 - t;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null && state.getBlock() instanceof GrandDoorBlock door) door.gone(level, pos, state, this);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putInt("out", this.out);
		out.putInt("up", up);
		out.putBoolean("right", right);
		out.putBoolean("open", open);
		if (joined) out.putBoolean("joined", true);
		if (powered) out.putBoolean("powered", true);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		out = in.getIntOr("out", 0);
		up = in.getIntOr("up", 0);
		right = in.getBooleanOr("right", false);
		joined = in.getBooleanOr("joined", false);
		powered = in.getBooleanOr("powered", false);
		boolean now = in.getBooleanOr("open", false);
		if (known && now != open && level != null) moved = level.getGameTime();
		known = true;
		open = now;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}
}
