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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Wiring lights to a controller (server only). A strand is the light cells connected through any of their 26
 * neighbours (faces, edges and corners), so runs that turn corners or step diagonally stay one strand. Power cable
 * cells are light cells without bulbs, and redstone dust carries the link too: the fill runs along dust (to the dust
 * beside it, or a step up or down) and picks up light cells touching it. A controller drives the strand it touches,
 * up to {@link #CAP} light cells (cable included) and {@link #DUST_CAP} dust; a cell another controller already drives
 * is left alone.
 */
public final class Strand {
	private Strand() {}

	public static final int CAP = 256;
	/** Redstone dust the fill will follow, on top of {@link #CAP} light cells. */
	public static final int DUST_CAP = 1024;

	public static boolean isDust(BlockState s) {
		return s.is(Blocks.REDSTONE_WIRE);
	}

	/** Flood-fill from the controller, link what's reached (in order, for chase), unlink what isn't any more. */
	public static void relink(ServerLevel level, BlockPos pos, LightControllerBlockEntity ctrl, boolean powered) {
		LongLinkedOpenHashSet found = new LongLinkedOpenHashSet();
		LongOpenHashSet visited = new LongOpenHashSet();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		visited.add(pos.asLong());
		enqueue(level, pos, visited, queue);
		int bulb = 0, dust = 0;
		BlockPos conflict = null;
		while (!queue.isEmpty() && found.size() < CAP) {
			BlockPos p = queue.poll();
			if (isDust(level.getBlockState(p))) {
				if (dust++ < DUST_CAP) {
					enqueueFromDust(level, p, visited, queue);
				}
				continue;
			}
			if (!(level.getBlockEntity(p) instanceof LightsBlockEntity be) || !be.data().hasLights()) {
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

	/**
	 * Redstone or the town switch: turn the controller's lights on or off. False if some of them weren't loaded, so
	 * still need telling.
	 */
	public static boolean applyPower(ServerLevel level, BlockPos pos, LightControllerBlockEntity ctrl, boolean powered) {
		boolean all = true;
		for (long l : ctrl.members()) {
			BlockPos p = BlockPos.of(l);
			if (!level.isLoaded(p)) {
				all = false;
			} else if (level.getBlockEntity(p) instanceof LightsBlockEntity be && pos.equals(be.controller())) {
				setLit(level, p, powered);
			}
		}
		return all;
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
		for (int n = 0; !queue.isEmpty() && n < CAP + DUST_CAP; n++) {
			BlockPos p = queue.poll();
			if (isDust(level.getBlockState(p))) {
				enqueueFromDust(level, p, visited, queue);
				continue;
			}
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
					} else if (isDust(s)) {
						controllersAlongDust(level, n.immutable(), controllers);
					}
				}
			}
		}
		schedule(level, controllers, except);
	}

	/**
	 * Redstone dust was placed or removed at {@code pos} (from the dust mixin): the controllers whose strands run
	 * through or touch the dust line there re-link next tick. Only on placing and removing, not on power changes.
	 */
	public static void dustChanged(Level level, BlockPos pos) {
		if (level.isClientSide()) {
			return;
		}
		Set<BlockPos> controllers = new HashSet<>();
		controllersAlongDust(level, pos, controllers);
		schedule(level, controllers, null);
	}

	/**
	 * Follow the dust line from {@code start} (dust, or where dust just was), up to {@link #DUST_CAP}, collecting the
	 * controllers it touches: controller blocks, and the controllers of light cells touching it.
	 */
	private static void controllersAlongDust(Level level, BlockPos start, Set<BlockPos> controllers) {
		LongOpenHashSet visited = new LongOpenHashSet();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		visited.add(start.asLong());
		queue.add(start);
		BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
		for (int count = 0; !queue.isEmpty() && count < DUST_CAP; count++) {
			BlockPos p = queue.poll();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) {
							continue;
						}
						n.setWithOffset(p, dx, dy, dz);
						if (!level.isLoaded(n)) {
							continue;
						}
						BlockState s = level.getBlockState(n);
						if (s.is(ModBlocks.LIGHT_CONTROLLER)) {
							controllers.add(n.immutable());
						} else if (s.is(ModBlocks.LIGHTS)) {
							if (level.getBlockEntity(n) instanceof LightsBlockEntity be && be.controller() != null) {
								controllers.add(be.controller());
							}
						} else if (isDust(s) && dustStep(dx, dz) && visited.add(n.asLong())) {
							queue.add(n.immutable());
						}
					}
				}
			}
		}
	}

	/** Dust joins dust beside it, or a step up or down: one horizontal step along x or z (not diagonal). */
	private static boolean dustStep(int dx, int dz) {
		return Math.abs(dx) + Math.abs(dz) == 1;
	}

	private static void schedule(Level level, Set<BlockPos> controllers, @Nullable BlockPos except) {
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

	/** Switch a cell's {@code lit} (its light). A cell with no bulbs (only cable) is never lit. */
	public static void setLit(Level level, BlockPos p, boolean lit) {
		if (lit && level.getBlockEntity(p) instanceof LightsBlockEntity be && be.layout().bulbCount() == 0) {
			lit = false;
		}
		BlockState s = level.getBlockState(p);
		if (s.is(ModBlocks.LIGHTS) && s.getValue(LightsBlock.LIT) != lit) {
			// No shape updates: toggling a strand mustn't make every neighbour re-check itself.
			level.setBlock(p, s.setValue(LightsBlock.LIT, lit), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	/** Lights or cable. A cell with only garland or tinsel isn't part of any strand. */
	private static boolean carries(Level level, BlockPos p, BlockState s) {
		return s.is(ModBlocks.LIGHTS) && level.getBlockEntity(p) instanceof LightsBlockEntity be && be.data().hasLights();
	}

	private static void enqueue(ServerLevel level, BlockPos from, LongOpenHashSet visited, ArrayDeque<BlockPos> queue) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dy == 0 && dz == 0) {
						continue;
					}
					BlockPos n = from.offset(dx, dy, dz);
					if (!visited.contains(n.asLong()) && level.isLoaded(n)) {
						BlockState s = level.getBlockState(n);
						if (carries(level, n, s) || isDust(s)) {
							visited.add(n.asLong());
							queue.add(n);
						}
					}
				}
			}
		}
	}

	/** From dust: light cells touching it (26 neighbours), and the dust it joins (beside, or a step up or down). */
	private static void enqueueFromDust(ServerLevel level, BlockPos from, LongOpenHashSet visited, ArrayDeque<BlockPos> queue) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dy == 0 && dz == 0) {
						continue;
					}
					BlockPos n = from.offset(dx, dy, dz);
					if (!visited.contains(n.asLong()) && level.isLoaded(n)) {
						BlockState s = level.getBlockState(n);
						if (carries(level, n, s) || (isDust(s) && dustStep(dx, dz))) {
							visited.add(n.asLong());
							queue.add(n);
						}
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
