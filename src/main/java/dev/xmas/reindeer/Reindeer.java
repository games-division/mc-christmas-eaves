// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.reindeer;

import dev.xmas.Xmas;
import dev.xmas.registry.ModEntities;
import dev.xmas.village.Stable;
import dev.xmas.village.Village;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A reindeer. Wild ones roam in herds, and are tamed, saddled, ridden and bred as horses are, but are quicker over snow and
 * ice and don't sink into powder snow. Santa's nine stand in their stalls, put there by {@link Stable}: they can't be taken
 * or ridden, and what Rudolph eats changes the colour of his nose ({@link Nose}).
 */
public class Reindeer extends AbstractHorse {
	public static final List<String> SANTAS = List.of("Dasher", "Dancer", "Prancer", "Vixen", "Comet", "Cupid", "Donner", "Blitzen", "Rudolph");
	private static final int RUDOLPH = SANTAS.size() - 1, WILD = -1;
	/** Brown, dark, grey and white, as drawn by tools/build_textures.py. */
	public static final int COATS = 4;
	private static final int[] SANTAS_COATS = {0, 1, 2, 0, 1, 3, 2, 1, 0};

	private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM, Xmas.id("reindeer_food"));
	private static final TagKey<Block> SNOWY = TagKey.create(Registries.BLOCK, Xmas.id("reindeer_quick_on"));
	private static final TagKey<Block> ROAMS = TagKey.create(Registries.BLOCK, Xmas.id("reindeer_spawnable_on"));
	/** Proposed: how much quicker with a rider on snow or ice. */
	private static final float ON_SNOW = 1.3F;

	private static final EntityDataAccessor<Integer> COAT = SynchedEntityData.defineId(Reindeer.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SANTAS_NUMBER = SynchedEntityData.defineId(Reindeer.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> NOSE = SynchedEntityData.defineId(Reindeer.class, EntityDataSerializers.INT);

	private @Nullable Vec3 stall;
	private float facing;
	private int village;
	/** On the client: what's drawn, a little behind {@link #NOSE} so that it fades from one to the next. */
	private int shown = Nose.RED.colour(0), shownBefore = shown;

	public Reindeer(EntityType<? extends Reindeer> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(COAT, 0);
		data.define(SANTAS_NUMBER, WILD);
		data.define(NOSE, 0);
	}

	public int coat() {
		return Math.floorMod(entityData.get(COAT), COATS);
	}

	/** One of the nine. */
	public boolean santas() {
		return entityData.get(SANTAS_NUMBER) != WILD;
	}

	public boolean rudolph() {
		return entityData.get(SANTAS_NUMBER) == RUDOLPH;
	}

	public Nose nose() {
		return Nose.of(entityData.get(NOSE));
	}

	public void setNose(Nose nose) {
		entityData.set(NOSE, nose.ordinal());
	}

	/** On the client: the colour to draw. */
	public int noseColour(float partialTick) {
		return ARGB.srgbLerp(partialTick, shownBefore, shown);
	}

	// ------------------------------------------------------------------ Santa's

	/** Puts one of Santa's in its stall, for as long as somebody's near. */
	public void settle(int number, int village, Vec3 stall, float facing) {
		this.stall = stall;
		this.facing = facing;
		this.village = village;
		entityData.set(SANTAS_NUMBER, number);
		entityData.set(COAT, SANTAS_COATS[number]);
		setCustomName(Component.literal(SANTAS.get(number)));
		snapTo(stall.x, stall.y, stall.z, facing, 0);
		setYHeadRot(facing);
		setYBodyRot(facing);
		goalSelector.removeAllGoals(goal -> true);
		goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8, 0.1F));
		goalSelector.addGoal(2, new RandomLookAroundGoal(this));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (stall == null) return;
		if (position().distanceToSqr(stall) > 0.01) {
			snapTo(stall.x, stall.y, stall.z, facing, getXRot());
			setDeltaMovement(Vec3.ZERO);
		}
		setYRot(facing);
	}

	/** They keep facing out of the stall, and only turn their heads. */
	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				if (santas()) yBodyRot = getYRot();
				else super.clientTick();
			}
		};
	}

	/** One of Santa's, given something to eat over the gate. */
	public void munch(ServerLevel level, net.minecraft.world.item.Item food) {
		if (!santas()) return;
		Vec3 mouth = position().add(Vec3.directionFromRotation(0, facing).scale(1.7)).add(0, 1.8, 0);
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food), mouth.x, mouth.y, mouth.z, 8, 0.1, 0.1, 0.1, 0.04);
		level.sendParticles(ParticleTypes.HEART, mouth.x, mouth.y + 0.5, mouth.z, 3, 0.3, 0.2, 0.3, 0);
		playSound(SoundEvents.CAMEL_EAT, 1, 0.9F + random.nextFloat() * 0.2F);
	}

	private InteractionResult feed(Player player, InteractionHand hand) {
		ItemStack food = player.getItemInHand(hand);
		Nose nose = rudolph() ? Nose.from(food) : null;
		if (nose == null && !isFood(food)) return InteractionResult.PASS;
		if (!(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		munch(level, food.getItem());
		usePlayerItem(player, hand, food);
		heal(4);
		if (nose != null) {
			setNose(nose);
			Stable.fed(level, village, nose);
			if (nose != Nose.RED) playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.8F + random.nextFloat() * 0.4F);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public boolean shouldBeSaved() {
		return !santas() && super.shouldBeSaved();
	}

	@Override
	public boolean canBeLeashed() {
		return !santas() && super.canBeLeashed();
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return !santas() && super.canUsePortal(ignorePassenger);
	}

	@Override
	public boolean isPushable() {
		return !santas() && super.isPushable();
	}

	@Override
	protected boolean canPerformRearing() {
		return entityData == null || !santas();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && santas() && amount > 0 && source.getEntity() instanceof ServerPlayer player && !player.isCreative()) Stable.wronged(level, village, player);
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		if (level() instanceof ServerLevel level && santas()) Stable.died(level, village, entityData.get(SANTAS_NUMBER));
		super.die(source);
	}

	@Override
	protected boolean shouldDropLoot(ServerLevel level) {
		return !santas() && super.shouldDropLoot(level);
	}

	// ------------------------------------------------------------------ all of them

	@Override
	protected void addBehaviourGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new PanicGoal(this, 1.3) {
			@Override
			public boolean shouldPanic() {
				return !isMobControlled() && super.shouldPanic();
			}
		});
		goalSelector.addGoal(3, new TemptGoal(this, 1.2, this::isFood, false));
	}

	/** Santa's have their hay behind them, and would put their antlers through the gate. */
	@Override
	public boolean canEatGrass() {
		return !santas() && super.canEatGrass();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && rudolph()) {
			shownBefore = shown;
			shown = tickCount < 5 ? nose().colour(tickCount) : ARGB.srgbLerp(0.25F, shown, nose().colour(tickCount));
			if (tickCount < 5) shownBefore = shown;
		}
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(FOOD);
	}

	/** What a horse doesn't eat: berries, moss and lichen. */
	@Override
	protected boolean handleEating(Player player, ItemStack stack) {
		// Wheat will do to breed them (owner, 2027-01-01), as well as a horse's golden carrots and apples.
		if (stack.is(net.minecraft.world.item.Items.WHEAT) && isTamed() && !isBaby() && getAge() == 0 && !isInLove() && getHealth() >= getMaxHealth()) {
			if (!level().isClientSide()) setInLove(player);
			playSound(SoundEvents.CAMEL_EAT, 1, 1);
			return true;
		}
		if (stack.is(net.minecraft.tags.ItemTags.HORSE_FOOD)) return super.handleEating(player, stack);
		boolean ate = false;
		if (getHealth() < getMaxHealth()) {
			heal(2);
			ate = true;
		}
		if (isBaby()) {
			if (!level().isClientSide()) ageUp(60);
			ate = true;
		}
		if (!isTamed() && getTemper() < getMaxTemper()) {
			if (!level().isClientSide()) modifyTemper(3);
			ate = true;
		}
		if (ate) playSound(SoundEvents.CAMEL_EAT, 1, 1);
		return ate;
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (santas()) return feed(player, hand);
		ItemStack stack = player.getItemInHand(hand);
		if (!isVehicle() && !(isTamed() && player.isSecondaryUseActive()) && !stack.isEmpty()) {
			if (isFood(stack)) return fedFood(player, stack);
			if (!isTamed() && !isBaby()) {
				makeMad();
				return InteractionResult.SUCCESS;
			}
		}
		return super.mobInteract(player, hand);
	}

	@Override
	protected void randomizeAttributes(RandomSource random) {
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(generateMaxHealth(random::nextInt));
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(generateSpeed(random::nextDouble));
		getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(generateJumpStrength(random::nextDouble));
	}

	@Override
	protected float getRiddenSpeed(Player rider) {
		BlockPos under = getOnPos();
		boolean snow = level().getBlockState(under).is(SNOWY) || level().getBlockState(under.above()).is(SNOWY);
		return super.getRiddenSpeed(rider) * (snow ? ON_SNOW : 1);
	}

	/** Snow, frozen ground and grass, in the light. None wander into Santa's village, where his own are. */
	public static boolean canSpawn(EntityType<Reindeer> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		return level.getBlockState(pos.below()).is(ROAMS) && (EntitySpawnReason.ignoresLightRequirements(reason) || isBrightEnoughToSpawn(level, pos))
				&& !Village.covers(level.getLevel(), pos);
	}

	/** One coat for most of a herd, and the odd other. */
	private static final class Herd extends AgeableMob.AgeableMobGroupData {
		private final int coat;

		Herd(int coat) {
			super(0.2F);
			this.coat = coat;
		}
	}

	private static int anyCoat(RandomSource random) {
		return new int[] {0, 0, 0, 1, 1, 2, 2, 3}[random.nextInt(8)];
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
		RandomSource random = level.getRandom();
		if (!(group instanceof Herd)) group = new Herd(anyCoat(random));
		entityData.set(COAT, random.nextInt(4) == 0 ? anyCoat(random) : ((Herd) group).coat);
		return super.finalizeSpawn(level, difficulty, reason, group);
	}

	@Override
	public boolean canMate(Animal partner) {
		return partner != this && partner instanceof Reindeer other && canParent() && other.canParent();
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		Reindeer calf = ModEntities.REINDEER.create(level, EntitySpawnReason.BREEDING);
		if (calf != null) {
			calf.entityData.set(COAT, random.nextBoolean() || !(partner instanceof Reindeer other) ? coat() : other.coat());
			setOffspringAttributes(partner, calf);
		}
		return calf;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("Coat", coat());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(COAT, in.getIntOr("Coat", 0));
	}

	/** Low grunts, the nearest thing the game has. */
	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.CAMEL_AMBIENT;
	}

	@Override
	protected SoundEvent getAngrySound() {
		return SoundEvents.CAMEL_HURT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.CAMEL_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.CAMEL_DEATH;
	}

	@Override
	protected SoundEvent getEatingSound() {
		return SoundEvents.CAMEL_EAT;
	}
}
