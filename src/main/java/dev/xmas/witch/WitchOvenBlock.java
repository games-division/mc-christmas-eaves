// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.Claims;
import dev.xmas.Xmas;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The witch's oven, two blocks high with a fire always in it. 8 states: facing and half. Gingerbread dough bakes in it, and
 * a {@link GingerbreadWitch} nearby can't help coming to look in. Walls stacked on top of it are its chimney, and smoke.
 */
public class WitchOvenBlock extends Block implements EntityBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	/** How long dough takes to bake: also about how long the witch looks in for. */
	public static final int BAKES = 200;
	private static final int SMELLS = 16;
	/** Bricks a chimney can be built of, below the wall at its top. */
	private static final TagKey<Block> CHIMNEY = TagKey.create(Registries.BLOCK, Xmas.id("chimney_bricks"));
	/** The mouth is a hollow in the front of the lower half, up to this many pixels deep. */
	private static final VoxelShape[] LOWER = new VoxelShape[4];

	static {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			// Drawn facing south: the back 8 pixels solid, then a floor and two sides.
			VoxelShape shape = Shapes.empty();
			for (double[] b : new double[][] {{0, 0, 0, 16, 16, 8}, {0, 0, 8, 16, 3, 16}, {0, 3, 8, 3, 16, 16}, {13, 3, 8, 16, 16, 16}}) {
				double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
				for (int turn = d.get2DDataValue(); turn > 0; turn--) { // south, west, north, east: clockwise
					double nx0 = 16 - z1, nz0 = x0, nx1 = 16 - z0, nz1 = x1;
					x0 = nx0;
					z0 = nz0;
					x1 = nx1;
					z1 = nz1;
				}
				shape = Shapes.or(shape, Block.box(x0, b[1], z0, x1, b[4], z1));
			}
			LOWER[d.get2DDataValue()] = shape;
		}
	}

	public WitchOvenBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(HALF, DoubleBlockHalf.LOWER));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER ? Shapes.block() : LOWER[state.getValue(FACING).get2DDataValue()];
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockPos above = ctx.getClickedPos().above();
		return ctx.getLevel().isInsideBuildHeight(above) && ctx.getLevel().getBlockState(above).canBeReplaced(ctx)
				? defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()) : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
	}

	/** It stands or falls as one. Only the lower half drops anything. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos otherPos,
			BlockState other, RandomSource random) {
		Direction toOther = state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
		return side == toOther && !(other.is(this) && other.getValue(HALF) != state.getValue(HALF)) ? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, level, ticks, pos, side, otherPos, other, random);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER && player.preventsBlockDrops() && level.getBlockState(pos.below()).is(this)) {
			level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModItems.GINGERBREAD_DOUGH)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		BlockPos oven = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (level.getBlockTicks().hasScheduledTick(oven, this)) {
			return InteractionResult.CONSUME; // one at a time
		}
		stack.consume(1, player);
		level.scheduleTick(oven, this, BAKES);
		level.playSound(null, oven, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4F, 1.4F);
		for (GingerbreadWitch witch : level.getEntitiesOfClass(GingerbreadWitch.class, new AABB(oven).inflate(SMELLS), LivingEntity::isAlive)) {
			witch.lookIn(oven, state.getValue(FACING));
			break;
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Baked: it comes out of the front. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
			Direction out = state.getValue(FACING);
			ItemEntity baked = new ItemEntity(level, pos.getX() + 0.5 + out.getStepX() * 0.8, pos.getY() + 0.5, pos.getZ() + 0.5 + out.getStepZ() * 0.8,
					new ItemStack(ModItems.GINGERBREAD), out.getStepX() * 0.12, 0.15, out.getStepZ() * 0.12);
			level.addFreshEntity(baked);
			level.playSound(null, pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1, 1);
		}
	}

	/** Hot, if you lean in. The witch is used to it. */
	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (level instanceof ServerLevel server && state.getValue(HALF) == DoubleBlockHalf.LOWER && entity instanceof LivingEntity && !(entity instanceof GingerbreadWitch)) {
			entity.hurtServer(server, level.damageSources().campfire(), 1);
		}
		super.entityInside(state, level, pos, entity, effects, precise);
	}

	/**
	 * The top of the chimney: the last of the walls standing on the oven, or null if there are none or it's blocked off. It goes
	 * through a floor or a roof one block thick, if there's more chimney on the other side. It can be brick for as far as you like,
	 * but only a wall lets the smoke out at the top.
	 */
	static @Nullable BlockPos chimneyTop(BlockGetter level, BlockPos upperHalf, Predicate<BlockState> wall, Predicate<BlockState> brick) {
		BlockPos at = upperHalf.above(), top = null;
		while (true) {
			BlockState state = level.getBlockState(at), next = level.getBlockState(at.above());
			if (wall.test(state)) {
				top = at;
				at = at.above();
			} else if (brick.test(state)) {
				top = null;
				at = at.above();
			} else if (state.getCollisionShape(level, at).isEmpty()) {
				return top;
			} else if (wall.test(next) || brick.test(next)) {
				at = at.above();
			} else {
				return null;
			}
		}
	}

	/** Holds nothing: it's what lets the chimney smoke steadily, and be seen from far away, as a campfire's does. */
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WitchOvenBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER ? (l, pos, s, be) -> smoke(l, pos) : null;
	}

	private static void smoke(Level level, BlockPos upperHalf) {
		// Thinner from far away, where it can't be told: a whole village of chimneys is thousands of puffs.
		boolean near = level.hasNearbyAlivePlayer(upperHalf.getX(), upperHalf.getY(), upperHalf.getZ(), 32);
		if (level.getRandom().nextFloat() >= (near ? 0.11F : 0.04F)) {
			return;
		}
		BlockPos top = chimneyTop(level, upperHalf, s -> s.is(BlockTags.WALLS), s -> s.is(CHIMNEY));
		if (top != null) {
			for (int i = level.getRandom().nextInt(2) + 1; i > 0; i--) {
				level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, top.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.3,
						top.getY() + 1 + level.getRandom().nextDouble() * 0.5, top.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.3, 0, 0.07, 0);
			}
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			level.getBlockEntity(pos); // ovens from 0.26.0 have none until they're asked for it
			return;
		}
		Direction out = state.getValue(FACING);
		double x = pos.getX() + 0.5 + out.getStepX() * 0.25 + (random.nextDouble() - 0.5) * 0.4, y = pos.getY() + 0.3,
				z = pos.getZ() + 0.5 + out.getStepZ() * 0.25 + (random.nextDouble() - 0.5) * 0.4;
		level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.01, 0);
		if (random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.SMOKE, x, y + 0.4, z, 0, 0.02, 0);
		}
		if (random.nextInt(12) == 0) {
			level.playLocalSound(pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1, 1, false);
		}
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}
}
