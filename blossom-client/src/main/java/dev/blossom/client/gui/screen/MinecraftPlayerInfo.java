package dev.blossom.client.gui.screen;

import dev.blossom.client.gui.api.PlayerInfo;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

/**
 * Real account name from the running client's session and the real Minecraft version from the Fabric loader.
 * UNVERIFIED against the 1.21.11 jar: {@code MinecraftClient.getSession()} and {@code Session.getUsername()}.
 * This is the only class that touches them.
 */
public final class MinecraftPlayerInfo implements PlayerInfo {
    /** Project target (gradle.properties minecraft_version); used only when the loader cannot report a version. */
    private static final String TARGET_VERSION = "1.21.11";

    @Override
    public String name() {
        try {
            return MinecraftClient.getInstance().getSession().getUsername();
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public String gameVersion() {
        return FabricLoader.getInstance().getModContainer("minecraft")
            .map(c -> c.getMetadata().getVersion().getFriendlyString())
            .orElse(TARGET_VERSION);
    }
}
