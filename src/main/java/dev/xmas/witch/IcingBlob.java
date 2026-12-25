// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.registry.ModEntities;
import dev.xmas.registry.ModItems;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Icing, thrown by a {@link GingerbreadWitch}: it stings, and it's sticky. */
public class IcingBlob extends ThrowableItemProjectile {
	static final float DAMAGE = 4;
	static final int STICKY = 80;

	public IcingBlob(EntityType<? extends IcingBlob> type, Level level) {
		super(type, level);
	}

	public IcingBlob(ServerLevel level, LivingEntity thrower, ItemStack stack) {
		super(ModEntities.ICING_BLOB, thrower, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.ICING.get(DyeColor.WHITE);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (level() instanceof ServerLevel level) {
			boolean hurt = hit.getEntity().hurtServer(level, damageSources().thrown(this, getOwner()), DAMAGE);
			if (hurt && hit.getEntity() instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STICKY, 2), getEffectSource());
			}
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel level) {
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem())), getX(), getY(), getZ(), 10, 0.1, 0.1, 0.1, 0.08);
			playSound(SoundEvents.SLIME_BLOCK_PLACE, 0.8F, 1.3F);
			discard();
		}
	}
}
