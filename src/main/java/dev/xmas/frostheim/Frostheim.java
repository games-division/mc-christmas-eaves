// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import dev.xmas.Xmas;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Frostheim: a world of snow and ice, reached through a fireplace (FROSTHEIM.md). The world itself is data:
 * data/xmas/dimension/frostheim.json and what it refers to, written by tools/build_data.py.
 */
public final class Frostheim {
	private Frostheim() {}

	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, Xmas.id("frostheim"));
	/** What a hearth can be built of. */
	public static final TagKey<Block> FRAME = TagKey.create(Registries.BLOCK, Xmas.id("fireplace_frame"));

	public static boolean isFrame(BlockState state) {
		return state.is(FRAME);
	}

	/** The world a fireplace in this one leads to, or null where they don't work (the Nether, the End, other mods' worlds). */
	public static ResourceKey<Level> otherEnd(ResourceKey<Level> from) {
		return from == Level.OVERWORLD ? LEVEL : from == LEVEL ? Level.OVERWORLD : null;
	}

	public static void init() {
		CandyNights.init();
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Xmas.id("candy_cane_tree"), CandyCaneTreeFeature.CODEC);
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Xmas.id("gingerbread_tree"), GingerbreadTreeFeature.CODEC);
		Scenery.init();
	}
}
