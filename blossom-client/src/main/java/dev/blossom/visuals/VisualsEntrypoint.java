package dev.blossom.visuals;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.render.mc.WorldPasses;
import dev.blossom.visuals.hand.HandEditor;
import dev.blossom.visuals.hud.HudManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.text.Text;

import java.util.Map;

/**
 * Entry point of the Visuals tab: Ambience, Block Overlay, Custom Fog, Animations, Custom Hand, Target Esp. Declared after the GUI
 * entry point in fabric.mod.json; if the GUI is not ready yet the modules are registered once the client has started.
 * {@code /blossomvisuals hooks} lists which game hooks have fired (see {@link HookStatus}).
 */
public final class VisualsEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (BlossomClientGui.initialized()) Visuals.register(BlossomClientGui.context());
        else ClientLifecycleEvents.CLIENT_STARTED.register(client -> Visuals.register(BlossomClientGui.context()));

        WorldPasses.add(Visuals.ambience()::renderSky);        // sky first, at the far plane
        WorldPasses.add(Visuals.blockOverlay()::render);
        WorldPasses.add(Visuals.targetEsp()::render);
        ClientTickEvents.END_CLIENT_TICK.register(client -> Visuals.animations().tick(client));
        HandEditor.register();
        HudManager.register();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("blossomvisuals")
                .then(ClientCommandManager.literal("hooks").executes(ctx -> {
                    ctx.getSource().sendFeedback(Text.literal("Blossom Visuals hooks (fired since start):"));
                    for (Map.Entry<String, String> e : HookStatus.all().entrySet()) {
                        boolean ok = HookStatus.fired(e.getKey());
                        ctx.getSource().sendFeedback(Text.literal((ok ? "\u00a7a[OK] " : "\u00a7c[--] ") + "\u00a7r" + e.getValue()));
                    }
                    ctx.getSource().sendFeedback(Text.literal("\u00a77[--] = not fired yet: the module/setting may be off, or the hook did not apply (see the log)."));
                    return 1;
                }))));
    }
}
