// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block.entity;

import dev.xmas.block.GiftBlock;
import dev.xmas.block.StockingBlock;
import dev.xmas.gift.GiftLabel;
import dev.xmas.gift.StockingTilt;
import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModItems;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A present or stocking: its items, wrapping colour and label.
 *
 * <p><b>Deliberately not a {@link Container}</b> (nor a {@code WorldlyContainer}, nor registered with Fabric's
 * {@code ItemStorage.SIDED}): hoppers, droppers, hopper minecarts, Sorting Pipes and anything else using vanilla
 * containers or Fabric Transfer find nothing here. The only way in is the {@link View} handed to a menu after
 * {@link GiftBlock} has checked the player may open it.
 *
 * <p>Clients get the colour and label (for the tint and "To/From"), never the items. Broken, it drops whole: the loot
 * table copies {@code minecraft:container}, {@code minecraft:dyed_color} and {@code xmas:gift_label} from here.
 */
public class GiftBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	private NonNullList<ItemStack> items;
	private int colour = -1;
	/** A stocking's turn on the wall, in {@link StockingTilt} steps. Not kept by the item. */
	private int tilt;
	/** A stocking with something in it looks full. Clients are told only that, never what's inside. */
	private boolean full;
	private @Nullable GiftLabel label;

	public GiftBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.GIFT, pos, state);
		items = NonNullList.withSize(slots(state), ItemStack.EMPTY);
	}

	private static int slots(BlockState state) {
		return state.getBlock() instanceof GiftBlock g ? g.slots() : 9;
	}

	public @Nullable GiftLabel label() {
		return label;
	}

	public void setLabel(@Nullable GiftLabel l) {
		label = l;
		synced();
	}

	/** The wrapping (or stocking) colour, or -1 for the default. */
	public int colour() {
		return colour;
	}

	/** What the chunk mesh needs: the colour (tint), and a stocking's tilt and whether it's full. */
	public record Look(int colour, int tilt, boolean full) {}

	public int tilt() {
		return tilt;
	}

	public void setTilt(int steps) {
		tilt = StockingTilt.clamp(steps);
		synced();
	}

	public boolean isEmpty() {
		return items.stream().allMatch(ItemStack::isEmpty);
	}

	/**
	 * Put a stack in (for Santa's gifts and stockings, later): what doesn't fit is returned. Bypasses the label on
	 * purpose; only server code calls it.
	 */
	public ItemStack insert(ItemStack stack) {
		ItemStack rest = stack.copy();
		for (int i = 0; i < items.size() && !rest.isEmpty(); i++) {
			ItemStack in = items.get(i);
			if (in.isEmpty()) {
				items.set(i, rest);
				rest = ItemStack.EMPTY;
			} else if (ItemStack.isSameItemSameComponents(in, rest)) {
				int move = Math.min(rest.getCount(), in.getMaxStackSize() - in.getCount());
				in.grow(move);
				rest.shrink(move);
			}
		}
		setChanged();
		return rest;
	}

	/** The menu's window onto the items. */
	public Container view() {
		return new View();
	}

	private boolean looksFull() {
		return getBlockState().getBlock() instanceof StockingBlock && !isEmpty();
	}

	/** Items went in or out: if a stocking became full or empty, tell the clients. */
	@Override
	public void setChanged() {
		super.setChanged();
		if (level != null && !level.isClientSide() && full != looksFull()) {
			synced();
		}
	}

	private void synced() {
		full = looksFull();
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public Object getRenderData() {
		return new Look(colour, tilt, full);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		ContainerHelper.saveAllItems(out, items, false);
		writeLook(out);
	}

	private void writeLook(ValueOutput out) {
		if (colour != -1) {
			out.putInt("color", colour);
		}
		if (tilt != 0) {
			out.putInt("tilt", tilt);
		}
		out.storeNullable("label", GiftLabel.CODEC, label);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		Object before = getRenderData();
		items = NonNullList.withSize(slots(getBlockState()), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(in, items);
		colour = in.getIntOr("color", -1);
		tilt = StockingTilt.clamp(in.getIntOr("tilt", 0));
		label = in.read("label", GiftLabel.CODEC).orElse(null);
		full = in.getBooleanOr("full", false) || looksFull(); // sent to clients; worked out from the items on the server
		if (level != null && level.isClientSide() && !before.equals(getRenderData())) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE); // re-mesh
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** How it looks and its label only: nobody's client learns what's inside. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		if (colour != -1) {
			tag.putInt("color", colour);
		}
		if (tilt != 0) {
			tag.putInt("tilt", tilt);
		}
		if (looksFull()) {
			tag.putBoolean("full", true);
		}
		tag.storeNullable("label", GiftLabel.CODEC, label);
		return tag;
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
		DyedItemColor dyed = components.get(DataComponents.DYED_COLOR);
		colour = dyed == null ? -1 : dyed.rgb();
		label = components.get(ModItems.GIFT_LABEL);
		full = looksFull();
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		if (!isEmpty()) {
			components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
		}
		if (colour != -1) {
			components.set(DataComponents.DYED_COLOR, new DyedItemColor(colour));
		}
		if (label != null) {
			components.set(ModItems.GIFT_LABEL, label);
		}
	}

	@Override
	public void removeComponentsFromTag(ValueOutput out) {
		super.removeComponentsFromTag(out);
		out.discard("Items");
		out.discard("color");
		out.discard("label");
		out.discard("tilt");
	}

	/** The items, as only an open menu sees them. Writes straight through; several viewers share it. */
	private final class View implements Container {
		@Override
		public int getContainerSize() {
			return items.size();
		}

		@Override
		public boolean isEmpty() {
			return GiftBlockEntity.this.isEmpty();
		}

		@Override
		public ItemStack getItem(int slot) {
			return items.get(slot);
		}

		@Override
		public ItemStack removeItem(int slot, int count) {
			ItemStack out = ContainerHelper.removeItem(items, slot, count);
			if (!out.isEmpty()) {
				setChanged();
			}
			return out;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			return ContainerHelper.takeItem(items, slot);
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			items.set(slot, stack);
			stack.limitSize(getMaxStackSize(stack));
			setChanged();
		}

		/** No presents (or shulker boxes) inside presents. */
		@Override
		public boolean canPlaceItem(int slot, ItemStack stack) {
			return stack.getItem().canFitInsideContainerItems();
		}

		@Override
		public void setChanged() {
			GiftBlockEntity.this.setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return level != null && level.getBlockEntity(worldPosition) == GiftBlockEntity.this
					&& Container.stillValidBlockEntity(GiftBlockEntity.this, player)
					&& getBlockState().getBlock() instanceof GiftBlock g && g.mayOpenNow(GiftBlockEntity.this, player);
		}

		@Override
		public void clearContent() {
			items.clear();
			GiftBlockEntity.this.setChanged();
		}
	}
}
