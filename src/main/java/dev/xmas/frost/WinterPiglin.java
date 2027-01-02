// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.piglin.PiglinArmPose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jspecify.annotations.Nullable;

/**
 * A winter piglin (owner): goes for anyone on sight who isn't wearing a Christmas jumper, any of them. Diamonds are to them what gold
 * is to the Nether's (proposed): hand one over and they'll give you something for it; touch theirs and a jumper won't save you.
 */
public class WinterPiglin extends Monster implements CrossbowAttackMob, Garrison {
	/** As drawn. A captain is bigger, tougher and has the good axe. */
	public static final int GUARD = 0, BOWMAN = 1, CAPTAIN = 2;
	private static final int ADMIRES = 120, REMEMBERS = 1_200;
	private static final double SEES = 16;
	private static final EntityDataAccessor<Integer> RANK = SynchedEntityData.defineId(WinterPiglin.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(WinterPiglin.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> ADMIRING = SynchedEntityData.defineId(WinterPiglin.class, EntityDataSerializers.BOOLEAN);
	/** What they think of as theirs, besides anything things are kept in. */
	private static final TagKey<Block> GUARDED = TagKey.create(Registries.BLOCK, Xmas.id("guarded_by_winter_piglins"));
	private static final ResourceKey<LootTable> SWAPS = ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("gameplay/winter_piglin_swaps"));

	private @Nullable UUID wrongedBy, swapper;
	private long forgets;
	private int admiring;

	public WinterPiglin(EntityType<? extends WinterPiglin> type, Level level) {
		super(type, level);
		xpReward = 6;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 24);
	}

	public static void init() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (state.is(GUARDED) || be instanceof net.minecraft.world.Container) touched(level, player, pos);
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!player.isSpectator() && level.getBlockEntity(hit.getBlockPos()) instanceof net.minecraft.world.RandomizableContainer) touched(level, player, hit.getBlockPos());
			return InteractionResult.PASS;
		});
	}

	/** Anyone near enough to see takes it badly. */
	private static void touched(Level in, Player player, BlockPos at) {
		if (!(in instanceof ServerLevel level) || player.isCreative()) return;
		for (WinterPiglin one : level.getEntitiesOfClass(WinterPiglin.class, new net.minecraft.world.phys.AABB(at).inflate(SEES))) {
			if (one.hasLineOfSight(player)) one.wronged(level, player);
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new Admire());
		goalSelector.addGoal(2, new RangedCrossbowAttackGoal<>(this, 1, 12));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1, false) {
			@Override
			public boolean canUse() {
				return !isHolding(Items.CROSSBOW) && super.canUse();
			}
		});
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.8));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Garrison.class).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (who, level) -> who instanceof Player p && against(p)));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(RANK, GUARD);
		builder.define(CHARGING, false);
		builder.define(ADMIRING, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("rank", rank());
		if (wrongedBy != null) {
			out.store("wronged_by", UUIDUtil.CODEC, wrongedBy);
			out.putLong("forgets", forgets);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(RANK, in.getIntOr("rank", GUARD));
		wrongedBy = in.read("wronged_by", UUIDUtil.CODEC).orElse(null);
		forgets = in.getLongOr("forgets", 0);
	}

	public int rank() {
		return entityData.get(RANK);
	}

	/** Whatever they're to be, before they're let loose. */
	public void enlist(int rank) {
		entityData.set(RANK, rank);
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(rank == CAPTAIN ? Items.DIAMOND_AXE : rank == BOWMAN ? Items.CROSSBOW : random.nextInt(3) == 0 ? Items.IRON_AXE : Items.IRON_SWORD));
		if (rank == CAPTAIN) {
			getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
			getAttribute(Attributes.SCALE).setBaseValue(1.2);
			getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
			setHealth(getMaxHealth());
			xpReward = 20;
		}
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		enlist(random.nextInt(5) < 2 ? BOWMAN : GUARD);
		return out;
	}

	/** Hunting parties, out after dark. */
	public static boolean canSpawn(EntityType<WinterPiglin> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		return checkMonsterSpawnRules(type, level, reason, pos, random) && (EntitySpawnReason.isSpawner(reason) || level.canSeeSky(pos));
	}

	// ------------------------------------------------------------------ who they go for

	/** Any Christmas jumper will do; a Santa hat by itself won't (owner). */
	public static boolean dressedForIt(LivingEntity who) {
		return ModItems.JUMPERS.contains(who.getItemBySlot(EquipmentSlot.CHEST).getItem());
	}

	boolean against(Player p) {
		return canAttack(p) && (p.getUUID().equals(wrongedBy) || !dressedForIt(p));
	}

	private void wronged(ServerLevel level, Player by) {
		wrongedBy = by.getUUID();
		forgets = level.getGameTime() + REMEMBERS;
		if (canAttack(by)) setTarget(by);
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return !(target instanceof Garrison) && super.canAttack(target);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof Garrison) return false;
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof Player p && !p.isCreative()) {
			drop(level);
			for (WinterPiglin one : level.getEntitiesOfClass(WinterPiglin.class, getBoundingBox().inflate(SEES))) if (one == this || one.hasLineOfSight(p)) one.wronged(level, p);
		}
		return hurt;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (wrongedBy != null && level.getGameTime() > forgets) wrongedBy = null;
		if (getTarget() instanceof Player p && !against(p)) {
			setTarget(null);
			setAggressive(false);
		}
	}

	// ------------------------------------------------------------------ swapping a diamond for something

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!held.is(Items.DIAMOND) || entityData.get(ADMIRING) || getTarget() != null || against(player) && !player.isCreative()) return super.mobInteract(player, hand);
		if (level() instanceof ServerLevel) {
			ItemStack one = held.consumeAndReturn(1, player);
			setItemSlot(EquipmentSlot.OFFHAND, one);
			swapper = player.getUUID();
			admiring = ADMIRES;
			entityData.set(ADMIRING, true);
			playSound(SoundEvents.PIGLIN_ADMIRING_ITEM, 1, 0.8F);
		}
		return InteractionResult.SUCCESS;
	}

	/** Interrupted: the diamond goes on the ground. */
	private void drop(ServerLevel level) {
		if (!entityData.get(ADMIRING)) return;
		spawnAtLocation(level, getOffhandItem());
		done();
	}

	private void done() {
		setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		entityData.set(ADMIRING, false);
		admiring = 0;
		swapper = null;
	}

	private final class Admire extends Goal {
		Admire() {
			setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return entityData.get(ADMIRING);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			if (--admiring > 0 || !(level() instanceof ServerLevel level)) return;
			Player to = swapper == null ? null : level.getPlayerByUUID(swapper);
			List<ItemStack> swaps = level.getServer().reloadableRegistries().getLootTable(SWAPS)
					.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, WinterPiglin.this).create(LootContextParamSets.PIGLIN_BARTER));
			done();
			swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
			for (ItemStack stack : swaps) BehaviorUtils.throwItem(WinterPiglin.this, stack, (to == null ? position() : to.position()).add(0, 1, 0));
			level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(0.7), getZ(), 8, 0.3, 0.3, 0.3, 0.02);
			playSound(SoundEvents.PIGLIN_CELEBRATE, 1, 0.8F);
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		drop(level);
	}

	// ------------------------------------------------------------------ crossbows, and how they stand

	@Override
	public void setChargingCrossbow(boolean charging) {
		entityData.set(CHARGING, charging);
	}

	@Override
	public void onCrossbowAttackPerformed() {
		noActionTime = 0;
	}

	@Override
	public void performRangedAttack(LivingEntity target, float power) {
		performCrossbowAttack(this, 1.6F);
	}

	@Override
	public boolean canUseNonMeleeWeapon(ItemStack item) {
		return item.is(Items.CROSSBOW);
	}

	public PiglinArmPose armPose() {
		if (entityData.get(ADMIRING)) return PiglinArmPose.ADMIRING_ITEM;
		if (entityData.get(CHARGING)) return PiglinArmPose.CROSSBOW_CHARGE;
		if (isHolding(Items.CROSSBOW)) return CrossbowItem.isCharged(getMainHandItem()) ? PiglinArmPose.CROSSBOW_HOLD : PiglinArmPose.DEFAULT;
		return isAggressive() ? PiglinArmPose.ATTACKING_WITH_MELEE_WEAPON : PiglinArmPose.DEFAULT;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return getTarget() != null ? SoundEvents.PIGLIN_ANGRY : SoundEvents.PIGLIN_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() * 0.82F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PIGLIN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PIGLIN_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.PIGLIN_STEP, 0.15F, 0.9F);
	}
}
