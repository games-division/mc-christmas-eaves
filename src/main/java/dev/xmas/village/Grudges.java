// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** What a village holds against anyone, and which of its people have been killed. Kept with the world, by game time, which nobody can turn back. */
final class Grudges extends SavedData {
	/** A village stays angry this long after the last blow: a day. */
	static final int HELD = Townsfolk.DAY;

	/** {@code village} is which of the world's villages it is. */
	record Grudge(int village, UUID who, long until) {
		static final Codec<Grudge> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("village").forGetter(Grudge::village),
				UUIDUtil.CODEC.fieldOf("who").forGetter(Grudge::who), Codec.LONG.fieldOf("until").forGetter(Grudge::until)).apply(i, Grudge::new));
	}

	/** {@code person} is the village and their number in it, as in Townsfolk. */
	record Death(long person, long until) {
		static final Codec<Death> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("person").forGetter(Death::person),
				Codec.LONG.fieldOf("until").forGetter(Death::until)).apply(i, Death::new));
	}

	static final Codec<Grudges> CODEC = RecordCodecBuilder.create(i -> i.group(Grudge.CODEC.listOf().fieldOf("grudges").forGetter(g -> g.grudges),
			Death.CODEC.listOf().fieldOf("deaths").forGetter(g -> g.deaths)).apply(i, Grudges::new));
	static final SavedDataType<Grudges> TYPE = new SavedDataType<>(Xmas.id("village_grudges"), Grudges::new, CODEC, null);

	private final List<Grudge> grudges;
	private final List<Death> deaths;

	Grudges() {
		this(List.of(), List.of());
	}

	private Grudges(List<Grudge> grudges, List<Death> deaths) {
		this.grudges = new ArrayList<>(grudges);
		this.deaths = new ArrayList<>(deaths);
	}

	/** True if this village wasn't already angry with them. */
	boolean wrong(int village, UUID who, long now) {
		boolean fresh = !angry(village, who, now);
		grudges.removeIf(g -> g.until <= now || g.village == village && g.who.equals(who));
		grudges.add(new Grudge(village, who, now + HELD));
		setDirty();
		return fresh;
	}

	boolean angry(int village, UUID who, long now) {
		for (Grudge g : grudges) if (g.village == village && g.until > now && g.who.equals(who)) return true;
		return false;
	}

	/** They've paid for it. */
	void forgive(UUID who) {
		if (grudges.removeIf(g -> g.who.equals(who))) setDirty();
	}

	/** They're back at the next dawn. */
	void died(long person, long now, long timeOfDay) {
		deaths.removeIf(d -> d.until <= now);
		deaths.add(new Death(person, now + untilDawn(timeOfDay)));
		setDirty();
	}

	boolean dead(long person, long now) {
		for (Death d : deaths) if (d.person == person && d.until > now) return true;
		return false;
	}

	static long untilDawn(long timeOfDay) {
		return Townsfolk.DAY - Math.floorMod(timeOfDay, Townsfolk.DAY);
	}
}
