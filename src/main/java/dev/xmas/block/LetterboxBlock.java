// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.block;

import dev.xmas.registry.ModItems;
import dev.xmas.santa.SantaData;
import dev.xmas.wish.ChristmasList;
import dev.xmas.wish.Wishes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The North Pole letterbox (owner, 2026-12-23): right-click it with a Christmas list to post the list to Santa. The
 * list goes in the box, and its author's newest posted list is the one he picks from. 4 states: facing.
 */
public class LetterboxBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 2, 14), Block.box(3, 2, 3, 13, 12, 13),
			Block.box(2, 12, 2, 14, 14, 14), Block.box(3, 14, 3, 13, 16, 13));

	public LetterboxBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModItems.CHRISTMAS_LIST)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		ChristmasList list = stack.getOrDefault(ModItems.CHRISTMAS_LIST_DATA, ChristmasList.BLANK);
		List<List<Identifier>> wishes = list.lines().stream().map(ChristmasList.Line::items)
				.filter(items -> items.stream().anyMatch(Wishes::canBring)).toList();
		if (list.author().isEmpty() || wishes.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.xmas.list_empty"));
			return InteractionResult.FAIL;
		}
		SantaData.get(server.getServer()).setWishes(list.author().get(), wishes);
		stack.consume(1, player);
		level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0F, 0.9F);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.6F, 1.6F);
		server.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 24, 0.3, 0.3, 0.3, 0.03);
		player.sendOverlayMessage(Component.translatable("message.xmas.list_posted", wishes.size()));
		return InteractionResult.SUCCESS_SERVER;
	}

	/** An empty hand: has Santa had your list? */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			int wishes = SantaData.get(server.getServer()).wishes(player.getUUID()).size();
			player.sendOverlayMessage(wishes == 0 ? Component.translatable("message.xmas.letterbox_none")
					: Component.translatable("message.xmas.letterbox_has", wishes));
		}
		return InteractionResult.SUCCESS;
	}
}
