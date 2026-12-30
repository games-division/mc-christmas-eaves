// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sugar;

import dev.xmas.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Keeps a sugar block's pattern. It's drawn as part of the world, so any number of them costs nothing extra to show. */
public class SugarBlockEntity extends BlockEntity {
	private SugarPattern pattern = SugarPattern.ALL_PLAIN;

	public SugarBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SUGAR, pos, state);
	}

	public SugarPattern pattern() {
		return pattern;
	}

	@Override
	public Object getRenderData() {
		return pattern;
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.store("pattern", SugarPattern.CODEC, pattern);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		SugarPattern before = pattern;
		pattern = in.read("pattern", SugarPattern.CODEC).orElse(SugarPattern.ALL_PLAIN);
		if (level != null && level.isClientSide() && !before.equals(pattern)) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE); // draw it again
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

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		pattern = components.getOrDefault(SugarPattern.TYPE, SugarPattern.ALL_PLAIN);
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		components.set(SugarPattern.TYPE, pattern);
	}

	@Override
	public void removeComponentsFromTag(ValueOutput out) {
		super.removeComponentsFromTag(out);
		out.discard("pattern");
	}
}
