// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.gift.PresentSize;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wrapped present, one block per size (small, medium, large: 9, 18 or 27 slots). One block state each: the box is
 * square and the bow symmetric, so it needs no facing; the wrapping colour is in the block entity.
 */
public class PresentBlock extends GiftBlock {
	public static final int DEFAULT_COLOUR = 0xB3202A;

	public final PresentSize size;
	private final VoxelShape shape;

	public PresentBlock(PresentSize size, Properties props) {
		super(props);
		this.size = size;
		double lo = 8 - size.half, hi = 8 + size.half;
		this.shape = box(lo, 0, lo, hi, size.height + size.bow, hi);
	}

	@Override
	public int slots() {
		return size.slots;
	}

	@Override
	public boolean waitsForChristmas() {
		return true;
	}

	@Override
	public int defaultColour() {
		return DEFAULT_COLOUR;
	}

	@Override
	protected SoundEvent openSound() {
		return SoundEvents.BUNDLE_DROP_CONTENTS;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shape;
	}
}
