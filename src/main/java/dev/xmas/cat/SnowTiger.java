// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.cat;

import dev.xmas.registry.ModSounds;
import dev.xmas.reindeer.Reindeer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The snow tiger: dangerous (owner). It growls, and comes for you if you go near it; less near if you creep. Run far enough and it gives up. */
public class SnowTiger extends SnowCat {
	/** How near you can go (proposed), walking and creeping, and how far it'll chase you. */
	private static final double NEAR = 14, CREPT = 5, GIVES_UP = 26;

	public SnowTiger(EntityType<? extends SnowTiger> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 34).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.FOLLOW_RANGE, 28)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(1, new PanicGoal(this, 1.5) {
			@Override
			public boolean canUse() {
				return (isBaby() || isOnFire()) && super.canUse();
			}
		});
		targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return !isBaby() && super.canUse();
			}
		});
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (who, level) -> !isBaby() && !isInLove() && distanceTo(who) < (who.isShiftKeyDown() ? CREPT : NEAR)));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide() && getTarget() != null && distanceTo(getTarget()) > GIVES_UP) setTarget(null);
	}

	@Override
	protected boolean eats(LivingEntity prey) {
		return prey instanceof Rabbit || prey instanceof Goat || prey instanceof Reindeer;
	}

	@Override
	protected SoundEvent growl() {
		return ModSounds.TIGER_ROAR;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return ModSounds.TIGER_GROWL;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.TIGER_GROWL;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.TIGER_ROAR;
	}
}
