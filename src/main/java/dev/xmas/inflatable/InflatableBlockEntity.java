// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The inflatables standing on one block. */
public class InflatableBlockEntity extends BlockEntity {
	public static final int MOST = 12;
	static final int WOBBLE = 1;
	/** Wobble event data: every one on the block. */
	static final int ALL = 255;

	private final List<Placed> placed = new ArrayList<>();
	private VoxelShape outline = Shapes.block();
	/** On the client: when each was last knocked (game time). */
	private final long[] knocked = new long[MOST];

	public InflatableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.INFLATABLE, pos, state);
		Arrays.fill(knocked, Long.MIN_VALUE / 2);
	}

	public List<Placed> placed() {
		return placed;
	}

	VoxelShape outline() {
		return outline;
	}

	/** Ticks since that one was last knocked. */
	public float sinceKnock(int index, float partialTick) {
		return level == null ? 1000 : Math.min(1000, level.getGameTime() - knocked[index] + partialTick);
	}

	boolean add(Placed one) {
		if (placed.size() >= MOST) {
			return false;
		}
		placed.add(one);
		changed();
		return true;
	}

	void set(int index, Inflatable shape) {
		placed.set(index, placed.get(index).with(shape));
		changed();
	}

	/** Take one away, and the block with it if it was the last. */
	private void remove(int index) {
		placed.remove(index);
		if (placed.isEmpty() && level != null) {
			level.removeBlock(worldPosition, false);
		} else {
			changed();
		}
	}

	/** The one {@code player} is looking at; the first if that can't be told, -1 if there are none. */
	int lookedAt(Player player) {
		Vec3 eye = player.getEyePosition(), end = eye.add(player.getViewVector(1).scale(player.blockInteractionRange() + 1));
		int best = placed.isEmpty() ? -1 : 0;
		double nearest = Double.MAX_VALUE;
		for (int i = 0; i < placed.size(); i++) {
			AABB box = placed.get(i).box().move(worldPosition);
			double d = box.contains(eye) ? 0 : box.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d < nearest) {
				nearest = d;
				best = i;
			}
		}
		return best;
	}

	/**
	 * A player has broken the block: only the one they were looking at goes. This has already been taken out of the
	 * world, so it's left holding just what's to drop, and the others go back in a new one.
	 */
	void brokenBy(Player player, Level level, BlockState state) {
		int gone = lookedAt(player);
		if (placed.size() < 2 || gone < 0 || !level.getBlockState(worldPosition).isAir()) {
			return;
		}
		List<Placed> rest = new ArrayList<>(placed);
		Placed taken = rest.remove(gone);
		placed.clear();
		placed.add(taken);
		level.setBlock(worldPosition, state, Block.UPDATE_ALL);
		if (level.getBlockEntity(worldPosition) instanceof InflatableBlockEntity be) {
			be.placed.addAll(rest);
			be.changed();
		}
	}

	List<ItemStack> drops() {
		return placed.stream().map(p -> asItem(p.shape())).toList();
	}

	static ItemStack asItem(Inflatable shape) {
		ItemStack stack = new ItemStack(ModBlocks.INFLATABLE_ITEM);
		stack.set(ModItems.INFLATABLE_SHAPE, shape);
		return stack;
	}

	/** Something sharp has hit the block at {@code at}: whichever is nearest goes bang. */
	void hitBy(ServerLevel level, Projectile arrow, Vec3 at) {
		int nearest = -1;
		double best = Double.MAX_VALUE;
		for (int i = 0; i < placed.size(); i++) {
			AABB box = placed.get(i).box().move(worldPosition);
			// Inside several at once, the one whose middle is nearest.
			double d = box.distanceToSqr(at) * 1000 + box.getCenter().distanceToSqr(at);
			if (d < best) {
				best = d;
				nearest = i;
			}
		}
		if (nearest >= 0) {
			pop(level, arrow, nearest);
		}
	}

	/** Bang (owner, 2026-12-24). It leaves a blank one, so a stray shot costs only the shape. */
	private boolean pop(ServerLevel level, Projectile arrow, int index) {
		if (!arrow.mayInteract(level, worldPosition) || !arrow.mayBreak(level, worldPosition)) {
			return false;
		}
		Placed one = placed.get(index);
		AABB whole = one.whole(worldPosition);
		Vec3 middle = whole.getCenter();
		remove(index);
		int scraps = 15 + 20 * one.shape().size();
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), middle.x, middle.y, middle.z, scraps,
				whole.getXsize() / 4, whole.getYsize() / 4, whole.getZsize() / 4, 0.15);
		level.sendParticles(ParticleTypes.POOF, middle.x, middle.y, middle.z, scraps / 3, whole.getXsize() / 4, whole.getYsize() / 4,
				whole.getZsize() / 4, 0.08);
		level.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 1.5F, 1.7F - 0.25F * one.shape().size());
		Block.popResource(level, worldPosition, new ItemStack(ModBlocks.INFLATABLE_ITEM));
		return true;
	}

	/** Big ones stand well out of their block, where arrows would sail through: watch for those. */
	static void tick(Level level, BlockPos pos, BlockState state, InflatableBlockEntity be) {
		for (int i = be.placed.size() - 1; i >= 0; i--) {
			Placed one = be.placed.get(i);
			if (one.shape().size() < Inflatable.MEDIUM) {
				continue;
			}
			AABB whole = one.whole(pos);
			for (AbstractArrow arrow : level.getEntitiesOfClass(AbstractArrow.class, whole.inflate(4))) {
				Vec3 step = arrow.getDeltaMovement(), at = arrow.position();
				// Its last step went through; one stuck in the ground isn't going anywhere.
				if (step.lengthSqr() > 0.01 && !arrow.position().equals(arrow.oldPosition())
						&& (whole.contains(at) || whole.clip(arrow.oldPosition(), at).isPresent())) {
					if (be.pop((ServerLevel) level, arrow, i)) {
						return; // one a tick; the block itself may have gone
					}
				}
			}
		}
	}

	private void changed() {
		outline = placed.stream().map(p -> Shapes.create(p.box())).reduce(Shapes::or).orElse(Shapes.block());
		setChanged();
		if (level == null || level.isClientSide() || isRemoved()) {
			return;
		}
		BlockState state = getBlockState(), lit = state.setValue(InflatableBlock.LIT, placed.stream().anyMatch(p -> p.shape().glow()));
		if (state != lit) {
			level.setBlock(worldPosition, lit, Block.UPDATE_ALL);
		}
		level.sendBlockUpdated(worldPosition, lit, lit, Block.UPDATE_CLIENTS);
	}

	@Override
	public boolean triggerEvent(int id, int data) {
		if (id == WOBBLE && level != null) {
			if (data == ALL) {
				Arrays.fill(knocked, level.getGameTime());
			} else if (data >= 0 && data < MOST) {
				knocked[data] = level.getGameTime();
			}
			return true;
		}
		return super.triggerEvent(id, data);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		var list = out.list("placed", Placed.CODEC);
		placed.forEach(list::add);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		placed.clear();
		in.listOrEmpty("placed", Placed.CODEC).stream().limit(MOST).forEach(placed::add);
		if (placed.isEmpty()) { // 0.20.0 had one to a block
			in.read("inflatable", Inflatable.CODEC).ifPresent(shape -> placed.add(new Placed(shape, 8, 8, in.getIntOr("turn", 0) & 15)));
		}
		outline = placed.stream().map(p -> Shapes.create(p.box())).reduce(Shapes::or).orElse(Shapes.block());
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}
}
