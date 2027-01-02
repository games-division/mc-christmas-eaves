// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frost;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.block.Blocks;

/**
 * Frozen to the spot (owner; how, proposed): only after three hits close together, for three seconds. Tapping jump breaks out sooner,
 * as does a friend hitting the ice or anything hot, and then it can't happen again for a while, or a group could hold you until you
 * died. Warm clothes: it takes five. It's an effect, and the ice is only drawn, so it can't harm what anyone's built.
 * A {@link CrystalBow} may do it with a single arrow (owner), and to mobs as well.
 */
public final class Frozen {
	private Frozen() {}

	static final int HITS = 3, WARM_HITS = 5, WITHIN = 120, LASTS = 60, TAP = 9, SAFE = 200;
	/** A mob that a crystal bow freezes, which can't struggle: how long for, and how long until anyone it froze can be again (proposed). */
	static final int MOB_LASTS = 100, BETWEEN = 100;
	/** When the ice round somebody goes, in the world's time: for everyone near to see. */
	private static final AttachmentType<Long> ICE = AttachmentRegistry.create(Xmas.id("in_ice"), b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	private static final class Effect extends MobEffect {
		Effect() {
			super(MobEffectCategory.HARMFUL, 0xBFE6FF);
		}
	}

	public static final Holder<MobEffect> EFFECT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Xmas.id("frozen"), new Effect()
			.addAttributeModifier(Attributes.MOVEMENT_SPEED, Xmas.id("frozen"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
			.addAttributeModifier(Attributes.JUMP_STRENGTH, Xmas.id("frozen"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

	/** Counted for each player (or mob), and forgotten when the server stops. */
	static final class Cold {
		int hits;
		long last, safeUntil;
		boolean jumping;

		/** One more hit. True if that's enough to freeze them. */
		boolean hit(long now, boolean warm) {
			if (now < safeUntil) return false;
			hits = now - last > WITHIN ? 1 : hits + 1;
			last = now;
			if (hits < (warm ? WARM_HITS : HITS)) return false;
			hits = 0;
			safeUntil = now + LASTS + SAFE;
			return true;
		}

		/** Hit by an arrow from a {@link CrystalBow}: frozen straight away, or not at all. */
		boolean struck(long now, float roll, boolean warm, int lasts) {
			if (now < safeUntil || roll >= CrystalBow.FREEZES * (warm ? 0.5F : 1)) return false;
			hits = 0;
			safeUntil = now + lasts + BETWEEN;
			return true;
		}
	}

	private static final Map<UUID, Cold> COLD = new HashMap<>();

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> COLD.clear());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((who, source, base, taken, blocked) -> {
			if (!(who.level() instanceof ServerLevel level) || blocked) return;
			if (source.is(DamageTypeTags.IS_FIRE)) thaw(level, who);
			if (source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getWeaponItem() != null && arrow.getWeaponItem().is(ModItems.CRYSTAL_BOW) && CrystalBow.canFreeze(who)) {
				long now = level.getGameTime();
				if (COLD.size() > 400) COLD.values().removeIf(c -> now > c.safeUntil && now - c.last > WITHIN);
				int lasts = who instanceof ServerPlayer ? LASTS : MOB_LASTS;
				if (COLD.computeIfAbsent(who.getUUID(), u -> new Cold()).struck(now, level.getRandom().nextFloat(), who instanceof ServerPlayer && !who.canFreeze(), lasts)) {
					freeze(level, who, lasts);
					return;
				}
			}
			if (source.getEntity() instanceof IceSkeleton && source.getDirectEntity() != source.getEntity() && who instanceof ServerPlayer
					&& COLD.computeIfAbsent(who.getUUID(), u -> new Cold()).hit(level.getGameTime(), !who.canFreeze())) freeze(level, who, LASTS);
		});
		AttackEntityCallback.EVENT.register((player, in, hand, target, hit) -> {
			if (!(in instanceof ServerLevel level) || !(target instanceof ServerPlayer friend) || !friend.hasEffect(EFFECT)) return InteractionResult.PASS;
			thaw(level, friend);
			return InteractionResult.SUCCESS; // the ice, and not them
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				MobEffectInstance now = p.getEffect(EFFECT);
				if (now != null) struggle(p, now);
				else if (p.hasAttached(ICE)) p.removeAttached(ICE); // milk, perhaps
			}
		});
	}

	/** Is there ice round them? Known on both sides. */
	public static boolean inIce(LivingEntity who) {
		Long until = who.getAttached(ICE);
		return until != null && who.level().getGameTime() < until;
	}

	public static void freeze(ServerLevel level, LivingEntity who, int lasts) {
		if (!who.addEffect(new MobEffectInstance(EFFECT, lasts, 0, false, false, true))) return;
		who.setAttached(ICE, level.getGameTime() + lasts);
		if (who instanceof Mob mob) {
			mob.getNavigation().stop();
			mob.stopUsingItem();
		}
		level.playSound(null, who.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1, 0.7F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), who.getX(), who.getY(0.5), who.getZ(), 40, 0.4, 0.7, 0.4, 0.02);
		if (who instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("xmas.frozen"));
	}

	/** How much of a creeper's blast gets out of the ice, and the shards that fly with it: more from a charged one (proposed). */
	public static final float MUFFLED = 0.85F;
	static final int SHARDS = 20, CHARGED_SHARDS = 36;

	/** A frozen creeper can't think, but it still goes off (owner) if whoever it's after comes as close as ever, and stops if they get away. */
	public static void fuse(Creeper creeper) {
		if (creeper.level().isClientSide() || !creeper.isAlive() || !creeper.hasEffect(EFFECT)) return;
		LivingEntity after = creeper.getTarget() != null ? creeper.getTarget() : creeper.getLastHurtByMob();
		boolean lit = creeper.getSwellDir() > 0;
		creeper.setSwellDir(after != null && after.isAlive() && creeper.canAttack(after) && creeper.distanceToSqr(after) < (lit ? 49 : 9) && creeper.hasLineOfSight(after) ? 1 : -1);
	}

	/** Takes the ice off as it goes off, so the cloud a creeper leaves of its effects doesn't freeze people. True if there was any. */
	public static boolean shed(Creeper creeper) {
		creeper.removeAttached(ICE);
		return creeper.removeEffect(EFFECT);
	}

	public static void burst(ServerLevel level, Creeper creeper) {
		IceShard.burst(level, creeper, creeper.isPowered() ? CHARGED_SHARDS : SHARDS);
		level.playSound(null, creeper.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2, 0.7F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), creeper.getX(), creeper.getY(0.5), creeper.getZ(), 120, 0.5, 0.8, 0.5, 0.3);
	}

	private static void struggle(ServerPlayer p, MobEffectInstance now) {
		ServerLevel level = p.level();
		// The frost closes in round the screen, but stops short of hurting.
		p.setTicksFrozen(Math.max(p.getTicksFrozen(), p.getTicksRequiredToFreeze() - 1));
		p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
		Cold cold = COLD.computeIfAbsent(p.getUUID(), u -> new Cold());
		boolean jump = p.getLastClientInput().jump();
		if (jump && !cold.jumping) {
			int left = now.getDuration() - TAP;
			p.removeEffect(EFFECT);
			if (left > 0) {
				p.addEffect(new MobEffectInstance(EFFECT, left, 0, false, false, true));
				p.setAttached(ICE, level.getGameTime() + left);
			} else broke(level, p);
			level.playSound(null, p.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1, 1.2F);
		}
		cold.jumping = jump;
		if (p.tickCount % 8 == 0) level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY(0.5), p.getZ(), 6, 0.35, 0.6, 0.35, 0);
	}

	private static void thaw(ServerLevel level, LivingEntity who) {
		if (who.removeEffect(EFFECT)) broke(level, who);
	}

	private static void broke(ServerLevel level, LivingEntity who) {
		who.setTicksFrozen(0);
		who.removeAttached(ICE);
		level.playSound(null, who.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1, 1);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), who.getX(), who.getY(0.5), who.getZ(), 50, 0.4, 0.7, 0.4, 0.15);
	}
}
