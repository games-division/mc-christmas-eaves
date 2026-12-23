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
 * A holly wreath on one side of a door (owner, 2026-12-23). {@link #getPos()} is the door's lower half; where the wreath
 * is follows from the door's block state ({@link DoorFace}), on the server and on each client, so it swings with the
 * door. Right-clicking it works the door behind it; hitting it takes it down. It drops when the door goes.
 */
public class Wreath extends BlockAttachedEntity {
	/** The middle of the wreath, this far out from the door; and half its width and its depth, for the hit box. */
	public static final double OUT = 0.06;
	private static final double HALF = 0.38, HALF_DEPTH = 0.06;

	private boolean front = true;
	private @Nullable BlockState lastDoor;

	public Wreath(EntityType<? extends Wreath> type, Level level) {
		super(type, level);
	}

	public Wreath(Level level, BlockPos lower, boolean front) {
		super(ModEntities.WREATH, level, lower);
		this.front = front;
		recalculateBoundingBox();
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
			boolean taken = !level.getEntitiesOfClass(Wreath.class, new AABB(lower).expandTowards(0, 1, 0).inflate(0.5),
					w -> w.getPos().equals(lower) && w.front == front && !w.isRemoved()).isEmpty();
			if (taken || !(level.getBlockState(lower).getBlock() instanceof DoorBlock)) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide() && level.mayInteract(player, lower)) {
				Wreath wreath = new Wreath(level, lower, front);
				level.addFreshEntity(wreath);
				wreath.playPlacementSound();
				level.gameEvent(player, GameEvent.ENTITY_PLACE, wreath.position());
				stack.consume(1, player);
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** On the front of the door (the side it was placed from) or the back? */
	public boolean front() {
		return front;
	}

	/** The door's lower half, or null if it's gone (or its chunk isn't loaded). */
	public @Nullable BlockState door() {
		if (pos == null || !level().isLoaded(pos)) {
			return null;
		}
		BlockState s = level().getBlockState(pos);
		return s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? s : null;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {}

	@Override
	protected void recalculateBoundingBox() {
		BlockState door = door();
		if (door == null) {
			return; // still being made, or the door isn't there (yet)
		}
		lastDoor = door;
		Vec3 c = DoorFace.point(door, pos, front, OUT);
		boolean alongX = DoorFace.normal(door, front).getAxis() == Direction.Axis.X;
		setPosRaw(c.x, c.y, c.z);
		setBoundingBox(AABB.ofSize(c, 2 * (alongX ? HALF_DEPTH : HALF), 2 * HALF, 2 * (alongX ? HALF : HALF_DEPTH)));
	}

	/** Once it's on a door, the door decides where it is. */
	@Override
	public void setPos(double x, double y, double z) {
		if (door() == null) {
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
		BlockState door = door();
		if (door != null && door != lastDoor) {
			recalculateBoundingBox();
		} else if (!survives() && level() instanceof ServerLevel server) {
			discard();
			dropItem(server, null);
		}
	}

	@Override
	public boolean survives() {
		return !level().isLoaded(pos) || door() != null;
	}

	/** Right-clicking the wreath is right-clicking the door (through the usual events, so claims are respected). */
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		BlockState door = door();
		if (door == null || hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		BlockHitResult hit = new BlockHitResult(position(), DoorFace.normal(door, front), pos.above(), false);
		InteractionResult event = UseBlockCallback.EVENT.invoker().interact(player, level(), hand, hit);
		return event != InteractionResult.PASS ? event : level().getBlockState(pos.above()).useWithoutItem(level(), player, hit);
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
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		front = in.getBooleanOr("front", true);
		recalculateBoundingBox();
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
		return new ClientboundAddEntityPacket(this, front ? 1 : 0, getPos());
	}

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		super.recreateFromPacket(packet);
		front = packet.getData() == 1;
		pos = BlockPos.containing(packet.getX(), packet.getY(), packet.getZ());
		recalculateBoundingBox();
	}
}
