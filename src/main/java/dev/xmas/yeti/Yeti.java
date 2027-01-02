// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.yeti;

import dev.xmas.giant.IceBoulder;
import dev.xmas.registry.ModSounds;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The yeti (owner), asleep in its cave among everything it's carried off ({@link YetiCave}). Creep and you can help yourself, if
 * you're careful. Wake it and it's the biggest fight in the mountains. Kill it, and another moves in after a while ({@link Yetis}).
 */
public class Yeti extends Monster {
	public static final int SWIPE = 18, THROW = 22;
	private static final int SWIPE_LANDS = 9, THROW_LEAVES = 12;
	private static final byte SWIPE_EVENT = 4, THROW_EVENT = 5;
	/** How near you can come before it wakes (proposed): walking, and creeping. */
	private static final double HEARS = 9, HEARS_CREEPING = 2.2;
	/** How far from its bed it follows anyone. */
	private static final int LEASH = 44;
	private static final double REACH = 1.7;

	private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(Yeti.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> ANGRY = SynchedEntityData.defineId(Yeti.class, EntityDataSerializers.BOOLEAN);

	private @Nullable BlockPos bed;
	private List<BlockPos> hoard = List.of();
	private int swipe, toss, idle;

	public Yeti(EntityType<? extends Yeti> type, Level level) {
		super(type, level);
		xpReward = 60;
		setPathfindingMalus(PathType.POWDER_SNOW, 0);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 150).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ATTACK_DAMAGE, 11)
				.add(Attributes.ATTACK_KNOCKBACK, 1.4).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.6);
	}

	/** One asleep in its bed. */
	static void moveIn(WorldGenLevel level, BlockPos bed, float yaw, List<BlockPos> hoard) {
		Yeti yeti = dev.xmas.registry.ModEntities.YETI.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (yeti == null) return;
		yeti.snapTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, yaw, 0);
		yeti.setYBodyRot(yaw);
		yeti.setYHeadRot(yaw);
		yeti.bed = bed;
		yeti.hoard = List.copyOf(hoard);
		yeti.entityData.set(ASLEEP, true);
		yeti.setPersistenceRequired();
		level.addFreshEntity(yeti);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new Fight());
		goalSelector.addGoal(2, new ToBed());
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (who, level) -> !asleep() && inReach(who)));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(ASLEEP, false);
		data.define(ANGRY, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("asleep", asleep());
		if (bed != null) out.store("bed", BlockPos.CODEC, bed);
		out.store("hoard", BlockPos.CODEC.listOf(), hoard);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(ASLEEP, in.getBooleanOr("asleep", false));
		bed = in.read("bed", BlockPos.CODEC).orElse(null);
		hoard = in.read("hoard", BlockPos.CODEC.listOf()).orElse(List.of());
	}

	public boolean asleep() {
		return entityData.get(ASLEEP);
	}

	public boolean angry() {
		return entityData.get(ANGRY);
	}

	/** How much of a swipe or a throw is left, from 1 to 0. */
	public float swipe(float partialTick) {
		return swipe <= 0 ? 0 : Math.max(0, swipe - partialTick) / SWIPE;
	}

	public float toss(float partialTick) {
		return toss <= 0 ? 0 : Math.max(0, toss - partialTick) / THROW;
	}

	boolean guards(BlockPos pos) {
		return hoard.contains(pos);
	}

	void wake(@Nullable LivingEntity by) {
		if (!asleep()) return;
		entityData.set(ASLEEP, false);
		idle = 0;
		playSound(ModSounds.YETI_ROAR, 3, 1);
		if (by != null && canAttack(by)) setTarget(by);
	}

	private boolean inReach(LivingEntity who) {
		return bed == null || who.blockPosition().closerThan(bed, LEASH);
	}

	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || asleep();
	}

	@Override
	public boolean isPushable() {
		return !asleep() && super.isPushable();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	public void handleEntityEvent(byte event) {
		if (event == SWIPE_EVENT) swipe = SWIPE;
		else if (event == THROW_EVENT) toss = THROW;
		else super.handleEntityEvent(event);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (swipe > 0) swipe--;
		if (toss > 0) toss--;
		if (!(level() instanceof ServerLevel level)) return;
		if (asleep()) {
			if (tickCount % 10 == 0) {
				Player near = level.getNearestPlayer(getX(), getY(), getZ(), HEARS, who -> who instanceof Player p && !p.isSpectator() && !p.isCreative());
				if (near != null && canAttack(near) && distanceTo(near) < (near.isShiftKeyDown() ? HEARS_CREEPING : HEARS) && Math.abs(near.getY() - getY()) < 5) wake(near);
			}
			if (tickCount % 20 == 0) heal(1);
			return;
		}
		if (getTarget() != null && !inReach(getTarget())) setTarget(null);
		boolean angry = getTarget() != null;
		if (angry != angry()) entityData.set(ANGRY, angry);
		idle = angry ? 0 : idle + 1;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) wake(source.getEntity() instanceof LivingEntity by ? by : null);
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel level && bed != null) Yetis.gone(level, bed, hoard);
	}

	/** Both arms, one after the other, and a boulder of snow for anyone who keeps away. */
	private final class Fight extends Goal {
		private int rest, reload, path;

		Fight() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return !asleep() && getTarget() != null && getTarget().isAlive() && canAttack(getTarget());
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			rest = 15;
			reload = 40;
		}

		@Override
		public void stop() {
			getNavigation().stop();
			if (getTarget() != null && !canAttack(getTarget())) setTarget(null);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null || !(level() instanceof ServerLevel level)) return;
			getLookControl().setLookAt(target, 30, 60);
			if (swipe > 0) {
				if (swipe == SWIPE - SWIPE_LANDS) land(level, target);
				return;
			}
			if (toss > 0) {
				if (toss == THROW - THROW_LEAVES) throwSnow(level, target);
				return;
			}
			rest--;
			reload--;
			double far = distanceTo(target);
			if (getBoundingBox().inflate(REACH, 1, REACH).intersects(target.getBoundingBox()) && rest <= 0) {
				begin(level, SWIPE_EVENT);
				swipe = SWIPE;
				rest = 12;
			} else if (far > 6 && far < 28 && reload <= 0 && hasLineOfSight(target)) {
				begin(level, THROW_EVENT);
				toss = THROW;
				reload = 60 + random.nextInt(40);
			} else if (--path <= 0) {
				path = 6 + random.nextInt(6);
				getNavigation().moveTo(target, 1.2);
			}
		}

		private void begin(ServerLevel level, byte event) {
			getNavigation().stop();
			level.broadcastEntityEvent(Yeti.this, event);
			playSound(ModSounds.YETI_GROWL, 1.6F, 1.1F);
		}
	}

	private void land(ServerLevel level, LivingEntity target) {
		Vec3 front = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(1.9));
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), front.x, front.y + 0.2, front.z, 40, 0.8, 0.2, 0.8, 0.2);
		for (LivingEntity who : level.getEntitiesOfClass(LivingEntity.class, new AABB(front, front).inflate(1.9, 3, 1.9), e -> e != this)) {
			if (who != target && !(who instanceof Player p && canAttack(p))) continue;
			if (doHurtTarget(level, who)) who.push(0, 0.3, 0);
		}
	}

	private void throwSnow(ServerLevel level, LivingEntity target) {
		Vec3 moving = target.getDeltaMovement();
		double x = target.getX() + moving.x * 6 - getX(), y = target.getY(0.4) - getEyeY(), z = target.getZ() + moving.z * 6 - getZ();
		Projectile.spawnProjectileUsingShoot(IceBoulder::new, level, new ItemStack(Items.SNOW_BLOCK), this, x, y + Math.sqrt(x * x + z * z) * 0.11, z, 1.3F, 4);
		playSound(SoundEvents.SNOW_GOLEM_SHOOT, 2, 0.5F);
	}

	/** Nobody left to chase: home, and back to sleep. */
	private final class ToBed extends Goal {
		private int tries;

		ToBed() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return bed != null && !asleep() && getTarget() == null && idle > 100;
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public void start() {
			tries = 0;
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			BlockPos to = bed;
			if (to == null) return;
			if (distanceToSqr(Vec3.atBottomCenterOf(to)) < 5) {
				getNavigation().stop();
				entityData.set(ASLEEP, true);
			} else if (getNavigation().isDone()) {
				// Somewhere it can't walk back from: once nobody's looking, it's home.
				if (++tries > 60 && level().getNearestPlayer(Yeti.this, 24) == null) snapTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, getYRot(), 0);
				else getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 0.8);
			}
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return asleep() ? ModSounds.YETI_SNORE : ModSounds.YETI_GROWL;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.YETI_GROWL;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.YETI_ROAR;
	}
}
