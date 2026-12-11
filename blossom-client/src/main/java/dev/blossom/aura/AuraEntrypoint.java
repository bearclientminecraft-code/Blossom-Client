package dev.blossom.aura;

import dev.blossom.client.gui.BlossomClientGui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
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
    private static AuraModule instance;

    /** The Aura module, or null before the client has started (never registered twice). */
    public static AuraModule aura() { return instance; }

    @Override
    public void onInitializeClient() {
        AuraModule aura = new AuraModule();
        instance = aura;
        if (BlossomClientGui.initialized()) register(aura);
        else ClientLifecycleEvents.CLIENT_STARTED.register(client -> register(aura));

        ClientTickEvents.START_CLIENT_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, PHASE);
        ClientTickEvents.START_CLIENT_TICK.register(PHASE, aura::preTick);
        ClientTickEvents.END_CLIENT_TICK.addPhaseOrdering(PHASE, Event.DEFAULT_PHASE);
        ClientTickEvents.END_CLIENT_TICK.register(PHASE, aura::postTick);

        // FOV circle + Target ESP HUD pass (was: az.m_super(gV) on the HUD render event).
        // The Target Esp module owns the circle while it is active (module on, mode != none, Show FOV on);
        // otherwise the Aura draws its own (renderColor) when enabled with Show FOV on.
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            // idempotent: the HUD can render before the menu ever initialized the render core
            dev.blossom.render.mc.RenderCore core = dev.blossom.render.mc.RenderCore.init();
            dev.blossom.render.mc.Render2D r = core.render2d();
            r.begin(ctx);
            try {
                dev.blossom.visuals.module.TargetEspModule esp = dev.blossom.visuals.Visuals.targetEsp();
                if (esp.fovCircleWanted()) {
                    esp.renderHud(r, esp.fovColor());
                } else if (aura.fovCircleVisible()) {
                    esp.renderHud(r, aura.renderColor());
                }
            } finally {
                r.end();
            }
        });
    }

    private static synchronized void register(AuraModule aura) {
        if (registered) return;
        registered = true;
        BlossomClientGui.context().registerModule(aura.module);
    }
}
