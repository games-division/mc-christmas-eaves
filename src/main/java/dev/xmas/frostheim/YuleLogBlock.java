// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import dev.xmas.Claims;
import dev.xmas.registry.ModBlocks;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An enchanted Yule log (owner, 2026-12-30). They go right across the bottom of a brick hearth, and each is lit with
 * flint and steel; when the last one catches, they burn away and the way to Frostheim opens.
 * Fire spreads to a log from a burning one beside it, or from ordinary fire (owner, 2026-12-30). 4 states: which way it
 * lies, and lit.
 */
public class YuleLogBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final VoxelShape ALONG_X = Block.box(0, 0, 4, 16, 8, 12);
	private static final VoxelShape ALONG_Z = Block.box(4, 0, 0, 12, 8, 16);

	public YuleLogBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LIT, false));
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean steel = stack.is(Items.FLINT_AND_STEEL);
		if (!steel && !stack.is(Items.FIRE_CHARGE)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		// Always "consumed": anything else and the flint and steel would go on to light an ordinary fire beside it.
		if (!Claims.mayBuild(player, level, pos)) return InteractionResult.CONSUME;
		if (Frostheim.otherEnd(level.dimension()) == null) {
			player.sendOverlayMessage(Component.translatable("message.xmas.yule_log.wrong_world"));
			return InteractionResult.CONSUME;
		}
		Optional<Hearth> hearth = hearthRound(level, pos);
		if (hearth.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.xmas.yule_log.no_hearth"));
			return InteractionResult.CONSUME;
		}
		int missing = burn(level, pos, state, hearth.get());
		if (missing > 0) {
			player.sendOverlayMessage(Component.translatable("message.xmas.yule_log.more", missing));
		}
		level.playSound(null, pos, steel ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, 1);
		if (steel) {
			stack.hurtAndBreak(1, player, hand);
		} else {
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	/** Light this log if it isn't, and open the way if that was the last. Returns how many logs the row is short of. */
	private static int burn(Level level, BlockPos pos, BlockState state, Hearth hearth) {
		if (!state.getValue(LIT)) level.setBlockAndUpdate(pos, state.setValue(LIT, true).setValue(AXIS, hearth.axis()));
		Row row = Row.of(level, hearth);
		if (row.ready()) open(level, hearth);
		return row.missing();
	}

	/** Every log keeps an eye on its neighbours, a few seconds apart: a burning one sees to its row, others catch from what's beside them. */
	private static void again(ScheduledTickAccess ticks, BlockPos pos, Block block, RandomSource random) {
		ticks.scheduleTick(pos, block, 30 + random.nextInt(50));
	}

	static boolean burning(BlockState state) {
		return state.is(BlockTags.FIRE) || state.getBlock() instanceof YuleLogBlock && state.getValue(LIT);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (!level.isClientSide()) again(level, pos, this, level.getRandom());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos neighbourPos,
			BlockState neighbour, RandomSource random) {
		if (!state.getValue(LIT) && burning(neighbour)) again(ticks, pos, this, random);
		return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean lit = state.getValue(LIT);
		if (!lit) {
			for (Direction side : Direction.values()) lit |= burning(level.getBlockState(pos.relative(side)));
			if (!lit) return;
		}
		Optional<Hearth> hearth = Frostheim.otherEnd(level.dimension()) == null ? Optional.empty() : hearthRound(level, pos);
		if (hearth.isPresent()) burn(level, pos, state, hearth.get());
		if (level.getBlockState(pos).is(this)) again(level, pos, this, random);
	}

	static Optional<Hearth> hearthRound(BlockGetter level, BlockPos pos) {
		return Hearth.find(level, pos, Direction.Axis.X, Frostheim::isFrame, YuleLogBlock::empty)
				.or(() -> Hearth.find(level, pos, Direction.Axis.Z, Frostheim::isFrame, YuleLogBlock::empty));
	}

	static boolean empty(BlockState state) {
		return state.isAir() || state.is(BlockTags.FIRE) || state.getBlock() instanceof YuleLogBlock;
	}

	/** Along the bottom of the hearth: how many places have no log, and whether every one has a lit one. */
	record Row(int missing, boolean ready) {
		static Row of(BlockGetter level, Hearth hearth) {
			int missing = 0;
			boolean ready = true;
			for (int i = 0; i < hearth.width(); i++) {
				BlockState state = level.getBlockState(hearth.corner().relative(hearth.axis(), i));
				boolean log = state.getBlock() instanceof YuleLogBlock;
				if (!log) missing++;
				ready &= log && state.getValue(LIT);
			}
			return new Row(missing, ready);
		}
	}

	/** The row burns away and the way opens. Any logs above it drop. */
	private static void open(Level level, Hearth hearth) {
		BlockState portal = ModBlocks.FIREPLACE_PORTAL.defaultBlockState().setValue(FireplacePortalBlock.AXIS, hearth.axis());
		int spare = 0;
		for (BlockPos cell : hearth.cells()) {
			if (cell.getY() > hearth.corner().getY() && level.getBlockState(cell).getBlock() instanceof YuleLogBlock) spare++;
			level.setBlock(cell, portal, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		if (spare > 0) Block.popResource(level, hearth.corner(), new ItemStack(ModBlocks.YULE_LOG, spare));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) return;
		if (random.nextInt(10) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS,
					0.5f + random.nextFloat(), random.nextFloat() * 0.7f + 0.6f, false);
		}
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + random.nextDouble(), pos.getY() + 0.6, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
		}
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		// Across the hearth if it's in one, whichever way you're looking.
		Direction.Axis axis = hearthRound(ctx.getLevel(), ctx.getClickedPos()).map(Hearth::axis).orElse(ctx.getHorizontalDirection().getClockWise().getAxis());
		return defaultBlockState().setValue(AXIS, axis);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(AXIS) : state;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, LIT);
	}
}
