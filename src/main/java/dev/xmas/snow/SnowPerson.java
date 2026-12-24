// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import dev.xmas.registry.ModItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A snowman or snow woman brought to life by a hat (owner, 2026-12-24): friendly, and guards the place it was built like
 * a village's iron golem. It hits hostile mobs (not creepers, which would go off next to the house), waves at players and
 * villagers, and comes up to windows to look in. It never fights players, and doesn't melt.
 */
public class SnowPerson extends AbstractGolem {
	public enum Hat { TOP_HAT, BONNET }

	/** How far from where it was built it wanders and guards. */
	public static final int GUARD_RADIUS = 32;
	/** Entity events (vanilla uses the low numbers). */
	private static final byte ATTACK = 4, WAVE = 90;
	public static final int WAVE_TICKS = 40, ATTACK_TICKS = 10;
	/** It waves at the same person again after this long. */
	private static final int GREET_AGAIN = 60 * 20;
	private static final float SNOWBALL_HEALS = 5;

	private static final EntityDataAccessor<Boolean> WOMAN = SynchedEntityData.defineId(SnowPerson.class, EntityDataSerializers.BOOLEAN);

	private int waveTicks, attackTicks;
	private final Map<UUID, Long> greeted = new HashMap<>();

	public SnowPerson(EntityType<? extends SnowPerson> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
		goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(3, new GreetGoal(this));
		goalSelector.addGoal(4, new PeekInWindowGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, true,
				(target, level) -> target instanceof Enemy && isWithinHome(target.blockPosition())));
	}

	/** Never a player, nor anyone it looks after; and it leaves creepers alone, as iron golems do. */
	@Override
	public boolean canAttack(LivingEntity target) {
		return !(target instanceof Player || target instanceof AbstractVillager || target instanceof AbstractGolem || target instanceof Creeper)
				&& super.canAttack(target);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(WOMAN, false);
	}

	public Hat hat() {
		return entityData.get(WOMAN) ? Hat.BONNET : Hat.TOP_HAT;
	}

	public void setHat(Hat hat) {
		entityData.set(WOMAN, hat == Hat.BONNET);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("woman", hat() == Hat.BONNET);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		setHat(in.getBooleanOr("woman", false) ? Hat.BONNET : Hat.TOP_HAT);
	}

	@Override
	protected Component getTypeName() {
		return hat() == Hat.BONNET ? Component.translatable("entity.xmas.snow_woman") : super.getTypeName();
	}

	/** Someone it waves at and looks in on. */
	static boolean isFriend(LivingEntity e) {
		return e.isAlive() && !e.isInvisible() && (e instanceof AbstractVillager || e instanceof Player p && !p.isSpectator());
	}

	boolean hasGreeted(LivingEntity who) {
		Long at = greeted.get(who.getUUID());
		return at != null && level().getGameTime() - at < GREET_AGAIN;
	}

	/** Waves, and remembers who at. */
	public void greet(LivingEntity who) {
		long now = level().getGameTime();
		greeted.values().removeIf(at -> now - at >= GREET_AGAIN);
		greeted.put(who.getUUID(), now);
		waveTicks = WAVE_TICKS;
		level().broadcastEntityEvent(this, WAVE);
	}

	@Override
	public void handleEntityEvent(byte id) {
		switch (id) {
			case ATTACK -> attackTicks = ATTACK_TICKS;
			case WAVE -> waveTicks = WAVE_TICKS;
			default -> super.handleEntityEvent(id);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		waveTicks = Math.max(0, waveTicks - 1);
		attackTicks = Math.max(0, attackTicks - 1);
	}

	/** Ticks of the wave left, for drawing (0: not waving). */
	public float waveLeft(float partialTick) {
		return Math.max(0, waveTicks - partialTick);
	}

	public float attackLeft(float partialTick) {
		return Math.max(0, attackTicks - partialTick);
	}

	/** A swipe with both stick arms: knocks back, and leaves the mob chilled and slow. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		level.broadcastEntityEvent(this, ATTACK);
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living) {
			living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this);
			level.sendParticles(ParticleTypes.ITEM_SNOWBALL, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
		}
		playSound(SoundEvents.SNOW_BREAK, 1, 0.8F);
		return hit;
	}

	/** A snowball patches it up; sneaking with an empty hand takes the hat off, and it's a snowman you built again. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (stack.is(Items.SNOWBALL) && getHealth() < getMaxHealth()) {
			if (level() instanceof ServerLevel level) {
				heal(SNOWBALL_HEALS);
				stack.consume(1, player);
				level.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY(0.6), getZ(), 10, 0.3, 0.4, 0.3, 0.05);
				playSound(SoundEvents.SNOW_PLACE, 1, 1);
			}
			return InteractionResult.SUCCESS;
		}
		if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && player.isSecondaryUseActive()) {
			if (level() instanceof ServerLevel level && isAlive()) {
				BlockPos pos = blockPosition();
				if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.above()).canBeReplaced()
						|| !level.getFluidState(pos).isEmpty() || !player.mayUseItemAt(pos, net.minecraft.core.Direction.UP, stack)) {
					player.sendOverlayMessage(Component.translatable("message.xmas.snowman_no_room"));
					return InteractionResult.FAIL;
				}
				ItemStack hat = hatItem();
				discard();
				SnowmanBlock.place(level, pos, yBodyRot, SnowPart.ALL);
				player.setItemInHand(hand, hat);
				level.playSound(null, pos, SoundEvents.SNOW_PLACE, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 0.8F);
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	/** Its hat, carrying its name if it has one. */
	ItemStack hatItem() {
		ItemStack hat = new ItemStack(hat() == Hat.BONNET ? ModItems.BONNET : ModItems.TOP_HAT);
		if (hasCustomName()) {
			hat.set(DataComponents.CUSTOM_NAME, getCustomName());
		}
		return hat;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		spawnAtLocation(level, hatItem());
		spawnAtLocation(level, new ItemStack(Items.SNOWBALL, 4 + random.nextInt(5)));
		for (SnowPart p : SnowPart.values()) {
			spawnAtLocation(level, p.item());
		}
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SNOW_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SNOW_GOLEM_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.SNOW_STEP, 0.15F, 0.9F);
	}
}
