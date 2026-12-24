// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.star;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * What a precious star does from the top of a tree (owner, 2026-12-24): an effect for every player near it, as a beacon
 * gives, and for the radiant star also strikes at hostile mobs.
 */
public enum StarPower {
	DIAMOND(MobEffects.RESISTANCE, false),
	EMERALD(MobEffects.HERO_OF_THE_VILLAGE, false),
	NETHERITE(MobEffects.FIRE_RESISTANCE, false),
	RADIANT(MobEffects.REGENERATION, true);

	/** How far it reaches (blocks), for players and for mobs. */
	public static final double RANGE = 16, STRIKE_RANGE = 12;
	private static final int EVERY = 80, STRIKE_EVERY = 40;
	/** Longer than the 10 s at which an effect's icon starts to blink, even just before the next top-up. */
	private static final int LASTS = 300;
	private static final int STRIKES = 3;
	private static final float DAMAGE = 4;

	public final Holder<MobEffect> effect;
	public final boolean strikes;

	StarPower(Holder<MobEffect> effect, boolean strikes) {
		this.effect = effect;
		this.strikes = strikes;
	}

	/** Every tick, from a star at {@code at} on top of a tree. {@code age} is how long it's been loaded. */
	public void tick(ServerLevel level, Vec3 at, int age) {
		if (age % EVERY == 0) {
			for (Player p : level.getEntitiesOfClass(Player.class, AABB.ofSize(at, 2 * RANGE, 2 * RANGE, 2 * RANGE),
					p -> p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(at) <= RANGE * RANGE)) {
				p.addEffect(new MobEffectInstance(effect, LASTS, 0, true, false, true));
			}
		}
		if (strikes && age % STRIKE_EVERY == 0) {
			strike(level, at);
		}
	}

	/** Hurt the nearest few hostile mobs it can see. */
	private static void strike(ServerLevel level, Vec3 at) {
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, AABB.ofSize(at, 2 * STRIKE_RANGE, 2 * STRIKE_RANGE, 2 * STRIKE_RANGE),
				m -> isTarget(m) && m.getEyePosition().distanceToSqr(at) <= STRIKE_RANGE * STRIKE_RANGE && canSee(level, at, m));
		mobs.stream().sorted(java.util.Comparator.comparingDouble(m -> m.getEyePosition().distanceToSqr(at))).limit(STRIKES).forEach(m -> {
			Vec3 to = m.getEyePosition().subtract(at);
			int dots = (int) (to.length() * 2);
			for (int i = 1; i <= dots; i++) {
				Vec3 dot = at.add(to.scale((double) i / dots));
				level.sendParticles(ParticleTypes.END_ROD, dot.x, dot.y, dot.z, 1, 0, 0, 0, 0);
			}
			level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.4F);
			m.hurtServer(level, level.damageSources().magic(), DAMAGE);
		});
	}

	/** Hostile mobs, but not ones people keep (named) and not endermen and the like until they're after someone. */
	static boolean isTarget(Mob m) {
		return m instanceof Enemy && m.isAlive() && !m.hasCustomName() && !(m instanceof NeutralMob && m.getTarget() == null);
	}

	private static boolean canSee(ServerLevel level, Vec3 at, Mob m) {
		BlockHitResult hit = level.clip(new ClipContext(m.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		return hit.getType() == HitResult.Type.MISS || dev.xmas.block.ChristmasTreeBlock.isTree(level.getBlockState(hit.getBlockPos()));
	}
}
