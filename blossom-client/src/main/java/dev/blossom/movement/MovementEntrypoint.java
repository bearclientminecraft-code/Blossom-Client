package dev.blossom.movement;

import dev.blossom.client.gui.BlossomClientGui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Registers the Movement tab modules (Speed). Same pattern as the Misc entry point: if the GUI is not ready yet, the
 * module is registered once the client has started. Logic runs at the start of every client tick, before the player's tick.
 */
public final class MovementEntrypoint implements ClientModInitializer {
    private static boolean registered;

    @Override
    public void onInitializeClient() {
        SpeedModule speed = new SpeedModule();
        if (BlossomClientGui.initialized()) register(speed);
        else ClientLifecycleEvents.CLIENT_STARTED.register(client -> register(speed));
        ClientTickEvents.START_CLIENT_TICK.register(speed::preTick);
    }

    private static synchronized void register(SpeedModule speed) {
        if (registered) return;
        registered = true;
        BlossomClientGui.context().registerModule(speed.module);
    }
}
