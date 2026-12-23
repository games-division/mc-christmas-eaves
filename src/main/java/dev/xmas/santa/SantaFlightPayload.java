// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import dev.xmas.Xmas;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells a client that Santa is setting off now. The seed picks his direction, the same for everyone. */
public record SantaFlightPayload(long seed) implements CustomPacketPayload {
	public static final Type<SantaFlightPayload> TYPE = new Type<>(Xmas.id("santa_flight"));
	public static final StreamCodec<ByteBuf, SantaFlightPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.LONG, SantaFlightPayload::seed, SantaFlightPayload::new);

	@Override
	public Type<SantaFlightPayload> type() {
		return TYPE;
	}
}
