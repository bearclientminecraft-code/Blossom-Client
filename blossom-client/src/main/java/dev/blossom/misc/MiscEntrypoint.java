package dev.blossom.misc;

import dev.blossom.client.gui.BlossomClientGui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;

/**
 * Misc tab: Key Pearl, PearlCatch, Auto Respawn. Declared after the GUI entry point; if the GUI is not ready yet the modules
 * are registered once the client has started. Logic runs at the end of every client tick; PearlCatch's camera flick runs
 * once per rendered frame from the end of the main world pass (the same event {@code WorldHook} uses), so the new angles
 * reach the camera on the next frame.
 */
public final class MiscEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (BlossomClientGui.initialized()) MiscModules.register(BlossomClientGui.context());
        else ClientLifecycleEvents.CLIENT_STARTED.register(client -> MiscModules.register(BlossomClientGui.context()));

        ClientTickEvents.END_CLIENT_TICK.register(MiscModules::tick);
        WorldRenderEvents.END_MAIN.register(ctx -> MiscModules.frame());
    }
}
