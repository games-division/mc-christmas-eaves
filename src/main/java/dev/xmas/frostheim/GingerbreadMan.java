// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import dev.xmas.Xmas;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModEntities;
import dev.xmas.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A gingerbread man of the candy forest (owner), as tall as you are. By day he stands among the trees like a decoration until someone comes
 * close or breaks a tree; after dark they're all awake. He crumbles as he's hurt, first an arm and then a leg, and hops after you on the other.
 * Water makes him soggy and slow, and a bucket of milk stops him (proposed).
 */
public class GingerbreadMan extends Monster {
	private static final EntityDataAccessor<Boolean> AWAKE = SynchedEntityData.defineId(GingerbreadMan.class, EntityDataSerializers.BOOLEAN);
	/** Drawn darker; the slowness itself is the server's business. */
	private static final EntityDataAccessor<Boolean> SOGGY = SynchedEntityData.defineId(GingerbreadMan.class, EntityDataSerializers.BOOLEAN);
	private static final TagKey<Block> TREES = TagKey.create(Registries.BLOCK, Xmas.id("wakes_gingerbread_men"));
	public static final int LOOKS = 4;
	static final double WAKES = 5, WAKES_SNEAKING = 2, HEARS = 16, MILK_REACHES = 3;
	static final int SOAKED = 200, MILKED = 1_200, DOZES_OFF = 400, CROWD = 5, ABOUT = 8, EVERY = 60;
	private static final ResourceKey<Biome> FOREST = ResourceKey.create(Registries.BIOME, Xmas.id("candy_forest"));
	private static final AttributeModifier WET = new AttributeModifier(Xmas.id("soggy"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
			ONE_LEG = new AttributeModifier(Xmas.id("one_leg"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
			ONE_ARM = new AttributeModifier(Xmas.id("one_arm"), -0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	private int soggy, milked, idle;

	public GingerbreadMan(EntityType<? extends GingerbreadMan> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 24);
	}

	public static void init() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (!(level instanceof ServerLevel in) || player.isCreative() || !state.is(TREES)) return;
			for (GingerbreadMan one : in.getEntitiesOfClass(GingerbreadMan.class, new AABB(pos).inflate(HEARS))) one.wake();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.getTickCount() % EVERY == 0 ? server.getLevel(Frostheim.LEVEL) : null;
			if (level != null) standAbout(level);
		});
	}

	/**
	 * By day the monsters in the caves below leave no room for any up here, so a few are stood among the trees round each player, out of sight.
	 */
	private static void standAbout(ServerLevel level) {
		if (!level.isSpawningMonsters() || level.getDifficulty() == Difficulty.PEACEFUL) return;
		RandomSource random = level.getRandom();
		for (Player player : level.players()) {
			if (player.isSpectator() || !level.getBiome(player.blockPosition()).is(FOREST)) continue;
			if (level.getEntitiesOfClass(GingerbreadMan.class, player.getBoundingBox().inflate(64)).size() >= ABOUT) continue;
			for (int tries = 0; tries < 8; tries++) {
				double way = random.nextDouble() * Math.PI * 2, far = 24 + random.nextInt(32);
				BlockPos at = BlockPos.containing(player.getX() + Math.cos(way) * far, 0, player.getZ() + Math.sin(way) * far);
				if (!level.canSpawnEntitiesInChunk(net.minecraft.world.level.ChunkPos.containing(at))) continue;
				at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
				EntityType<GingerbreadMan> type = ModEntities.GINGERBREAD_MAN;
				if (!level.getBiome(at).is(FOREST) || !SpawnPlacements.isSpawnPositionOk(type, level, at)
						|| !SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, at, random)
						|| !level.noCollision(type.getSpawnAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5)) || seen(level, at)) continue;
				type.spawn(level, at, EntitySpawnReason.NATURAL);
				break;
			}
		}
	}

	private static boolean seen(ServerLevel level, BlockPos at) {
		Vec3 face = Vec3.atBottomCenterOf(at).add(0, 1.6, 0);
		for (Player p : level.players()) {
			double far = p.getEyePosition().distanceTo(face);
			if (far < 20 || far < 80 && level.clip(new ClipContext(p.getEyePosition(), face, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return true;
		}
		return false;
	}

	/** Day and night, on top of the land, and never too many together: they don't mind the light, so nothing else would hold them back. */
	public static boolean canSpawn(EntityType<GingerbreadMan> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (level.getDifficulty() == Difficulty.PEACEFUL || !checkMobSpawnRules(type, level, reason, pos, random)) return false;
		return EntitySpawnReason.isSpawner(reason)
				|| level.canSeeSky(pos) && level.getEntitiesOfClass(GingerbreadMan.class, new AABB(pos).inflate(24)).size() < CROWD;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, false));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, GingerbreadMan.class).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(AWAKE, false);
		data.define(SOGGY, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("awake", awake());
		out.putInt("soggy", soggy);
		out.putInt("milked", milked);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(AWAKE, in.getBooleanOr("awake", false));
		soggy = in.getIntOr("soggy", 0);
		milked = in.getIntOr("milked", 0);
		crumble();
	}

	// ------------------------------------------------------------------ as drawn

	public boolean awake() {
		return entityData.get(AWAKE);
	}

	public boolean soggy() {
		return entityData.get(SOGGY);
	}

	/** Which of the four he was iced as. */
	public int look() {
		return Math.floorMod(getUUID().hashCode(), LOOKS);
	}

	/** Which side goes first. */
	public boolean leftFirst() {
		return (getUUID().hashCode() & 4) != 0;
	}

	/** 0 whole, 1 without an arm, 2 without a leg as well. Nothing mends him, so his health says which. */
	public int lost() {
		return lost(getHealth(), getMaxHealth());
	}

	public static int lost(float health, float whole) {
		return health <= whole / 3 ? 2 : health <= whole * 2 / 3 ? 1 : 0;
	}

	// ------------------------------------------------------------------ awake and asleep

	public void wake() {
		if (milked > 0 || awake() || !isAlive()) return;
		entityData.set(AWAKE, true);
		idle = 0;
		playSound(ModSounds.GINGERBREAD_WAKE, 1, 0.9F + random.nextFloat() * 0.2F);
	}

	/** Standing stock still is all he does asleep, or full of milk. */
	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || !awake();
	}

	@Override
	public void setTarget(@Nullable LivingEntity target) {
		if (target != null) {
			if (milked > 0) return;
			wake();
		}
		super.setTarget(target);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || !isAlive() || isNoAi()) return;
		if (isInWaterOrRain()) soggy = SOAKED;
		else if (soggy > 0) soggy--;
		if (soggy() != soggy > 0) {
			entityData.set(SOGGY, soggy > 0);
			set(Attributes.MOVEMENT_SPEED, WET, soggy > 0);
		}
		if (milked > 0) {
			if (--milked % 20 == 0) level.sendParticles(ParticleTypes.FALLING_WATER, getX(), getY() + 1.6, getZ(), 3, 0.25, 0.2, 0.15, 0);
			return;
		}
		boolean dark = level.isDarkOutside();
		if (!awake()) {
			if (dark || tickCount % 5 == 0 && level.getNearestPlayer(getX(), getY(), getZ(), WAKES, this::notices) != null) wake();
		} else if (dark || getTarget() != null) idle = 0;
		else if (++idle >= DOZES_OFF) {
			getNavigation().stop();
			entityData.set(AWAKE, false);
		}
		if (awake() && lost() == 2 && onGround() && getDeltaMovement().horizontalDistanceSqr() > 1.0E-4) {
			setDeltaMovement(getDeltaMovement().x, 0.26, getDeltaMovement().z);
			needsSync = true;
		}
	}

	private boolean notices(net.minecraft.world.entity.Entity who) {
		return who instanceof Player p && canAttack(p) && !p.isSpectator() && !p.isCreative() && (!p.isShiftKeyDown() || distanceToSqr(p) < WAKES_SNEAKING * WAKES_SNEAKING) && hasLineOfSight(p);
	}

	private void set(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> of, AttributeModifier how, boolean on) {
		var at = getAttribute(of);
		if (at == null) return;
		if (on) at.addOrUpdateTransientModifier(how);
		else at.removeModifier(how.id());
	}

	// ------------------------------------------------------------------ crumbling

	private void crumble() {
		set(Attributes.ATTACK_DAMAGE, ONE_ARM, lost() > 0);
		set(Attributes.MOVEMENT_SPEED, ONE_LEG, lost() > 1);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		int before = lost();
		boolean hurt = super.hurtServer(level, source, amount);
		if (!hurt) return false;
		wake();
		if (lost() > before) {
			crumble();
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.GINGERBREAD_BLOCK.defaultBlockState()), getX(), getY() + (lost() == 2 ? 0.5 : 1.2), getZ(), 24, 0.3, 0.3, 0.3, 0.05);
			playSound(ModSounds.GINGERBREAD_CRUMBLE, 1, 0.9F + random.nextFloat() * 0.2F);
		}
		return true;
	}

	/** Nothing like a glass of milk: a bucket over one stops him, and any other close by. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!held.is(Items.MILK_BUCKET)) return super.mobInteract(player, hand);
		if (level() instanceof ServerLevel level) {
			for (GingerbreadMan one : level.getEntitiesOfClass(GingerbreadMan.class, getBoundingBox().inflate(MILK_REACHES))) one.milk();
			level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1.5, getZ(), 40, 0.5, 0.5, 0.5, 0.1);
			playSound(SoundEvents.BUCKET_EMPTY, 1, 1);
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
		}
		return InteractionResult.SUCCESS;
	}

	private void milk() {
		setTarget(null);
		getNavigation().stop();
		entityData.set(AWAKE, false);
		milked = MILKED;
		soggy = MILKED;
	}

	public boolean milked() {
		return milked > 0;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return awake() ? ModSounds.GINGERBREAD_AMBIENT : null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.GINGERBREAD_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.GINGERBREAD_CRUMBLE;
	}
}
