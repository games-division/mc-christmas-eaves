// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.reindeer.Nose;
import dev.xmas.reindeer.Reindeer;
import dev.xmas.registry.ModEntities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/** Santa's nine reindeer, in the stalls of the sleigh barn. Like the {@link Townsfolk}, they're there while a player is near and aren't saved. */
public final class Stable {
	private Stable() {}

	/** On the plan, as in tools/village_workshop.py: the first stall's left side and the one after; each is two wide, and they face south to the gates. */
	static final int FIRST = 62, APART = 3, BACK = -88, FRONT = -87;
	/** Their numbers for {@link Grudges}, well after the villagers'. */
	private static final int NUMBER = 60_000;

	/** What Rudolph last ate, and until when it shows. */
	private record Fed(Nose nose, long until) {}

	private static final Map<Integer, Reindeer> ABOUT = new HashMap<>();
	private static final Map<Integer, Fed> FED = new HashMap<>();

	static void clear() {
		ABOUT.clear();
		FED.clear();
	}

	/** Between the back and front blocks of the stall, in the middle. */
	private static Vec3 stall(Village.Site site, int number) {
		BlockPos a = site.onPlan(FIRST + APART * number + 1, 1, BACK), b = site.onPlan(FIRST + APART * number + 2, 1, FRONT);
		return Vec3.atBottomCenterOf(a).add(Vec3.atBottomCenterOf(b)).scale(0.5);
	}

	/** Every half second, from {@link Townsfolk}. {@code away}: they're out with the sleigh. */
	static void look(ServerLevel level, boolean away) {
		ABOUT.entrySet().removeIf(e -> {
			Reindeer one = e.getValue();
			if (one.isRemoved()) return true;
			boolean gone = !level.isPositionEntityTicking(one.blockPosition()) || !Townsfolk.anyone(level, one.blockPosition(), Townsfolk.FAR) || away && !Townsfolk.anyone(level, one.blockPosition(), 40);
			if (gone) one.discard();
			else if (one.rudolph()) one.setNose(nose(level, e.getKey() >> 16));
			return gone;
		});
		if (away) return;
		List<Village.Site> sites = Village.sites(level);
		for (int s = 0; s < sites.size(); s++) {
			for (int n = 0; n < Reindeer.SANTAS.size(); n++) {
				int key = s << 16 | NUMBER + n; // the same as Townsfolk.person, as Santa's villages are so few
				if (ABOUT.containsKey(key)) continue;
				Vec3 at = stall(sites.get(s), n);
				BlockPos pos = BlockPos.containing(at);
				if (!Townsfolk.anyone(level, pos, Townsfolk.NEAR) || !level.isPositionEntityTicking(pos) || Townsfolk.grudges(level).dead(key, level.getGameTime())) continue;
				Reindeer one = ModEntities.REINDEER.create(level, EntitySpawnReason.STRUCTURE);
				if (one == null) continue;
				one.settle(n, s, at, Mth.wrapDegrees(90F * sites.get(s).turns()));
				if (one.rudolph()) one.setNose(nose(level, s));
				if (level.addFreshEntity(one)) ABOUT.put(key, one);
			}
		}
	}

	private static Nose nose(ServerLevel level, int village) {
		Fed fed = FED.get(village);
		return fed == null || fed.until <= level.getGameTime() ? Nose.RED : fed.nose;
	}

	public static void fed(ServerLevel level, int village, Nose nose) {
		FED.put(village, new Fed(nose, level.getGameTime() + Nose.TICKS));
	}

	/** Hurting one is as bad as hurting an elf. */
	public static void wronged(ServerLevel level, int village, ServerPlayer player) {
		Townsfolk.wronged(level, village, player);
	}

	/** Back in its stall at dawn. */
	public static void died(ServerLevel level, int village, int number) {
		Townsfolk.grudges(level).died(village << 16 | NUMBER + number, level.getGameTime(), level.getDefaultClockTime());
	}
}
