package dev.blossom.visuals.mixin;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block Overlay: hides the vanilla block outline while the module draws its own. */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererOutlineMixin {
    @Inject(method = "renderTargetBlockOutline", at = @At("HEAD"), cancellable = true)
    private void blossom$hideOutline(CallbackInfo ci) {
        if (Visuals.blockOverlay().hidesVanilla()) {
            HookStatus.hit("outline");
            ci.cancel();
        }
    }
}
