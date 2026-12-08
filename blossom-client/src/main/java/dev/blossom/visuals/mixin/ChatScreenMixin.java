package dev.blossom.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animations > Chat: the chat input slides up when the chat is opened. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Unique private boolean blossom$pushed;

    @Inject(method = "render", at = @At("HEAD"))
    private void blossom$begin(CallbackInfo ci, @Local(argsOnly = true) DrawContext context) {
        HookStatus.hit("chat_screen");
        blossom$pushed = Visuals.animations().beginChatScreen(context);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void blossom$end(CallbackInfo ci, @Local(argsOnly = true) DrawContext context) {
        if (blossom$pushed) {
            blossom$pushed = false;
            context.getMatrices().popMatrix();
        }
    }
}
