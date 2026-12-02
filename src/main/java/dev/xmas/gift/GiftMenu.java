// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The vanilla chest screen (1, 2 or 3 rows) over a present's items, so clients need nothing new. On the server its
 * present slots refuse what {@link Container#canPlaceItem} refuses: no presents or shulker boxes inside presents.
 */
public class GiftMenu extends ChestMenu {
	public GiftMenu(int rows, int id, Inventory inv, Container gift) {
		super(type(rows), id, inv, gift, rows);
		for (int i = 0; i < gift.getContainerSize(); i++) {
			Slot old = slots.get(i);
			Slot s = new Slot(gift, old.getContainerSlot(), old.x, old.y) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return container.canPlaceItem(getContainerSlot(), stack);
				}
			};
			s.index = old.index;
			slots.set(i, s);
		}
	}

	private static MenuType<ChestMenu> type(int rows) {
		return switch (rows) {
			case 1 -> MenuType.GENERIC_9x1;
			case 2 -> MenuType.GENERIC_9x2;
			default -> MenuType.GENERIC_9x3;
		};
	}
}
