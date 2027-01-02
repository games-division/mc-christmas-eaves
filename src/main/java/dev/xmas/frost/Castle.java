// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import dev.xmas.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.WorldGenLevel;

/**
 * Who holds a frozen castle (proposed): so many, each at their post from when the castle's made, and nobody to replace them.
 * Only the Freezes of the keep come back, from the spawner there.
 */
public final class Castle {
	private Castle() {}

	/** As in tools/build_castle.py: a winter piglin's rank, or a Freeze. */
	public static final int FREEZE = 3;
	/** How far they wander from where they're posted. */
	private static final int BEAT = 7;

	public static void post(WorldGenLevel level, BlockPos at, float yaw, int kind) {
		Monster one = kind == FREEZE ? ModEntities.FREEZE.create(level.getLevel(), EntitySpawnReason.STRUCTURE) : ModEntities.WINTER_PIGLIN.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (one == null) return;
		one.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
		one.setYHeadRot(yaw);
		one.setYBodyRot(yaw);
		if (one instanceof WinterPiglin piglin) piglin.enlist(kind);
		one.setPersistenceRequired();
		one.setHomeTo(at, BEAT);
		level.addFreshEntityWithPassengers(one);
	}
}
