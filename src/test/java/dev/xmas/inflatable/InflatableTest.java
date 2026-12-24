// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class InflatableTest {
	@Test
	void keepsOnlyWhatShows() {
		CompoundTag sheep = new CompoundTag();
		sheep.putInt("Color", 6);
		sheep.putInt("Age", -431);
		sheep.putFloat("Health", 8);
		sheep.putString("Owner", "someone");
		CompoundTag look = Inflatable.look(sheep);
		assertEquals(java.util.Set.of("Color", "Age"), look.keySet());
		assertEquals(-24000, look.getIntOr("Age", 0)); // all lambs alike, so they stack

		sheep.putInt("Age", 200);
		assertFalse(Inflatable.look(sheep).contains("Age"));
	}

	@Test
	void sizesGoRoundAndNothingElseChanges() {
		Inflatable first = Inflatable.of(Identifier.withDefaultNamespace("creeper")), i = first;
		for (int n = 0; n < 4; n++) {
			i = i.nextSize();
		}
		assertEquals(first, i);
		assertEquals(4, first.nextSize().blocks());
		assertEquals(0.5F, first.nextSize().nextSize().blocks());
	}

	@Test
	void savesAndLoads() {
		Inflatable santa = Inflatable.of(Inflatable.SANTA).nextSize().withGlow(false);
		var saved = Inflatable.CODEC.encodeStart(NbtOps.INSTANCE, santa).getOrThrow();
		assertEquals(santa, Inflatable.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
		assertFalse(santa.isMob());
	}
}
