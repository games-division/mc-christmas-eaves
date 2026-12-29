// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import dev.xmas.frostheim.Frostheim;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.WeatherCommand;
import net.minecraft.world.level.saveddata.WeatherData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** /weather, run at Frostheim, sets the weather there. */
@Mixin(WeatherCommand.class)
abstract class WeatherCommandMixin {
	@Redirect(method = {"setClear", "setRain", "setThunder"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/MinecraftServer;setWeatherParameters(IIZZ)V"))
	private static void xmas$here(MinecraftServer server, int clear, int rain, boolean raining, boolean thundering, CommandSourceStack source, int duration) {
		if (source.getLevel().dimension() != Frostheim.LEVEL) {
			server.setWeatherParameters(clear, rain, raining, thundering);
			return;
		}
		WeatherData weather = source.getLevel().getWeatherData();
		weather.setClearWeatherTime(clear);
		weather.setRainTime(rain);
		weather.setThunderTime(rain);
		weather.setRaining(raining);
		weather.setThundering(thundering);
	}
}
