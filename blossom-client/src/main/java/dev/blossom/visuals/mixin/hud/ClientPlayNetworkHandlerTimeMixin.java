package dev.blossom.visuals.mixin.hud;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.hud.HudState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the TPS estimate. require = 0: if the handler name differs in 1.21.11 the TPS shows "--" and /blossomvisuals hooks shows it. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerTimeMixin {
    @Inject(method = "onWorldTimeUpdate", at = @At("HEAD"), require = 0)
    private void blossom$hudTime(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        // the handler first runs on the network thread, then again on the client thread: count only the second run
        if (!MinecraftClient.getInstance().isOnThread()) return;
        HudState.TPS.onTimeUpdate(System.nanoTime());
        HookStatus.hit("hud_tps");
    }
}
