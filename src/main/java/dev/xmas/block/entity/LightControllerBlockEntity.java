// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block.entity;

import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import dev.xmas.block.LightControllerBlock;
import dev.xmas.lights.Pattern;
import dev.xmas.lights.Strand;
import dev.xmas.registry.ModBlockEntities;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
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

/**
 * A light controller: the pattern its lights show, a seed for the random-looking patterns, and the light cells it
 * drives (found by {@link Strand#relink}). Clients only need the pattern and seed; the lights read them at render time.
 */
public class LightControllerBlockEntity extends BlockEntity {
	private Pattern pattern = Pattern.STEADY;
	private long seed;
	/** The linked light cells, in flood-fill order. */
	private final LongLinkedOpenHashSet members = new LongLinkedOpenHashSet();
	private static final com.mojang.serialization.Codec<java.util.List<Long>> MEMBERS_CODEC =
			com.mojang.serialization.Codec.LONG.listOf();

	public LightControllerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LIGHT_CONTROLLER, pos, state);
		seed = pos.asLong() * 0x9E3779B97F4A7C15L;
	}

	public Pattern pattern() {
		return pattern;
	}

	public long seed() {
		return seed;
	}

	public void cycle(int step) {
		pattern = pattern.cycle(step);
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** Some of its lights weren't loaded when it last switched: tell them again. */
	private boolean retry;

	/** Every tick: follow the town switch (redstone comes through neighbour updates). */
	public static void serverTick(Level level, BlockPos pos, BlockState state, LightControllerBlockEntity be) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		boolean on = state.getValue(LightControllerBlock.POWERED);
		boolean town = LightControllerBlock.townOn(server, pos);
		if (town ? !on : on && !level.hasNeighborSignal(pos)) {
			level.setBlock(pos, state.setValue(LightControllerBlock.POWERED, town), Block.UPDATE_CLIENTS);
			be.retry = !Strand.applyPower(server, pos, be, town);
		} else if (be.retry && level.getGameTime() % 40 == 0) {
			be.retry = !Strand.applyPower(server, pos, be, on);
		}
	}

	public LongLinkedOpenHashSet members() {
		return members;
	}

	public boolean hasMember(BlockPos pos) {
		return members.contains(pos.asLong());
	}

	public void setMembers(LongLinkedOpenHashSet m) {
		members.clear();
		members.addAll(m);
		setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putInt("pattern", pattern.ordinal());
		out.putLong("seed", seed);
		out.store("members", MEMBERS_CODEC, java.util.List.copyOf(members));
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		pattern = Pattern.byId(in.getIntOr("pattern", 0));
		seed = in.getLongOr("seed", seed);
		members.clear();
		in.read("members", MEMBERS_CODEC).ifPresent(members::addAll);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** Clients draw the pattern; they don't need the member list. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("pattern", pattern.ordinal());
		tag.putLong("seed", seed);
		return tag;
	}
}
