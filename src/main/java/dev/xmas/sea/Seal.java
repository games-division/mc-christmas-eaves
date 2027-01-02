// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sea;

import dev.xmas.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A seal: lies about on the ice, and slips into the sea if you walk up. Creep, or bring fish, and it stays. */
public class Seal extends SeaAnimal {
	private static final double WALKS = 0.16, SHY = 7;

	public Seal(EntityType<? extends Seal> type, Level level) {
		super(type, level, 0.28, WALKS);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(12, WALKS);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(1, new Across(1.7, true) {
			@Override
			public boolean canUse() {
				return shied() && super.canUse();
			}

			@Override
			protected int nextStartTick(PathfinderMob mob) {
				return reducedTickDelay(20);
			}
		});
		goalSelector.addGoal(1, new PanicGoal(this, 1.5));
	}

	private boolean shied() {
		return level().getNearestPlayer(getX(), getY(), getZ(), SHY, who -> who instanceof Player p && !p.isSpectator() && !p.isCreative() && !p.isShiftKeyDown()
				&& !isFood(p.getMainHandItem()) && !isFood(p.getOffhandItem())) != null;
	}

	@Override
	protected SoundEvent says() {
		return ModSounds.SEAL;
	}
}
