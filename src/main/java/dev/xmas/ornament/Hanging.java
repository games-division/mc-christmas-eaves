// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.ornament;

import dev.xmas.star.StarItem;
import dev.xmas.tree.FirTree;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hanging items (DESIGN.md §4). Right-click with any item:
 * <ul>
 *   <li>near a branch tip of a potted Christmas tree (aim at the tip; it works in the air too): hang one there;</li>
 *   <li>with a star, anywhere on a potted Christmas tree: put it on top;</li>
 *   <li>on radiata needles: hang one on the hook of the face you clicked.</li>
 * </ul>
 * Sneaking does what the item normally does (place the block...). The XMAS lights and power cable keep their own use.
 */
public final class Hanging {
	private Hanging() {}

	public static void init() {
		Wreath.init();
		UseBlockCallback.EVENT.register(Hanging::use);
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!canUse(player, stack)) {
				return InteractionResult.PASS;
			}
			TreeHook aim = forStar(level, stack, aimedTreeHook(player, level, Double.MAX_VALUE, stack.getItem() instanceof StarItem), null);
			return aim == null ? InteractionResult.PASS : hangOnTree(player, level, stack, aim);
		});
	}

	private static boolean canUse(Player player, ItemStack stack) {
		return !stack.isEmpty() && !player.isSecondaryUseActive() && !player.isSpectator()
				&& !(stack.getItem() instanceof dev.xmas.item.LightItem);
	}

	/** A branch tip on a potted tree: the tree's base and the tip's index, and how far along the player's look it is. */
	record TreeHook(BlockPos base, int index, double along) {}

	/** How close (blocks) the look has to pass to a tip to pick it. */
	private static final double AIM = 0.3;
	/** And to the top of a tree with a star in hand. */
	private static final double AIM_TOP = 0.45;

	/**
	 * The free branch tip the player is aiming at, nearest along their look and closer than {@code before} (the block
	 * they clicked, if any), within reach. Searches the trees whose base is within reach of their eyes.
	 */
	static @org.jspecify.annotations.Nullable TreeHook aimedTreeHook(Player player, Level level, double before, boolean star) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0F);
		double reach = player.blockInteractionRange();
		int r = (int) Math.ceil(reach) + 2;
		BlockPos centre = BlockPos.containing(eye);
		TreeHook best = null;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r - 6; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					p.setWithOffset(centre, dx, dy, dz);
					if (!level.getBlockState(p).is(dev.xmas.registry.ModBlocks.CHRISTMAS_TREE)
							|| !(level.getBlockEntity(p) instanceof dev.xmas.block.entity.ChristmasTreeBlockEntity tree)) {
						continue;
					}
					dev.xmas.tree.FirTree.Design d = tree.design();
					if (d == null) {
						continue;
					}
					BlockPos base = p.immutable();
					if (star) {
						Vec3 to = tree.hookPoint(FirTree.TOP).subtract(eye);
						double along = to.dot(look);
						if (along > 0 && along <= reach && along < before && (best == null || along < best.along())
								&& to.subtract(look.scale(along)).length() <= AIM_TOP && HungItem.onTree(level, base, FirTree.TOP).isEmpty()) {
							best = new TreeHook(base, FirTree.TOP, along);
						}
					}
					for (int i = 0; i < d.hooks(); i++) {
						Vec3 h = tree.hookPoint(i);
						Vec3 to = h.subtract(eye);
						double along = to.dot(look);
						if (along <= 0 || along > reach || along >= before || (best != null && along >= best.along())) {
							continue;
						}
						if (to.subtract(look.scale(along)).length() <= AIM && !behind(eye, base, d.blocks(), h) && HungItem.onTree(level, base, i).isEmpty()) {
							best = new TreeHook(base, i, along);
						}
					}
				}
			}
		}
		return best;
	}

	/** The base of the small tree whose foliage the player's look passes through first, nearer than {@code before}, or null. */
	public static @org.jspecify.annotations.Nullable BlockPos aimedTree(Player player, Level level, double before) {
		Vec3 eye = player.getEyePosition(), look = player.getViewVector(1.0F);
		double reach = Math.min(before, player.blockInteractionRange());
		for (double along = 0; along <= reach; along += 0.1) {
			Vec3 p = eye.add(look.scale(along));
			for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(p).offset(-1, -FirTree.BLOCKS, -1), BlockPos.containing(p).offset(1, 0, 1))) {
				if (level.getBlockEntity(b) instanceof dev.xmas.block.entity.ChristmasTreeBlockEntity tree && tree.design() != null) {
					double y = p.y - b.getY();
					if (y > 0.1 && y < FirTree.BLOCKS && Math.hypot(p.x - b.getX() - 0.5, p.z - b.getZ() - 0.5) <= FirTree.outline(tree.design(), y)) {
						return b.immutable();
					}
				}
			}
		}
		return null;
	}

	/**
	 * A star goes on top: aiming anywhere at a tree (a branch tip, or the clicked block) picks the top while it's free.
	 * Once the tree has its star, another hangs on a branch like anything else.
	 */
	private static @org.jspecify.annotations.Nullable TreeHook forStar(Level level, ItemStack stack,
			@org.jspecify.annotations.Nullable TreeHook aim, @org.jspecify.annotations.Nullable BlockPos clicked) {
		if (!(stack.getItem() instanceof StarItem)) {
			return aim;
		}
		BlockPos base = aim != null ? aim.base() : clicked == null ? null : dev.xmas.block.ChristmasTreeBlock.baseOf(level, clicked);
		return base != null && HungItem.treeHookPoint(level, base, FirTree.TOP) != null && HungItem.onTree(level, base, FirTree.TOP).isEmpty()
				? new TreeHook(base, FirTree.TOP, 0) : aim;
	}

	/**
	 * Is this tip on the back of the tree, hidden from the player: does its branch point away from them? Someone looking
	 * down from above the tree sees every side, so nothing is behind for them.
	 */
	static boolean behind(Vec3 eye, BlockPos base, int blocks, Vec3 tip) {
		if (eye.y > base.getY() + blocks) {
			return false;
		}
		double cx = base.getX() + 0.5, cz = base.getZ() + 0.5;
		double awayX = cx - eye.x, awayZ = cz - eye.z;
		double outX = tip.x - cx, outZ = tip.z - cz;
		double lengths = Math.hypot(awayX, awayZ) * Math.hypot(outX, outZ);
		return awayX * outX + awayZ * outZ > 0.3 * lengths;
	}

	private static InteractionResult hangOnTree(Player player, Level level, ItemStack stack, TreeHook aim) {
		if (!level.isClientSide() && dev.xmas.Claims.mayBuild(player, level, aim.base())) {
			HungItem item = new HungItem(level, aim.base(), aim.index(), stack);
			item.setYRot(Math.round(player.getYRot() / 45) * 45); // a star on top faces whoever put it there
			level.addFreshEntity(item);
			item.placeLight();
			item.playPlacementSound();
			level.gameEvent(player, GameEvent.ENTITY_PLACE, item.position());
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult use(Player player, Level level, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		ItemStack stack = player.getItemInHand(hand);
		BlockPos pos = hit.getBlockPos();
		if (!canUse(player, stack)) {
			return InteractionResult.PASS;
		}
		// A branch tip in front of the clicked block (or on the tree that was clicked) wins.
		boolean clickedTree = dev.xmas.block.ChristmasTreeBlock.isTree(level.getBlockState(pos));
		double hitAlong = clickedTree ? Double.MAX_VALUE : hit.getLocation().subtract(player.getEyePosition()).length();
		TreeHook aim = forStar(level, stack, aimedTreeHook(player, level, hitAlong, stack.getItem() instanceof StarItem), pos);
		if (aim != null) {
			return hangOnTree(player, level, stack, aim);
		}
		if (clickedTree && stack.getItem() instanceof StarItem) {
			tell(player, "message.xmas.star_taken");
			return InteractionResult.FAIL;
		}
		if (!level.getBlockState(pos).is(HungItem.HOSTS) || stack.getItem() instanceof dev.xmas.item.WreathItem) {
			return InteractionResult.PASS;
		}
		// A star clicked onto the top of a pine stands there.
		boolean star = stack.getItem() instanceof StarItem && hit.getDirection() == Direction.UP && level.getBlockState(pos.above()).canBeReplaced();
		Direction hook = star ? Direction.UP : hookFor(hit);
		return hang(player, level, stack, pos, hook);
	}

	/** Hang a bauble under a block, as a lantern would. Passes if this isn't somewhere a lantern could hang. */
	public static InteractionResult hangUnder(Player player, Level level, ItemStack stack, BlockPos above) {
		return HungItem.canHang(level, above, Direction.DOWN, stack) ? hang(player, level, stack, above, Direction.DOWN) : InteractionResult.PASS;
	}

	private static InteractionResult hang(Player player, Level level, ItemStack stack, BlockPos pos, Direction hook) {
		if (!HungItem.canHang(level, pos, hook, stack)) {
			tell(player, "message.xmas.no_room_to_hang");
			return InteractionResult.FAIL;
		}
		if (HungItem.on(level, pos, hook).isPresent()) {
			tell(player, "message.xmas.hook_taken");
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide() && dev.xmas.Claims.mayBuild(player, level, pos)) {
			HungItem item = new HungItem(level, pos, hook, stack);
			if (hook == Direction.UP) {
				item.setYRot(Math.round(player.getYRot() / 45) * 45);
			}
			level.addFreshEntity(item);
			item.placeLight();
			item.playPlacementSound();
			level.gameEvent(player, GameEvent.ENTITY_PLACE, item.position());
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	/** The clicked face's hook; on the top face, the side nearest the click. */
	static Direction hookFor(BlockHitResult hit) {
		Direction face = hit.getDirection();
		if (face != Direction.UP) {
			return face;
		}
		Vec3 c = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()));
		return Math.abs(c.x) > Math.abs(c.z) ? (c.x > 0 ? Direction.EAST : Direction.WEST) : (c.z > 0 ? Direction.SOUTH : Direction.NORTH);
	}

	private static void tell(Player player, String key) {
		if (!player.level().isClientSide()) {
			player.sendOverlayMessage(Component.translatable(key));
		}
	}
}
