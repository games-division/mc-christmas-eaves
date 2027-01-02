// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.yeti;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import dev.xmas.frostheim.Frostheim;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;

/** Which caves are empty, and until when. Once it's time, and nobody's about, another yeti has moved in, with a hoard of its own. */
public final class Yetis extends SavedData {
	/** Three weeks of the game's days (proposed): seven hours or so. */
	public static final int AWAY = 21 * 24_000;

	record Empty(BlockPos bed, List<BlockPos> hoard, long until) {
		static final Codec<Empty> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("bed").forGetter(Empty::bed), BlockPos.CODEC.listOf().fieldOf("hoard").forGetter(Empty::hoard),
				Codec.LONG.fieldOf("until").forGetter(Empty::until)).apply(i, Empty::new));
	}

	static final Codec<Yetis> CODEC = Empty.CODEC.listOf().xmap(Yetis::new, y -> y.empty);
	static final SavedDataType<Yetis> TYPE = new SavedDataType<>(Xmas.id("yetis"), () -> new Yetis(List.of()), CODEC, null);
	private final List<Empty> empty;

	private Yetis(List<Empty> empty) {
		this.empty = new ArrayList<>(empty);
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() == Frostheim.LEVEL && level.getGameTime() % 200 == 0) level.getDataStorage().computeIfAbsent(TYPE).moveIn(level);
		});
		// The lid creaks: one time in three, that wakes it.
		UseBlockCallback.EVENT.register((player, in, hand, hit) -> {
			if (in instanceof ServerLevel level && level.dimension() == Frostheim.LEVEL && !player.isSpectator() && !player.isCreative() && level.getBlockEntity(hit.getBlockPos()) instanceof RandomizableContainerBlockEntity) {
				for (Yeti yeti : level.getEntitiesOfClass(Yeti.class, new AABB(hit.getBlockPos()).inflate(12), y -> y.asleep() && y.guards(hit.getBlockPos()))) if (level.getRandom().nextInt(3) == 0) yeti.wake(player);
			}
			return InteractionResult.PASS;
		});
	}

	static void gone(ServerLevel level, BlockPos bed, List<BlockPos> hoard) {
		Yetis all = level.getDataStorage().computeIfAbsent(TYPE);
		all.empty.removeIf(e -> e.bed.equals(bed));
		all.empty.add(new Empty(bed, hoard, level.getGameTime() + AWAY));
		all.setDirty();
	}

	/** For trying it out: as if the time had passed. */
	public static void hurry(ServerLevel level) {
		Yetis all = level.getDataStorage().computeIfAbsent(TYPE);
		all.empty.replaceAll(e -> new Empty(e.bed, e.hoard, 0));
		all.setDirty();
	}

	private void moveIn(ServerLevel level) {
		if (empty.removeIf(e -> {
			if (e.until > level.getGameTime() || !level.isLoaded(e.bed) || level.getNearestPlayer(e.bed.getX(), e.bed.getY(), e.bed.getZ(), 32, false) != null) return false;
			for (BlockPos at : e.hoard) {
				if (level.getBlockState(at).canBeReplaced()) level.setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
				// What somebody's left in a chest stays there.
				if (level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest && chest.isEmpty()) chest.setLootTable(YetiCave.HOARD, level.getRandom().nextLong());
			}
			Yeti.moveIn(level, e.bed, level.getRandom().nextFloat() * 360, e.hoard);
			return true;
		})) setDirty();
	}
}
