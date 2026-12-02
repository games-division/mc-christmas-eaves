// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A whole radiata pine as carried in the {@code xmas:christmas_tree} item component.
 *
 * <p>The shape is not stored block by block: {@link RadiataShape#shape(long, int)} is deterministic, so
 * {@code seed + height} gives every position, and {@code present} is a bitset over that shape's entries (in
 * its iteration order) saying which of them were really there when the tree was taken. A tree that grew
 * against a wall, or had a branch chopped off, rebuilds exactly as it was.
 *
 * <p>{@code shapeVersion} records which version of the shape function the bitset belongs to, so a future
 * change to the shape can be detected. Decorations will be added later as another optional field (the
 * codec uses optional fields, so old items keep loading).
 *
 * @param maxHeight the height the tree was growing towards (0 = unknown; a planted tree then rolls one)
 */
public record ChristmasTree(int shapeVersion, long seed, int height, int maxHeight, long[] present) {
	public static final Codec<ChristmasTree> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("shape_version", 1).forGetter(ChristmasTree::shapeVersion),
			Codec.LONG.fieldOf("seed").forGetter(ChristmasTree::seed),
			Codec.intRange(RadiataShape.MIN_HEIGHT, RadiataShape.MAX_HEIGHT).fieldOf("height").forGetter(ChristmasTree::height),
			Codec.INT.optionalFieldOf("max_height", 0).forGetter(ChristmasTree::maxHeight),
			Codec.LONG_STREAM.xmap(s -> s.toArray(), Arrays::stream).fieldOf("present").forGetter(ChristmasTree::present)
	).apply(i, ChristmasTree::new));

	public static final StreamCodec<ByteBuf, ChristmasTree> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ChristmasTree::shapeVersion,
			ByteBufCodecs.LONG, ChristmasTree::seed,
			ByteBufCodecs.VAR_INT, ChristmasTree::height,
			ByteBufCodecs.VAR_INT, ChristmasTree::maxHeight,
			ByteBufCodecs.LONG_ARRAY, ChristmasTree::present,
			ChristmasTree::new);

	public ChristmasTree {
		present = present.clone();
	}

	/** A tree with every position of its shape present. */
	public static ChristmasTree full(long seed, int height, int maxHeight) {
		BitSet bits = new BitSet();
		bits.set(0, RadiataShape.shape(seed, height).size());
		return of(seed, height, maxHeight, bits);
	}

	public static ChristmasTree of(long seed, int height, int maxHeight, BitSet present) {
		return new ChristmasTree(RadiataShape.VERSION, seed, height, maxHeight, present.toLongArray());
	}

	public BitSet presentBits() {
		return BitSet.valueOf(present);
	}

	/** The shape's entries in order (relative to the root), as the bitset indexes them. */
	public List<Map.Entry<BlockPos, RadiataShape.Part>> shapeEntries() {
		return new ArrayList<>(RadiataShape.shape(seed, height).entrySet());
	}

	/** The present entries only, bottom-up. */
	public List<Map.Entry<BlockPos, RadiataShape.Part>> presentEntries() {
		List<Map.Entry<BlockPos, RadiataShape.Part>> all = shapeEntries();
		BitSet bits = presentBits();
		List<Map.Entry<BlockPos, RadiataShape.Part>> out = new ArrayList<>();
		for (int i = 0; i < all.size(); i++) {
			if (bits.get(i)) out.add(all.get(i));
		}
		return out;
	}

	/** How many blocks the rebuilt tree has. */
	public int blockCount() {
		return presentEntries().size();
	}

	/**
	 * The fit check: true only if every present position, placed with its root at {@code root}, is free
	 * ({@code free} also answers "inside the world height"). Nothing is placed unless this passes.
	 */
	public boolean fits(BlockPos root, Predicate<BlockPos> free) {
		for (Map.Entry<BlockPos, RadiataShape.Part> e : presentEntries()) {
			if (!free.test(root.offset(e.getKey()))) return false;
		}
		return true;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof ChristmasTree t && shapeVersion == t.shapeVersion && seed == t.seed && height == t.height
				&& maxHeight == t.maxHeight && presentBits().equals(t.presentBits());
	}

	@Override
	public int hashCode() {
		return ((Long.hashCode(seed) * 31 + height) * 31 + maxHeight) * 31 + presentBits().hashCode() + shapeVersion;
	}

	@Override
	public String toString() {
		return "ChristmasTree[v" + shapeVersion + ", seed=" + seed + ", height=" + height + ", max=" + maxHeight
				+ ", present=" + presentBits().cardinality() + "/" + RadiataShape.shape(seed, height).size() + "]";
	}
}
