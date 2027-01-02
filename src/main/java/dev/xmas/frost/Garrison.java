// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import net.minecraft.world.entity.LivingEntity;

/** Those who hold the frozen castles: none of them fights another, whoever's shot went astray. */
public interface Garrison {
	static boolean friends(LivingEntity a, net.minecraft.world.entity.Entity b) {
		return a instanceof Garrison && b instanceof Garrison;
	}
}
