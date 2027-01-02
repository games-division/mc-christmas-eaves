// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jspecify.annotations.Nullable;

/** An ice skeleton (owner): see-through, blue-white. Its arrows slow you, and three close together freeze you where you stand ({@link Frozen}). */
public class IceSkeleton extends AbstractSkeleton {
	public IceSkeleton(EntityType<? extends IceSkeleton> type, Level level) {
		super(type, level);
	}

	public static boolean canSpawn(EntityType<IceSkeleton> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (EntitySpawnReason.isSpawner(reason) || level.canSeeSky(pos));
	}

	/** Now and then, a {@link CrystalBow}. */
	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, net.minecraft.world.DifficultyInstance difficulty) {
		super.populateDefaultEquipmentSlots(random, difficulty);
		if (random.nextFloat() >= CrystalBow.CARRIED) return;
		setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(dev.xmas.registry.ModItems.CRYSTAL_BOW));
		setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, CrystalBow.DROPPED);
	}

	@Override
	protected AbstractArrow getArrow(ItemStack projectile, float power, @Nullable ItemStack weapon) {
		AbstractArrow arrow = super.getArrow(projectile, power, weapon);
		if (arrow instanceof Arrow plain) plain.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
		return arrow;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.STRAY_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() * 1.25F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.STRAY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.STRAY_DEATH;
	}

	@Override
	protected SoundEvent getStepSound() {
		return SoundEvents.STRAY_STEP;
	}
}
