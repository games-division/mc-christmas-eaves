// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.star;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The flecks in a speckled star (owner, 2026-12-24): one of these in the empty square at the bottom of the star's recipe. */
public enum Speckle implements StringRepresentable {
	IRON("iron", Items.IRON_NUGGET),
	COPPER("copper", Items.COPPER_NUGGET),
	GOLD("gold", Items.GOLD_NUGGET),
	REDSTONE("redstone", Items.REDSTONE),
	LAPIS("lapis", Items.LAPIS_LAZULI),
	EMERALD("emerald", Items.EMERALD),
	DIAMOND("diamond", Items.DIAMOND),
	AMETHYST("amethyst", Items.AMETHYST_SHARD);

	public static final Codec<Speckle> CODEC = StringRepresentable.fromEnum(Speckle::values);
	public static final StreamCodec<ByteBuf, Speckle> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], Speckle::ordinal);

	private final String name;
	private final Item item;

	Speckle(String name, Item item) {
		this.name = name;
		this.item = item;
	}

	public Item item() {
		return item;
	}

	public static @Nullable Speckle of(Item item) {
		for (Speckle s : values()) {
			if (s.item == item) {
				return s;
			}
		}
		return null;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
