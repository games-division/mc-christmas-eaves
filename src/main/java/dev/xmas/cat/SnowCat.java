// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.cat;

import dev.xmas.Xmas;
import dev.xmas.registry.ModSounds;
import dev.xmas.reindeer.Reindeer;
import dev.xmas.village.Village;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Snow leopards and snow tigers (owner): they creep up on what they're after, then pounce. Having eaten, they leave everything be for a good while. */
public abstract class SnowCat extends Animal {
	private static final EntityDataAccessor<Boolean> CREEPING = SynchedEntityData.defineId(SnowCat.class, EntityDataSerializers.BOOLEAN);
	private static final TagKey<Block> ROAMS = TagKey.create(Registries.BLOCK, Xmas.id("reindeer_spawnable_on"));
	private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM, Xmas.id("snow_cat_food"));
	/** Most of a day between meals (proposed), or there'd soon be nothing left to eat. */
	private static final int FULL = 16_000;
	private static final double POUNCES = 6;
	private int full;

	protected SnowCat(EntityType<? extends SnowCat> type, Level level) {
		super(type, level);
		setPathfindingMalus(PathType.POWDER_SNOW, 0);
		full = random.nextInt(FULL / 2);
	}

	public static boolean canSpawn(EntityType<? extends SnowCat> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		return level.getBlockState(pos.below()).is(ROAMS) && (EntitySpawnReason.ignoresLightRequirements(reason) || isBrightEnoughToSpawn(level, pos)) && !Village.covers(level.getLevel(), pos);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(3, new Hunt());
		goalSelector.addGoal(4, new BreedGoal(this, 1));
		goalSelector.addGoal(5, new FollowParentGoal(this, 1.1));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Animal.class, 20, true, true, (prey, level) -> hungry() && eats(prey) && !spared(level, prey)));
	}

	/** Is this what it eats? */
	protected abstract boolean eats(LivingEntity prey);

	protected abstract SoundEvent growl();

	/** Anything that's somebody's, or in a village. */
	private static boolean spared(ServerLevel level, LivingEntity prey) {
		return prey instanceof Reindeer r && r.isTamed() || prey.hasCustomName() || prey instanceof Animal a && a.isLeashed() || Village.covers(level, prey.blockPosition());
	}

	public boolean hungry() {
		return full <= 0 && !isBaby();
	}

	public void setHungry() {
		full = 0;
	}

	public boolean creeping() {
		return entityData.get(CREEPING);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(CREEPING, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("full", full);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		full = in.getIntOr("full", 0);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide() && full > 0) full--;
	}

	@Override
	public boolean killedEntity(ServerLevel level, LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
		if (victim instanceof Animal) {
			full = FULL;
			heal(6);
		}
		return super.killedEntity(level, victim, source);
	}

	/** Low and slow until it's near enough, one great leap, and then as fast as it can go. */
	private final class Hunt extends Goal {
		private int path, rest, leaps;
		private boolean seen;

		Hunt() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return getTarget() != null && getTarget().isAlive() && canAttack(getTarget());
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			path = rest = leaps = 0;
			seen = hurtTime > 0;
		}

		@Override
		public void stop() {
			entityData.set(CREEPING, false);
			getNavigation().stop();
			if (getTarget() != null && !canAttack(getTarget())) setTarget(null);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null || !(level() instanceof ServerLevel level)) return;
			getLookControl().setLookAt(target, 30, 30);
			double far = distanceTo(target);
			if (far < POUNCES || hurtTime > 0) seen = true;
			entityData.set(CREEPING, !seen);
			if (leaps > 0) leaps--;
			if (rest > 0) rest--;
			if (seen && leaps == 0 && far > 2.2 && far < POUNCES && onGround() && hasLineOfSight(target)) {
				Vec3 to = target.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.32 + far * 0.09);
				setDeltaMovement(to.x, 0.42, to.z);
				needsSync = true;
				leaps = 60;
				playSound(growl(), 1, 1);
			}
			if (--path <= 0) {
				path = 6 + random.nextInt(5);
				getNavigation().moveTo(target, seen ? 1.5 : 0.75);
			}
			if (rest <= 0 && isWithinMeleeAttackRange(target) && hasLineOfSight(target)) {
				rest = 20;
				swingForAttack(InteractionHand.MAIN_HAND);
				doHurtTarget(level, target);
			}
		}
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	/** They land on their feet. */
	@Override
	protected int calculateFallDamage(double distance, float multiplier) {
		return super.calculateFallDamage(distance - 6, multiplier);
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(FOOD);
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		return (AgeableMob) getType().create(level, EntitySpawnReason.BREEDING);
	}

	@Override
	public int getAmbientSoundInterval() {
		return 500;
	}
}
