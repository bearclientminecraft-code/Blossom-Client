package dev.blossom.aura;

import dev.blossom.client.gui.BlossomClientGui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.util.Identifier;

/**
 * Registers Aura in the Combat tab and hooks its two tick halves. The order does not depend on the entry point order in
 * fabric.mod.json: a Fabric event phase puts Aura's START_CLIENT_TICK listener after every default-phase listener
 * ({@code CombatController.preTick} calls {@code RotationManager.clear()} first) and its END_CLIENT_TICK listener before
 * every default-phase listener ({@code CombatController.postTick} clears the rotation plan that Aura still needs to read).
 * UNVERIFIED against the 1.21.11 Fabric API jar: {@code Event.addPhaseOrdering}, {@code Event.register(Identifier, T)},
 * {@code Event.DEFAULT_PHASE}.
 */
public final class AuraEntrypoint implements ClientModInitializer {
    private static final Identifier PHASE = Identifier.of("blossom_render", "aura");
    private static boolean registered;

    @Override
    public void onInitializeClient() {
        AuraModule aura = new AuraModule();
        if (BlossomClientGui.initialized()) register(aura);
        else ClientLifecycleEvents.CLIENT_STARTED.register(client -> register(aura));

        ClientTickEvents.START_CLIENT_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, PHASE);
        ClientTickEvents.START_CLIENT_TICK.register(PHASE, aura::preTick);
        ClientTickEvents.END_CLIENT_TICK.addPhaseOrdering(PHASE, Event.DEFAULT_PHASE);
        ClientTickEvents.END_CLIENT_TICK.register(PHASE, aura::postTick);
    }

    private static synchronized void register(AuraModule aura) {
        if (registered) return;
        registered = true;
        BlossomClientGui.context().registerModule(aura.module);
    }
}
