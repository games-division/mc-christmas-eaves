// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.net;

import dev.xmas.Xmas;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Turns away players whose copy of the mod isn't the server's version, saying which one they need. Otherwise they get
 * in, and are thrown out with a decoder error by the first item whose data has changed.
 *
 * <p>The client's version is in the name of a channel it listens on ({@code xmas:version/0.27.1}). Fabric tells the
 * server a client's channels before any items are sent. Copies from before this check have no such channel.
 */
public final class VersionCheck {
	private static final String PREFIX = "version/";
	public static final String VERSION = FabricLoader.getInstance().getModContainer(Xmas.MOD_ID).orElseThrow()
			.getMetadata().getVersion().getFriendlyString();

	/** Never sent: only its channel's name matters. */
	public record Payload() implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(channel(VERSION));
		public static final StreamCodec<FriendlyByteBuf, Payload> CODEC = StreamCodec.unit(new Payload());

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	private VersionCheck() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundConfiguration().register(Payload.TYPE, Payload.CODEC);
		ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) ->
				refusal(VERSION, ServerConfigurationNetworking.getSendable(handler)).ifPresent(why -> {
					Xmas.LOG.info("Turned a player away: {}", why.replace('\n', ' '));
					handler.disconnect(Component.literal(why));
				}));
	}

	/** Channel names allow fewer characters than versions do (no "+"). */
	static Identifier channel(String version) {
		return Xmas.id(PREFIX + version.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_"));
	}

	/** What to tell a client listening on these channels, or empty if it has the server's version. In plain English, as an old copy has no translation for it. */
	static Optional<String> refusal(String version, Collection<Identifier> channels) {
		if (channels.contains(channel(version))) {
			return Optional.empty();
		}
		String theirs = channels.stream()
				.filter(c -> c.getNamespace().equals(Xmas.MOD_ID) && c.getPath().startsWith(PREFIX))
				.map(c -> "version " + c.getPath().substring(PREFIX.length())).findFirst().orElse("an older version, or none");
		return Optional.of("This server needs Christmas Eaves " + version + ".\nYou have " + theirs
				+ ".\n\nClose the game, put xmas-" + version + ".jar in your mods folder and take out any other xmas jar.");
	}
}
