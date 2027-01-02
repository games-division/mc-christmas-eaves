// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.cat;

import dev.xmas.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The owner's white leopard: shy, and gone before you're near unless you creep or bring it meat. It pounces on small things. */
public class SnowLeopard extends SnowCat {
	private static final float SHY = 12;

	public SnowLeopard(EntityType<? extends SnowLeopard> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.FOLLOW_RANGE, 20);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(1, new PanicGoal(this, 1.6));
		goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, SHY, 1.1, 1.5, who -> who instanceof Player p && !p.isCreative() && !p.isSpectator() && !p.isShiftKeyDown()
				&& !isFood(p.getMainHandItem()) && !isFood(p.getOffhandItem())));
		goalSelector.addGoal(2, new TemptGoal(this, 0.8, this::isFood, true));
	}

	@Override
	protected boolean eats(LivingEntity prey) {
		return prey instanceof Rabbit || prey instanceof Chicken;
	}

	@Override
	protected SoundEvent growl() {
		return ModSounds.LEOPARD_GROWL;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return ModSounds.LEOPARD_CALL;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.LEOPARD_GROWL;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.LEOPARD_GROWL;
	}
}
