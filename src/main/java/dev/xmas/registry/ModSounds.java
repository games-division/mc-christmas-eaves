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

	/** Frost Giants. They're the game's own ravager sounds, lower, with words of their own for the subtitles. */
	public static final SoundEvent GIANT_GRUNT = sound("giant.grunt"), GIANT_ROAR = sound("giant.roar"), GIANT_HURT = sound("giant.hurt"), GIANT_DEATH = sound("giant.death");

	/** What the animals of the frozen sea say: the game's own voices, pitched to suit. */
	public static final SoundEvent PENGUIN = sound("penguin.calls"), SEAL = sound("seal.calls"), SEA_LION = sound("sea_lion.barks"), WALRUS = sound("walrus.bellows");
	/** And what the big cats and the yeti do. */
	public static final SoundEvent LEOPARD_CALL = sound("snow_leopard.calls"), LEOPARD_GROWL = sound("snow_leopard.growls"), TIGER_GROWL = sound("snow_tiger.growls"), TIGER_ROAR = sound("snow_tiger.roars"),
			YETI_GROWL = sound("yeti.growls"), YETI_ROAR = sound("yeti.roars"), YETI_SNORE = sound("yeti.snores");
	/** Gingerbread men: dry biscuit, from the game's own sounds. */
	public static final SoundEvent GINGERBREAD_AMBIENT = sound("gingerbread_man.ambient"), GINGERBREAD_WAKE = sound("gingerbread_man.wake"),
			GINGERBREAD_HURT = sound("gingerbread_man.hurt"), GINGERBREAD_CRUMBLE = sound("gingerbread_man.crumble");
	/** The Freeze: ice and glass from the game itself. */
	public static final SoundEvent FREEZE_AMBIENT = sound("freeze.ambient"), FREEZE_GATHER = sound("freeze.gather"), FREEZE_SHOOT = sound("freeze.shoot"),
			FREEZE_HURT = sound("freeze.hurt"), FREEZE_DEATH = sound("freeze.death");

	private static SoundEvent sound(String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, Xmas.id(name), SoundEvent.createVariableRangeEvent(Xmas.id(name)));
	}

	public static void init() {}
}
