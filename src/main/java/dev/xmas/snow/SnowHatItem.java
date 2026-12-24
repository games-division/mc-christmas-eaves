// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import net.minecraft.world.item.Item;

/** The hat that brings a finished snowman to life. A hat renamed on an anvil names the snowman too. */
public class SnowHatItem extends Item {
	public final SnowPerson.Hat hat;

	public SnowHatItem(SnowPerson.Hat hat, Properties props) {
		super(props);
		this.hat = hat;
	}
}
