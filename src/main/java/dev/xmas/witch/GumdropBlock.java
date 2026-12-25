// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A sugary gumdrop. 4 states: each one placed is the next colour along, so a row of them is mixed. */
public class GumdropBlock extends Block {
	public enum Colour implements StringRepresentable {
		RED, GREEN, YELLOW, PURPLE;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public static final EnumProperty<Colour> COLOUR = EnumProperty.create("colour", Colour.class);
	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 8, 12);

	public GumdropBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(COLOUR, Colour.RED));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(COLOUR);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	/** By where it is, so the client and server agree and neighbours differ. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockPos pos = ctx.getClickedPos();
		return defaultBlockState().setValue(COLOUR, Colour.values()[Math.floorMod(pos.getX() + pos.getY() * 2 + pos.getZ(), 4)]);
	}
}
