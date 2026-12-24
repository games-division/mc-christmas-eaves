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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One item hung on a tree branch (DESIGN.md §4, hung items). Either:
 * <ul>
 *   <li>on radiata needles: attached to a needle block ({@link #getPos()}) on one of its fixed hooks, the middle of a
 *       side face or the centre of the bottom face ({@link #hook()}); or</li>
 *   <li>on a potted Christmas tree (the fir): {@link #getPos()} is the tree's base block and {@link #treeHook()} the
 *       branch tip it hangs from.</li>
 * </ul>
 * The item hangs from the hook on a short thread (a candy cane hooks straight over the branch) and sways on the
 * client. Hit it to take it down; it drops if its needles or tree go, or the space it hangs in is filled.
 */
public class HungItem extends BlockAttachedEntity {
	/** Blocks items can hang from. */
	public static final TagKey<Block> HOSTS = TagKey.create(Registries.BLOCK, dev.xmas.Xmas.id("ornament_hosts"));

	private static final EntityDataAccessor<ItemStack> DATA_ITEM = SynchedEntityData.defineId(HungItem.class, EntityDataSerializers.ITEM_STACK);
	/** The tree's base, for drawing a tree-hung item facing out from the trunk (clients only know its position). */
	private static final EntityDataAccessor<BlockPos> DATA_ANCHOR = SynchedEntityData.defineId(HungItem.class, EntityDataSerializers.BLOCK_POS);
	/** Packet data at or above this is a tree hook (data - TREE_DATA); below it, a needle hook's direction. */
	private static final int TREE_DATA = 6;
	/** Hook height on a side face, and how far out from the face the hook sits. */
	public static final double SIDE_HOOK_Y = 0.625, HOOK_OUT = 0.08;
	/** Rough size of the hanging item, for its hit box. */
	private static final double SIZE = 0.4;
	/** The star on top: just wider than the tree's own outline, so a hit from any side finds the star first. */
	private static final double STAR_SIZE = 0.72;

	private Direction hook = Direction.DOWN;
	/** Branch tip + 1 on a potted tree; 0 = hung on needles. (Stored +1 so the default 0 means needles, even while the
	 * Entity constructor runs before our field initialisers.) */
	private int treeHookPlusOne;

	public HungItem(EntityType<? extends HungItem> type, Level level) {
		super(type, level);
	}

	public HungItem(Level level, BlockPos pos, Direction hook, ItemStack item) {
		super(ModEntities.HUNG_ITEM, level, pos);
		this.hook = hook;
		setItem(item);
		recalculateBoundingBox();
	}

	/** On a potted tree: hang from branch tip {@code index} of the tree whose base is {@code base}. */
	public HungItem(Level level, BlockPos base, int index, ItemStack item) {
		super(ModEntities.HUNG_ITEM, level, base);
		this.treeHookPlusOne = index + 1;
		getEntityData().set(DATA_ANCHOR, base);
		setItem(item);
		recalculateBoundingBox();
	}

	/** The branch tip it hangs from on a potted tree, or -1 if it hangs on needles. */
	public int treeHook() {
		return treeHookPlusOne - 1;
	}

	/** Is this the star on the very top of a tree? */
	public boolean onTop() {
		return onTree() ? treeHook() == dev.xmas.tree.FirTree.TOP : hook == Direction.UP;
	}

	public boolean onTree() {
		return treeHookPlusOne > 0;
	}

	/** The tree's base (synced; for drawing). */
	public BlockPos anchor() {
		return getEntityData().get(DATA_ANCHOR);
	}

	/** Hook {@code index} of the tree whose base is at {@code base}, in world coordinates; null if there's no such hook. */
	public static @Nullable Vec3 treeHookPoint(Level level, BlockPos base, int index) {
		return level.getBlockEntity(base) instanceof dev.xmas.block.entity.ChristmasTreeBlockEntity tree ? tree.hookPoint(index) : null;
	}

	/** The item already on this tree hook, if any. */
	public static Optional<HungItem> onTree(Level level, BlockPos base, int index) {
		return level.getEntitiesOfClass(HungItem.class, new AABB(base).inflate(3.0),
				e -> e.onTree() && e.treeHook() == index && e.getPos().equals(base) && !e.isRemoved()).stream().findFirst();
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
		if (hook == Direction.UP) { // a star, standing on the top of a pine
			return new Vec3(pos.getX() + 0.5, pos.getY() + 1 + STAR_SIZE / 2, pos.getZ() + 0.5);
		}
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

	/**
	 * Can this item hang on this hook? Needles here (or, for a bauble, a block a lantern could hang under), and an open
	 * space for it to hang in.
	 */
	public static boolean canHang(Level level, BlockPos pos, Direction hook, ItemStack stack) {
		boolean needles = (hook != Direction.UP || stack.getItem() instanceof dev.xmas.star.StarItem) && level.getBlockState(pos).is(HOSTS);
		boolean likeALantern = hook == Direction.DOWN && stack.getItem() instanceof dev.xmas.item.BaubleItem
				&& Block.canSupportCenter(level, pos, Direction.DOWN);
		if (!needles && !likeALantern) {
			return false;
		}
		BlockPos space = hangSpace(pos, hook);
		BlockState s = level.getBlockState(space);
		return s.getCollisionShape(level, space).isEmpty();
	}

	/** The item already on this hook, if any. */
	public static Optional<HungItem> on(Level level, BlockPos pos, Direction hook) {
		return level.getEntitiesOfClass(HungItem.class, new AABB(pos).inflate(1.0),
				e -> !e.onTree() && e.getPos().equals(pos) && e.hook == hook && !e.isRemoved()).stream().findFirst();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(DATA_ITEM, ItemStack.EMPTY);
		data.define(DATA_ANCHOR, BlockPos.ZERO);
	}

	@Override
	protected void recalculateBoundingBox() {
		if (pos == null || hook == null) {
			return; // the Entity constructor positions us before our fields are set
		}
		Vec3 h;
		if (onTree()) {
			h = treeHookPoint(level(), pos, treeHook());
			if (h == null) {
				h = position(); // tree not loaded yet (a client): keep the position we were sent
			}
		} else {
			h = hookPoint(pos, hook);
		}
		setPosRaw(h.x, h.y, h.z);
		setBoundingBox(boxAt(h));
	}

	/** Below the hook; round it for the star on top. */
	private AABB boxAt(Vec3 h) {
		double r = SIZE / 2;
		return onTop() ? AABB.ofSize(h, STAR_SIZE, STAR_SIZE, STAR_SIZE) : new AABB(h.x - r, h.y - SIZE - 0.1, h.z - r, h.x + r, h.y, h.z + r);
	}

	/**
	 * On a tree the anchor (the tree's base) never moves and the position is the hook point: worked out from the tree
	 * where it's loaded (the server), else as sent (a client, whose packet carries the hook point).
	 */
	@Override
	public void setPos(double x, double y, double z) {
		if (onTree() && pos != null) {
			Vec3 h = treeHookPoint(level(), pos, treeHook());
			if (h != null) {
				x = h.x;
				y = h.y;
				z = h.z;
			}
			setPosRaw(x, y, z);
			setBoundingBox(boxAt(new Vec3(x, y, z)));
			needsSync = true;
			return;
		}
		super.setPos(x, y, z);
	}

	@Override
	public boolean survives() {
		return onTree() ? treeHookPoint(level(), pos, treeHook()) != null : canHang(level(), pos, hook, getItem());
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

	/** Glowing items (the glow berry candy cane, the baubles) light the space they hang in: an invisible light block there. */
	public boolean glows() {
		return light() > 0;
	}

	private int light() {
		return dev.xmas.registry.ModItems.treeLight(getItem());
	}

	/**
	 * Light the hang space if this glows and the space is empty air, or lit less brightly by another hung item (placed on
	 * hanging; restored by the 5 s check).
	 */
	public void placeLight() {
		BlockState here = level().getBlockState(space());
		boolean dimmer = here.is(Blocks.LIGHT) && here.getValue(LightBlock.LEVEL) < light();
		if (glows() && (here.isAir() || dimmer)) {
			setLight(space(), light());
		}
	}

	/** Where a star on top puts its light: over the tree, or beside its top block if there's a ceiling. */
	private java.util.List<BlockPos> starSpaces() {
		if (!onTree()) {
			return java.util.List.of(pos.above()); // on a pine
		}
		BlockPos top = pos.above(dev.xmas.tree.FirTree.BLOCKS - 1);
		return java.util.List.of(top.above(), top.north(), top.east(), top.south(), top.west());
	}

	/** Take our light away, or turn it down to the brightest other item hanging in the same space. */
	private void clearLight() {
		if (onTop()) {
			starSpaces().forEach(this::clearLight);
		} else {
			clearLight(space());
		}
	}

	private void clearLight(BlockPos space) {
		if (!level().getBlockState(space).is(Blocks.LIGHT)) {
			return;
		}
		setLight(space, level().getEntitiesOfClass(HungItem.class, new AABB(space).inflate(1.5),
				e -> e != this && !e.isRemoved() && e.space().equals(space)).stream().mapToInt(HungItem::light).max().orElse(0));
	}

	private void setLight(BlockPos space, int light) {
		level().setBlock(space, light == 0 ? Blocks.AIR.defaultBlockState()
				: Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light), Block.UPDATE_ALL);
	}

	/** The block space the item hangs in (for a glowing item's light). */
	private BlockPos space() {
		if (onTop()) {
			java.util.List<BlockPos> all = starSpaces();
			return all.stream().filter(p -> level().getBlockState(p).isAir() || level().getBlockState(p).is(Blocks.LIGHT)).findFirst().orElse(all.get(0));
		}
		return onTree() ? BlockPos.containing(position().subtract(0, 0.25, 0)) : hangSpace(pos, hook);
	}

	/** A precious star on top of a tree gives its power to those near it. */
	@Override
	public void tick() {
		super.tick();
		if (onTop() && !isRemoved() && level() instanceof ServerLevel level && getItem().getItem() instanceof dev.xmas.star.StarItem star
				&& star.power() != null) {
			star.power().tick(level, position(), tickCount);
		}
	}

	@Override
	protected void tickAtCheckInterval() {
		placeLight(); // put the light back if something cleared it
	}

	@Override
	public void remove(RemovalReason reason) {
		boolean server = !level().isClientSide() && pos != null && hook != null;
		boolean wasGlowing = server && glows();
		super.remove(reason);
		if (wasGlowing && reason.shouldDestroy()) {
			clearLight(); // taken down, dropped or killed (not just unloaded)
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
		return getItem().copy();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.store("hook", Direction.CODEC, hook);
		if (onTree()) {
			out.putInt("tree_hook", treeHook());
		}
		if (!getItem().isEmpty()) {
			out.store("item", ItemStack.CODEC, getItem());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		hook = in.read("hook", Direction.CODEC).orElse(Direction.DOWN);
		treeHookPlusOne = in.getIntOr("tree_hook", -1) + 1;
		if (onTree() && pos != null) {
			getEntityData().set(DATA_ANCHOR, pos);
		}
		setItem(in.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
		recalculateBoundingBox();
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
		if (onTree()) {
			return new ClientboundAddEntityPacket(this, serverEntity, TREE_DATA + treeHook()); // at the hook point itself
		}
		return new ClientboundAddEntityPacket(this, hook.get3DDataValue(), getPos());
	}

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		int data = packet.getData();
		if (data >= TREE_DATA) {
			treeHookPlusOne = data - TREE_DATA + 1;
			pos = BlockPos.containing(packet.getX(), packet.getY(), packet.getZ()); // until the anchor syncs; not used for drawing
		} else {
			hook = Direction.from3DDataValue(data);
		}
		super.recreateFromPacket(packet);
		recalculateBoundingBox();
	}
}
