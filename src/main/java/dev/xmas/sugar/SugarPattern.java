// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sugar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.xmas.Xmas;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;

/**
 * The nine colours of a block of sugar (owner, 2026-12-30), row by row from the top left as it's crafted. Each is a dye's
 * id, or {@link #PLAIN}. The picture runs right through the block, like a stick of rock.
 */
public record SugarPattern(List<Integer> cells) {
	public static final int PLAIN = 16;
	/** Squares to a side. */
	public static final int SIDE = 3;
	private static final String PLAIN_NAME = "sugar";

	public static final SugarPattern ALL_PLAIN = new SugarPattern(Collections.nCopies(SIDE * SIDE, PLAIN));

	private static final Codec<Integer> COLOUR = Codec.STRING.comapFlatMap(name -> {
		DyeColor dye = DyeColor.byName(name, null);
		return name.equals(PLAIN_NAME) ? DataResult.success(PLAIN) : dye == null ? DataResult.error(() -> "No such sugar: " + name) : DataResult.success(dye.ordinal());
	}, id -> id == PLAIN ? PLAIN_NAME : DyeColor.byId(id).getName());
	public static final Codec<SugarPattern> CODEC = COLOUR.listOf(SIDE * SIDE, SIDE * SIDE).xmap(SugarPattern::new, SugarPattern::cells);
	public static final StreamCodec<ByteBuf, SugarPattern> STREAM_CODEC = ByteBufCodecs.VAR_INT.<List<Integer>>apply(ByteBufCodecs.list(SIDE * SIDE))
			.map(SugarPattern::received, SugarPattern::cells);
	public static final DataComponentType<SugarPattern> TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("sugar_pattern"),
			DataComponentType.<SugarPattern>builder().persistent(CODEC).networkSynchronized(STREAM_CODEC).cacheEncoding().build());

	/** The picture as the back shows it. */
	public SugarPattern mirrored() {
		List<Integer> out = new ArrayList<>();
		for (int s = 0; s < SIDE * SIDE; s++) out.add(cells.get(s / SIDE * SIDE + SIDE - 1 - s % SIDE));
		return new SugarPattern(out);
	}

	public SugarPattern {
		cells = List.copyOf(cells);
	}

	private static SugarPattern received(List<Integer> cells) {
		return cells.size() == SIDE * SIDE && cells.stream().allMatch(c -> c >= 0 && c <= PLAIN) ? new SugarPattern(cells) : ALL_PLAIN;
	}

	/** What to tint sugar of this colour. */
	public static int tint(int colour) {
		return colour == PLAIN ? 0xFFFFFFFF : 0xFF000000 | DyeColor.byId(colour).getTextureDiffuseColor();
	}
}
