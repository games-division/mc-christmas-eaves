// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import dev.xmas.block.entity.GiftBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Fills a named stocking on Christmas Day. A named stocking's ticker calls it every 10 s; {@code dev.xmas.santa.Santa}
 * sets the real filler at start-up (it checks the season and the once-a-year rule itself). Use
 * {@link GiftBlockEntity#insert} to put items in (it bypasses the owner check, server side only).
 */
@FunctionalInterface
public interface StockingFiller {
	StockingFiller NONE = (level, pos, stocking) -> {};

	void fill(ServerLevel level, BlockPos pos, GiftBlockEntity stocking);

	static StockingFiller get() {
		return Holder.filler;
	}

	static void set(StockingFiller filler) {
		Holder.filler = filler;
	}

	final class Holder {
		private Holder() {}

		private static volatile StockingFiller filler = NONE;
	}
}
