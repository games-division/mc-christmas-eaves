// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sea;

import dev.xmas.Xmas;
import dev.xmas.village.Village;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the penguins, seals, sea lions and walruses share (owner): a while in the sea, a while on the ice, and a liking for fish.
 * They're awkward on land and quick in the water, and never drown.
 */
public abstract class SeaAnimal extends Animal {
	private static final TagKey<Block> RESTS_ON = TagKey.create(Registries.BLOCK, Xmas.id("sea_animals_rest_on"));
	private static final ResourceKey<Biome> SEA = ResourceKey.create(Registries.BIOME, Xmas.id("frozen_sea"));

	/** @param swims blocks a tick in the water, @param walks its speed on land, as it's set below */
	protected SeaAnimal(EntityType<? extends SeaAnimal> type, Level level, double swims, double walks) {
		super(type, level);
		setPathfindingMalus(PathType.WATER, 0);
		// In the water speed and push are both the walking speed, so what's wanted is divided by its square, and by the drag.
		moveControl = new SmoothSwimmingMoveControl<>(this, 85, 10, (float) (swims / (9 * walks * walks)), 1, false);
	}

	protected static AttributeSupplier.Builder attributes(double health, double walks) {
		return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, walks).add(Attributes.STEP_HEIGHT, 1);
	}

	/** On the ice or snow, in the light, by the frozen sea or other water. */
	public static boolean canSpawn(EntityType<? extends SeaAnimal> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (!level.getBlockState(pos.below()).is(RESTS_ON) || !level.getFluidState(pos).isEmpty()) return false;
		if (!EntitySpawnReason.ignoresLightRequirements(reason) && !isBrightEnoughToSpawn(level, pos) || Village.covers(level.getLevel(), pos)) return false;
		return level.getBiome(pos).is(SEA) || nearWater(level, pos);
	}

	private static boolean nearWater(ServerLevelAccessor level, BlockPos pos) {
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI / 4;
			int far = i < 8 ? 5 : 10;
			BlockPos at = pos.offset((int) Math.round(Math.cos(a) * far), -1, (int) Math.round(Math.sin(a) * far));
			for (int down = 0; down < 3; down++) if (level.getFluidState(at.below(down)).is(FluidTags.WATER)) return true;
		}
		return false;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(2, new BreedGoal(this, 1));
		goalSelector.addGoal(3, new TemptGoal(this, 1.1, this::isFood, false));
		goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
		goalSelector.addGoal(5, new Across(1, true));
		goalSelector.addGoal(5, new Across(1, false));
		goalSelector.addGoal(6, new RandomSwimmingGoal(this, 1, 30) {
			@Override
			public boolean canUse() {
				return isInWater() && super.canUse();
			}
		});
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1) {
			@Override
			public boolean canUse() {
				return !isInWater() && super.canUse();
			}
		});
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	/** Now and then, out of the water on to the ice, or back in again. */
	protected class Across extends MoveToBlockGoal {
		private final boolean toSea;

		protected Across(double speed, boolean toSea) {
			super(SeaAnimal.this, speed, 16, 5);
			this.toSea = toSea;
			nextStartTick = nextStartTick(SeaAnimal.this);
		}

		@Override
		public boolean canUse() {
			return isInWater() != toSea && super.canUse();
		}

		@Override
		protected int nextStartTick(PathfinderMob mob) {
			return reducedTickDelay(800 + random.nextInt(1_600));
		}

		@Override
		public boolean canContinueToUse() {
			return tryTicks < 400 && (isInWater() != toSea || toSea && !isReachedTarget()) && isValidTarget(level(), blockPos);
		}

		/** Into the water itself, not the air over it, which there's no way to. */
		@Override
		protected BlockPos getMoveToTarget() {
			return toSea ? blockPos : blockPos.above();
		}

		@Override
		protected void moveMobToBlock() {
			BlockPos to = getMoveToTarget();
			getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, speedModifier);
		}

		@Override
		public double acceptedDistance() {
			return 1.5;
		}

		@Override
		protected boolean isValidTarget(LevelReader level, BlockPos pos) {
			if (!level.getBlockState(pos.above()).isAir() && !level.getBlockState(pos.above()).is(net.minecraft.world.level.block.Blocks.SNOW)) return false;
			if (toSea) return level.getFluidState(pos).is(FluidTags.WATER);
			return level.getFluidState(pos).isEmpty() && level.getBlockState(pos).isFaceSturdy(level, pos, net.minecraft.core.Direction.UP) && level.getBlockState(pos.above(2)).isAir();
		}
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new AmphibiousPathNavigation(this, level);
	}

	@Override
	protected void travelInWater(Vec3 input, double gravity, boolean falling, double oldY) {
		moveRelative(getSpeed(), input);
		move(MoverType.SELF, getDeltaMovement());
		Vec3 now = getDeltaMovement().scale(0.9);
		// With nowhere to go they come up and lie at the surface.
		if (getNavigation().isDone()) now = now.add(0, isEyeInFluid(FluidTags.WATER) ? 0.008 : -0.004, 0);
		setDeltaMovement(now);
		// Up against the edge with somewhere to be that's no lower: up the side of it, and out.
		if (horizontalCollision && getNavigation().getPath() instanceof Path path && !path.isDone() && path.getNextNodePos().getY() + 0.9 > getY()) {
			setDeltaMovement(now.x, isFree(now.x, now.y + 0.6 - getY() + oldY, now.z) ? 0.34 : Math.max(now.y, 0.16), now.z);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide() && !isInWater() && getXRot() != 0 && !getNavigation().isInProgress()) setXRot(getXRot() * 0.7F);
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	public float getWalkTargetValue(BlockPos pos, LevelReader level) {
		return level.getFluidState(pos).is(FluidTags.WATER) || level.getBlockState(pos.below()).is(RESTS_ON) ? 10 : 0;
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(ItemTags.FISHES);
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		return (AgeableMob) getType().create(level, EntitySpawnReason.BREEDING);
	}

	protected abstract SoundEvent says();

	@Override
	protected SoundEvent getAmbientSound() {
		return says();
	}

	@Override
	public int getAmbientSoundInterval() {
		return 240;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return says();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return says();
	}
}
