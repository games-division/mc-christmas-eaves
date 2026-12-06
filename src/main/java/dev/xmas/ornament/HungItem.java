// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import dev.xmas.registry.ModEntities;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One item hung on a tree branch (DESIGN.md §4, hung items). Attached to a needle block ({@link #getPos()}) on one of
 * its fixed hooks: the middle of a side face, or the centre of the bottom face ({@link #hook()}). The item hangs from
 * the hook on a short thread (a candy cane hooks straight over the branch) and sways on the client. Hit it to take it
 * down; it drops if the needles go or the space it hangs in is filled.
 */
public class HungItem extends BlockAttachedEntity {
	/** Blocks items can hang from. */
	public static final TagKey<Block> HOSTS = TagKey.create(Registries.BLOCK, dev.xmas.Xmas.id("ornament_hosts"));

	private static final EntityDataAccessor<ItemStack> DATA_ITEM = SynchedEntityData.defineId(HungItem.class, EntityDataSerializers.ITEM_STACK);
	/** Hook height on a side face, and how far out from the face the hook sits. */
	public static final double SIDE_HOOK_Y = 0.625, HOOK_OUT = 0.08;
	/** Rough size of the hanging item, for its hit box. */
	private static final double SIZE = 0.4;

	private Direction hook = Direction.DOWN;

	public HungItem(EntityType<? extends HungItem> type, Level level) {
		super(type, level);
	}

	public HungItem(Level level, BlockPos pos, Direction hook, ItemStack item) {
		super(ModEntities.HUNG_ITEM, level, pos);
		this.hook = hook;
		setItem(item);
		recalculateBoundingBox();
	}

	/** The hook it hangs on: a horizontal direction (that side face) or DOWN (under the block). */
	public Direction hook() {
		return hook;
	}

	public ItemStack getItem() {
		return getEntityData().get(DATA_ITEM);
	}

	public void setItem(ItemStack stack) {
		getEntityData().set(DATA_ITEM, stack.copyWithCount(1));
	}

	/** Where the thread is tied, in world coordinates. */
	public static Vec3 hookPoint(BlockPos pos, Direction hook) {
		if (hook == Direction.DOWN) {
			return new Vec3(pos.getX() + 0.5, pos.getY() - 0.02, pos.getZ() + 0.5);
		}
		return new Vec3(pos.getX() + 0.5 + hook.getStepX() * (0.5 + HOOK_OUT), pos.getY() + SIDE_HOOK_Y,
				pos.getZ() + 0.5 + hook.getStepZ() * (0.5 + HOOK_OUT));
	}

	/** The block space the item hangs in (must stay open). */
	public static BlockPos hangSpace(BlockPos pos, Direction hook) {
		return pos.relative(hook);
	}

	/** Can an item hang on this hook? Needles here, and an open space for it to hang in. */
	public static boolean canHang(Level level, BlockPos pos, Direction hook) {
		if (hook == Direction.UP || !level.getBlockState(pos).is(HOSTS)) {
			return false;
		}
		BlockPos space = hangSpace(pos, hook);
		BlockState s = level.getBlockState(space);
		return s.getCollisionShape(level, space).isEmpty();
	}

	/** The item already on this hook, if any. */
	public static Optional<HungItem> on(Level level, BlockPos pos, Direction hook) {
		return level.getEntitiesOfClass(HungItem.class, new AABB(pos).inflate(1.0),
				e -> e.getPos().equals(pos) && e.hook == hook && !e.isRemoved()).stream().findFirst();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(DATA_ITEM, ItemStack.EMPTY);
	}

	@Override
	protected void recalculateBoundingBox() {
		if (pos == null || hook == null) {
			return; // the Entity constructor positions us before our fields are set
		}
		Vec3 h = hookPoint(pos, hook);
		setPosRaw(h.x, h.y, h.z);
		double r = SIZE / 2;
		setBoundingBox(new AABB(h.x - r, h.y - SIZE - 0.1, h.z - r, h.x + r, h.y, h.z + r));
	}

	@Override
	public boolean survives() {
		return canHang(level(), pos, hook);
	}

	@Override
	public void dropItem(ServerLevel level, @Nullable Entity causedBy) {
		playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 1.0F, 1.0F);
		ItemStack stack = getItem();
		if (stack.isEmpty() || (causedBy instanceof Player p && p.hasInfiniteMaterials())) {
			return; // creative: just take it down, like an item frame
		}
		spawnAtLocation(level, stack.copy(), 0.0F);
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
		return getItem().copy();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.store("hook", Direction.CODEC, hook);
		if (!getItem().isEmpty()) {
			out.store("item", ItemStack.CODEC, getItem());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		hook = in.read("hook", Direction.CODEC).orElse(Direction.DOWN);
		setItem(in.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
		recalculateBoundingBox();
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
		return new ClientboundAddEntityPacket(this, hook.get3DDataValue(), getPos());
	}

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		hook = Direction.from3DDataValue(packet.getData());
		super.recreateFromPacket(packet);
		recalculateBoundingBox();
	}
}
