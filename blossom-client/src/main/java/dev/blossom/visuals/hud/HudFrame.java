package dev.blossom.visuals.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/** Per-frame inputs shared by all elements. */
public record HudFrame(MinecraftClient mc, ClientPlayerEntity player, float sw, float sh, float dt,
                       HudTheme.Colors colors, boolean editing, long nowNs) {
    public long nowMs() { return nowNs / 1_000_000L; }
}
