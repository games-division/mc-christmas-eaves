// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.item;

import dev.xmas.frostheim.Frostheim;
import dev.xmas.village.Village;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import org.jspecify.annotations.Nullable;

/**
 * Points to the North Pole in Santa's village while you're in Frostheim, and spins anywhere else (owner). It's drawn as the game
 * draws a compass that's been set to a lodestone; this finds out where to point it once somebody's carrying it.
 */
public class NorthPoleCompassItem extends Item {
	private static final int EVERY = 20;

	public NorthPoleCompassItem(Properties props) {
		super(props);
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		if (owner.tickCount % EVERY != 0) return;
		ServerLevel frostheim = level.getServer().getLevel(Frostheim.LEVEL);
		Village.Site site = frostheim == null ? null : Village.site(frostheim);
		LodestoneTracker to = new LodestoneTracker(Optional.ofNullable(site).map(s -> GlobalPos.of(Frostheim.LEVEL, s.onPlan(0, 1, 0))), false);
		if (!to.equals(stack.get(DataComponents.LODESTONE_TRACKER))) stack.set(DataComponents.LODESTONE_TRACKER, to);
	}
}
