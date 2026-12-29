package dev.xmas.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.xmas.client.Aurora;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Frostheim's northern lights go behind the snow and clouds, in front of the stars. */
@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
	@Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
	private void xmas$aurora(RenderPass pass, PoseStack pose, float sunAngle, float moonAngle, float starAngle, MoonPhase phase, float clear, float stars, CallbackInfo ci) {
		Aurora.render(pass, sunAngle, clear);
	}
}
