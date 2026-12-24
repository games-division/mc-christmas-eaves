// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.EntityHitResult;

/**
 * An inflatable. A blank one takes the shape of the mob it's used on, from a distance too, so there's one recipe for
 * every mob there is, other mods' included. The mob isn't touched.
 */
public class InflatableItem extends BlockItem {
	/** Far enough for a ghast, a dolphin out at sea, or a creeper you'd rather not stand beside. */
	private static final double REACH = 24;
	/** Mobs that can't be drawn still, or not at a sensible size. */
	public static final TagKey<EntityType<?>> NOT_INFLATABLE = TagKey.create(Registries.ENTITY_TYPE, Xmas.id("not_inflatable"));

	public InflatableItem(Block block, Properties props) {
		super(block, props);
	}

	public static void init() {
		// Before the mob's own right-click: a villager would open its shop, a horse would be mounted.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			return !player.isSpectator() && isBlank(stack) && canCopy(entity) ? copy(player, hand, stack, (Mob) entity) : InteractionResult.PASS;
		});
	}

	static boolean isBlank(ItemStack stack) {
		return stack.getItem() instanceof InflatableItem && !stack.has(ModItems.INFLATABLE_SHAPE);
	}

	private static boolean canCopy(Entity e) {
		return e instanceof Mob && e.isAlive() && !e.isInvisible() && !e.typeHolder().is(NOT_INFLATABLE);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!isBlank(stack)) {
			return super.use(level, player, hand);
		}
		if (ProjectileUtil.getHitResultOnViewVector(player, InflatableItem::canCopy, REACH) instanceof EntityHitResult hit) {
			return copy(player, hand, stack, (Mob) hit.getEntity());
		}
		if (!level.isClientSide()) {
			player.sendOverlayMessage(Component.translatable("message.xmas.inflatable_blank"));
		}
		return InteractionResult.FAIL;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		return isBlank(ctx.getItemInHand()) ? InteractionResult.PASS : super.useOn(ctx);
	}

	private static InteractionResult copy(Player player, InteractionHand hand, ItemStack blank, Mob mob) {
		if (!(player.level() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack shaped = blank.copyWithCount(1);
		shaped.set(ModItems.INFLATABLE_SHAPE, Inflatable.of(mob));
		blank.consume(1, player);
		if (blank.isEmpty()) {
			player.setItemInHand(hand, shaped);
		} else {
			player.getInventory().placeItemBackInInventory(shaped, net.minecraft.util.Prediction.SERVER_ONLY);
		}
		level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 8, mob.getBbWidth() / 2, mob.getBbHeight() / 3,
				mob.getBbWidth() / 2, 0.02);
		level.playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 0.8F, 1.2F);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public Component getName(ItemStack stack) {
		Inflatable shape = stack.get(ModItems.INFLATABLE_SHAPE);
		return shape == null ? super.getName(stack) : Component.translatable("item.xmas.inflatable.shaped", shape.shapeName());
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		super.appendHoverText(stack, ctx, display, out, flag);
		Inflatable shape = stack.get(ModItems.INFLATABLE_SHAPE);
		if (shape != null) {
			out.accept(shape.sizeName().copy().withStyle(ChatFormatting.GRAY));
		}
	}
}
