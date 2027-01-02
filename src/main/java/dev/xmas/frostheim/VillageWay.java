// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import dev.xmas.Xmas;
import dev.xmas.village.Village;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** The northern lights stream towards Santa's village (owner). Each player's game is told only which way that is, not where. */
public final class VillageWay {
	private VillageWay() {}

	private static final int EVERY = 40;
	/** Nearer than this it's all around them, and the lights stay as they were. */
	private static final int NEAR = 250;
	/** Turned by less than this, in radians, nobody would notice. */
	private static final double LEAST = 0.02;

	/** In radians, round from east towards south. */
	public record Payload(float bearing) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(Xmas.id("village_way"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Payload::bearing, Payload::new);

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	private static final Map<UUID, Float> TOLD = new HashMap<>();

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.getTickCount() % EVERY == 0 ? server.getLevel(Frostheim.LEVEL) : null;
			if (level == null) return;
			TOLD.keySet().removeIf(who -> !(server.getPlayerList().getPlayer(who) instanceof ServerPlayer p) || p.level() != level);
			for (ServerPlayer p : level.players()) {
				float way = (float) Village.bearing(level, p.getX(), p.getZ(), NEAR);
				Float told = TOLD.get(p.getUUID());
				if (Float.isNaN(way) || told != null && Math.abs(Math.IEEEremainder(way - told, Math.PI * 2)) < LEAST || !ServerPlayNetworking.canSend(p, Payload.TYPE)) continue;
				TOLD.put(p.getUUID(), way);
				ServerPlayNetworking.send(p, new Payload(way));
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TOLD.clear());
	}
}
