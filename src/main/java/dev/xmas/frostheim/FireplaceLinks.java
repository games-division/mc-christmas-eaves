// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Which fireplace leads to which, by the corner of each hearth. They go in pairs: at 16 blocks to one, going by position
 * alone (as Nether portals do) would bring you out at a neighbour's.
 */
public final class FireplaceLinks extends SavedData {
	private record Pair(GlobalPos a, GlobalPos b) {
		static final Codec<Pair> CODEC = RecordCodecBuilder.create(i -> i.group(
				GlobalPos.CODEC.fieldOf("a").forGetter(Pair::a), GlobalPos.CODEC.fieldOf("b").forGetter(Pair::b)).apply(i, Pair::new));
	}

	static final Codec<FireplaceLinks> CODEC = Pair.CODEC.listOf().fieldOf("fireplaces").codec().xmap(FireplaceLinks::new, FireplaceLinks::pairs);
	public static final SavedDataType<FireplaceLinks> TYPE = new SavedDataType<>(Xmas.id("fireplaces"), FireplaceLinks::new, CODEC, null);

	private final Map<GlobalPos, GlobalPos> partners = new HashMap<>();

	public FireplaceLinks() {}

	private FireplaceLinks(List<Pair> pairs) {
		pairs.forEach(p -> {
			partners.put(p.a(), p.b());
			partners.put(p.b(), p.a());
		});
	}

	private List<Pair> pairs() {
		return partners.entrySet().stream().filter(e -> e.getKey().dimension() != Frostheim.LEVEL).map(e -> new Pair(e.getKey(), e.getValue())).toList();
	}

	public static FireplaceLinks get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** The other end of this one, or null. It may have been knocked down since. */
	public GlobalPos partner(GlobalPos hearth) {
		return partners.get(hearth);
	}

	/** Pair these two, letting go of whatever either was paired with. */
	public void link(GlobalPos a, GlobalPos b) {
		for (GlobalPos end : List.of(a, b)) {
			GlobalPos old = partners.remove(end);
			if (old != null) partners.remove(old);
		}
		partners.put(a, b);
		partners.put(b, a);
		setDirty();
	}
}
