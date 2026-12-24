// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.town;

import dev.xmas.Xmas;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Opens the town light switch's screen. Times are the server's local time in seconds; {@code at} is -1 if none is set. */
public record TownSwitchPayload(BlockPos pos, long now, long at, boolean on, int controllers) implements CustomPacketPayload {
	public static final Type<TownSwitchPayload> TYPE = new Type<>(Xmas.id("town_switch"));
	public static final StreamCodec<ByteBuf, TownSwitchPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, TownSwitchPayload::pos, ByteBufCodecs.LONG, TownSwitchPayload::now,
			ByteBufCodecs.LONG, TownSwitchPayload::at, ByteBufCodecs.BOOL, TownSwitchPayload::on,
			ByteBufCodecs.VAR_INT, TownSwitchPayload::controllers, TownSwitchPayload::new);

	@Override
	public Type<TownSwitchPayload> type() {
		return TYPE;
	}
}
