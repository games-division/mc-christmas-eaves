// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

import dev.xmas.block.LightsBlock;
import dev.xmas.block.entity.LightControllerBlockEntity;
import dev.xmas.block.entity.LightsBlockEntity;
import dev.xmas.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Wiring lights to a controller (server only). A strand is the light cells connected through any of their 26
 * neighbours (faces, edges and corners), so runs that turn corners or step diagonally stay one strand. A controller
 * drives the strand it touches, up to {@link #CAP} cells; a cell another controller already drives is left alone.
 */
public final class Strand {
	private Strand() {}

	public static final int CAP = 256;

	/** Flood-fill from the controller, link what's reached (in order, for chase), unlink what isn't any more. */
	public static void relink(ServerLevel level, BlockPos pos, LightControllerBlockEntity ctrl, boolean powered) {
		LongLinkedOpenHashSet found = new LongLinkedOpenHashSet();
		LongOpenHashSet visited = new LongOpenHashSet();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		visited.add(pos.asLong());
		enqueue(level, pos, visited, queue);
		int bulb = 0;
		BlockPos conflict = null;
		while (!queue.isEmpty() && found.size() < CAP) {
			BlockPos p = queue.poll();
			if (!(level.getBlockEntity(p) instanceof LightsBlockEntity be)) {
				continue;
			}
			BlockPos owner = be.controller();
			if (owner != null && !owner.equals(pos) && drivenBy(level, owner, p)) {
				conflict = p;
				continue;
			}
			found.add(p.asLong());
			be.link(pos, bulb);
			bulb += be.layout().bulbCount();
			setLit(level, p, powered);
			enqueue(level, p, visited, queue);
		}
		for (long l : ctrl.members()) {
			if (found.contains(l)) {
				continue;
			}
			BlockPos p = BlockPos.of(l);
			if (level.isLoaded(p) && level.getBlockEntity(p) instanceof LightsBlockEntity be && pos.equals(be.controller())) {
				be.link(null, 0);
				setLit(level, p, false);
				lightChanged(level, p, pos);
			}
		}
		ctrl.setMembers(found);
		if (conflict != null) {
			reportConflict(level, pos, conflict);
		}
	}

	/** Redstone into the controller: switch its lights on or off. */
	public static void applyPower(ServerLevel level, BlockPos pos, LightControllerBlockEntity ctrl, boolean powered) {
		for (long l : ctrl.members()) {
			BlockPos p = BlockPos.of(l);
			if (level.isLoaded(p) && level.getBlockEntity(p) instanceof LightsBlockEntity be && pos.equals(be.controller())) {
				setLit(level, p, powered);
			}
		}
	}

	/**
	 * The controller at {@code pos} is gone: every light cell it could reach (the same fill, capped) checks its link
	 * next tick, then goes dark, or joins another controller it touches.
	 */
	public static void release(ServerLevel level, BlockPos pos) {
		LongOpenHashSet visited = new LongOpenHashSet();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		visited.add(pos.asLong());
		enqueue(level, pos, visited, queue);
		for (int n = 0; !queue.isEmpty() && n < CAP; n++) {
			BlockPos p = queue.poll();
			level.scheduleTick(p, ModBlocks.LIGHTS, 1);
			enqueue(level, p, visited, queue);
		}
	}

	/**
	 * A light cell was placed, changed or unlinked: the controllers around it (its own, its neighbours', and any
	 * controller block touching it) re-link next tick. Several changes in one tick make one re-link per controller.
	 */
	public static void lightChanged(Level level, BlockPos pos, @Nullable BlockPos except) {
		Set<BlockPos> controllers = new HashSet<>();
		if (level.getBlockEntity(pos) instanceof LightsBlockEntity own && own.controller() != null) {
			controllers.add(own.controller());
		}
		BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dy == 0 && dz == 0) {
						continue;
					}
					n.setWithOffset(pos, dx, dy, dz);
					if (!level.isLoaded(n)) {
						continue;
					}
					BlockState s = level.getBlockState(n);
					if (s.is(ModBlocks.LIGHT_CONTROLLER)) {
						controllers.add(n.immutable());
					} else if (s.is(ModBlocks.LIGHTS) && level.getBlockEntity(n) instanceof LightsBlockEntity be
							&& be.controller() != null) {
						controllers.add(be.controller());
					}
				}
			}
		}
		for (BlockPos c : controllers) {
			if (!c.equals(except) && level.isLoaded(c) && level.getBlockState(c).is(ModBlocks.LIGHT_CONTROLLER)) {
				level.scheduleTick(c, ModBlocks.LIGHT_CONTROLLER, 1);
			}
		}
	}

	/** Is the cell at {@code p} really driven by the controller at {@code owner}? (Unloaded: assume so.) */
	public static boolean drivenBy(Level level, BlockPos owner, BlockPos p) {
		if (!level.isLoaded(owner)) {
			return true;
		}
		return level.getBlockEntity(owner) instanceof LightControllerBlockEntity c && c.hasMember(p);
	}

	public static void setLit(Level level, BlockPos p, boolean lit) {
		BlockState s = level.getBlockState(p);
		if (s.is(ModBlocks.LIGHTS) && s.getValue(LightsBlock.LIT) != lit) {
			// No shape updates: toggling a strand mustn't make every neighbour re-check itself.
			level.setBlock(p, s.setValue(LightsBlock.LIT, lit), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	private static void enqueue(ServerLevel level, BlockPos from, LongOpenHashSet visited, ArrayDeque<BlockPos> queue) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dy == 0 && dz == 0) {
						continue;
					}
					BlockPos n = from.offset(dx, dy, dz);
					if (visited.add(n.asLong()) && level.isLoaded(n) && level.getBlockState(n).is(ModBlocks.LIGHTS)) {
						queue.add(n);
					}
				}
			}
		}
	}

	private static void reportConflict(ServerLevel level, BlockPos controller, BlockPos cell) {
		level.sendParticles(ParticleTypes.SMOKE, cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5, 8, 0.25, 0.25, 0.25, 0.01);
		level.sendParticles(ParticleTypes.SMOKE, controller.getX() + 0.5, controller.getY() + 1.0, controller.getZ() + 0.5, 8, 0.25, 0.1, 0.25, 0.01);
		for (ServerPlayer player : level.players()) {
			if (player.blockPosition().distSqr(controller) <= 16 * 16) {
				player.sendOverlayMessage(Component.translatable("message.xmas.two_controllers"));
			}
		}
	}
}
