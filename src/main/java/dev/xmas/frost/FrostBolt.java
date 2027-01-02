// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import dev.xmas.registry.ModEntities;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * What a {@link Freeze} throws, and a frost charge in a player's hand: it flies straight, chills whoever it hits, puts out fire
 * and freezes water over for a while, as frost walker boots do. It never leaves anything that lasts.
 */
public class FrostBolt extends ThrowableItemProjectile {
	static final float DAMAGE = 5;
	private static final int SLOWED = 60, COLD = 90, LASTS = 80;

	public FrostBolt(EntityType<? extends FrostBolt> type, Level level) {
		super(type, level);
	}

	public FrostBolt(Level level, LivingEntity thrower, ItemStack stack) {
		super(ModEntities.FROST_BOLT, thrower, level, stack);
	}

	public FrostBolt(Level level, double x, double y, double z, ItemStack stack) {
		super(ModEntities.FROST_BOLT, x, y, z, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.FROST_CHARGE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0;
	}

	@Override
	protected float getAirDrag() {
		return 1;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level) {
			if (isAlive() && level.getFluidState(blockPosition()).is(Fluids.WATER)) {
				shatter(level, blockPosition());
			} else if (tickCount > LASTS) {
				discard();
			}
		} else {
			level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.15, getZ(), 0, 0, 0);
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && !(getOwner() instanceof Garrison && entity instanceof Garrison);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!(level() instanceof ServerLevel level)) return;
		Entity who = hit.getEntity();
		who.clearFire();
		if (who.hurtServer(level, damageSources().thrown(this, getOwner()), DAMAGE) && who instanceof LivingEntity living) chill(living, COLD, SLOWED, getEffectSource());
	}

	/** Colder, and slower for it. Anyone dressed for it (a Santa hat, a jumper, leather) is only slowed half as long. */
	static void chill(LivingEntity who, int cold, int slowed, @org.jspecify.annotations.Nullable Entity by) {
		boolean warm = !who.canFreeze();
		if (!warm) who.setTicksFrozen(Math.min(who.getTicksFrozen() + cold, who.getTicksRequiredToFreeze() + 60));
		who.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, warm ? slowed / 2 : slowed, 0), by);
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel level) shatter(level, BlockPos.containing(hit.getLocation().subtract(getDeltaMovement().normalize().scale(0.1))));
	}

	private void shatter(ServerLevel level, BlockPos at) {
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem())), getX(), getY(), getZ(), 10, 0.1, 0.1, 0.1, 0.1);
		level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 14, 0.3, 0.3, 0.3, 0.05);
		playSound(SoundEvents.GLASS_BREAK, 0.6F, 1.5F + random.nextFloat() * 0.3F);
		boolean allowed = getOwner() instanceof Player p ? p.mayBuild() && level.mayInteract(p, at) : level.getGameRules().get(GameRules.MOB_GRIEFING);
		if (allowed) freezeOver(level, at);
		discard();
	}

	static void freezeOver(ServerLevel level, BlockPos at) {
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
			if (dev.xmas.village.Village.covers(level, pos)) continue; // no putting out Santa's ovens
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof BaseFireBlock) {
				level.removeBlock(pos, false);
				level.levelEvent(null, 1009, pos, 0);
			} else if (state.is(Blocks.WATER)) {
				FluidState water = state.getFluidState();
				if (water.isSource() && level.getBlockState(pos.above()).isAir() && level.isUnobstructed(Blocks.FROSTED_ICE.defaultBlockState(), pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) {
					level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
					level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, 60 + level.getRandom().nextInt(60));
				}
			}
		}
	}
}
