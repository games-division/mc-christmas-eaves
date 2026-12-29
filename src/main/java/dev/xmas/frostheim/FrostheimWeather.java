// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import dev.xmas.Xmas;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.saveddata.WeatherData;

/**
 * It snows most of the time in Frostheim (owner, 2026-12-30). The game keeps one weather for every world, so this
 * world has its own here; sharing it would also run the Overworld's twice as fast.
 */
public final class FrostheimWeather {
	private FrostheimWeather() {}

	/** Ticks: snow for 10 to 30 minutes, then 2.5 to 7.5 clear, so about four fifths of the time. */
	static final IntProvider SNOW = UniformInt.of(12000, 36000);
	static final IntProvider CLEAR = UniformInt.of(3000, 9000);
	private static final int NO_THUNDER = 1_000_000;

	private static final SavedDataType<WeatherData> TYPE = new SavedDataType<>(Xmas.id("frostheim_weather"), FrostheimWeather::fresh, WeatherData.CODEC, null);
	private static final ResourceKey<Biome> TUNDRA = ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, Xmas.id("tundra"));

	/** Snowing from the start. */
	static WeatherData fresh() {
		return new WeatherData(0, 0, 0, true, false);
	}

	public static WeatherData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Change it now, for one ordinary spell. */
	public static void set(MinecraftServer server, boolean snow) {
		WeatherData weather = get(server);
		weather.setClearWeatherTime(0);
		weather.setRaining(snow);
		weather.setRainTime(0); // beforeTick picks how long
		weather.setThundering(false);
		weather.setThunderTime(0);
	}

	/** Before the game's own turn: it picks how long the weather lasts only when there's no time set, so we always set it first. */
	public static void beforeTick(WeatherData weather, RandomSource random) {
		if (weather.getClearWeatherTime() > 0) return;
		if (weather.getRainTime() <= 0) weather.setRainTime((weather.isRaining() ? SNOW : CLEAR).sample(random));
		if (!weather.isThundering() && weather.getThunderTime() <= 1) weather.setThunderTime(NO_THUNDER);
	}

	/** The game tells everyone on the server when any world's weather turns. Only the players it's turning for should hear. */
	public static void tell(MinecraftServer server, Packet<?> packet, ResourceKey<Level> world) {
		server.getPlayerList().getPlayers().forEach(player -> {
			if ((world == Frostheim.LEVEL) == (player.level().dimension() == Frostheim.LEVEL)) player.connection.send(packet);
		});
	}

	/** Snow falls on the tundra too, but blows away: its ground stays patchy. */
	public static boolean settles(Level level, net.minecraft.core.BlockPos pos) {
		return level.dimension() != Frostheim.LEVEL || !level.getBiome(pos).is(TUNDRA);
	}
}
