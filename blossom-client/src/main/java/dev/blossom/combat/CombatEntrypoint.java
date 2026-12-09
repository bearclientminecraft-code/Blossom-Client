package dev.blossom.combat;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.combat.rotation.RotationManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Combat tab: Spear Swap, Auto Mace, Auto Stun Slam; Auto Mace and Auto Stun Slam attack by themselves while armed (see {@link CombatController}). Declared after the GUI entry point; if the
 * GUI is not ready yet the modules are registered once the client has started.
 * {@code /blossomcombat hooks} shows whether the rotation mixin fired.
 */
public final class CombatEntrypoint implements ClientModInitializer {
    private static CombatController active;

    /** True when Auto Mace / Auto Stun Slam / Spear Swap own the current tick (valid after START_CLIENT_TICK's preTick). Client thread only. */
    public static boolean combatBusy() {
        CombatController c = active;
        return c != null && c.busy();
    }

    @Override public void onInitializeClient() {
        CombatController combat = new CombatController();
        active = combat;
        if (BlossomClientGui.initialized()) combat.register(BlossomClientGui.context());
        else ClientLifecycleEvents.CLIENT_STARTED.register(client -> combat.register(BlossomClientGui.context()));

        ClickHook.set(combat::onAttackClick);
        ClientTickEvents.START_CLIENT_TICK.register(combat::preTick);
        ClientTickEvents.END_CLIENT_TICK.register(combat::postTick);
        HudElementRegistry.addLast(Identifier.of("blossom_render", "combat_fov"), (draw, counter) -> combat.drawFov(draw));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("blossomcombat")
                .then(ClientCommandManager.literal("hooks").executes(ctx -> {
                    boolean fired = RotationManager.INSTANCE.hookFired();
                    ctx.getSource().sendFeedback(Text.literal((fired ? "§a[OK] " : "§c[--] ") + "§r"
                        + "GrimAC Snap: ClientPlayerEntity.sendMovementPackets hook"));
                    ctx.getSource().sendFeedback(Text.literal((ClickHook.fired() ? "§a[OK] " : "§c[--] ") + "§r"
                        + "Click hook: MinecraftClient.doAttack (swallows your click in the tick of an automatic attack)"));
                    ctx.getSource().sendFeedback(Text.literal((RotationManager.INSTANCE.renderHookFired() ? "§a[OK] " : "§c[--] ") + "§r"
                        + "Snap in third person: LivingEntityRenderer.updateRenderState hook (your own model, runs while you are rendered)"));
                    ctx.getSource().sendFeedback(Text.literal("§7Attacks dropped because the rotation was not applied: "
                        + combat.silentSkips()));
                    ctx.getSource().sendFeedback(Text.literal("§7[--] = the hook has not run yet (join a world and wait one tick; for the click hook, left click once) "
                        + "or the mixin target did not match in this build (see the log)."));
                    return 1;
                }))));
    }
}
