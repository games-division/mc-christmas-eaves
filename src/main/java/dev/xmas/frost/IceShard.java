// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import dev.xmas.Xmas;
import dev.xmas.registry.ModEntities;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A piece of the ice round a creeper that went off while it was {@link Frozen} (owner). It cuts and chills whoever it hits, and harms no blocks. */
public class IceShard extends ThrowableItemProjectile {
	static final float DAMAGE = 3;
	private static final int COLD = 60, SLOWED = 60, LASTS = 100;
	private static final double TURN = Math.PI * (3 - Math.sqrt(5));

	public IceShard(EntityType<? extends IceShard> type, Level level) {
		super(type, level);
	}

	/** Ice, drawn as a shard: there's no such item to be had. */
	private static ItemStack look() {
		ItemStack shard = new ItemStack(Items.ICE);
		shard.set(DataComponents.ITEM_MODEL, Xmas.id("ice_shard"));
		return shard;
	}

	/** Out in all directions, from just below level to almost straight up, and more of them low, where people are. */
	static void burst(ServerLevel level, LivingEntity from, int many) {
		for (int i = 0; i < many; i++) {
			double up = -0.1 + Math.pow((i + 0.5) / many, 1.7), out = Math.sqrt(1 - up * up), round = i * TURN;
			IceShard shard = new IceShard(ModEntities.ICE_SHARD, level);
			shard.setItem(look());
			shard.setOwner(from);
			double x = Math.cos(round) * out, z = Math.sin(round) * out;
			shard.setPos(from.getX() + x * 0.4, from.getY(0.5) + up * 0.4, from.getZ() + z * 0.4);
			shard.shoot(x, up, z, 1.1F, 4);
			level.addFreshEntity(shard);
		}
	}

	@Override
	protected Item getDefaultItem() {
		return Items.ICE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.05;
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount > LASTS) discard();
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (level() instanceof ServerLevel level && hit.getEntity().hurtServer(level, damageSources().thrown(this, getOwner()), DAMAGE) && hit.getEntity() instanceof LivingEntity who)
			FrostBolt.chill(who, COLD, SLOWED, getEffectSource());
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel level)) return;
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.05);
		playSound(SoundEvents.GLASS_BREAK, 0.4F, 1.5F + random.nextFloat() * 0.4F);
		discard();
	}
}
