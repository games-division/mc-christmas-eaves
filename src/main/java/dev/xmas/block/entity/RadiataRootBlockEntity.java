// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block.entity;

import dev.xmas.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Growth data of one radiata pine, kept in its root log (never in block states).
 * {@code height == 0} means "not initialised yet": the root works it out from the tree on its next tick.
 */
public class RadiataRootBlockEntity extends BlockEntity {
	private long seed;
	private int height;
	private int maxHeight;
	/** A frozen tree (e.g. a potted Christmas tree, later) never grows. */
	private boolean frozen;
	/** The Christmas it was found decorated (0: never). It stops growing, so the decorations keep their places. */
	private int decorated;

	public RadiataRootBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.RADIATA_ROOT, pos, state);
	}

	public boolean isInitialised() {
		return height > 0;
	}

	public void init(long seed, int height, int maxHeight) {
		this.seed = seed;
		this.height = height;
		this.maxHeight = Math.max(height, maxHeight);
		setChanged();
	}

	public long seed() {
		return seed;
	}

	public int height() {
		return height;
	}

	public int maxHeight() {
		return maxHeight;
	}

	public boolean frozen() {
		return frozen;
	}

	public int decorated() {
		return decorated;
	}

	public void setDecorated(int year) {
		decorated = year;
		setChanged();
	}

	public void setHeight(int height) {
		this.height = height;
		setChanged();
	}

	public void setFrozen(boolean frozen) {
		this.frozen = frozen;
		setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putLong("seed", seed);
		out.putInt("height", height);
		out.putInt("max_height", maxHeight);
		out.putBoolean("frozen", frozen);
		if (decorated != 0) {
			out.putInt("decorated", decorated);
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		seed = in.getLongOr("seed", 0L);
		height = in.getIntOr("height", 0);
		maxHeight = in.getIntOr("max_height", 0);
		frozen = in.getBooleanOr("frozen", false);
		decorated = in.getIntOr("decorated", 0);
	}
}
