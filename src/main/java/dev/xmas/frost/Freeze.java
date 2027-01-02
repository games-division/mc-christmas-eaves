// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import dev.xmas.registry.ModItems;
import dev.xmas.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The Freeze (owner): the blaze's cold twin. It hangs in the air in a whirl of ice shards and throws frost bolts. */
public class Freeze extends Monster implements Garrison {
	/** How long it gathers itself before it throws, how many it throws, how far apart, and how long it rests. */
	static final int GATHERS = 30, BOLTS = 3, APART = 6, RESTS = 70;
	private static final int CLOSE = 5, FAR = 30;
	private static final EntityDataAccessor<Boolean> GATHERING = SynchedEntityData.defineId(Freeze.class, EntityDataSerializers.BOOLEAN);

	private float hover = 1.5F;
	private int nextHover;
	/** For the look of it: how far into its whirl it is, and how fast that's turning. Client only. */
	private float whirl, whirlBefore, speed = 1;

	public Freeze(EntityType<? extends Freeze> type, Level level) {
		super(type, level);
		setPathfindingMalus(PathType.LAVA, -1);
		setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 16);
		setPathfindingMalus(PathType.FIRE, -1);
		xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.FOLLOW_RANGE, 32);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(4, new ThrowFrost());
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1, 0));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(GATHERING, false);
	}

	public boolean gathering() {
		return entityData.get(GATHERING);
	}

	public float whirl(float partialTick) {
		return whirlBefore + (whirl - whirlBefore) * partialTick;
	}

	/** 1 at rest, 3 and a bit when it's about to throw. */
	public float speed() {
		return speed;
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return !(target instanceof Garrison) && super.canAttack(target);
	}

	@Override
	public float getLightLevelDependentMagicValue() {
		return 1;
	}

	@Override
	public void aiStep() {
		if (!onGround() && getDeltaMovement().y < 0) setDeltaMovement(getDeltaMovement().multiply(1, 0.6, 1));
		if (level().isClientSide()) {
			speed += ((gathering() ? 3.2F : 1) - speed) * 0.1F;
			whirlBefore = whirl;
			whirl += speed;
			if (random.nextInt(gathering() ? 1 : 3) == 0) level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, -0.02, 0);
		}
		super.aiStep();
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (--nextHover <= 0) {
			nextHover = 80;
			hover = (float) random.triangle(1.5, 2.5);
		}
		LivingEntity target = getTarget();
		if (target != null && target.getEyeY() + hover > getEyeY() && canAttack(target)) {
			Vec3 moving = getDeltaMovement();
			setDeltaMovement(moving.add(0, (0.3 - moving.y) * 0.3, 0));
			needsSync = true;
		}
		super.customServerAiStep(level);
	}

	/** Heat is what it can't stand. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof Garrison) return false;
		return super.hurtServer(level, source, source.is(DamageTypeTags.IS_FIRE) ? amount * 2 : amount);
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
		boolean hurt = super.doHurtTarget(level, target);
		if (hurt && target instanceof LivingEntity who) FrostBolt.chill(who, 60, 40, this);
		return hurt;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return ModSounds.FREEZE_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.FREEZE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.FREEZE_DEATH;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {}

	/** Keeps its distance, draws its shards in, then throws three bolts one after another: time to get behind something. */
	private final class ThrowFrost extends Goal {
		private int step, wait, unseen;

		ThrowFrost() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return getTarget() != null && getTarget().isAlive() && Freeze.this.canAttack(getTarget());
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			step = 0;
			wait = 15;
			unseen = 0;
		}

		@Override
		public void stop() {
			entityData.set(GATHERING, false);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null || !(level() instanceof ServerLevel level)) return;
			boolean sees = getSensing().hasLineOfSight(target);
			unseen = sees ? 0 : unseen + 1;
			double far = distanceTo(target);
			wait--;
			getLookControl().setLookAt(target, 20, 20);
			if (far < 2.2 && sees && step == 0 && wait <= 0) {
				wait = 20;
				doHurtTarget(level, target);
			}
			if (far < CLOSE && sees) { // backs off
				Vec3 away = position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(4);
				getMoveControl().setWantedPosition(getX() + away.x, getY() + 1, getZ() + away.z, 1);
			} else if (!sees && unseen > 5 || far > FAR) {
				if (tickCount % 10 == 0) getNavigation().moveTo(target, 1);
			}
			if (wait > 0) return;
			if (step == 0) {
				if (!sees || far > FAR) return;
				step = 1;
				wait = GATHERS;
				entityData.set(GATHERING, true);
				playSound(ModSounds.FREEZE_GATHER, 1.2F, 0.9F + random.nextFloat() * 0.2F);
			} else if (step <= BOLTS) {
				step++;
				wait = APART;
				bolt(level, target);
			} else {
				step = 0;
				wait = RESTS;
				entityData.set(GATHERING, false);
			}
		}

		private void bolt(ServerLevel level, LivingEntity target) {
			double spread = Math.sqrt(distanceTo(target)) * 0.25;
			double x = random.triangle(target.getX() - getX(), spread), y = target.getY(0.5) - getEyeY() + 0.1, z = random.triangle(target.getZ() - getZ(), spread);
			Projectile.spawnProjectileUsingShoot(FrostBolt::new, level, new ItemStack(ModItems.FROST_CHARGE), Freeze.this, x, y, z, 1.1F, 0);
			playSound(ModSounds.FREEZE_SHOOT, 1, 1.1F + random.nextFloat() * 0.3F);
		}
	}
}
