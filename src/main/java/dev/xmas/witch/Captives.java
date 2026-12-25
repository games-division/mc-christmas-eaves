// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import dev.xmas.registry.ModBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;

/** Hansel and Gretel, in the witch's cage: villager children with a tag, who reward whoever lets them out. */
public final class Captives {
	private Captives() {}

	/** Two houses in five have them (owner: "random, not guaranteed"). */
	static final float CHANCE = 0.4F;
	static final String TAG = "xmas.captive";
	/** They don't grow up while they wait: this is ten days of someone being near. */
	private static final int YOUNG = -24000 * 10;
	/** Shut in, if they can't get to more than this many blocks of floor. */
	private static final int CAGE = 12;

	static void lockUp(ServerLevelAccessor level, BlockPos one, BlockPos other) {
		int i = 0;
		for (BlockPos pos : List.of(one, other)) {
			Villager child = EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (child == null) {
				return;
			}
			child.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
			child.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			child.setAge(YOUNG);
			child.setCustomName(Component.translatable(i++ == 0 ? "xmas.hansel" : "xmas.gretel"));
			child.setPersistenceRequired();
			child.addTag(TAG);
			level.addFreshEntityWithPassengers(child);
		}
	}

	static void init() {
		initKnocking();
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!(entity instanceof Villager child) || !child.entityTags().contains(TAG) || !child.isAlive() || player.isSpectator()) {
				return InteractionResult.PASS;
			}
			if (hand == InteractionHand.MAIN_HAND && level instanceof ServerLevel server) {
				if (shutIn(level, child.blockPosition())) {
					callOut(player, child);
				} else {
					thank(server, child, player);
				}
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** The bars are in the way of talking to them, so knocking on those does: they answer. */
	private static void initKnocking() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.getMainHandItem().isEmpty() || !level.getBlockState(hit.getBlockPos()).is(ModBlocks.CANDY_CANE_BARS)) {
				return InteractionResult.PASS;
			}
			List<Villager> inside = level.getEntitiesOfClass(Villager.class, new AABB(hit.getBlockPos()).inflate(3), v -> v.isAlive() && v.entityTags().contains(TAG));
			if (level.isClientSide() || inside.isEmpty()) {
				return InteractionResult.PASS; // the client doesn't know who's a captive
			}
			callOut(player, inside.get(level.getRandom().nextInt(inside.size())));
			return InteractionResult.SUCCESS_SERVER;
		});
	}

	private static void callOut(Player player, Villager child) {
		player.sendOverlayMessage(Component.translatable("xmas.captive.help", child.getName()));
		child.playSound(SoundEvents.VILLAGER_NO, 1, 1.6F);
	}

	private static void thank(ServerLevel level, Villager child, Player player) {
		child.removeTag(TAG);
		child.setAge(-24000);
		player.sendOverlayMessage(Component.translatable("xmas.captive.thanks", child.getName()));
		child.playSound(SoundEvents.VILLAGER_CELEBRATE, 1, 1.6F);
		level.sendParticles(ParticleTypes.HEART, child.getX(), child.getY() + 1.2, child.getZ(), 6, 0.3, 0.3, 0.3, 0);
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, child.position())
				.withParameter(LootContextParams.THIS_ENTITY, child).create(LootContextParamSets.GIFT);
		for (ItemStack gift : level.getServer().reloadableRegistries().getLootTable(WitchHouses.table("hansel_and_gretel")).getRandomItems(params)) {
			child.spawnAtLocation(level, gift);
		}
	}

	/** Can someone standing here only walk about in a cage? */
	static boolean shutIn(Level level, BlockPos from) {
		Set<BlockPos> seen = new HashSet<>(Set.of(from));
		ArrayDeque<BlockPos> next = new ArrayDeque<>(seen);
		while (!next.isEmpty()) {
			BlockPos pos = next.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos to = pos.relative(d);
				if (level.getBlockState(to).getCollisionShape(level, to).isEmpty() && seen.add(to)) {
					if (seen.size() > CAGE) {
						return false;
					}
					next.add(to);
				}
			}
		}
		return true;
	}
}
