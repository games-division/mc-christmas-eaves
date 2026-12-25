// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import dev.xmas.registry.ModEntities;
import dev.xmas.registry.ModItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A holly wreath on one side of a door, or on the side of any other block (owner, 2026-12-23). {@link #getPos()} is the
 * block, or the door's lower half. Where the wreath is follows from that block's state ({@link DoorFace},
 * {@link WallFace}), on the server and on each client, so it swings with a door. Right-clicking it is right-clicking what
 * it hangs on; hitting it takes it down. It drops when its door or block goes, or something covers it.
 */
public class Wreath extends BlockAttachedEntity {
	/** The middle of the wreath, this far out from the door; and half its width and its depth, for the hit box. */
	public static final double OUT = 0.06;
	/** Packet data at or above this is a wall side (data - WALL_DATA); below it, 1 for a door's front and 0 for its back. */
	private static final int WALL_DATA = 2;
	private static final double HALF = 0.38, HALF_DEPTH = 0.06;

	private boolean front = true;
	/** The side of an ordinary block it hangs on; null on a door. */
	private @Nullable Direction wall;
	private @Nullable BlockState lastState;

	public Wreath(EntityType<? extends Wreath> type, Level level) {
		super(type, level);
	}

	public Wreath(Level level, BlockPos lower, boolean front) {
		super(ModEntities.WREATH, level, lower);
		this.front = front;
		recalculateBoundingBox();
	}

	public Wreath(Level level, BlockPos block, Direction side) {
		super(ModEntities.WREATH, level, block);
		this.wall = side;
		recalculateBoundingBox();
	}

	/** Put this new wreath up, unless it has nothing to hang on or there's one there already. */
	public static InteractionResult hang(Player player, ItemStack stack, Wreath wreath) {
		Level level = wreath.level();
		BlockPos at = wreath.getPos();
		boolean taken = !level.getEntitiesOfClass(Wreath.class, new AABB(at).expandTowards(0, 1, 0).inflate(0.5),
				w -> w.getPos().equals(at) && w.front == wreath.front && w.wall == wreath.wall && !w.isRemoved()).isEmpty();
		if (taken || wreath.spot() == null) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide() && dev.xmas.Claims.mayBuild(player, level, at)) {
			level.addFreshEntity(wreath);
			wreath.playPlacementSound();
			level.gameEvent(player, GameEvent.ENTITY_PLACE, wreath.position());
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	/** Where the middle of a wreath is, and which way it looks. */
	public record Spot(Vec3 at, Direction normal) {}

	/** Where it hangs now, or null if what it hung on is gone (or its chunk isn't loaded). */
	public @Nullable Spot spot() {
		if (pos == null || !level().isLoaded(pos)) {
			return null;
		}
		if (wall != null) {
			Vec3 at = WallFace.point(level(), pos, wall, OUT);
			return at == null ? null : new Spot(at, wall);
		}
		BlockState door = door();
		return door == null ? null : new Spot(DoorFace.point(door, pos, front, OUT), DoorFace.normal(door, front));
	}

	/** Hang a wreath by right-clicking a door with one. A side that already has one works the door as usual. */
	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			BlockState door = level.getBlockState(hit.getBlockPos());
			if (!stack.is(ModItems.HOLLY_WREATH) || player.isSpectator() || !(door.getBlock() instanceof DoorBlock)) {
				return InteractionResult.PASS;
			}
			BlockPos lower = door.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? hit.getBlockPos().below() : hit.getBlockPos();
			boolean front = DoorFace.inFront(door, lower, player.getEyePosition());
			return hang(player, stack, new Wreath(level, lower, front));
		});
	}

	/** The door's lower half, or null if it's gone. */
	private @Nullable BlockState door() {
		BlockState s = level().getBlockState(pos);
		return s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? s : null;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {}

	@Override
	protected void recalculateBoundingBox() {
		Spot spot = spot();
		if (spot == null) {
			return; // still being made, or the block isn't there (yet)
		}
		lastState = level().getBlockState(pos);
		Vec3 c = spot.at();
		boolean alongX = spot.normal().getAxis() == Direction.Axis.X;
		setPosRaw(c.x, c.y, c.z);
		setBoundingBox(AABB.ofSize(c, 2 * (alongX ? HALF_DEPTH : HALF), 2 * HALF, 2 * (alongX ? HALF : HALF_DEPTH)));
	}

	/** Once it's hung, what it hangs on decides where it is. */
	@Override
	public void setPos(double x, double y, double z) {
		if (spot() == null) {
			super.setPos(x, y, z);
		} else {
			recalculateBoundingBox();
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (isRemoved()) {
			return;
		}
		if (level().isLoaded(pos) && level().getBlockState(pos) != lastState) {
			recalculateBoundingBox();
		}
		if (!survives() && level() instanceof ServerLevel server) {
			discard();
			dropItem(server, null);
		}
	}

	@Override
	public boolean survives() {
		return !level().isLoaded(pos) || spot() != null;
	}

	/** Right-clicking the wreath is right-clicking what it hangs on (through the usual events, so claims are respected). */
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		Spot spot = spot();
		if (spot == null || hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		BlockHitResult hit = new BlockHitResult(position(), spot.normal(), wall == null ? pos.above() : pos, false);
		InteractionResult event = UseBlockCallback.EVENT.invoker().interact(player, level(), hand, hit);
		return event != InteractionResult.PASS ? event : level().getBlockState(hit.getBlockPos()).useWithoutItem(level(), player, hit);
	}

	@Override
	public void dropItem(ServerLevel level, @Nullable Entity causedBy) {
		playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 1.0F, 1.0F);
		if (!(causedBy instanceof Player p && p.hasInfiniteMaterials())) {
			spawnAtLocation(level, new ItemStack(ModItems.HOLLY_WREATH), 0.0F);
		}
	}

	public void playPlacementSound() {
		playSound(SoundEvents.ITEM_FRAME_ADD_ITEM, 1.0F, 1.0F);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 64 * 64;
	}

	@Override
	public ItemStack getPickResult() {
		return new ItemStack(ModItems.HOLLY_WREATH);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("front", front);
		out.storeNullable("wall", Direction.CODEC, wall);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		front = in.getBooleanOr("front", true);
		wall = in.read("wall", Direction.CODEC).orElse(null);
		recalculateBoundingBox();
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
		return new ClientboundAddEntityPacket(this, wall != null ? WALL_DATA + wall.get3DDataValue() : front ? 1 : 0, getPos());
	}

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		super.recreateFromPacket(packet);
		front = packet.getData() != 0; // as it is by default, on a wall
		wall = packet.getData() >= WALL_DATA ? Direction.from3DDataValue(packet.getData() - WALL_DATA) : null;
		pos = BlockPos.containing(packet.getX(), packet.getY(), packet.getZ());
		recalculateBoundingBox();
	}
}
