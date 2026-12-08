package dev.blossom.client.gui;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import dev.blossom.client.gui.screen.ClientChat;
import dev.blossom.client.gui.screen.RawInput;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Client entrypoint of the GUI. The menu opens with the configurable menu key (default Right Shift; polled every
 * client tick, so a new key works at once) and with /blossom. The chat command {@code .uid <number>} sets the UID
 * shown in the player card ({@link UidCommand}); it is intercepted before the message is sent. Pending module state is
 * flushed on shutdown.
 */
public final class BlossomGuiEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlossomClientGui.init(FabricLoader.getInstance().getConfigDir());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            GuiContext ctx = BlossomClientGui.context();
            boolean down = RawInput.keyDown(ctx.menuKey());
            boolean canOpen = client.currentScreen == null && client.world != null;
            if (ctx.menuKeyEdge().update(down, canOpen)) BlossomClientGui.open();
            ctx.tickAutosave();
        });
        // UNVERIFIED against fabric-api 0.141.1+1.21.11: ClientSendMessageEvents.ALLOW_CHAT (fabric-message-api-v1); false cancels the message.
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            UidCommand.Result r = UidCommand.handle(message, BlossomClientGui.context());
            if (r.handled()) ClientChat.info(r.message());
            return !r.handled();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> BlossomClientGui.context().flush());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("blossom").executes(ctx -> {
                BlossomClientGui.open();
                return 1;
            })));
    }
}
