// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import dev.xmas.Xmas;
import dev.xmas.gift.XmasDate;
import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/**
 * Over Christmas the northern lights are sometimes candy cane striped (owner, 2026-12-30). The server picks the nights, by
 * its own date and the world's seed, so everyone sees the same ones.
 */
public final class CandyNights {
	private static final MonthDay FROM = MonthDay.of(Month.DECEMBER, 1), TO = MonthDay.of(Month.JANUARY, 6);
	/** One night in this many; every night on Christmas Eve and Christmas Day. */
	static final int ONE_IN = 3;

	public record Payload(boolean candy) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(Xmas.id("candy_night"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC =
				StreamCodec.composite(ByteBufCodecs.BOOL, Payload::candy, Payload::new);

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	private static boolean candy;

	private CandyNights() {}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			boolean now = now(server);
			if (now == candy) return;
			candy = now;
			server.getPlayerList().getPlayers().forEach(CandyNights::tell);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> tell(handler.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> candy = false);
	}

	private static void tell(ServerPlayer player) {
		if (ServerPlayNetworking.canSend(player, Payload.TYPE)) ServerPlayNetworking.send(player, new Payload(candy));
	}

	private static boolean now(MinecraftServer server) {
		return is(XmasDate.today(), Math.floorDiv(server.overworld().getOverworldClockTime(), 24_000L), server.overworld().getSeed());
	}

	/** Whether this Minecraft day's night is one, on this real date. */
	static boolean is(LocalDate date, long day, long seed) {
		MonthDay today = MonthDay.from(date);
		if (today.isBefore(FROM) && today.isAfter(TO)) return false;
		if (today.equals(XmasDate.CHRISTMAS) || today.equals(MonthDay.of(Month.DECEMBER, 24))) return true;
		RandomSource random = RandomSource.create(seed ^ day * 0x9E3779B97F4A7C15L);
		return random.nextInt(ONE_IN) == 0;
	}
}
