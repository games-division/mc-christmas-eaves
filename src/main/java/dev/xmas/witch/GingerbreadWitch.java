// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.registry.ModEntities;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The witch who lives in a gingerbread house: she stays at home, throws icing, and can't resist seeing how the baking is getting on. */
public class GingerbreadWitch extends Witch {
	/** How far from home she'll go of her own accord. */
	private static final int HOME = 12;
	/** Once she's there, how long she looks into the oven for. */
	static final int LOOKS = 140;
	private static final int GIVES_UP = 200;
	private static final DyeColor[] ICING = {DyeColor.WHITE, DyeColor.PINK, DyeColor.RED, DyeColor.LIME, DyeColor.LIGHT_BLUE};

	/** The oven she's on her way to, or looking into. */
	private @Nullable BlockPos oven;
	private Direction mouth = Direction.SOUTH;
	private boolean bending;
	private int time;

	public GingerbreadWitch(EntityType<? extends GingerbreadWitch> type, Level level) {
		super(type, level);
		setCanJoinRaid(false);
	}

	static void moveIn(ServerLevelAccessor level, BlockPos pos) {
		GingerbreadWitch witch = ModEntities.GINGERBREAD_WITCH.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (witch != null) {
			witch.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
			witch.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			witch.setCanJoinRaid(false);
			witch.setHomeTo(pos, HOME);
			level.addFreshEntityWithPassengers(witch);
		}
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(0, new LookIn());
		goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1));
	}

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	public boolean canJoinRaid() {
		return false;
	}

	/** Something's in the oven. */
	void lookIn(BlockPos oven, Direction mouth) {
		this.oven = oven;
		this.mouth = mouth;
		bending = false;
		time = 0;
		playSound(SoundEvents.WITCH_CELEBRATE, 1, 1.2F);
	}

	/** Bent over, with her head in the oven. */
	public boolean isLookingIn() {
		return oven != null && bending;
	}

	private final class LookIn extends Goal {
		LookIn() {
			setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return oven != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			oven = null;
			bending = false;
			getNavigation().stop();
		}

		@Override
		public void tick() {
			BlockPos at = oven;
			if (at == null) {
				return;
			}
			if (!(level().getBlockState(at).getBlock() instanceof WitchOvenBlock)) {
				oven = null;
				return;
			}
			Vec3 front = Vec3.atBottomCenterOf(at.relative(mouth));
			getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.5, 30, 60);
			time++;
			if (!bending) {
				if (position().distanceToSqr(front) < 0.8) {
					bending = true;
					time = 0;
					getNavigation().stop();
				} else if (time > GIVES_UP) {
					oven = null;
				} else if (time % 10 == 1) {
					getNavigation().moveTo(front.x, front.y, front.z, 1.1);
				}
			} else if (time > LOOKS) {
				oven = null;
			} else if (time % 40 == 1) {
				playSound(SoundEvents.WITCH_AMBIENT, 1, 1);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isLookingIn() && source.getEntity() instanceof Player player && source.getDirectEntity() == player && isAlive()) {
			intoTheOven(level, player);
			return true;
		}
		return super.hurtServer(level, source, amount);
	}

	/** And that was the end of the wicked witch. */
	private void intoTheOven(ServerLevel level, Player player) {
		BlockPos at = oven;
		Vec3 front = Vec3.atBottomCenterOf(at.relative(mouth));
		level.playSound(null, at, SoundEvents.WITCH_DEATH, getSoundSource(), 1.4F, 1);
		level.playSound(null, at, SoundEvents.FIRECHARGE_USE, getSoundSource(), 1, 0.8F);
		level.sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 40, 0.3, 0.3, 0.3, 0.06);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 20, 0.3, 0.5, 0.3, 0.02);
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, position())
				.withParameter(LootContextParams.THIS_ENTITY, this).withLuck(player.getLuck()).create(LootContextParamSets.GIFT);
		for (ItemStack stack : level.getServer().reloadableRegistries().getLootTable(WitchHouses.table("witch_baked")).getRandomItems(params)) {
			spawnAtLocation(level, stack, front.subtract(position()));
		}
		net.minecraft.world.entity.ExperienceOrb.award(level, front, 20);
		player.sendOverlayMessage(Component.translatable("xmas.witch.baked"));
		discard();
	}

	/** Icing instead of potions. She's too taken up with the oven to throw any while she's at it. */
	@Override
	public void performRangedAttack(LivingEntity target, float power) {
		if (isDrinkingPotion() || oven != null || !(level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 moving = target.getDeltaMovement();
		double x = target.getX() + moving.x - getX(), y = target.getY(0.5) - getEyeY(), z = target.getZ() + moving.z - getZ();
		double far = Math.sqrt(x * x + z * z);
		ItemStack icing = new ItemStack(ModItems.ICING.get(ICING[random.nextInt(ICING.length)]));
		Projectile.spawnProjectileUsingShoot(IcingBlob::new, level, icing, this, x, y + far * 0.12, z, 1.1F, 5);
		playSound(SoundEvents.WITCH_THROW, 1, 0.8F + random.nextFloat() * 0.4F);
	}
}
