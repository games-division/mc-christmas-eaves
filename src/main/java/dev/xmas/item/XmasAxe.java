// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import dev.xmas.tree.ChristmasTree;
import dev.xmas.tree.TreeCapture;
import java.util.Optional;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;

/**
 * The XMAS axe enchantment ({@code data/xmas/enchantment/xmas.json}). Breaking a radiata log or root log with
 * an axe that has an enchantment in {@code #xmas:takes_whole_tree} takes the whole tree as a Christmas tree
 * item, if the log belongs to a tree (see {@link TreeCapture}). Otherwise the log breaks as usual.
 */
public final class XmasAxe {
	private XmasAxe() {}

	public static final TagKey<Enchantment> TAKES_WHOLE_TREE = TagKey.create(Registries.ENCHANTMENT, Xmas.id("takes_whole_tree"));

	public static void init() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (!(level instanceof ServerLevel server) || !TreeCapture.canStart(state)) return true;
			ItemStack axe = player.getMainHandItem();
			if (!axe.is(ItemTags.AXES) || !EnchantmentHelper.hasTag(axe, TAKES_WHOLE_TREE)) return true;
			Optional<ChristmasTree> tree = TreeCapture.capture(server, pos);
			if (tree.isEmpty()) return true;
			server.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(state));
			axe.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
			ItemStack item = new ItemStack(ModItems.CHRISTMAS_TREE);
			item.set(ModItems.CHRISTMAS_TREE_DATA, tree.get());
			if (!player.getInventory().add(item)) Block.popResource(level, pos, item);
			return false;
		});
	}
}
