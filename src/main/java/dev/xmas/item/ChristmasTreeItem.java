// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import dev.xmas.tree.ChristmasTree;
import dev.xmas.tree.TreePlacing;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A whole radiata pine, taken with an XMAS axe. Used on any solid floor or a {@code tree_pot} it
 * becomes the small Christmas tree (FirTree); used while sneaking where a sapling could grow, it is planted again as a
 * full-size, growing tree.
 */
public class ChristmasTreeItem extends Item {
	public ChristmasTreeItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		ChristmasTree tree = ctx.getItemInHand().get(ModItems.CHRISTMAS_TREE_DATA);
		if (tree == null) return InteractionResult.PASS;
		Level level = ctx.getLevel();
		BlockPos clicked = ctx.getClickedPos();
		BlockState clickedState = level.getBlockState(clicked);
		BlockPos root;
		if (clickedState.is(ModBlocks.TREE_POT)) {
			root = clicked.above();
		} else {
			root = clickedState.canBeReplaced() ? clicked : clicked.relative(ctx.getClickedFace());
		}
		boolean pot = level.getBlockState(root.below()).is(ModBlocks.TREE_POT);
		boolean plant = !pot && ctx.isSecondaryUseActive() && ModBlocks.RADIATA_SAPLING.defaultBlockState().canSurvive(level, root);
		if (!pot && !plant && !level.getBlockState(root.below()).isFaceSturdy(level, root.below(), Direction.UP)) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		Player player = ctx.getPlayer();
		if (player != null && !dev.xmas.Claims.mayBuild(player, level, root)) return InteractionResult.FAIL;
		TreePlacing.Result result = plant ? TreePlacing.place(server, root, tree, false) : TreePlacing.placeFir(server, root, tree);
		if (result == TreePlacing.Result.NO_ROOM) {
			if (player != null) player.sendOverlayMessage(Component.translatable("message.xmas.no_room"));
			return InteractionResult.FAIL;
		}
		level.playSound(null, root, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
		ctx.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> out, TooltipFlag flag) {
		ChristmasTree tree = stack.get(ModItems.CHRISTMAS_TREE_DATA);
		if (tree != null) {
			out.accept(Component.translatable("item.xmas.christmas_tree.height", tree.height()).withStyle(ChatFormatting.GRAY));
		}
	}
}
