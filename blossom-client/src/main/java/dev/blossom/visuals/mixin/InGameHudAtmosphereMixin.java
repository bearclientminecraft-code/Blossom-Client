package dev.blossom.visuals.mixin;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Atmosphere > Lighting and World: the 3D scene is already rendered when the in-game HUD starts, so a wash and a vignette
 * drawn at the head of {@code InGameHud.render} sit over the world and under every HUD element. The descriptor is spelled
 * out; if this build's signature differs the hook is skipped (require = 0) and {@code atmo_overlay} stays [--].
 */
@Mixin(InGameHud.class)
public abstract class InGameHudAtmosphereMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
        at = @At("HEAD"), require = 0)
    private void blossom$atmosphere(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (Visuals.atmosphere().drawOverlay(context)) HookStatus.hit("atmo_overlay");
    }
}
