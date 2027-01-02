// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sea;

import dev.xmas.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A walrus: big, slow and no trouble to anyone who leaves it alone. Hit one and the grown-ups near by all turn on you, until you're well away. */
public class Walrus extends SeaAnimal {
	private static final double WALKS = 0.15, LETS_GO = 14;

	public Walrus(EntityType<? extends Walrus> type, Level level) {
		super(type, level, 0.22, WALKS);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(40, WALKS).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 16);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(1, new PanicGoal(this, 1.4) {
			@Override
			public boolean canUse() {
				return (isBaby() || isOnFire()) && super.canUse();
			}
		});
		goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.5, true));
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
	}

	@Override
	public void setTarget(@Nullable LivingEntity target) {
		super.setTarget(isBaby() ? null : target);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide() && getTarget() != null && distanceToSqr(getTarget()) > LETS_GO * LETS_GO) setTarget(null);
	}

	@Override
	protected SoundEvent says() {
		return ModSounds.WALRUS;
	}
}
