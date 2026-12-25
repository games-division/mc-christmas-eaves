// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import org.jspecify.annotations.Nullable;
import dev.xmas.block.entity.GiftBlockEntity;
import dev.xmas.gift.GiftLabel;
import dev.xmas.gift.GiftMenu;
import dev.xmas.gift.GiftRules;
import dev.xmas.gift.Gifts;
import dev.xmas.gift.XmasDate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A present or a stocking: a block that holds items in a {@link GiftBlockEntity} (never a vanilla container), opened
 * through a chest-like screen, labelled with a renamed name tag, and dropped whole when broken. Who may do what is in
 * {@link GiftRules}.
 */
public abstract class GiftBlock extends Block implements EntityBlock {
	protected GiftBlock(Properties props) {
		super(props);
	}

	/** How many slots (a multiple of 9). */
	public abstract int slots();

	/** Labelled presents wait for Christmas, or the date on them; stockings don't. */
	public abstract boolean waitsForChristmas();

	/** The default colour (no {@code minecraft:dyed_color}). */
	public abstract int defaultColour();

	protected abstract SoundEvent openSound();

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new GiftBlockEntity(pos, state);
	}

	/** May this player open it right now (the menu checks this every tick too)? */
	public boolean mayOpenNow(GiftBlockEntity be, Player player) {
		GiftLabel l = be.label();
		return GiftRules.openRefusal(l, player.getUUID(), Gifts.name(player), XmasDate.today().toEpochDay())
				== GiftRules.Refusal.NONE;
	}

	/** Labelled in an anvil for someone who wasn't online: look up who they are now. */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.@Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof GiftBlockEntity be) {
			Gifts.resolve(server, pos, be);
		}
	}

	/** A renamed name tag labels it; anything else in hand opens it as if the hand were empty. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(Items.NAME_TAG)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!(level.getBlockEntity(pos) instanceof GiftBlockEntity be)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		return Gifts.label((ServerLevel) level, pos, be, this, player, stack) ? InteractionResult.SUCCESS_SERVER
				: InteractionResult.FAIL;
	}

	/** Right-click: open (if allowed). Sneak + right-click with empty hands: take the label off (if allowed). */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof GiftBlockEntity be)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && be.label() != null) {
			Gifts.unlabel((ServerLevel) level, pos, be, this, player);
			return InteractionResult.SUCCESS_SERVER;
		}
		GiftLabel l = be.label();
		GiftRules.Refusal no = GiftRules.openRefusal(l, player.getUUID(), Gifts.name(player), XmasDate.today().toEpochDay());
		if (no != GiftRules.Refusal.NONE) {
			player.sendOverlayMessage(Gifts.refusalMessage(this, l, no));
			return InteractionResult.SUCCESS_SERVER;
		}
		if (l != null && !l.opened()) {
			be.setLabel(Gifts.recipientSeen(l, player).asOpened()); // first opening: it's theirs now
			Gifts.unwrapped((ServerLevel) level, pos, player);
		}
		int rows = slots() / 9;
		player.openMenu(new SimpleMenuProvider((id, inv, p) -> new GiftMenu(rows, id, inv, be.view()), getName()));
		level.playSound(null, pos, openSound(), SoundSource.BLOCKS, 0.6f, 1.0f);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Players who may not break it make no progress at all (creative breaking is stopped in {@link Gifts}). */
	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof GiftBlockEntity be && !Gifts.mayBreak(be, player)) {
			return 0f;
		}
		return super.getDestroyProgress(state, player, level, pos);
	}

	/** Creative players get no loot, so (like a shulker box) a filled or labelled one drops itself here. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.preventsBlockDrops() && level.getBlockEntity(pos) instanceof GiftBlockEntity be
				&& (!be.isEmpty() || be.label() != null || be.colour() != -1)) {
			ItemStack drop = new ItemStack(this);
			drop.applyComponents(be.collectComponents());
			ItemEntity e = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
			e.setDefaultPickUpDelay();
			level.addFreshEntity(e);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	public Component typeName() {
		return getName();
	}
}
