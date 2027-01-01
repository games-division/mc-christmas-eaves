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
import org.jspecify.annotations.Nullable;

/** The names on Santa's Naughty and Nice Lists (owner, 2027-01-01), each village's own, and when the elves last gave somebody something. A name is on one list or neither, and comes off by itself. */
final class NaughtyNice extends SavedData {
	/** Proposed: how long a name stays on each list. */
	static final int NAUGHTY_FOR = 3 * Townsfolk.DAY, NICE_FOR = 7 * Townsfolk.DAY;
	/** Proposed: how long until the elves have something for the same person again. */
	static final int GIFT_EVERY = Townsfolk.DAY / 2;
	/** No more names than this on a list. */
	static final int MOST = 50;

	record Name(int village, String name, boolean nice, long until) {
		static final Codec<Name> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("village").forGetter(Name::village), Codec.STRING.fieldOf("name").forGetter(Name::name),
				Codec.BOOL.fieldOf("nice").forGetter(Name::nice), Codec.LONG.fieldOf("until").forGetter(Name::until)).apply(i, Name::new));
	}

	record Given(UUID who, long at) {
		static final Codec<Given> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("who").forGetter(Given::who), Codec.LONG.fieldOf("at").forGetter(Given::at)).apply(i, Given::new));
	}

	static final Codec<NaughtyNice> CODEC = RecordCodecBuilder.create(i -> i.group(Name.CODEC.listOf().fieldOf("names").forGetter(l -> l.names),
			Given.CODEC.listOf().fieldOf("given").forGetter(l -> l.given)).apply(i, NaughtyNice::new));
	static final SavedDataType<NaughtyNice> TYPE = new SavedDataType<>(Xmas.id("naughty_nice"), NaughtyNice::new, CODEC, null);

	private final List<Name> names;
	private final List<Given> given;

	NaughtyNice() {
		this(List.of(), List.of());
	}

	private NaughtyNice(List<Name> names, List<Given> given) {
		this.names = new ArrayList<>(names);
		this.given = new ArrayList<>(given);
	}

	private @Nullable Name find(int village, String name, long now) {
		for (Name n : names) if (n.village == village && n.until > now && n.name.equalsIgnoreCase(name)) return n;
		return null;
	}

	boolean naughty(int village, String name, long now) {
		Name n = find(village, name, now);
		return n != null && !n.nice;
	}

	boolean nice(int village, String name, long now) {
		Name n = find(village, name, now);
		return n != null && n.nice;
	}

	/** Everyone on this village's lists, the newest first. */
	List<Name> all(int village, long now) {
		return names.stream().filter(n -> n.village == village && n.until > now).toList().reversed();
	}

	/** Writes a name down, crossing it off the other list. False if there's no room. */
	boolean write(int village, String name, boolean nice, long now) {
		names.removeIf(n -> n.until <= now);
		if (names.stream().filter(n -> n.village == village && n.nice == nice && !n.name.equalsIgnoreCase(name)).count() >= MOST) return false;
		cross(village, name);
		names.add(new Name(village, name, nice, now + (nice ? NICE_FOR : NAUGHTY_FOR)));
		setDirty();
		return true;
	}

	boolean cross(int village, String name) {
		boolean was = names.removeIf(n -> n.village == village && n.name.equalsIgnoreCase(name));
		if (was) setDirty();
		return was;
	}

	boolean owed(UUID who, long now) {
		for (Given g : given) if (g.who.equals(who) && now - g.at < GIFT_EVERY) return false;
		return true;
	}

	void gave(UUID who, long now) {
		given.removeIf(g -> g.who.equals(who) || now - g.at >= GIFT_EVERY);
		given.add(new Given(who, now));
		setDirty();
	}
}
