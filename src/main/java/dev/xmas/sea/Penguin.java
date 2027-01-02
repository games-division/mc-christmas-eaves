// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sea;

import dev.xmas.Xmas;
import dev.xmas.registry.ModSounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** A penguin: waddles, and on snow or ice now and then goes down on its belly and slides, always if it's in a hurry. */
public class Penguin extends SeaAnimal {
	private static final EntityDataAccessor<Boolean> SLIDING = SynchedEntityData.defineId(Penguin.class, EntityDataSerializers.BOOLEAN);
	private static final TagKey<Block> SLIPPERY = TagKey.create(Registries.BLOCK, Xmas.id("penguins_slide_on"));
	private static final AttributeModifier QUICKER = new AttributeModifier(Xmas.id("sliding"), 0.8, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	private static final double WALKS = 0.17;
	private int slide;

	public Penguin(EntityType<? extends Penguin> type, Level level) {
		super(type, level, 0.3, WALKS);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(8, WALKS);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(1, new PanicGoal(this, 1.4));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SLIDING, false);
	}

	public boolean sliding() {
		return entityData.get(SLIDING);
	}

	/** Down on its belly for this long, if it's somewhere slippery. */
	public void slide(int ticks) {
		slide = Math.max(slide, ticks);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) slide(100);
		return hurt;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide()) return;
		boolean going = !isInWater() && getNavigation().isInProgress() && (getBlockStateOn().is(SLIPPERY) || getInBlockState().is(SLIPPERY) || getBlockStateOnLegacy().is(SLIPPERY));
		if (going && slide == 0 && random.nextInt(120) == 0) slide = 40 + random.nextInt(40);
		if (slide > 0) slide--;
		boolean now = going && slide > 0 || sliding() && !onGround() && !isInWater();
		if (now == sliding()) return;
		entityData.set(SLIDING, now);
		var speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (now) speed.addOrUpdateTransientModifier(QUICKER);
		else speed.removeModifier(QUICKER.id());
	}

	@Override
	protected SoundEvent says() {
		return ModSounds.PENGUIN;
	}
}
