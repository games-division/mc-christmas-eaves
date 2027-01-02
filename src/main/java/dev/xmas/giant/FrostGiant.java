// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.giant;

import dev.xmas.registry.ModEntities;
import dev.xmas.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A Frost Giant, after the ones of Norse myth (owner), seven blocks tall. Gruff, but they leave you alone until you hit one or
 * they see you stealing, and then their whole village is after you ({@link GiantVillage}). They sit round their fire at night.
 */
public class FrostGiant extends PathfinderMob {
	/** As drawn: three sets of clothes, each with a beard or with plaits. */
	public static final int LOOKS = 6;
	static final int LINES = 7;
	/** How long a blow and a throw take, and when in each it lands, in ticks. */
	public static final int SLAM = 22, THROW = 24;
	private static final int SLAM_LANDS = 11, THROW_LEAVES = 13;
	private static final byte SLAM_EVENT = 4, THROW_EVENT = 5;
	/** How far they see someone they're after, and how far from home they'll follow. */
	static final int CHASE = 40, LEASH = 72;
	private static final int ROAM = 34;
	private static final double REACH = 2.2;
	private static final int THROW_FROM = 7, THROW_TO = 32;

	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(FrostGiant.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(FrostGiant.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> ANGRY = SynchedEntityData.defineId(FrostGiant.class, EntityDataSerializers.BOOLEAN);

	/** Their own place by the fire, if they live in a village. */
	private @Nullable BlockPos seat;
	/** Ticks left of a blow or a throw: kept on both sides, for the look of it on the client. */
	private int slam, toss;

	public FrostGiant(EntityType<? extends FrostGiant> type, Level level) {
		super(type, level);
		xpReward = 30;
		setPathfindingMalus(PathType.LEAVES, 0);
		setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 8);
		setPathfindingMalus(PathType.FIRE, 32);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.KNOCKBACK_RESISTANCE, 1)
				.add(Attributes.ATTACK_DAMAGE, 14).add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 2);
	}

	/** One who lives in a village, at their place by the fire, when the land is made. */
	static void moveIn(WorldGenLevel level, BlockPos seat, float yaw, BlockPos fire, int look) {
		FrostGiant giant = ModEntities.FROST_GIANT.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (giant == null) return;
		giant.snapTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, yaw, 0);
		giant.setYBodyRot(yaw);
		giant.setHomeTo(fire, ROAM);
		giant.seat = seat;
		giant.entityData.set(LOOK, look);
		giant.setPersistenceRequired();
		level.addFreshEntity(giant);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new Fight());
		goalSelector.addGoal(2, new SitByTheFire());
		goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.8));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new VillageGrudge());
		targetSelector.addGoal(2, new HurtByTargetGoal(this, FrostGiant.class));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LOOK, 0);
		builder.define(SITTING, false);
		builder.define(ANGRY, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("look", look());
		if (seat != null) out.store("seat", BlockPos.CODEC, seat);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(LOOK, in.getIntOr("look", 0));
		seat = in.read("seat", BlockPos.CODEC).orElse(null);
	}

	@Override
	public net.minecraft.world.entity.@Nullable SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.DifficultyInstance difficulty,
			EntitySpawnReason reason, net.minecraft.world.entity.@Nullable SpawnGroupData data) {
		entityData.set(LOOK, random.nextInt(LOOKS));
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	public int look() {
		return Math.floorMod(entityData.get(LOOK), LOOKS);
	}

	public boolean sitting() {
		return entityData.get(SITTING);
	}

	public boolean angry() {
		return entityData.get(ANGRY);
	}

	/** How much of a blow or a throw is left, from 1 to 0. */
	public float slam(float partialTick) {
		return slam <= 0 ? 0 : Math.max(0, slam - partialTick) / SLAM;
	}

	public float toss(float partialTick) {
		return toss <= 0 ? 0 : Math.max(0, toss - partialTick) / THROW;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public int getMaxHeadYRot() {
		return 50;
	}

	@Override
	public void handleEntityEvent(byte event) {
		if (event == SLAM_EVENT) slam = SLAM;
		else if (event == THROW_EVENT) toss = THROW;
		else super.handleEntityEvent(event);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (slam > 0) slam--;
		if (toss > 0) toss--;
		if (!(level() instanceof ServerLevel level)) return;
		boolean angry = getTarget() != null;
		if (angry != angry()) {
			entityData.set(ANGRY, angry);
			if (angry) playSound(ModSounds.GIANT_ROAR, 3, 1);
		}
		if (angry) pushThrough(level);
		if (tickCount % 20 == 0 && isOnFire()) level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.6), getZ(), 12, 0.8, 1.5, 0.8, 0.02);
	}

	/** Branches don't stop an angry giant, as they don't a ravager. */
	private void pushThrough(ServerLevel level) {
		if (!horizontalCollision || !level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
		AABB box = getBoundingBox().inflate(0.3, 0, 0.3);
		for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
			if (level.getBlockState(pos).getBlock() instanceof LeavesBlock) level.destroyBlock(pos, true, this);
		}
	}

	// ------------------------------------------------------------------ what they won't stand for

	/** Fire is what they fear. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, source.is(DamageTypeTags.IS_FIRE) ? amount * 3 : amount);
		if (hurt && source.getEntity() instanceof ServerPlayer player && !player.isCreative()) GiantVillage.wronged(level, this, player);
		return hurt;
	}

	/** Can they see what this player's up to? Not behind their backs, nor somebody creeping about unless they're close. */
	boolean sees(Player player) {
		double far = distanceTo(player);
		if (!isAlive() || far > (player.isCrouching() ? 7 : 28) || !hasLineOfSight(player)) return false;
		Vec3 to = player.position().subtract(position()).multiply(1, 0, 1).normalize();
		return far < 5 || to.dot(Vec3.directionFromRotation(0, yHeadRot)) > 0.1;
	}

	/** Whoever their village is angry with, if they're near enough. */
	private final class VillageGrudge extends Goal {
		private @Nullable ServerPlayer who;

		VillageGrudge() {
			setFlags(EnumSet.of(Flag.TARGET));
		}

		@Override
		public boolean canUse() {
			if (random.nextInt(reducedTickDelay(10)) != 0 || !(level() instanceof ServerLevel level)) return false;
			who = GiantVillage.culprit(level, FrostGiant.this);
			return who != null;
		}

		@Override
		public boolean canContinueToUse() {
			return who != null && who == getTarget() && level() instanceof ServerLevel level && GiantVillage.after(level, FrostGiant.this, who);
		}

		@Override
		public void start() {
			setTarget(who);
		}

		@Override
		public void stop() {
			setTarget(null);
			who = null;
		}
	}

	/** Slow, heavy blows, and boulders of ice for anyone who keeps away. Both can be seen coming. */
	private final class Fight extends Goal {
		private int rest, reload, path;

		Fight() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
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
			getUp();
			rest = 10;
			reload = 30;
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null || !(level() instanceof ServerLevel level)) return;
			getLookControl().setLookAt(target, 30, 60);
			if (slam > 0) {
				if (slam == SLAM - SLAM_LANDS) land(level, target);
				return;
			}
			if (toss > 0) {
				if (toss == THROW - THROW_LEAVES) throwIce(level, target);
				return;
			}
			rest--;
			reload--;
			double far = distanceTo(target);
			if (near(target, REACH) && rest <= 0) {
				begin(level, SLAM_EVENT);
				slam = SLAM;
				rest = 16;
			} else if (far > THROW_FROM && far < THROW_TO && reload <= 0 && hasLineOfSight(target)) {
				begin(level, THROW_EVENT);
				toss = THROW;
				reload = 60 + random.nextInt(40);
			} else if (--path <= 0) {
				path = 8 + random.nextInt(6);
				getNavigation().moveTo(target, 1.15);
			}
		}

		private void begin(ServerLevel level, byte event) {
			getNavigation().stop();
			level.broadcastEntityEvent(FrostGiant.this, event);
			playSound(SoundEvents.RAVAGER_ATTACK, 1.6F, 0.6F);
		}
	}

	private boolean near(LivingEntity target, double reach) {
		return getBoundingBox().inflate(reach, 1, reach).intersects(target.getBoundingBox());
	}

	/** The club comes down in front of them: whoever's still there is hit, and anyone beside them. */
	private void land(ServerLevel level, LivingEntity target) {
		Vec3 front = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(2.6));
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), front.x, front.y + 0.2, front.z, 60, 1, 0.2, 1, 0.2);
		playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, 0.7F);
		for (LivingEntity who : level.getEntitiesOfClass(LivingEntity.class, new AABB(front, front).inflate(2.2, 3, 2.2), e -> e != this && !(e instanceof FrostGiant))) {
			if (who != target && !(who instanceof Player p && canAttack(p))) continue;
			if (doHurtTarget(level, who)) who.push(0, 0.35, 0);
		}
	}

	private void throwIce(ServerLevel level, LivingEntity target) {
		ItemStack ice = new ItemStack(random.nextInt(3) == 0 ? Items.BLUE_ICE : Items.PACKED_ICE);
		Vec3 moving = target.getDeltaMovement();
		double x = target.getX() + moving.x * 6 - getX(), y = target.getY(0.4) - getEyeY(), z = target.getZ() + moving.z * 6 - getZ();
		double far = Math.sqrt(x * x + z * z);
		Projectile.spawnProjectileUsingShoot(IceBoulder::new, level, ice, this, x, y + far * 0.11, z, 1.35F, 4);
		playSound(SoundEvents.SNOW_GOLEM_SHOOT, 2, 0.5F);
	}

	// ------------------------------------------------------------------ the rest of their day

	private void getUp() {
		entityData.set(SITTING, false);
	}

	/** From dusk until dawn, and now and then by day. */
	private final class SitByTheFire extends Goal {
		private int until, tries;

		SitByTheFire() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
		}

		private boolean night() {
			long time = Math.floorMod(((ServerLevel) level()).getDefaultClockTime(), 24_000L);
			return time > 12_500 && time < 23_300;
		}

		@Override
		public boolean canUse() {
			return seat != null && getTarget() == null && (night() ? random.nextInt(40) == 0 : random.nextInt(1_200) == 0);
		}

		@Override
		public boolean canContinueToUse() {
			return seat != null && getTarget() == null && hurtTime == 0 && (sitting() ? night() || tickCount < until : tries < 12);
		}

		@Override
		public void start() {
			tries = 0;
			until = tickCount + 1_200 + random.nextInt(1_200);
		}

		@Override
		public void stop() {
			getUp();
			getNavigation().stop();
		}

		@Override
		public void tick() {
			BlockPos at = seat;
			if (at == null || sitting()) return;
			Vec3 middle = Vec3.atBottomCenterOf(at);
			if (position().distanceToSqr(middle) < 5) {
				getNavigation().stop();
				float yaw = GiantVillage.facing(at, getHomePosition());
				snapTo(middle.x, middle.y, middle.z, yaw, 0);
				setYBodyRot(yaw);
				setYHeadRot(yaw);
				entityData.set(SITTING, true);
			} else if (getNavigation().isDone()) {
				tries++;
				getNavigation().moveTo(middle.x, middle.y, middle.z, 0.7);
			}
		}
	}

	/** Talkative they're not. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) return super.mobInteract(player, hand);
		if (player instanceof ServerPlayer to && !angry()) {
			to.sendOverlayMessage(Component.translatable("xmas.folk.says", getName(), Component.translatable("xmas.giant.says." + (1 + random.nextInt(LINES)))));
			getLookControl().setLookAt(player, 30, 60);
			playSound(ModSounds.GIANT_GRUNT, 1.5F, 0.9F + random.nextFloat() * 0.2F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return ModSounds.GIANT_GRUNT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.GIANT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.GIANT_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.RAVAGER_STEP, 0.7F, 0.6F);
	}
}
