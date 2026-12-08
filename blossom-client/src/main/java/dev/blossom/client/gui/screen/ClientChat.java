package dev.blossom.client.gui.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;

/**
 * Prints a local (never sent to the server) line into the player's chat.
 * UNVERIFIED against the 1.21.11 jar: {@code MinecraftClient.player} (ClientPlayerEntity) and
 * {@code ClientPlayerEntity.sendMessage(Text, boolean overlay)}. This is the only class that touches them.
 */
public final class ClientChat {
    private ClientChat() {}

    public static void info(String text) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) p.sendMessage(Text.literal(text), false);
    }
}
