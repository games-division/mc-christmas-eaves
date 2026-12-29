// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.xmas.frostheim.Frostheim;
import dev.xmas.frostheim.FrostheimWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.saveddata.WeatherData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Frostheim's own weather: see {@link FrostheimWeather}. */
@Mixin(ServerLevel.class)
abstract class ServerLevelWeatherMixin {
	@Inject(method = "getWeatherData", at = @At("HEAD"), cancellable = true)
	private void xmas$ownWeather(CallbackInfoReturnable<WeatherData> cir) {
		ServerLevel level = (ServerLevel) (Object) this;
		if (level.dimension() == Frostheim.LEVEL) cir.setReturnValue(FrostheimWeather.get(level.getServer()));
	}

	@Inject(method = "advanceWeatherCycle", at = @At("HEAD"))
	private void xmas$mostlySnow(CallbackInfo ci) {
		ServerLevel level = (ServerLevel) (Object) this;
		if (level.dimension() == Frostheim.LEVEL) FrostheimWeather.beforeTick(level.getWeatherData(), level.getRandom());
	}

	@Redirect(method = "advanceWeatherCycle", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/players/PlayerList;broadcastAll(Lnet/minecraft/network/protocol/Packet;)V"))
	private void xmas$tellThisWorld(PlayerList players, Packet<?> packet) {
		ServerLevel level = (ServerLevel) (Object) this;
		FrostheimWeather.tell(level.getServer(), packet, level.dimension());
	}

	@ModifyExpressionValue(method = "tickPrecipitation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean xmas$patchyTundra(boolean snows, @Local(argsOnly = true) BlockPos pos) {
		return snows && FrostheimWeather.settles((ServerLevel) (Object) this, pos);
	}
}
