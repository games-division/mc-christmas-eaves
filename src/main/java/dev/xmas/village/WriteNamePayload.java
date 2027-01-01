// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.Xmas;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Writes a name on one of Santa's lists, or crosses it off: {@code action} is one of the constants. */
public record WriteNamePayload(BlockPos pos, String name, int action) implements CustomPacketPayload {
	public static final int NAUGHTY = 0, NICE = 1, OFF = 2;
	public static final Type<WriteNamePayload> TYPE = new Type<>(Xmas.id("write_name"));
	public static final StreamCodec<ByteBuf, WriteNamePayload> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, WriteNamePayload::pos,
			ByteBufCodecs.stringUtf8(32), WriteNamePayload::name, ByteBufCodecs.VAR_INT, WriteNamePayload::action, WriteNamePayload::new);

	@Override
	public Type<WriteNamePayload> type() {
		return TYPE;
	}
}
