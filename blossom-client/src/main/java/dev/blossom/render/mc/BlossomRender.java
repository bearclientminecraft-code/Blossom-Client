package dev.blossom.render.mc;

import dev.blossom.render.mc.gui.RenderTestScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.MinecraftClient;

public final class BlossomRender implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        RenderCore.init();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> RenderCore.shutdown());
        WorldHook.register();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("blossomrender")
                .then(ClientCommandManager.literal("test").executes(ctx -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.send(() -> mc.setScreen(new RenderTestScreen()));
                    return 1;
                }))));
    }
}
