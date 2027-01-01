// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.maypole;

import com.mojang.serialization.Codec;
import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModItems;
import dev.xmas.village.Dance;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** The ribbons on a maypole, in the order they were tied: each dancer takes one. Kept by its top block. */
public class MaypoleBlockEntity extends BlockEntity {
	private static final Codec<List<DyeColor>> CODEC = DyeColor.CODEC.listOf(0, Dance.DANCERS);

	private List<DyeColor> ribbons = List.of();

	public MaypoleBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MAYPOLE, pos, state);
	}

	public List<DyeColor> ribbons() {
		return ribbons;
	}

	/** Returns the one it takes the place of, if there was no room. */
	@Nullable DyeColor tie(DyeColor colour) {
		List<DyeColor> now = new java.util.ArrayList<>(ribbons);
		DyeColor old = now.size() < Dance.DANCERS ? null : now.removeFirst();
		now.add(colour);
		set(now);
		return old;
	}

	@Nullable DyeColor untie() {
		if (ribbons.isEmpty()) return null;
		DyeColor last = ribbons.getLast();
		set(ribbons.subList(0, ribbons.size() - 1));
		return last;
	}

	void moveTo(MaypoleBlockEntity other) {
		other.set(ribbons);
		set(List.of());
	}

	private void set(List<DyeColor> now) {
		ribbons = List.copyOf(now);
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null) for (DyeColor c : ribbons) Block.popResource(level, pos, new ItemStack(ModItems.ROPES.get(c)));
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.store("ribbons", CODEC, ribbons);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		ribbons = in.read("ribbons", CODEC).orElse(List.of());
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
