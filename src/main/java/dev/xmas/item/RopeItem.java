// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

/** Coloured rope (owner, 2027-01-01), to tie to a maypole as a ribbon. */
public class RopeItem extends Item {
	private final DyeColor colour;

	public RopeItem(DyeColor colour, Properties props) {
		super(props);
		this.colour = colour;
	}

	public DyeColor colour() {
		return colour;
	}
}
