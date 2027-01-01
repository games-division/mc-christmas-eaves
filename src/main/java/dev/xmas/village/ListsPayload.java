// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.Xmas;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Opens the Naughty and Nice Lists, or shows what's on them now if they're open already. {@code caught}: Santa's seen, so they're shut. */
public record ListsPayload(BlockPos pos, boolean caught, List<Row> rows) implements CustomPacketPayload {
	/** {@code left} is how many ticks until the name comes off. */
	public record Row(String name, boolean nice, int left) {
		static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(32), Row::name, ByteBufCodecs.BOOL, Row::nice, ByteBufCodecs.VAR_INT, Row::left, Row::new);
	}

	public static final Type<ListsPayload> TYPE = new Type<>(Xmas.id("naughty_nice"));
	public static final StreamCodec<ByteBuf, ListsPayload> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, ListsPayload::pos, ByteBufCodecs.BOOL, ListsPayload::caught,
			Row.CODEC.apply(ByteBufCodecs.list(NaughtyNice.MOST * 2)), ListsPayload::rows, ListsPayload::new);

	@Override
	public Type<ListsPayload> type() {
		return TYPE;
	}
}
