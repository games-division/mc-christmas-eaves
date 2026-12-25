// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModEntities;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A snowman being built (owner, 2026-12-24), or left as an ornament: two snow blocks that have had coal, a carrot or a
 * stick put on them. Once it has everything, a hat brings it to life as a {@link SnowPerson}. It has no item: it starts
 * from a free-standing stack of two snow blocks. 2 states: half; the rest is in {@link SnowmanBlockEntity}.
 */
public class SnowmanBlock extends Block implements EntityBlock {
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	private static final VoxelShape LOWER = Block.box(1, 0, 1, 15, 16, 15), UPPER = Block.box(3, 0, 3, 13, 12, 13);

	public SnowmanBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER));
	}

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (player.isSpectator() || !SnowPart.isPart(stack) || !level.getBlockState(hit.getBlockPos()).is(Blocks.SNOW_BLOCK)) {
				return InteractionResult.PASS;
			}
			BlockPos lower = stackAt(level, hit.getBlockPos());
			if (lower == null || !player.mayUseItemAt(lower, hit.getDirection(), stack) || !dev.xmas.Claims.mayBuild(player, level, lower)) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				place(level, lower, player.getYRot() + 180, 0);
				if (level.getBlockEntity(lower) instanceof SnowmanBlockEntity be) {
					add(level, lower, be, stack, player);
				}
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** The lower block of the two snow blocks {@code clicked} is part of, if they stand free of other snow; else null. */
	static @Nullable BlockPos stackAt(BlockGetter level, BlockPos clicked) {
		BlockPos lower = level.getBlockState(clicked.above()).is(Blocks.SNOW_BLOCK) ? clicked : clicked.below();
		for (BlockPos p : new BlockPos[] {lower, lower.above()}) {
			if (!level.getBlockState(p).is(Blocks.SNOW_BLOCK)) {
				return null;
			}
			for (Direction d : Direction.Plane.HORIZONTAL) {
				if (level.getBlockState(p.relative(d)).is(Blocks.SNOW_BLOCK)) {
					return null;
				}
			}
		}
		return level.getBlockState(lower.above(2)).isAir() ? lower : null;
	}

	static void place(Level level, BlockPos lower, float yaw, int parts) {
		BlockState state = ModBlocks.SNOWMAN.defaultBlockState();
		// Both halves before anything looks at them, or each finds the other missing.
		level.setBlock(lower, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.setBlock(lower.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
		if (level.getBlockEntity(lower) instanceof SnowmanBlockEntity be) {
			be.face(yaw);
			be.setParts(parts);
		}
	}

	private static boolean add(Level level, BlockPos lower, SnowmanBlockEntity be, ItemStack stack, Player player) {
		SnowPart part = SnowPart.next(stack, be.parts());
		if (part == null) {
			return false;
		}
		be.setParts(be.parts() | part.bit());
		stack.consume(1, player);
		level.playSound(null, lower, SoundEvents.SNOW_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
		if (be.parts() == SnowPart.ALL) {
			player.sendOverlayMessage(Component.translatable("message.xmas.snowman_ready"));
		}
		return true;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HALF);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new SnowmanBlockEntity(pos, state) : null;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER;
	}

	/** Half a snowman falls apart. The lower half drops everything (its block entity does it). */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
			BlockPos otherPos, BlockState other, RandomSource random) {
		DoubleBlockHalf half = state.getValue(HALF);
		if (side == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN) && !(other.is(this) && other.getValue(HALF) != half)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, side, otherPos, other, random);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
		boolean hat = stack.getItem() instanceof SnowHatItem;
		if (!(level.getBlockEntity(lower) instanceof SnowmanBlockEntity be) || !hat && !SnowPart.isPart(stack)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (!dev.xmas.Claims.mayBuild(player, level, lower)) {
			return InteractionResult.FAIL;
		}
		if (!hat) {
			// Already has it: don't eat the carrot instead.
			return add(level, lower, be, stack, player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
		}
		if (be.parts() != SnowPart.ALL) {
			player.sendOverlayMessage(missing(be.parts()));
			return InteractionResult.FAIL;
		}
		wake(server, lower, be, stack, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static Component missing(int parts) {
		MutableComponent list = Component.empty();
		String before = "";
		for (var item : SnowPart.missing(parts).stream().map(SnowPart::item).distinct().toList()) {
			list.append(before).append(new ItemStack(item).getHoverName());
			before = ", ";
		}
		return Component.translatable("message.xmas.snowman_needs", list);
	}

	private static void wake(ServerLevel level, BlockPos lower, SnowmanBlockEntity be, ItemStack hat, Player player) {
		SnowPerson person = new SnowPerson(ModEntities.SNOW_PERSON, level);
		float yaw = be.yaw();
		person.setHat(((SnowHatItem) hat.getItem()).hat);
		person.setCustomName(hat.get(DataComponents.CUSTOM_NAME));
		person.snapTo(lower.getX() + 0.5, lower.getY(), lower.getZ() + 0.5, yaw, 0);
		person.yBodyRot = person.yHeadRot = yaw;
		person.setHomeTo(lower, SnowPerson.GUARD_RADIUS);
		be.wake();
		level.setBlock(lower.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.setBlock(lower, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.updateNeighborsAt(lower.above(), Blocks.AIR);
		level.addFreshEntity(person);
		person.greet(player);
		hat.consume(1, player);
		level.sendParticles(ParticleTypes.SNOWFLAKE, lower.getX() + 0.5, lower.getY() + 1.2, lower.getZ() + 0.5, 40, 0.5, 0.8, 0.5, 0.05);
		level.playSound(null, lower, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 1.2F);
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
		return new ItemStack(Items.SNOW_BLOCK);
	}
}
