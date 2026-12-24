// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import dev.xmas.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A snowman still being built (in its lower block): the parts it has, and which way it faces. */
public class SnowmanBlockEntity extends BlockEntity {
	private int parts;
	/** Sixteenths of a turn. */
	private int turn;
	/** It's coming to life, so breaking its blocks mustn't drop anything. */
	private boolean waking;

	public SnowmanBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SNOWMAN, pos, state);
	}

	public int parts() {
		return parts;
	}

	public float yaw() {
		return turn * 22.5F;
	}

	public void face(float yaw) {
		turn = Mth.floor(yaw * 16 / 360 + 0.5F) & 15;
		changed();
	}

	public void setParts(int parts) {
		this.parts = parts & SnowPart.ALL;
		changed();
	}

	public void wake() {
		waking = true;
	}

	private void changed() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null && !level.isClientSide() && !waking) {
			Block.popResource(level, pos, new ItemStack(Items.SNOW_BLOCK, 2));
			for (SnowPart p : SnowPart.values()) {
				if ((parts & p.bit()) != 0) {
					Block.popResource(level, pos, new ItemStack(p.item()));
				}
			}
		}
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putInt("parts", parts);
		out.putInt("turn", turn);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		parts = in.getIntOr("parts", 0) & SnowPart.ALL;
		turn = in.getIntOr("turn", 0) & 15;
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
