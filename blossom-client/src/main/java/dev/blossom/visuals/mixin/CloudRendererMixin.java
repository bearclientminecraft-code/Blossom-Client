package dev.blossom.visuals.mixin;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.render.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Atmosphere > Sky: tints the colour that {@code CloudRenderer.renderClouds} draws the clouds with (its first int
 * argument; ClientWorld.getCloudsColor is gone in 1.21.11). require = 0 keeps a changed signature harmless: the hook is
 * skipped and stays [--] in {@code /blossomvisuals hooks}.
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @ModifyVariable(method = "renderClouds", at = @At("HEAD"), argsOnly = true, require = 0)
    private int blossom$cloudsColor(int color) {
        int tinted = Visuals.atmosphere().cloudsColor(color);
        if (tinted != color) HookStatus.hit("atmo_clouds");
        return tinted;
    }
}
