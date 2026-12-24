// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jspecify.annotations.Nullable;

/** Stops to wave at a player or villager it can see nearby, once a minute each. */
final class GreetGoal extends Goal {
	private static final double RANGE = 8;

	private final SnowPerson snow;
	private @Nullable LivingEntity who;
	private int ticks;

	GreetGoal(SnowPerson snow) {
		this.snow = snow;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (snow.getTarget() != null || snow.getRandom().nextInt(reducedTickDelay(20)) != 0) {
			return false;
		}
		who = snow.level().getEntitiesOfClass(LivingEntity.class, snow.getBoundingBox().inflate(RANGE, 4, RANGE),
				e -> SnowPerson.isFriend(e) && !snow.hasGreeted(e) && snow.hasLineOfSight(e))
				.stream().min(Comparator.comparingDouble(snow::distanceToSqr)).orElse(null);
		return who != null;
	}

	@Override
	public boolean canContinueToUse() {
		return who != null && who.isAlive() && ticks > 0 && snow.getTarget() == null;
	}

	@Override
	public void start() {
		ticks = SnowPerson.WAVE_TICKS;
		snow.getNavigation().stop();
		snow.greet(who);
	}

	@Override
	public void stop() {
		who = null;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		ticks--;
		snow.getLookControl().setLookAt(who, 30, 30);
	}
}
