// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One of the inflatables standing on a block (owner, 2026-12-24: they can share one, for mini scenes).
 *
 * @param x    where on the block, in pixels
 * @param turn which way it faces, in sixteenths of a turn
 */
public record Placed(Inflatable shape, int x, int z, int turn) {
	private static final int MIDDLE = 8;
	/** Half the width and the height of what can be clicked, in pixels, by size. It stays within the block. */
	private static final int[] HALF = {3, 6, 7, 7}, TALL = {8, 15, 16, 16};

	public static final Codec<Placed> CODEC = RecordCodecBuilder.create(i -> i.group(
			Inflatable.CODEC.fieldOf("inflatable").forGetter(Placed::shape),
			Codec.intRange(0, 16).optionalFieldOf("x", MIDDLE).forGetter(Placed::x),
			Codec.intRange(0, 16).optionalFieldOf("z", MIDDLE).forGetter(Placed::z),
			Codec.intRange(0, 15).optionalFieldOf("turn", 0).forGetter(Placed::turn)).apply(i, Placed::new));

	/** Mini and small ones stand right where {@code at} is; bigger ones in the middle, unless they're {@code sharing} the block. */
	static Placed at(Inflatable shape, BlockPos pos, Vec3 at, float yaw, boolean sharing) {
		boolean exact = shape.size() < Inflatable.MEDIUM || sharing;
		return new Placed(shape, exact ? pixel(at.x - pos.getX()) : MIDDLE, exact ? pixel(at.z - pos.getZ()) : MIDDLE,
				Mth.floor(yaw * 16 / 360 + 0.5F) & 15);
	}

	private static int pixel(double along) {
		return Mth.clamp((int) Math.round(along * 16), 1, 15);
	}

	public float yaw() {
		return turn * 22.5F;
	}

	Placed with(Inflatable shape) {
		return new Placed(shape, x, z, turn);
	}

	static double reach(Inflatable shape) {
		return HALF[shape.size()] / 16.0;
	}

	/** What can be clicked and bumped into, within the block. */
	AABB box() {
		int half = HALF[shape.size()];
		return new AABB(Math.max(0, x - half) / 16.0, 0, Math.max(0, z - half) / 16.0, Math.min(16, x + half) / 16.0, TALL[shape.size()] / 16.0,
				Math.min(16, z + half) / 16.0);
	}

	/** Roughly all of it, however big, in the world. */
	AABB whole(BlockPos pos) {
		return shape.room().makeBoundingBox(pos.getX() + x / 16.0, pos.getY(), pos.getZ() + z / 16.0);
	}
}
