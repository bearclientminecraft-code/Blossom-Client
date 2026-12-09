package dev.blossom.visuals.mixin;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Atmosphere > Sky: tints the sky colour the client world reports. In 1.21.11 the sky colour is computed by
 * {@code SkyRendering.updateRenderState} into {@link SkyRenderState#skyColor} (ClientWorld.getSkyColor is gone), so the
 * hook tints the state after the vanilla pass. The full descriptor is given on purpose, and require = 0 keeps a target
 * that differs from failing the injection; the hook then stays [--] in {@code /blossomvisuals hooks}.
 */
@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/client/world/ClientWorld;FLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/state/SkyRenderState;)V",
        at = @At("RETURN"), require = 0)
    private void blossom$skyColor(ClientWorld world, float tickProgress, Camera camera, SkyRenderState state, CallbackInfo ci) {
        int vanilla = state.skyColor;
        int tinted = Visuals.atmosphere().skyColor(vanilla);
        if (tinted != vanilla) {
            HookStatus.hit("atmo_sky");
            state.skyColor = tinted;
        }
    }
}
