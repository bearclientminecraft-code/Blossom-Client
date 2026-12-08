package dev.blossom.visuals.mixin;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

/**
 * Custom Fog and the Ambience fog tint. Hooks the private writer of the fog uniform block (1.21.6+):
 * {@code applyFog(ByteBuffer, int, Vector4f color, envStart, envEnd, renderDistanceStart, renderDistanceEnd, skyEnd, cloudEnd)}.
 * The color vector is the same object the public applyFog returns (used as the clear color), so changing it in place
 * tints both the fog and the background.
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    private static final String WRITE = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V";

    @Inject(method = WRITE, at = @At("HEAD"))
    private void blossom$fogColor(ByteBuffer buffer, int position, Vector4f color, float environmentalStart,
                                  float environmentalEnd, float renderDistanceStart, float renderDistanceEnd,
                                  float skyEnd, float cloudEnd, CallbackInfo ci) {
        HookStatus.hit("fog");
        if (renderDistanceEnd < 1e30f) Visuals.fogColor(color);   // skip the "no fog" block
    }

    @ModifyVariable(method = WRITE, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float blossom$environmentalStart(float v) { return Visuals.fog().environmentalStart(v); }

    @ModifyVariable(method = WRITE, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float blossom$environmentalEnd(float v) { return Visuals.fog().environmentalEnd(v); }

    @ModifyVariable(method = WRITE, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float blossom$renderDistanceStart(float v) { return Visuals.fog().renderDistanceStart(v); }

    @ModifyVariable(method = WRITE, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float blossom$renderDistanceEnd(float v) { return Visuals.fog().renderDistanceEnd(v); }
}
