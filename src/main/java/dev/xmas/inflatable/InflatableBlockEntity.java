// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** An inflatable's shape, and which way it faces. */
public class InflatableBlockEntity extends BlockEntity {
	static final int WOBBLE = 1;

	private @Nullable Inflatable shape;
	/** Sixteenths of a turn. */
	private int turn;
	/** On the client: when it was last knocked (game time). */
	private long knocked = Long.MIN_VALUE / 2;

	public InflatableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.INFLATABLE, pos, state);
	}

	public @Nullable Inflatable shape() {
		return shape;
	}

	public float yaw() {
		return turn * 22.5F;
	}

	/** Ticks since it was last knocked. */
	public float sinceKnock(float partialTick) {
		return level == null ? 1000 : Math.min(1000, level.getGameTime() - knocked + partialTick);
	}

	void setShape(Inflatable shape) {
		this.shape = shape;
		changed();
	}

	void face(float yaw) {
		turn = Mth.floor(yaw * 16 / 360 + 0.5F) & 15;
		changed();
	}

	ItemStack asItem() {
		ItemStack stack = new ItemStack(ModBlocks.INFLATABLE_ITEM);
		if (shape != null) {
			stack.set(ModItems.INFLATABLE_SHAPE, shape);
		}
		return stack;
	}

	private void changed() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public boolean triggerEvent(int id, int data) {
		if (id == WOBBLE && level != null) {
			knocked = level.getGameTime();
			return true;
		}
		return super.triggerEvent(id, data);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter in) {
		super.applyImplicitComponents(in);
		shape = in.get(ModItems.INFLATABLE_SHAPE);
	}

	/** So the loot table can copy it onto the item. */
	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder out) {
		super.collectImplicitComponents(out);
		out.set(ModItems.INFLATABLE_SHAPE, shape);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.storeNullable("inflatable", Inflatable.CODEC, shape);
		out.putInt("turn", turn);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		shape = in.read("inflatable", Inflatable.CODEC).orElse(null);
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
