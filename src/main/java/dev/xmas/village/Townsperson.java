// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.door.GrandDoorBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Santa, Mrs Claus or an elf. One who lives in the village ({@link Townsfolk}) has a day of their own there: they walk the
 * ways worked out for them when the village was designed, opening doors as they come to them, and never have to find a way.
 * One from a spawn egg only wanders about, and is saved with the world as any other mob is.
 */
public class Townsperson extends PathfinderMob implements Merchant {
	private static final EntityDataAccessor<Integer> DOING = SynchedEntityData.defineId(Townsperson.class, EntityDataSerializers.INT);
	/** How an elf looks: a number that picks the skin, hair and clothes. */
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Townsperson.class, EntityDataSerializers.INT);
	/** Which of the maypole's ribbons they have. */
	private static final EntityDataAccessor<Integer> RIBBON = SynchedEntityData.defineId(Townsperson.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> ANGRY = SynchedEntityData.defineId(Townsperson.class, EntityDataSerializers.BOOLEAN);
	private static final byte WAVE = 90;
	public static final int WAVE_TICKS = 40;
	/** They wave at the same person again after this long. */
	private static final int GREET_AGAIN = 20 * 60 * 5;
	/** No nearer to the next corner for this long, and they're put there. */
	private static final int STUCK = 100;
	/** Can't find the way back after a fight for this long, and they're put back. */
	private static final int GIVE_UP = 600;
	/** A snowball fight goes on this long after the player's last throw, and those this near join in. */
	static final int PLAY = 400;
	private static final int JOIN_IN = 14;
	private static final float THROW = 1.4F;
	/** How many things each job has to say, and anybody has. */
	static final int LINES = 2, SMALL_TALK = 6, CROSS_WORDS = 3;
	static final int WAY_LINES = 4;
	/** Deck the Halls, as note block pitches (0 is F sharp), a beat each; -1 holds the note before. */
	private static final int[] CAROL = {13, -1, -1, 11, 9, -1, 8, -1, 6, -1, 8, -1, 9, -1, 6, -1, 8, 9, 11, 8, 9, -1, -1, 8, 6, -1, 5, -1, 6, -1, -1, -1};
	private static final int BEAT = 5;
	/** Here We Go Round the Mulberry Bush, six to the bar, for the maypole. */
	private static final int[] JIG = {6, -1, 6, 6, -1, 10, 13, 13, 10, 6, -1, 6, 8, 8, 8, 8, -1, 8, 5, 5, 3, 1, -1, -1,
			6, -1, 6, 6, -1, 10, 13, 13, 10, 6, -1, 6, 8, -1, 8, 1, 3, 5, 6, -1, -1, 6, -1, -1};
	private static final int JIG_BEAT = 4;

	private Townsfolk.@Nullable Resident resident;
	private Village.@Nullable Site site;
	private int number, place, next, wait;
	/** The way being walked, how far along it they are, and how long they've made no headway. */
	private int @Nullable [] way;
	private int corner, still;
	private double nearest;
	private int waveTicks, pause;
	/** Off their usual round, because of a fight or a knock, and for how long they've been trying to get back. */
	private boolean astray;
	private int home;
	/** How much longer their snowball fight lasts, with whom, and who gets the next one, when. */
	private int play, throwIn;
	private @Nullable Player rival;
	private @Nullable LivingEntity foe;
	/** Who's at their counter. */
	private @Nullable Player customer;
	private int lastSaid;
	private final Map<UUID, Long> greeted = new HashMap<>();

	public Townsperson(EntityType<? extends Townsperson> type, Level level) {
		super(type, level);
		moveControl = new Walk(this);
		for (EquipmentSlot slot : EquipmentSlot.values()) setDropChance(slot, 0);
		if (!level.isClientSide()) entityData.set(LOOK, random.nextInt(1 << 20));
	}

	/** Santa and Mrs Claus are no ordinary folk: they have as much health as the Ender Dragon (owner, 2026-12-31). */
	public static AttributeSupplier.Builder createAttributes(EntityType<?> type) {
		boolean elf = type == dev.xmas.registry.ModEntities.ELF, santa = type == dev.xmas.registry.ModEntities.SANTA;
		// Steps are walked up, not jumped.
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, elf ? 20 : 200).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.STEP_HEIGHT, 1.0)
				.add(Attributes.FOLLOW_RANGE, Townsfolk.CHASE).add(Attributes.ATTACK_DAMAGE, elf ? 3 : santa ? 10 : 8).add(Attributes.KNOCKBACK_RESISTANCE, elf ? 0 : 0.8);
	}

	/** Straight for where they're going: the ways have no jumps in them, and stairs would set off the usual kind of walk's. */
	private static final class Walk extends MoveControl<Townsperson> {
		Walk(Townsperson mob) {
			super(mob);
		}

		@Override
		public void tick() {
			if (mob.resident == null || mob.astray) {
				super.tick();
				return;
			}
			if (operation != Operation.MOVE_TO) {
				mob.setZza(0);
				mob.setSpeed(0);
				return;
			}
			operation = Operation.WAIT;
			double x = wantedX - mob.getX(), z = wantedZ - mob.getZ();
			mob.setYRot(rotlerp(mob.getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90, 30));
			mob.setSpeed((float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
		}
	}

	@Override
	protected void registerGoals() { // mostly for those with nowhere to be
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.35, true));
		targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return resident == null && super.canUse();
			}

			@Override
			protected void alertOther(Mob other, LivingEntity by) {
				if (other instanceof Townsperson t && t.resident == null) super.alertOther(other, by);
			}
		}.setAlertOthers());
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8) {
			@Override
			public boolean canUse() {
				return resident == null && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8) {
			@Override
			public boolean canUse() {
				return !isSleeping() && super.canUse();
			}
		});
		goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
			@Override
			public boolean canUse() {
				return resident == null && super.canUse();
			}
		});
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DOING, 0);
		builder.define(LOOK, 0);
		builder.define(ANGRY, false);
		builder.define(RIBBON, 0);
	}

	public Doing doing() {
		return Doing.values()[Mth.clamp(entityData.get(DOING), 0, Doing.values().length - 1)];
	}

	/** Which dancer they are, round the maypole. */
	public int ribbon() {
		return entityData.get(RIBBON);
	}

	private void setDoing(Doing doing) {
		if (doing() != doing) entityData.set(DOING, doing.ordinal());
	}

	public int look() {
		return entityData.get(LOOK);
	}

	Village.@Nullable Site site() {
		return site;
	}

	boolean walking() {
		return way != null || astray;
	}

	/** Out of the gates, with the rest of the day off. */
	boolean goneHome() {
		return doing() == Doing.AWAY && level() instanceof ServerLevel in && resident.start(Townsfolk.time(in, number)) < 0;
	}

	Townsfolk.@Nullable Resident resident() {
		return resident;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("look", look());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(LOOK, in.getIntOr("look", 0));
	}

	/** Those who live here come and go with whoever is near to see them. */
	@Override
	public boolean shouldBeSaved() {
		return resident == null && super.shouldBeSaved();
	}

	// ------------------------------------------------------------------ their day

	/** Someone who lives here, at one of their places. */
	void settle(Townsfolk.Resident who, int number, Village.Site site, int place) {
		resident = who;
		this.number = number;
		this.site = site;
		entityData.set(LOOK, look(who.job(), number));
		setCustomName(Component.literal(who.name()));
		setPersistenceRequired();
		getNavigation().setCanOpenDoors(true);
		Townsfolk.Place p = who.places().get(place);
		BlockPos at = onPlan(p.at());
		snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw(p), 0);
		arrive(place);
	}

	/** What they make things with: Santa's are mostly lists. */
	private static ItemStack tools(String job) {
		return Doing.stack(switch (job) {
			case "santa", "clerk", "librarian" -> "minecraft:feather";
			case "mrs_claus", "baker", "cook", "confectioner", "cocoa_maker", "innkeeper" -> "minecraft:bowl";
			default -> "minecraft:stick";
		});
	}

	/** Skin, hair, clothes and whether it's long hair, the beard or neither, as TownspersonRenderer takes it apart. */
	static int look(String job, int number) {
		int clothes = switch (job) {
			case "baker", "cook", "confectioner", "cocoa_maker", "innkeeper" -> 8;
			case "toymaker", "glassblower", "bellfounder", "clockmaker", "armourer", "star_maker", "potter" -> 9;
			default -> number * 5 % 8;
		};
		return number * 7 % 4 | number * 11 % 5 << 2 | clothes << 5 | number * 3 % 4 << 9;
	}

	private BlockPos onPlan(BlockPos p) {
		return site.onPlan(p.getX(), p.getY(), p.getZ());
	}

	private float yaw(Townsfolk.Place p) {
		return Mth.wrapDegrees(p.yaw() + 90 * site.turns());
	}

	private void arrive(int at) {
		place = at;
		way = null;
		Townsfolk.Place p = resident.places().get(at);
		wait = random.nextIntBetweenInclusive(p.least(), Math.max(p.least(), p.most()));
		setDoing(p.doing());
		setItemSlot(EquipmentSlot.MAINHAND, p.doing() == Doing.MAKE ? tools(resident.job()) : p.doing().held());
		if (p.doing() == Doing.DANCE) entityData.set(RIBBON, p.yaw() / 45);
		else setYRot(yaw(p));
		if (p.on() == null) return;
		BlockPos on = onPlan(p.on());
		if (p.doing() == Doing.SLEEP) {
			// Not startSleeping: the bed would be left taken when they're not saved with it.
			if (!(level().getBlockState(on).getBlock() instanceof net.minecraft.world.level.block.BedBlock)) return;
			setPose(Pose.SLEEPING);
			setPos(on.getX() + 0.5, on.getY() + 0.6875, on.getZ() + 0.5);
			setSleepingPos(on);
		} else {
			noPhysics = true;
			setNoGravity(true);
			float turn = yaw(p) * Mth.DEG_TO_RAD;
			setPos(on.getX() + 0.5 - Mth.sin(turn) * 0.1, on.getY() + 0.5 - seat(), on.getZ() + 0.5 + Mth.cos(turn) * 0.1);
		}
		setDeltaMovement(0, 0, 0);
	}

	/** How far their feet are below what they're sitting on, with their legs out in front. */
	private double seat() {
		return getType() == dev.xmas.registry.ModEntities.ELF ? 0.2 : getType() == dev.xmas.registry.ModEntities.SANTA ? 0.5 : 0.55;
	}

	/** Up from a chair or out of bed. */
	private void getUp() {
		if (!isSleeping() && !noPhysics) return;
		if (isSleeping()) {
			clearSleepingPos();
			setPose(Pose.STANDING);
		}
		noPhysics = false;
		setNoGravity(false);
		BlockPos at = onPlan(resident.places().get(place).at());
		setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
	}

	@Override
	public void stopSleeping() { // the game does this if the bed has gone, or they're hit
		if (resident == null) super.stopSleeping();
		else disturbed();
	}

	private void leave(int to) {
		int[] by = resident.way(place, to);
		boolean here = resident.places().get(place).at().equals(resident.places().get(to).at());
		getUp();
		if (by == null || here) { // the time was changed: they're simply there
			BlockPos at = onPlan(resident.places().get(to).at());
			snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, getYRot(), 0);
			arrive(to);
			return;
		}
		next = to;
		way = by;
		corner = 1;
		still = 0;
		nearest = Double.MAX_VALUE;
		boolean skating = resident.places().get(place).doing() == Doing.SKATE && resident.places().get(to).doing() == Doing.SKATE;
		setDoing(skating ? Doing.SKATE : Doing.WALK);
		setItemSlot(EquipmentSlot.MAINHAND, skating ? ItemStack.EMPTY : Doing.stack(resident.tool()));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (resident == null || site == null) {
			entityData.set(ANGRY, getTarget() != null);
			if (playing()) snowballFight(level);
			else if (tickCount % 20 == 0 && !angry()) greet(level);
			return;
		}
		if (fight(level)) {
			play = 0;
			return;
		}
		if (playing()) {
			snowballFight(level);
			return;
		}
		if (tickCount % 20 == 0 && !isSleeping() && !angry()) greet(level);
		if (customer != null) {
			getNavigation().stop();
			getLookControl().setLookAt(customer, 30, 30);
			return;
		}
		if (astray) {
			goHome(level);
			return;
		}
		if (pause > 0) {
			pause--;
			return;
		}
		if (way != null) {
			walk(level);
			return;
		}
		Townsfolk.Shift now = resident.day().get(resident.shift(Townsfolk.time(level, number)));
		int at = -1;
		for (int i = 0; i < now.places().length; i++) if (now.places()[i] == place) at = i;
		if (at < 0) {
			leave(now.places()[0]);
		} else if (--wait <= 0 && now.places().length > 1) {
			leave(now.places()[(at + 1) % now.places().length]);
		} else {
			work(level);
		}
	}

	private void walk(ServerLevel level) {
		BlockPos to = corner * 3 < way.length ? onPlan(new BlockPos(way[corner * 3], way[corner * 3 + 1], way[corner * 3 + 2])) : null;
		if (to == null) {
			arrive(next);
			return;
		}
		double x = to.getX() + 0.5 - getX(), z = to.getZ() + 0.5 - getZ(), far = Math.sqrt(x * x + z * z);
		boolean skating = doing() == Doing.SKATE;
		if (far < (skating ? 0.9 : 0.25)) {
			corner++;
			still = 0;
			nearest = Double.MAX_VALUE;
			return;
		}
		if (far < nearest - 0.05) {
			nearest = far;
			still = 0;
		} else if (++still > STUCK) { // something's been put in the way
			snapTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, getYRot(), 0);
			setDeltaMovement(0, 0, 0);
			still = 0;
			return;
		}
		openAhead(level, x / far, z / far);
		getMoveControl().setWantedPosition(to.getX() + 0.5, getY(), to.getZ() + 0.5, skating ? 1.5 : 1);
	}

	private void openAhead(ServerLevel level, double x, double z) {
		if (tickCount % 4 != 0) return;
		for (double d = 0; d <= 2; d += 0.5) {
			BlockPos pos = BlockPos.containing(getX() + x * d, getY() + 0.2, getZ() + z * d);
			BlockState state = level.getBlockState(pos);
			BlockPos hinge = null;
			if (state.getBlock() instanceof DoorBlock door && DoorBlock.isWoodenDoor(state) && !door.isOpen(state)) {
				if (d > 1.5) continue;
				door.setOpen(this, level, state, pos, true);
				hinge = pos;
			} else if (state.getBlock() instanceof GrandDoorBlock door) {
				hinge = door.swing(level, pos, true);
			}
			if (hinge != null) {
				Townsfolk.opened(hinge);
				return;
			}
		}
	}

	/** The noises and bits that fly off, now and then. */
	private void work(ServerLevel level) {
		Townsfolk.Place p = resident.places().get(place);
		if (p.doing() == Doing.DANCE) {
			dance(level, p);
			return;
		}
		if (p.on() == null) {
			if (Math.abs(getX() - onPlan(p.at()).getX() - 0.5) + Math.abs(getZ() - onPlan(p.at()).getZ() - 0.5) > 2) { // shoved, or knocked
				disturbed();
				return;
			}
			float want = yaw(p);
			if (!getLookControl().isLookingAtTarget()) setYRot(Mth.approachDegrees(getYRot(), want, 10));
			yBodyRot = Mth.approachDegrees(yBodyRot, want, 10);
		} else if (!isSleeping()) {
			setYRot(yaw(p));
			yBodyRot = yaw(p);
		}
		double ahead = 0.6, x = getX() - Mth.sin(yBodyRot * Mth.DEG_TO_RAD) * ahead, z = getZ() + Mth.cos(yBodyRot * Mth.DEG_TO_RAD) * ahead;
		long t = tickCount + number * 13L;
		switch (p.doing()) {
			case HAMMER -> {
				if (t % 20 == 0 && t % 200 < 120) quietly(SoundEvents.WOOD_HIT, 1.3F);
			}
			case BAKE -> {
				if (t % 30 == 0) level.sendParticles(ParticleTypes.POOF, x, getY() + 1.1, z, 1, 0.1, 0.05, 0.1, 0.01);
			}
			case SWEEP -> {
				if (t % 24 == 0) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), x, getY() + 0.1, z, 6, 0.2, 0.05, 0.2, 0.05);
					quietly(SoundEvents.SNOW_STEP, 1.2F);
				}
			}
			case SEW -> {
				if (t % 60 == 0) quietly(SoundEvents.WOOL_PLACE, 1.4F);
			}
			case PAINT -> {
				if (t % 40 == 0) quietly(SoundEvents.SLIME_SQUISH_SMALL, 1.6F);
			}
			case FEED -> {
				if (t % 60 == 0) {
					for (dev.xmas.reindeer.Reindeer deer : level.getEntitiesOfClass(dev.xmas.reindeer.Reindeer.class, new net.minecraft.world.phys.AABB(x, getY(), z, x, getY() + 1, z).inflate(1.2))) deer.munch(level, Items.WHEAT);
				}
			}
			case DELIVER -> {
				if (wait == 40 || wait == 34 || wait == 28) quietly(SoundEvents.WOOD_HIT, 0.9F);
			}
			case LEAD -> carol(level);
			case PLAY -> {
				if (t % 30 == 0) level.sendParticles(ParticleTypes.NOTE, getX(), getY() + getBbHeight() + 0.6, getZ(), 1, 0.2, 0, 0.2, random.nextFloat());
				if (number % 3 == 0) carol(level); // one tune between them
			}
			case SING -> {
				if (t % 25 == 0) level.sendParticles(ParticleTypes.NOTE, getX(), getY() + getBbHeight() + 0.6, getZ(), 1, 0.2, 0, 0.2, random.nextFloat());
			}
			default -> { }
		}
	}

	/** In and out round the pole, always where the time says they should be, so that they keep together. */
	private void dance(ServerLevel level, Townsfolk.Place p) {
		BlockPos pole = onPlan(p.round() == null ? p.at() : p.round());
		double[] step = Dance.step(level.getGameTime(), ribbon()), soon = Dance.step(level.getGameTime() + 3, ribbon());
		double x = pole.getX() + 0.5 + step[0] - getX(), z = pole.getZ() + 0.5 + step[1] - getZ(), far = Math.sqrt(x * x + z * z);
		if (far > Dance.OUT * 2 + 3) { // knocked right out of it
			disturbed();
			return;
		}
		if (far > 0.001) {
			double go = Math.min(1, Dance.HURRY / far);
			move(net.minecraft.world.entity.MoverType.SELF, new Vec3(x * go, 0, z * go));
		}
		if (far > 1.5) setYRot(rotlerpTo(x, z));
		else setYRot(rotlerpTo(soon[0] - step[0], soon[1] - step[1]));
		yBodyRot = getYRot();
		if (ribbon() == 0) jig(level, pole);
	}

	private float rotlerpTo(double x, double z) {
		return Mth.approachDegrees(getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90, 15);
	}

	private void jig(ServerLevel level, BlockPos pole) {
		if (level.getGameTime() % JIG_BEAT != 0) return;
		int beat = (int) (level.getGameTime() / JIG_BEAT % (JIG.length * 3L));
		if (beat >= JIG.length * 2 || JIG[beat % JIG.length] < 0) return;
		int note = JIG[beat % JIG.length];
		level.playSound(null, pole, SoundEvents.NOTE_BLOCK_FLUTE.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.7F, (float) Math.pow(2, note / 12.0));
		if (beat % 3 == 0) level.playSound(null, pole, SoundEvents.NOTE_BLOCK_HAT.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.3F, 1);
		level.sendParticles(ParticleTypes.NOTE, pole.getX() + 0.5, pole.getY() + 2.5, pole.getZ() + 0.5, 1, 0.5, 0.3, 0.5, note / 24.0);
	}

	private void quietly(SoundEvent sound, float pitch) {
		playSound(sound, 0.25F, pitch + random.nextFloat() * 0.1F);
	}

	/** Twice through, then a rest. */
	private void carol(ServerLevel level) {
		if (tickCount % BEAT != 0) return;
		int beat = tickCount / BEAT % (CAROL.length * 3);
		if (beat >= CAROL.length * 2 || CAROL[beat % CAROL.length] < 0) return;
		int note = CAROL[beat % CAROL.length];
		float pitch = (float) Math.pow(2, (note - 12) / 12.0);
		level.playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.6F, pitch);
		if (note >= 8) level.playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.35F, pitch);
		level.sendParticles(ParticleTypes.NOTE, getX(), getY() + getBbHeight() + 0.6, getZ(), 1, 0.2, 0, 0.2, note / 24.0);
	}

	// ------------------------------------------------------------------ company

	private void greet(ServerLevel level) {
		Player who = level.getNearestPlayer(this, 6);
		if (who == null || who.isSpectator() || who.isInvisible() || !hasLineOfSight(who)) return;
		if (getType() == dev.xmas.registry.ModEntities.ELF && who instanceof ServerPlayer player && SantasLists.give(level, this, player)) {
			say(player, "xmas.folk.gift." + (1 + random.nextInt(SantasLists.GIFT_LINES)));
			voice(SoundEvents.VILLAGER_CELEBRATE);
			greeted.remove(who.getUUID());
		}
		long now = level.getGameTime();
		Long last = greeted.get(who.getUUID());
		if (last != null && now - last < GREET_AGAIN) return;
		greeted.put(who.getUUID(), now);
		wave();
		getLookControl().setLookAt(who, 30, 30);
	}

	/** Santa's seen (or heard) this player at his lists. */
	boolean catches(Player player) {
		if (isSleeping() || !isAlive() || player.isCreative() || distanceTo(player) > SantasLists.SEES || !hasLineOfSight(player)) return false;
		return distanceTo(player) <= SantasLists.HEARS || getViewVector(1).dot(player.getEyePosition().subtract(getEyePosition()).normalize()) > 0;
	}

	private void wave() {
		waveTicks = WAVE_TICKS;
		level().broadcastEntityEvent(this, WAVE);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == WAVE) waveTicks = WAVE_TICKS;
		else super.handleEntityEvent(id);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		waveTicks = Math.max(0, waveTicks - 1);
	}

	public float waveLeft(float partialTick) {
		return Math.max(0, waveTicks - partialTick);
	}

	/** They stop and say something. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player.getItemInHand(hand).is(Items.SNOWBALL)) return InteractionResult.PASS; // that's for throwing
		if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() && !sells()) return super.mobInteract(player, hand);
		if (level() instanceof ServerLevel) {
			if (isSleeping()) {
				say(player, "xmas.folk.asleep");
				return InteractionResult.SUCCESS;
			}
			if (angry()) {
				say(player, "xmas.folk.angry." + (1 + random.nextInt(CROSS_WORDS)));
				voice(SoundEvents.VILLAGER_NO);
				return InteractionResult.SUCCESS;
			}
			// Sneak for a chat instead.
			if (sells() && !player.isSecondaryUseActive()) {
				if (customer != null && customer != player) say(player, "xmas.folk.busy");
				else trade(player);
				return InteractionResult.SUCCESS;
			}
			if (site != null && site.hamlet() && random.nextInt(4) > 0 && way(player)) return InteractionResult.SUCCESS;
			String job = resident == null ? kind() : resident.job();
			boolean trade = !job.equals("elf") && random.nextInt(3) > 0;
			say(player, trade ? "xmas.folk." + job + "." + (1 + random.nextInt(LINES)) : "xmas.folk.any." + (1 + random.nextInt(SMALL_TALK)));
			voice(SoundEvents.VILLAGER_YES);
			face(player);
		}
		return InteractionResult.SUCCESS;
	}

	/** In the small villages they know roughly where Santa's is, and turn that way to point. */
	private boolean way(Player player) {
		double to = Village.bearing((ServerLevel) level(), getX(), getZ(), 1);
		if (Double.isNaN(to)) return false;
		int compass = Math.floorMod((int) Math.round(to / (Math.PI / 4)), 8);
		BlockPos pole = Village.site((ServerLevel) level()).onPlan(0, 0, 0);
		double far = Math.sqrt(pole.atY(0).distSqr(blockPosition().atY(0)));
		player.sendOverlayMessage(Component.translatable("xmas.folk.says", getName(), Component.translatable("xmas.folk.way." + (1 + random.nextInt(WAY_LINES)),
				Component.translatable("xmas.folk.compass." + compass), Component.translatable("xmas.folk.far." + (far < 500 ? "near" : far < 1200 ? "some" : far < 3000 ? "long" : "very_long")))));
		voice(SoundEvents.VILLAGER_YES);
		if (!noPhysics) {
			pause = 60;
			getLookControl().setLookAt(getX() + Math.cos(to) * 20, getEyeY(), getZ() + Math.sin(to) * 20, 90, 30);
			setYRot((float) (to * Mth.RAD_TO_DEG) - 90);
			wave();
		}
		return true;
	}

	private void face(Player player) {
		if (noPhysics) return;
		pause = 50;
		getLookControl().setLookAt(player, 90, 30);
		setYRot((float) (Mth.atan2(player.getZ() - getZ(), player.getX() - getX()) * Mth.RAD_TO_DEG) - 90);
	}

	// ------------------------------------------------------------------ buying and selling, as any villager does

	private boolean sells() {
		return resident != null && !resident.trades().isEmpty();
	}

	private void trade(Player player) {
		if (getOffers().isEmpty()) return;
		face(player);
		player.awardStat(net.minecraft.stats.Stats.TALKED_TO_VILLAGER);
		setTradingPlayer(player);
		openTradingScreen(player, getDisplayName(), stock().level());
	}

	/** Theirs, or their shop's: it's kept with the village, as they aren't. */
	private Trades.Stock stock() {
		ServerLevel level = (ServerLevel) level();
		return Trades.of(level).stock(level, Village.number(level, site), resident.trades(), this);
	}

	private void stopTrading() {
		if (customer instanceof ServerPlayer p) p.closeContainer();
		customer = null;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide()) stopTrading();
		super.remove(reason);
	}

	@Override
	public void setTradingPlayer(@Nullable Player player) {
		customer = player;
	}

	@Override
	public @Nullable Player getTradingPlayer() {
		return customer;
	}

	@Override
	public MerchantOffers getOffers() {
		return stock().offers();
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		if (!(level() instanceof ServerLevel level)) return;
		offer.increaseUses();
		Trades.Stock stock = stock();
		boolean promoted = stock.sold(offer);
		Trades.of(level).setDirty();
		level.addFreshEntity(new ExperienceOrb(level, getX(), getY() + 0.5, getZ(), 3 + random.nextInt(4) + (promoted ? 5 : 0)));
		if (!promoted) return;
		stock = stock(); // with the new ones in it
		voice(SoundEvents.VILLAGER_CELEBRATE);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() * 0.7, getZ(), 12, 0.4, 0.4, 0.4, 0);
		if (customer != null) customer.sendMerchantOffers(customer.containerMenu.containerId, stock.offers(), stock.level(), stock.xp(), true, true);
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
		if (level().isClientSide() || tickCount - lastSaid < 20) return;
		lastSaid = tickCount;
		voice(stack.isEmpty() ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_YES);
	}

	@Override
	public int getVillagerXp() {
		return stock().xp();
	}

	@Override
	public void overrideXp(int xp) {}

	@Override
	public boolean showProgressBar() {
		return true;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.VILLAGER_YES;
	}

	@Override
	public boolean canRestock() {
		return true;
	}

	@Override
	public boolean isClientSide() {
		return level().isClientSide();
	}

	@Override
	public boolean stillValid(Player player) {
		return customer == player && isAlive() && player.isWithinEntityInteractionRange(this, 4);
	}

	private String kind() {
		return EntityType.getKey(getType()).getPath();
	}

	private void say(Player player, String line) {
		player.sendOverlayMessage(Component.translatable("xmas.folk.says", getName(), Component.translatable(line)));
	}

	private void voice(SoundEvent sound) {
		playSound(sound, 0.7F, pitch());
	}

	/** Hurt one of them on purpose and the whole village knows of it. A snowball that does no harm is only a snowball. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (amount <= 0 && source.getDirectEntity() instanceof Snowball) {
			if (source.getEntity() instanceof Player player && isAlive()) snowballed(level, player);
			return false;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (!hurt) return false;
		if (resident != null && isAlive()) disturbed();
		if (amount > 0 && source.getEntity() instanceof ServerPlayer player) {
			if (player.isCreative()) say(player, "xmas.folk.ouch"); // nobody can fight back
			else Townsfolk.wronged(level, this, player);
		}
		return true;
	}

	@Override
	public void die(DamageSource source) {
		if (level() instanceof ServerLevel level && resident != null) Townsfolk.died(level, this);
		super.die(source);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VILLAGER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return pitch() + (random.nextFloat() - random.nextFloat()) * 0.1F;
	}

	private float pitch() {
		return getType() == dev.xmas.registry.ModEntities.ELF ? 1.6F : getType() == dev.xmas.registry.ModEntities.SANTA ? 0.75F : 1.15F;
	}

	/** Red eyes. */
	public boolean angry() {
		return entityData.get(ANGRY);
	}

	/** Whatever they were doing, they've stopped. */
	private void disturbed() {
		stopTrading();
		getUp();
		way = null;
		astray = true;
		home = 0;
	}

	/** Looks for whoever has hurt one of them. True if there's a fight on. */
	private boolean fight(ServerLevel level) {
		if ((tickCount + number) % 10 == 0) {
			ServerPlayer who = Townsfolk.target(level, this);
			if (who != getTarget()) setTarget(who);
			entityData.set(ANGRY, who != null || Townsfolk.glares(level, this));
		}
		if (getTarget() == null) return false;
		stopTrading();
		if (!astray || noPhysics || isSleeping()) {
			disturbed();
			setDoing(Doing.WALK);
		}
		home = 0;
		openOnPath(level);
		return true;
	}

	// ------------------------------------------------------------------ snowball fights

	/** Somebody's thrown a snowball at them, which can only be an invitation. */
	private void snowballed(ServerLevel level, Player by) {
		if (angry() || by.isSpectator()) return;
		if (getType() == dev.xmas.registry.ModEntities.MRS_CLAUS) { // one perfect shot, and back to her baking
			if (playing()) return;
			play(by, 60);
			throwIn = 20;
			say(by, "xmas.folk.snow.mrs_claus");
			return;
		}
		if (getType() == dev.xmas.registry.ModEntities.SANTA && !playing()) {
			say(by, "xmas.folk.snow.santa");
			voice(SoundEvents.VILLAGER_CELEBRATE);
		}
		play(by, PLAY);
		for (Townsperson t : level.getEntitiesOfClass(Townsperson.class, getBoundingBox().inflate(JOIN_IN))) {
			if (t.playing() || t.joinsIn(level)) t.play(by, PLAY);
		}
	}

	/** Those with nothing they can't leave: not anyone asleep or minding a shop, and Santa only if he's outside. */
	private boolean joinsIn(ServerLevel level) {
		if (isSleeping() || doing() == Doing.SERVE || getType() == dev.xmas.registry.ModEntities.MRS_CLAUS) return false;
		return getType() == dev.xmas.registry.ModEntities.ELF || level.canSeeSky(blockPosition());
	}

	public boolean playing() {
		return play > 0;
	}

	/** Joins in, or stays in for longer. {@code with} is the player who's playing, if one is. */
	void play(@Nullable Player with, int ticks) {
		if (angry() || getTarget() != null) return;
		if (!playing()) {
			if (resident != null) disturbed();
			setDoing(Doing.WALK);
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SNOWBALL));
			throwIn = random.nextIntBetweenInclusive(15, 45);
			foe = null;
		}
		play = Math.max(play, ticks);
		if (with != null) rival = with;
	}

	private void stopPlaying() {
		play = 0;
		rival = null;
		foe = null;
		getNavigation().stop();
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		if (resident == null) setDoing(Doing.NOTHING);
		else home = 0; // and so back to where they were
	}

	private void snowballFight(ServerLevel level) {
		if (--play <= 0 || angry()) {
			stopPlaying();
			return;
		}
		boolean bystander = getType() == dev.xmas.registry.ModEntities.MRS_CLAUS;
		if (rival != null && (rival.isRemoved() || !rival.isAlive() || rival.isSpectator() || distanceTo(rival) > 32)) rival = null;
		// It goes on for as long as the player does.
		if (!bystander && rival != null && tickCount % 5 == 0
				&& !level.getEntitiesOfClass(Snowball.class, rival.getBoundingBox().inflate(16), b -> b.getOwner() == rival).isEmpty()) play = Math.max(play, PLAY);
		if (--throwIn == 10 || throwIn <= 0 && foe == null) foe = pickFoe(level);
		if (foe != null) getLookControl().setLookAt(foe, 40, 40);
		if (throwIn <= 0) {
			if (foe != null && foe.isAlive() && hasLineOfSight(foe)) throwAt(level, foe);
			foe = null;
			throwIn = random.nextIntBetweenInclusive(30, 70);
			if (bystander) play = Math.min(play, 20);
		}
		if (bystander) return;
		openOnPath(level);
		if (getNavigation().isDone() && random.nextInt(15) == 0) {
			LivingEntity near = rival != null ? rival : foe;
			double far = near == null ? 6 : distanceTo(near);
			Vec3 to = far > 9 ? LandRandomPos.getPosTowards(this, 7, 2, near.position()) : far < 4 ? LandRandomPos.getPosAway(this, 6, 2, near.position()) : LandRandomPos.getPos(this, 4, 2);
			if (to != null) getNavigation().moveTo(to.x, to.y, to.z, 1.25);
		}
	}

	/** The player, as often as not, or anyone else who's playing. */
	private @Nullable LivingEntity pickFoe(ServerLevel level) {
		boolean seen = rival != null && hasLineOfSight(rival);
		if (seen && (getType() != dev.xmas.registry.ModEntities.ELF || random.nextInt(5) < 2)) return rival;
		List<Townsperson> others = level.getEntitiesOfClass(Townsperson.class, getBoundingBox().inflate(20, 6, 20), t -> t != this && t.playing() && t.isAlive() && hasLineOfSight(t));
		return others.isEmpty() ? seen ? rival : null : others.get(random.nextInt(others.size()));
	}

	private void throwAt(ServerLevel level, LivingEntity at) {
		boolean elf = getType() == dev.xmas.registry.ModEntities.ELF;
		ItemStack ball = new ItemStack(Items.SNOWBALL);
		Snowball snowball = new Snowball(level, this, ball) {
			@Override
			public boolean mayBreak(ServerLevel in, BlockPos pos) { // the village's pots are safe from its own people
				return false;
			}
		};
		double x = at.getX() - getX(), z = at.getZ() - getZ(), ticks = Math.sqrt(x * x + z * z) / THROW;
		if (!elf) { // where they'll be, not where they are
			x += at.getKnownMovement().x * ticks;
			z += at.getKnownMovement().z * ticks;
		}
		double y = at.getY() + at.getBbHeight() * 0.7 - snowball.getY() + 0.5 * snowball.getGravity() * ticks * ticks;
		double dx = x, dz = z;
		Projectile.spawnProjectile(snowball, level, ball, p -> p.shoot(dx, y, dz, THROW, elf ? 6 : 0));
		swingForAttack(InteractionHand.MAIN_HAND);
		playSound(SoundEvents.SNOWBALL_THROW, 0.5F, 0.4F / (random.nextFloat() * 0.4F + 0.8F));
	}

	/** Back to where they were, as best they can, and there all the same if they can't. */
	private void goHome(ServerLevel level) {
		BlockPos at = onPlan(resident.places().get(place).at());
		boolean there = position().distanceToSqr(at.getX() + 0.5, at.getY(), at.getZ() + 0.5) < 1.5;
		if (there || ++home > GIVE_UP || home > STUCK && level.getNearestPlayer(this, 24) == null) {
			getNavigation().stop();
			snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, getYRot(), 0);
			astray = false;
			arrive(place);
			return;
		}
		if (home % 40 == 1) {
			setDoing(Doing.WALK);
			getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1);
		}
		openOnPath(level);
	}

	private void openOnPath(ServerLevel level) {
		if (getNavigation().getPath() == null || getNavigation().isDone()) return;
		BlockPos to = getNavigation().getPath().getNextNodePos();
		double x = to.getX() + 0.5 - getX(), z = to.getZ() + 0.5 - getZ(), far = Math.sqrt(x * x + z * z);
		if (far > 0.05) openAhead(level, x / far, z / far);
	}

	@Override
	public boolean isPushable() {
		return !noPhysics && !isSleeping() && super.isPushable();
	}

	/** They step round each other, as in any busy street. */
	@Override
	protected void doPush(Entity entity) {
		if (!(entity instanceof Townsperson)) super.doPush(entity);
	}

	@Override
	public void push(Entity entity) {
		if (!(entity instanceof Townsperson)) super.push(entity);
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return resident == null && super.canRide(vehicle);
	}

	@Override
	public boolean canBeLeashed() {
		return resident == null && super.canBeLeashed();
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return resident == null && super.canUsePortal(ignorePassenger);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}
}
