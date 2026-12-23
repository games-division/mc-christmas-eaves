// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import dev.xmas.gift.XmasDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Santa's sleigh flying over the Overworld (DESIGN §6). The sleigh is only drawn by the clients, each along a path near
 * its own player; the server says when ({@link SantaNight}, or {@code /xmas santa fly}) and, while he's overhead,
 * scares hostile mobs away from players: they forget their targets and run (owner, 2026-12-23). Bosses aren't scared.
 */
public final class SantaFlight {
	private SantaFlight() {}

	public static final int DURATION = 24 * 20;
	public static final double SCARE_RANGE = 48;
	private static final int SCAN_TICKS = 10;

	private static final RandomGenerator RANDOM = new java.util.Random();
	private static SantaNight night = new SantaNight();
	private static int ticksLeft;
	/** Mobs running from this flight, with the goal that makes them. */
	private static final Map<Mob, Goal> scared = new HashMap<>();

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(SantaFlightPayload.TYPE, SantaFlightPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(SantaFlight::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			scared.clear();
			ticksLeft = 0;
			night = new SantaNight();
		});
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (night.tick(XmasDate.isChristmasDay(), XmasDate.override() != null,
				Math.floorMod(level.getOverworldClockTime(), 24_000L), RANDOM)) {
			launch(server);
		}
		if (ticksLeft > 0) {
			ticksLeft--;
			if (ticksLeft == 0) {
				calm();
			} else {
				if (ticksLeft % SCAN_TICKS == 0) {
					scare(level);
				}
				scared.keySet().forEach(mob -> {
					forgetTarget(mob);
					if (!walks(mob)) {
						shoo(mob);
					}
				});
			}
		}
	}

	/** Send Santa over now. Returns how many players (those in the Overworld) can see him. */
	public static int launch(MinecraftServer server) {
		SantaFlightPayload payload = new SantaFlightPayload(RANDOM.nextLong());
		int n = 0;
		for (ServerPlayer p : server.overworld().players()) {
			if (ServerPlayNetworking.canSend(p, SantaFlightPayload.TYPE)) {
				ServerPlayNetworking.send(p, payload);
				n++;
			}
		}
		ticksLeft = n > 0 ? DURATION : ticksLeft;
		return n;
	}

	private static void scare(ServerLevel level) {
		scared.keySet().removeIf(m -> m.isRemoved() || !m.isAlive());
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) {
				continue;
			}
			for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SCARE_RANGE), SantaFlight::scares)) {
				scared.computeIfAbsent(mob, m -> {
					Goal flee = walks(m) && m instanceof PathfinderMob walker ? new FleeGoal(walker) : null;
					if (flee != null) {
						m.getGoalSelector().addGoal(-1, flee);
					}
					return flee;
				});
				scared.putIfAbsent(mob, NOTHING); // not a walker: shooed instead
			}
		}
	}

	private static final Goal NOTHING = new Goal() {
		@Override
		public boolean canUse() {
			return false;
		}
	};

	/** Whether it can follow a path. Slimes only hop where they face, and ghasts and phantoms drift. */
	private static boolean walks(Mob mob) {
		return mob instanceof PathfinderMob && !(mob instanceof AbstractCubeMob);
	}

	/** Keep it moving away from the nearest player; a slime hops. */
	private static void shoo(Mob mob) {
		Player from = mob.isRemoved() ? null : mob.level().getNearestPlayer(mob, SCARE_RANGE);
		if (from == null) {
			return;
		}
		Vec3 away = mob.position().subtract(from.position()).multiply(1, 0, 1).normalize().scale(0.22);
		mob.setDeltaMovement(away.x, mob.onGround() ? 0.4 : mob.getDeltaMovement().y, away.z);
	}

	private static boolean scares(Mob mob) {
		return mob instanceof Enemy && mob.isAlive() && !mob.is(ConventionalEntityTypeTags.BOSSES);
	}

	private static void forgetTarget(Mob mob) {
		if (mob.getTarget() != null) {
			mob.setTarget(null);
		}
		if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
			mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		}
		if (mob instanceof Creeper creeper && !creeper.isIgnited()) {
			creeper.setSwellDir(-1);
		}
	}

	/** He's gone: everyone back to normal. */
	private static void calm() {
		scared.forEach((mob, goal) -> mob.getGoalSelector().removeGoal(goal));
		scared.clear();
	}

	/** Run from the nearest player, over whatever else the mob wanted to do. */
	private static final class FleeGoal extends Goal {
		private final PathfinderMob mob;

		FleeGoal(PathfinderMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public void start() {
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			if (!mob.getNavigation().isDone()) {
				return;
			}
			Player from = mob.level().getNearestPlayer(mob, SCARE_RANGE + 16);
			@Nullable Vec3 to = from == null ? null : DefaultRandomPos.getPosAway(mob, 16, 7, from.position());
			if (to != null) {
				mob.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
			}
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
		}
	}
}
