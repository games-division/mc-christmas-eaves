// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import dev.xmas.registry.ModBlockEntities;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The inflatables standing on one block. */
public class InflatableBlockEntity extends BlockEntity {
	public static final int MOST = 12;
	/** Block event: knocked. Plus 1 to 8: which way it was pushed, in eighths of a turn. */
	static final int WOBBLE = 1;
	private static final int EIGHTHS = 8;
	/** Ticks before the same one is knocked again by someone still walking through it, or by something else thrown. */
	private static final int AGAIN = 12;
	/** How near (blocks) a player has to be to matter: a large one and a player's reach. */
	private static final double NEAR = 10;
	/** Wobble event data: every one on the block. */
	static final int ALL = 255;

	private final List<Placed> placed = new ArrayList<>();
	private VoxelShape outline = Shapes.block();
	/** On the client: when each was last knocked (game time). */
	private final long[] knocked = new long[MOST];
	/** On the client: which way that knock pushed it (0: no way in particular, else 1 to 8). */
	private final int[] pushed = new int[MOST];
	/** On the server: which of them (a bit each) each player nearby is touching, so walking into one counts once. */
	private final Map<UUID, Integer> touching = new HashMap<>();
	/** On the server: how far through swinging their arm each of them was a tick ago (1: not). */
	private final Map<UUID, Float> swinging = new HashMap<>();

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

	/** The way that one was last pushed, as a unit vector on the ground; null if no way in particular. */
	public @Nullable Vec3 push(int index) {
		return pushed[index] == 0 ? null : Vec3.directionFromRotation(0, (pushed[index] - 1) * 360F / EIGHTHS);
	}

	/** Knock one that way ({@code towards} is flat), for everyone nearby. */
	void knock(int index, Vec3 towards) {
		if (level == null) {
			return;
		}
		int eighth = towards.horizontalDistanceSqr() < 1.0E-6 ? 0
				: 1 + Math.floorMod(Math.round((float) Math.toDegrees(Math.atan2(-towards.x, towards.z)) * EIGHTHS / 360), EIGHTHS);
		knocked[index] = level.getGameTime();
		level.blockEvent(worldPosition, getBlockState().getBlock(), WOBBLE + eighth, index);
	}

	private boolean knockable(int index) {
		return level != null && level.getGameTime() - knocked[index] >= AGAIN;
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

	/** Something has hit the block at {@code at}: whichever is nearest goes bang if it was an arrow, and wobbles if not. */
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
			hit(level, arrow, nearest);
		}
	}

	/** Returns whether it popped. */
	private boolean hit(ServerLevel level, Projectile thrown, int index) {
		if (thrown instanceof AbstractArrow) {
			return pop(level, thrown, index);
		}
		if (knockable(index)) {
			knock(index, thrown.getDeltaMovement());
		}
		return false;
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

	static void tick(Level level, BlockPos pos, BlockState state, InflatableBlockEntity be) {
		be.players((ServerLevel) level);
		be.thrown((ServerLevel) level);
	}

	/** Players walking into them, and hitting the parts that stand out of the block (owner, 2026-12-24). */
	private void players(ServerLevel level) {
		if (!swinging.isEmpty()) {
			swinging.keySet().removeIf(id -> !(level.getPlayerByUUID(id) instanceof Player p) || !p.blockPosition().closerThan(worldPosition, NEAR));
			touching.keySet().retainAll(swinging.keySet());
		}
		for (Player player : level.players()) {
			if (player.isSpectator() || !player.blockPosition().closerThan(worldPosition, NEAR)) {
				continue;
			}
			AABB body = player.getBoundingBox().inflate(0.06);
			int before = touching.getOrDefault(player.getUUID(), 0), now = 0;
			boolean moving = player.getKnownMovement().horizontalDistanceSqr() > 0.0025;
			// A new swing: it has only just begun, or has started over.
			float swing = player.isSwinging() ? player.getSwingAnimation(1) : 1;
			boolean swings = swing < swinging.getOrDefault(player.getUUID(), 1F);
			swinging.put(player.getUUID(), swing);
			for (int i = 0; i < placed.size(); i++) {
				Placed one = placed.get(i);
				AABB box = one.box().move(worldPosition), whole = one.whole(worldPosition);
				if (body.intersects(box) || body.intersects(whole)) {
					now |= 1 << i;
					if ((before & 1 << i) == 0 || moving && knockable(i)) {
						knock(i, away(player, whole));
					}
				}
				if (swings && reaches(player, whole)) {
					knock(i, player.getLookAngle());
				}
			}
			if (now != before) {
				touching.put(player.getUUID(), now);
			}
		}
	}

	private static Vec3 away(Player player, AABB whole) {
		Vec3 walking = player.getKnownMovement().horizontal();
		return walking.lengthSqr() > 0.0025 ? walking : whole.getCenter().subtract(player.position()).horizontal();
	}

	/** Is the player looking at it, within reach, with no other block in the way? The block's own part is hit as a block. */
	private boolean reaches(Player player, AABB whole) {
		Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(player.blockInteractionRange()));
		BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		if (block.getType() != HitResult.Type.MISS && block.getBlockPos().equals(worldPosition)) {
			return false;
		}
		double at = whole.contains(eye) ? 0 : whole.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
		return at < (block.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : eye.distanceToSqr(block.getLocation()));
	}

	/** Big ones stand well out of their block, where arrows and snowballs would sail through: watch for those. */
	private void thrown(ServerLevel level) {
		for (int i = placed.size() - 1; i >= 0; i--) {
			Placed one = placed.get(i);
			if (one.shape().size() < Inflatable.MEDIUM) {
				continue;
			}
			AABB whole = one.whole(worldPosition);
			for (Projectile thrown : level.getEntitiesOfClass(Projectile.class, whole.inflate(4))) {
				Vec3 step = thrown.getDeltaMovement(), at = thrown.position();
				// Its last step went through; one stuck in the ground isn't going anywhere.
				if (step.lengthSqr() > 0.01 && !at.equals(thrown.oldPosition())
						&& (whole.contains(at) || whole.clip(thrown.oldPosition(), at).isPresent())) {
					if (hit(level, thrown, i)) {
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
		if (id >= WOBBLE && id <= WOBBLE + EIGHTHS && level != null) {
			if (data == ALL) {
				Arrays.fill(knocked, level.getGameTime());
				Arrays.fill(pushed, 0);
			} else if (data >= 0 && data < MOST) {
				knocked[data] = level.getGameTime();
				pushed[data] = id - WOBBLE;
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
