// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block.entity;

import dev.xmas.registry.ModBlockEntities;
import dev.xmas.lights.Garlands;
import dev.xmas.lights.LightKind;
import dev.xmas.registry.ModItems;
import dev.xmas.tree.ChristmasTree;
import dev.xmas.tree.FirTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The small Christmas tree's base (its lowest block): the chopped tree it was made from. The fir it draws and its
 * hooks come from {@link FirTree#design}. Carries the tree as the item's component, so breaking it gives the same tree.
 */
public class ChristmasTreeBlockEntity extends BlockEntity {
	private @Nullable ChristmasTree tree;
	/** Garland and tinsel wound round it: any two kinds, filled from the front ({@link LightKind#NONE} = none). */
	private final LightKind[] trims = {LightKind.NONE, LightKind.NONE};

	public ChristmasTreeBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CHRISTMAS_TREE, pos, state);
	}

	public @Nullable ChristmasTree tree() {
		return tree;
	}

	public void setTree(ChristmasTree tree) {
		this.tree = tree;
		setChanged();
	}

	/** What's in place 0 or 1 of the two things that can be wound round the tree. */
	public LightKind trim(int place) {
		return trims[place];
	}

	public boolean canWind(LightKind kind) {
		return trims[0] != kind && trims[1] != kind;
	}

	/** Wind garland or tinsel round the tree. With two on already, the older one comes off and is returned. */
	public ItemStack wind(LightKind kind) {
		if (trims[1] == LightKind.NONE) {
			trims[trims[0] == LightKind.NONE ? 0 : 1] = kind;
			trimsChanged();
			return ItemStack.EMPTY;
		}
		LightKind old = trims[0];
		trims[0] = trims[1];
		trims[1] = kind;
		trimsChanged();
		return new ItemStack(ModItems.lightItem(old));
	}

	/** Take the last one wound off (empty if there's none). */
	public ItemStack unwind() {
		int last = trims[1] != LightKind.NONE ? 1 : 0;
		LightKind old = trims[last];
		if (old == LightKind.NONE) {
			return ItemStack.EMPTY;
		}
		trims[last] = LightKind.NONE;
		trimsChanged();
		return new ItemStack(ModItems.lightItem(old));
	}

	private void trimsChanged() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
		}
	}

	/** The tree came down: its garland and tinsel drop. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null && !level.isClientSide()) {
			for (LightKind kind : trims) {
				if (kind != LightKind.NONE) {
					net.minecraft.world.level.block.Block.popResource(level, pos, new ItemStack(ModItems.lightItem(kind)));
				}
			}
		}
	}

	/** The fir this tree draws as, or null before its data has arrived. */
	public FirTree.@Nullable Design design() {
		return tree == null ? null : FirTree.design(tree.seed());
	}

	/** Hook {@code i} in world coordinates, or null if there's no such hook. */
	public @Nullable Vec3 hookPoint(int i) {
		FirTree.Design d = design();
		if (d != null && i == FirTree.TOP) {
			return Vec3.atBottomCenterOf(worldPosition).add(0, FirTree.STAR_Y, 0);
		}
		if (d == null || i < 0 || i >= d.hooks()) {
			return null;
		}
		return d.hook(i).add(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.storeNullable("tree", ChristmasTree.CODEC, tree);
		if (trims[0] != LightKind.NONE) {
			out.putInt("garland_format", Garlands.FORMAT);
			out.putInt("garlands", Garlands.pair(trims[0], trims[1]));
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		tree = in.read("tree", ChristmasTree.CODEC).orElse(null);
		int format = in.getIntOr("garland_format", 1), saved = in.getIntOr(format < Garlands.FORMAT ? "trims" : "garlands", 0);
		trims[0] = Garlands.ofPair(saved, 0, format);
		trims[1] = Garlands.ofPair(saved, 1, format);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		ChristmasTree t = components.get(ModItems.CHRISTMAS_TREE_DATA);
		if (t != null) {
			tree = t;
		}
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		if (tree != null) {
			components.set(ModItems.CHRISTMAS_TREE_DATA, tree);
		}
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
