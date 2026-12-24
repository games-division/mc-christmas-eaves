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

/** A button on the town light switch's screen: {@code action} is one of the constants, {@code at} the time for SET. */
public record UseTownSwitchPayload(BlockPos pos, int action, long at) implements CustomPacketPayload {
	public static final int SET = 0, CANCEL = 1, NOW = 2, OFF = 3;
	public static final Type<UseTownSwitchPayload> TYPE = new Type<>(Xmas.id("use_town_switch"));
	public static final StreamCodec<ByteBuf, UseTownSwitchPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, UseTownSwitchPayload::pos, ByteBufCodecs.VAR_INT, UseTownSwitchPayload::action,
			ByteBufCodecs.LONG, UseTownSwitchPayload::at, UseTownSwitchPayload::new);

	@Override
	public Type<UseTownSwitchPayload> type() {
		return TYPE;
	}
}
