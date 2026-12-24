// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An inflatable. A blank one takes the shape of the mob it's used on, from a distance too, so there's one recipe for
 * every mob there is, other mods' included. The mob isn't touched.
 */
public class InflatableItem extends BlockItem {
	/** Far enough for a ghast, a dolphin out at sea, or a creeper you'd rather not stand beside. */
	private static final double REACH = 24;
	private static final Pattern PLAYER_NAME = Pattern.compile("\\w{3,16}");
	/** Mobs that can't be drawn still, or not at a sensible size. */
	public static final TagKey<EntityType<?>> NOT_INFLATABLE = TagKey.create(Registries.ENTITY_TYPE, Xmas.id("not_inflatable"));

	public InflatableItem(Block block, Properties props) {
		super(block, props);
	}

	public static void init() {
		InflatableBlock.init();
		// Before the mob's own right-click: a villager would open its shop, a horse would be mounted.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			return !player.isSpectator() && isBlank(stack) && canCopy(entity) ? copy(player, hand, stack, (LivingEntity) entity) : InteractionResult.PASS;
		});
	}

	static boolean isBlank(ItemStack stack) {
		return stack.getItem() instanceof InflatableItem && !stack.has(ModItems.INFLATABLE_SHAPE);
	}

	private static boolean canCopy(Entity e) {
		return (e instanceof Mob || e instanceof Avatar) && !e.isSpectator() && e.isAlive() && !e.isInvisible() && !e.typeHolder().is(NOT_INFLATABLE);
	}

	/** Blank: copy the mob or player looked at, or else the player it's been named after. Otherwise: change its size. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		Inflatable shape = stack.get(ModItems.INFLATABLE_SHAPE);
		if (shape != null) {
			if (!level.isClientSide()) {
				stack.set(ModItems.INFLATABLE_SHAPE, shape.nextSize());
				InflatableBlock.resized(level, player.blockPosition(), player, shape.nextSize());
			}
			return InteractionResult.SUCCESS;
		}
		if (ProjectileUtil.getHitResultOnViewVector(player, e -> e != player && canCopy(e), REACH) instanceof EntityHitResult hit) {
			return copy(player, hand, stack, (LivingEntity) hit.getEntity());
		}
		Component name = stack.get(DataComponents.CUSTOM_NAME);
		if (name != null && PLAYER_NAME.matcher(name.getString()).matches()) {
			return level instanceof ServerLevel server ? blowUp(server, player, hand, stack, Inflatable.of(ResolvableProfile.createUnresolved(name.getString())))
					: InteractionResult.SUCCESS;
		}
		if (!level.isClientSide()) {
			player.sendOverlayMessage(Component.translatable("message.xmas.inflatable_blank"));
		}
		return InteractionResult.FAIL;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		ItemStack stack = ctx.getItemInHand();
		Inflatable shape = stack.get(ModItems.INFLATABLE_SHAPE);
		if (shape == null) {
			return InteractionResult.PASS;
		}
		// Onto a block that has some already: clicked on the ground beside them, or on one of them.
		Level level = ctx.getLevel();
		boolean onOne = level.getBlockState(ctx.getClickedPos()).is(getBlock());
		BlockPos pos = onOne ? ctx.getClickedPos() : new BlockPlaceContext(ctx).getClickedPos();
		if (!(level.getBlockEntity(pos) instanceof InflatableBlockEntity be)) {
			return super.useOn(ctx);
		}
		Player player = ctx.getPlayer();
		if (player != null && !player.mayUseItemAt(pos, ctx.getClickedFace(), stack)) {
			return InteractionResult.FAIL;
		}
		if (be.placed().size() >= InflatableBlockEntity.MOST) {
			if (player != null && !level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.xmas.inflatable_full"));
			}
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide()) {
			// Clicked on the side of one, stand next to it.
			Vec3 at = onOne ? ctx.getClickLocation().add(ctx.getClickedFace().getUnitVec3().scale(Placed.reach(shape))) : ctx.getClickLocation();
			be.add(Placed.at(shape, pos, at, ctx.getRotation() + 180, true));
			InflatableBlock.wobble(level, pos, be.placed().size() - 1);
			level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult place(BlockPlaceContext ctx) {
		Inflatable shape = ctx.getItemInHand().get(ModItems.INFLATABLE_SHAPE); // before it's used up
		InteractionResult result = super.place(ctx);
		if (shape != null && result.consumesAction() && ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof InflatableBlockEntity be
				&& be.placed().isEmpty()) {
			be.add(Placed.at(shape, ctx.getClickedPos(), ctx.getClickLocation(), ctx.getRotation() + 180, false));
			if (!ctx.getLevel().isClientSide()) {
				InflatableBlock.wobble(ctx.getLevel(), ctx.getClickedPos(), 0);
			}
		}
		return result;
	}

	private static InteractionResult copy(Player player, InteractionHand hand, ItemStack blank, LivingEntity mob) {
		if (!(player.level() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 8, mob.getBbWidth() / 2, mob.getBbHeight() / 3,
				mob.getBbWidth() / 2, 0.02);
		return blowUp(level, player, hand, blank, Inflatable.of(mob));
	}

	/** One of the blanks in hand takes this shape. */
	private static InteractionResult blowUp(ServerLevel level, Player player, InteractionHand hand, ItemStack blank, Inflatable shape) {
		ItemStack shaped = blank.copyWithCount(1);
		shaped.remove(DataComponents.CUSTOM_NAME);
		shaped.set(DataComponents.REPAIR_COST, 0); // from the anvil; 0 is as new
		shaped.set(ModItems.INFLATABLE_SHAPE, shape);
		blank.consume(1, player);
		InteractionResult.Success result = InteractionResult.SUCCESS_SERVER;
		if (blank.isEmpty()) {
			// Told both ways: the game empties a hand whose item was used up, unless the result says what it became.
			player.setItemInHand(hand, shaped);
			result = result.heldItemTransformedTo(shaped);
		} else {
			player.getInventory().placeItemBackInInventory(shaped, net.minecraft.util.Prediction.SERVER_ONLY);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 0.8F, 1.2F);
		return result;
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
