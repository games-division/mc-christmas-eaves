// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.treats;

import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What stands in a set-down mug's space (the mug itself, empty or full) or lies on a plate (up to four treats). */
public class TreatsBlockEntity extends BlockEntity {
	public static final int PLATE_SLOTS = 4;

	private final NonNullList<ItemStack> items = NonNullList.withSize(PLATE_SLOTS, ItemStack.EMPTY);
	/** Which way the front looks, in sixteenths of a turn: the yaw of whoever set it down. */
	private int turn;
	/** Santa has been: only crumbs are left on the plate. */
	private boolean crumbs;

	public TreatsBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TREATS, pos, state);
	}

	public NonNullList<ItemStack> items() {
		return items;
	}

	/** The mug set down here (empty for a plate). */
	public ItemStack mug() {
		return getBlockState().is(ModBlocks.SET_DOWN_MUG) ? items.getFirst() : ItemStack.EMPTY;
	}

	public int turn() {
		return turn;
	}

	public boolean crumbs() {
		return crumbs;
	}

	public void setMug(ItemStack mug, float yaw) {
		items.set(0, mug);
		turn = Mth.floor(yaw * 16 / 360 + 0.5F) & 15;
		changed();
	}

	/** Put one treat on the plate; false if it's full. */
	public boolean add(ItemStack treat) {
		for (int i = 0; i < PLATE_SLOTS; i++) {
			if (items.get(i).isEmpty()) {
				items.set(i, treat);
				crumbs = false;
				changed();
				return true;
			}
		}
		return false;
	}

	/** Take back the treat put down last; empty if there's none. */
	public ItemStack takeLast() {
		for (int i = PLATE_SLOTS - 1; i >= 0; i--) {
			ItemStack treat = items.get(i);
			if (!treat.isEmpty()) {
				items.set(i, ItemStack.EMPTY);
				changed();
				return treat;
			}
		}
		return ItemStack.EMPTY;
	}

	/** What Santa and his reindeer had. */
	public record Enjoyed(boolean drink, boolean food, boolean carrots) {
		public static final Enjoyed NOTHING = new Enjoyed(false, false, false);

		public Enjoyed and(Enjoyed o) {
			return new Enjoyed(drink || o.drink, food || o.food, carrots || o.carrots);
		}
	}

	/** Santa drinks the hot chocolate (the mug stays) and eats what's on the plate, leaving any bowl; the reindeer have the carrots. */
	public Enjoyed enjoy() {
		Enjoyed had = Enjoyed.NOTHING;
		if (getBlockState().is(ModBlocks.SET_DOWN_MUG)) {
			ItemStack empty = ModItems.emptyMug(items.getFirst());
			if (!empty.isEmpty()) {
				items.set(0, empty);
				had = new Enjoyed(true, false, false);
			}
		} else {
			for (int i = 0; i < PLATE_SLOTS; i++) {
				ItemStack treat = items.get(i);
				if (ModItems.goesOnPlate(treat)) { // not a bowl left from last time
					UseRemainder left = treat.get(DataComponents.USE_REMAINDER);
					items.set(i, left == null ? ItemStack.EMPTY : left.convertInto().create());
					boolean carrot = treat.is(Items.CARROT);
					had = had.and(new Enjoyed(false, !carrot, carrot));
					crumbs = true;
				}
			}
		}
		if (!had.equals(Enjoyed.NOTHING)) {
			changed();
		}
		return had;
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
		if (level != null) {
			Containers.dropContents(level, pos, items);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		ContainerHelper.saveAllItems(out, items);
		out.putInt("turn", turn);
		out.putBoolean("crumbs", crumbs);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		items.replaceAll(s -> ItemStack.EMPTY); // an update leaves out empty slots
		ContainerHelper.loadAllItems(in, items);
		turn = in.getIntOr("turn", 0) & 15;
		crumbs = in.getBooleanOr("crumbs", false);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
