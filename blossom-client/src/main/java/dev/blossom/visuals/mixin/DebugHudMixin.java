package dev.blossom.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.DebugHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animations > F3: the debug screen slides in when it is opened. */
@Mixin(DebugHud.class)
public abstract class DebugHudMixin {
    @Unique private boolean blossom$pushed;

    @Inject(method = "render", at = @At("HEAD"))
    private void blossom$begin(CallbackInfo ci, @Local(argsOnly = true) DrawContext context) {
        HookStatus.hit("debug");
        blossom$pushed = Visuals.animations().beginDebugHud(context);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void blossom$end(CallbackInfo ci, @Local(argsOnly = true) DrawContext context) {
        if (blossom$pushed) {
            blossom$pushed = false;
            context.getMatrices().popMatrix();
        }
    }
}
