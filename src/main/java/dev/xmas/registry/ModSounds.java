// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** The mod's sounds (made by tools/build_sounds.py). */
public final class ModSounds {
	private ModSounds() {}

	public static final SoundEvent SLEIGH_BELLS = Registry.register(BuiltInRegistries.SOUND_EVENT, Xmas.id("santa.sleigh_bells"),
			SoundEvent.createVariableRangeEvent(Xmas.id("santa.sleigh_bells")));

	public static void init() {}
}
