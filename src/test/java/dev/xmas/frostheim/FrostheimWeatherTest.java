// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.frostheim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.WeatherData;
import org.junit.jupiter.api.Test;

/** Owner, 2026-12-30: snowfall should be very common. */
class FrostheimWeatherTest {
	@Test
	void itSnowsMostOfTheTime() {
		WeatherData weather = FrostheimWeather.fresh();
		assertTrue(weather.isRaining(), "from the start");
		RandomSource random = RandomSource.create(1);
		long snow = 0, all = 0;
		for (int spell = 0; spell < 400; spell++) {
			FrostheimWeather.beforeTick(weather, random);
			int time = weather.getRainTime();
			assertTrue(time > 0);
			all += time;
			if (weather.isRaining()) snow += time;
			assertFalse(weather.isThundering());
			assertTrue(weather.getThunderTime() > time, "no thunder before the next change");
			// What the game does as the time runs out.
			weather.setRainTime(0);
			weather.setRaining(!weather.isRaining());
		}
		assertEquals(0.8, snow / (double) all, 0.03);
	}

	/** /weather clear sets a time of its own, which is left to run. */
	@Test
	void aSetTimeIsKept() {
		WeatherData weather = new WeatherData(5000, 0, 0, false, false);
		FrostheimWeather.beforeTick(weather, RandomSource.create(1));
		assertEquals(0, weather.getRainTime());
	}
}
