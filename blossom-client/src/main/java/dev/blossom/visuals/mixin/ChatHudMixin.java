package dev.blossom.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animations > Chat: after a new message the chat lines glide up instead of jumping. */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @Unique private boolean blossom$pushed;

    @Inject(method = "addVisibleMessage", at = @At("HEAD"))
    private void blossom$onMessage(CallbackInfo ci) {
        HookStatus.hit("chat_message");
        Visuals.animations().onChatMessage();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void blossom$begin(CallbackInfo ci, @Local(argsOnly = true) DrawContext context) {
        HookStatus.hit("chat_hud");
        blossom$pushed = Visuals.animations().beginChatHud(context);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void blossom$end(CallbackInfo ci, @Local(argsOnly = true) DrawContext context) {
        if (blossom$pushed) {
            blossom$pushed = false;
            context.getMatrices().popMatrix();
        }
    }
}
