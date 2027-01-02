// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sea;

import dev.xmas.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A sea lion: playful. Get in the water and it comes to swim rings round you, and you swim the faster for it, as with a dolphin. */
public class SeaLion extends SeaAnimal {
	private static final double WALKS = 0.2, PLAYS = 16;

	public SeaLion(EntityType<? extends SeaLion> type, Level level) {
		super(type, level, 0.36, WALKS);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(16, WALKS);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(1, new PanicGoal(this, 1.4));
		goalSelector.addGoal(4, new Play());
	}

	private final class Play extends Goal {
		private @Nullable Player with;
		private int bored;

		Play() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (bored > 0) {
				bored--;
				return false;
			}
			with = level().getNearestPlayer(getX(), getY(), getZ(), PLAYS, who -> who instanceof Player p && !p.isSpectator() && p.isInWater());
			return with != null;
		}

		@Override
		public boolean canContinueToUse() {
			return bored < 600 && with != null && with.isAlive() && with.isInWater() && distanceToSqr(with) < 24 * 24;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			bored++;
			getLookControl().setLookAt(with, 30, 30);
			if (bored % 8 == 1) {
				double a = bored * 0.07 + getId(), far = 3 + Math.sin(bored * 0.05);
				getNavigation().moveTo(with.getX() + Math.cos(a) * far, with.getY() + 0.3 + Math.sin(bored * 0.09), with.getZ() + Math.sin(a) * far, 1.2);
			}
			if (with.isSwimming() && bored % 20 == 0) with.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 100), SeaLion.this);
		}

		@Override
		public void stop() {
			// Half a minute's play, then a rest.
			bored = bored >= 600 ? 200 : 20;
			with = null;
			getNavigation().stop();
		}
	}

	@Override
	protected SoundEvent says() {
		return ModSounds.SEA_LION;
	}
}
