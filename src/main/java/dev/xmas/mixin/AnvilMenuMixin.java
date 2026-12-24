// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.gift.Gifts;
import dev.xmas.item.GiftItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A present or stocking and a name tag in an anvil: the gift comes out labelled, for one tag and one level. */
@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu {
	@Shadow
	private int repairItemCountCost;
	@Shadow
	private @Nullable String itemName;
	@Shadow
	@Final
	private DataSlot cost;
	@Shadow
	private boolean onlyRenaming;

	private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
		super(type, id, inventory, access, slots);
	}

	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void xmas$labelGift(CallbackInfo ci) {
		ItemStack gift = inputSlots.getItem(AnvilMenu.INPUT_SLOT), tag = inputSlots.getItem(AnvilMenu.ADDITIONAL_SLOT);
		if (!(gift.getItem() instanceof GiftItem) || !tag.is(Items.NAME_TAG)) {
			return;
		}
		ItemStack labelled = Gifts.labelled(player, gift, tag, itemName);
		onlyRenaming = false;
		repairItemCountCost = labelled.isEmpty() ? 0 : 1;
		cost.set(labelled.isEmpty() ? 0 : 1);
		resultSlots.setItem(0, labelled);
		broadcastChanges();
		ci.cancel();
	}
}
