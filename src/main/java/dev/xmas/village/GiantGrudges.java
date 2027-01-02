// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.Xmas;
import dev.xmas.frostheim.Frostheim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Lets the giants ({@code dev.xmas.giant}) use what every village has: a place, a plan, and {@link Grudges} that last a day. */
public final class GiantGrudges {
	private GiantGrudges() {}

	/** What nobody minds you digging up: snow, earth and stone. */
	private static final TagKey<Block> NOBODYS = TagKey.create(Registries.BLOCK, Xmas.id("giants_dont_mind"));

	private static Village.@Nullable Site at(ServerLevel level, BlockPos pos) {
		return level.dimension() == Frostheim.LEVEL ? Hamlets.GIANTS.at(level, pos.getX() >> 4, pos.getZ() >> 4, 0) : null;
	}

	/** Is this block one the village was built with? What players have put there themselves is their own. */
	public static boolean theirs(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.is(NOBODYS)) return false;
		Village.Site site = at(level, pos);
		return site != null && VillageTile.planned(site.look(), site.toPlan(pos)).is(state.getBlock());
	}

	/** True if they weren't angry with this player already. {@code home} is anywhere in the village. */
	public static boolean wrong(ServerLevel level, @Nullable BlockPos home, ServerPlayer who) {
		Village.Site site = home == null ? null : at(level, home);
		return site != null && Townsfolk.grudges(level).wrong(Village.number(level, site), who.getUUID(), level.getGameTime());
	}

	public static boolean angry(ServerLevel level, BlockPos home, ServerPlayer who) {
		Village.Site site = at(level, home);
		return site != null && Townsfolk.grudges(level).angry(Village.number(level, site), who.getUUID(), level.getGameTime());
	}
}
