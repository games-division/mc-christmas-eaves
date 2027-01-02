// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;

/** A winter zombie piglin (owner): wanders in groups and leaves you alone until you hit one, then they all come. Its hits chill you (proposed). */
public class WinterZombiePiglin extends ZombifiedPiglin {
	public WinterZombiePiglin(EntityType<? extends WinterZombiePiglin> type, Level level) {
		super(type, level);
	}

	/** Out in the open by day or night, on snow or earth. */
	public static boolean canSpawn(EntityType<WinterZombiePiglin> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		return level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL && checkMobSpawnRules(type, level, reason, pos, random)
				&& (EntitySpawnReason.isSpawner(reason) || level.canSeeSky(pos) && !level.getBlockState(pos.below()).is(Blocks.ICE));
	}

	@Override
	public void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(random.nextInt(4) == 0 ? Items.IRON_AXE : Items.IRON_SWORD));
	}

	/** No little ones: they're drawn only full size. */
	@Override
	public void setBaby(boolean baby) {}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hurt = super.doHurtTarget(level, target);
		if (hurt && target instanceof LivingEntity who) FrostBolt.chill(who, 50, 40, this);
		return hurt;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}
}
