// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.wish;

import dev.xmas.Xmas;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player has finished writing on the Christmas list in this hand. */
public record WriteListPayload(boolean mainHand, List<ChristmasList.Line> lines) implements CustomPacketPayload {
	public static final Type<WriteListPayload> TYPE = new Type<>(Xmas.id("write_list"));
	public static final StreamCodec<ByteBuf, WriteListPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, WriteListPayload::mainHand, ChristmasList.LINES_CODEC, WriteListPayload::lines, WriteListPayload::new);

	@Override
	public Type<WriteListPayload> type() {
		return TYPE;
	}
}
