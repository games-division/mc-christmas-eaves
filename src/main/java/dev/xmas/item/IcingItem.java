// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.block.LightsBlock;
import dev.xmas.block.entity.LightsBlockEntity;
import dev.xmas.lights.Edges;
import dev.xmas.lights.Icing;
import dev.xmas.lights.IcingLines;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Icing (owner, 2026-12-25): used on a block near an edge, it's piped along that edge. Used on icing of its own colour it
 * carries the line on; on another colour, it goes over it.
 */
public class IcingItem extends Item {
	public final DyeColor colour;

	public IcingItem(DyeColor colour, Properties props) {
		super(props);
		this.colour = colour;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		return use(ctx.getLevel(), ctx.getPlayer(), ctx.getItemInHand(), ctx.getClickedPos(), ctx.getClickedFace(), ctx.getClickLocation());
	}

	private InteractionResult use(Level level, @Nullable Player player, ItemStack stack, BlockPos clicked, Direction face, Vec3 hit) {
		boolean onCell = level.getBlockState(clicked).is(ModBlocks.LIGHTS);
		if (!onCell && !IcingLines.canIce(level, clicked)) {
			return InteractionResult.PASS;
		}
		BlockPos cell = onCell ? clicked : clicked.relative(face);
		if (!LightsBlock.isFree(level.getBlockState(cell))) {
			return InteractionResult.FAIL;
		}
		Vec3 at = hit.subtract(cell.getX(), cell.getY(), cell.getZ());
		int place = IcingLines.nearest(level, cell, onCell ? -1 : face.getOpposite().get3DDataValue(), at.x, at.y, at.z);
		if (place < 0) {
			return InteractionResult.FAIL;
		}
		if (colourAt(level, cell, place) == colour.getId()) {
			Direction.Axis along = Direction.from3DDataValue(Edges.face(3 - Edges.axisOfFace(Icing.host(place)) - Edges.axisOfFace(Icing.side(place)), true)).getAxis();
			IcingLines.Step on = IcingLines.carryOn(level, new IcingLines.Step(cell, place, Direction.fromAxisAndDirection(along,
					at.get(along) >= 0.5 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE)));
			if (on == null) {
				return InteractionResult.FAIL;
			}
			cell = on.cell();
			place = on.place();
		}
		if (player != null && !dev.xmas.Claims.mayBuild(player, level, cell)) {
			return InteractionResult.FAIL;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		BlockState there = level.getBlockState(cell);
		if (!there.is(ModBlocks.LIGHTS)) {
			level.setBlock(cell, ModBlocks.LIGHTS.defaultBlockState(), Block.UPDATE_ALL);
		}
		if (!(level.getBlockEntity(cell) instanceof LightsBlockEntity be)) {
			return InteractionResult.FAIL;
		}
		int old = be.data().icing().colour(place);
		be.setIcing(place, colour.getId());
		level.playSound(null, cell, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.6f, 1.3f);
		stack.consume(1, player);
		if (old >= 0 && player != null && !player.hasInfiniteMaterials()) {
			player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.ICING.get(DyeColor.byId(old))), Prediction.SERVER_ONLY);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	private static int colourAt(Level level, BlockPos cell, int place) {
		return level.getBlockEntity(cell) instanceof LightsBlockEntity be ? be.data().icing().colour(place) : -1;
	}
}
