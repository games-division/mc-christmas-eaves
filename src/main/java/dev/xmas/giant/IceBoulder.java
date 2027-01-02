// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.giant;

import dev.xmas.registry.ModEntities;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A lump of ice, thrown by a {@link FrostGiant}. It shatters on whatever it hits, and does buildings no harm. */
public class IceBoulder extends ThrowableItemProjectile {
	static final float DAMAGE = 9;
	private static final int CHILLED = 60;

	public IceBoulder(EntityType<? extends IceBoulder> type, Level level) {
		super(type, level);
	}

	public IceBoulder(ServerLevel level, LivingEntity thrower, ItemStack stack) {
		super(ModEntities.ICE_BOULDER, thrower, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.PACKED_ICE;
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!(level() instanceof ServerLevel level) || hit.getEntity() instanceof FrostGiant) return;
		if (hit.getEntity().hurtServer(level, damageSources().thrown(this, getOwner()), DAMAGE) && hit.getEntity() instanceof LivingEntity living) {
			living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, CHILLED, 1), getEffectSource());
			living.push(getDeltaMovement().multiply(0.6, 0, 0.6).add(0, 0.3, 0));
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel level)) return;
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem())), getX(), getY(), getZ(), 50, 0.5, 0.5, 0.5, 0.15);
		playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.6F);
		discard();
	}
}
