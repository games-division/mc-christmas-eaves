// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import dev.xmas.block.RadiataRootLogBlock;
import dev.xmas.block.entity.RadiataRootBlockEntity;
import dev.xmas.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Taking a whole radiata pine with an XMAS axe.
 *
 * <p>From the broken log, a flood fill over radiata logs, needles and root logs looks for the tree's
 * {@code radiata_root_log} (logs first, so it runs down the trunk). The capture is accepted only if it finds a
 * root whose shape contains the broken log, so a player's radiata-log build is never taken: it falls back to
 * a normal break. What is removed is exactly the root's shape positions that still hold the right block,
 * never a neighbouring tree's blocks that happen to touch.
 */
public final class TreeCapture {
	private TreeCapture() {}

	/** Most blocks the search visits. */
	public static final int MAX_VISITED = 400;
	/** Furthest the search goes from the broken block on any axis. */
	public static final int MAX_RADIUS = 24;

	/** Logs that can start a capture: a radiata log or the root log itself. */
	public static boolean canStart(BlockState state) {
		return state.is(ModBlocks.RADIATA_LOG) || state.is(ModBlocks.RADIATA_ROOT_LOG);
	}

	private static boolean isTreeBlock(BlockState state) {
		return state.is(ModBlocks.RADIATA_LOG) || state.is(ModBlocks.RADIATA_ROOT_LOG) || state.is(ModBlocks.RADIATA_NEEDLES);
	}

	/** Finds the root of the tree that {@code start} belongs to, or empty if none (a log build, etc.). */
	public static Optional<BlockPos> findRoot(Level level, BlockPos start) {
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		Set<BlockPos> seen = new HashSet<>();
		queue.add(start);
		seen.add(start);
		while (!queue.isEmpty() && seen.size() <= MAX_VISITED) {
			BlockPos p = queue.poll();
			BlockState s = level.getBlockState(p);
			if (s.is(ModBlocks.RADIATA_ROOT_LOG) && belongsTo(level, p, start)) return Optional.of(p);
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				if (seen.contains(n) || Math.abs(n.getX() - start.getX()) > MAX_RADIUS
						|| Math.abs(n.getY() - start.getY()) > MAX_RADIUS || Math.abs(n.getZ() - start.getZ()) > MAX_RADIUS) {
					continue;
				}
				BlockState ns = level.getBlockState(n);
				if (!isTreeBlock(ns)) continue;
				seen.add(n);
				// Logs first: the trunk leads to the root.
				if (ns.is(ModBlocks.RADIATA_NEEDLES)) queue.addLast(n);
				else queue.addFirst(n);
			}
		}
		return Optional.empty();
	}

	/** True if the root's tree has a log at {@code start}'s position in its shape. */
	private static boolean belongsTo(Level level, BlockPos root, BlockPos start) {
		if (!(level.getBlockEntity(root) instanceof RadiataRootBlockEntity be)) return false;
		RadiataRootLogBlock.ensureInitialised(level, root, be);
		RadiataShape.Part part = RadiataShape.shape(be.seed(), be.height()).get(start.subtract(root));
		return part != null && part.kind() == RadiataShape.Kind.LOG;
	}

	/** The block that a shape entry expects in the world. */
	private static boolean matches(BlockState state, BlockPos rel, RadiataShape.Part part) {
		if (rel.equals(BlockPos.ZERO)) return state.is(ModBlocks.RADIATA_ROOT_LOG);
		return part.kind() == RadiataShape.Kind.LOG ? state.is(ModBlocks.RADIATA_LOG) : state.is(ModBlocks.RADIATA_NEEDLES);
	}

	/** Reads the tree at {@code root} without changing anything. */
	public static Optional<ChristmasTree> read(Level level, BlockPos root) {
		if (!(level.getBlockEntity(root) instanceof RadiataRootBlockEntity be)) return Optional.empty();
		RadiataRootLogBlock.ensureInitialised(level, root, be);
		List<Map.Entry<BlockPos, RadiataShape.Part>> entries = List.copyOf(RadiataShape.shape(be.seed(), be.height()).entrySet());
		BitSet bits = new BitSet();
		for (int i = 0; i < entries.size(); i++) {
			BlockPos rel = entries.get(i).getKey();
			if (matches(level.getBlockState(root.offset(rel)), rel, entries.get(i).getValue())) bits.set(i);
		}
		// Hook: decorations on the tree's needles will be read here and stored with the tree.
		return Optional.of(ChristmasTree.of(be.seed(), be.height(), be.maxHeight(), bits));
	}

	/**
	 * Takes the tree that the log at {@code start} belongs to: reads it, then removes its blocks without drops
	 * (top down, water stays where needles were waterlogged). Empty if it isn't part of a tree.
	 */
	public static Optional<ChristmasTree> capture(ServerLevel level, BlockPos start) {
		Optional<BlockPos> root = findRoot(level, start);
		if (root.isEmpty()) return Optional.empty();
		Optional<ChristmasTree> tree = read(level, root.get());
		if (tree.isEmpty()) return Optional.empty();
		List<Map.Entry<BlockPos, RadiataShape.Part>> present = tree.get().presentEntries();
		for (int i = present.size() - 1; i >= 0; i--) {
			BlockPos p = root.get().offset(present.get(i).getKey());
			level.setBlock(p, level.getFluidState(p).createLegacyBlock(), Block.UPDATE_ALL);
		}
		return tree;
	}
}
