package dev.blossom.combat;

import net.minecraft.client.MinecraftClient;

/**
 * Bridge between the {@code MinecraftClient.doAttack} mixin and the combat controller. {@code doAttack} runs once per
 * physical left click (vanilla calls it from the attack key's press counter), so the combat modules can only act when
 * the player clicks: the handler decides whether to take that click over (return true, the vanilla attack is
 * cancelled) or leave it alone. Client thread only.
 */
public final class ClickHook {
    public interface Handler { boolean onAttackClick(MinecraftClient client); }

    private static Handler handler;
    private static boolean fired;
    private static int internal;

    private ClickHook() {}

    static void set(Handler h) { handler = h; }

    /** False means the mixin target did not match in this build: the combat modules then never take over a click. */
    public static boolean fired() { return fired; }

    /** Called by the mixin at the head of doAttack. True = the click was taken over, cancel the vanilla attack. */
    public static boolean intercept(MinecraftClient client) {
        fired = true;
        if (internal > 0 || handler == null) return false;
        internal++;
        try {
            return handler.onAttackClick(client);
        } finally {
            internal--;
        }
    }

    /** Runs a click that the client itself issues (Spear Swap) so that it is not offered to the handler again. */
    static boolean internal(java.util.function.BooleanSupplier click) {
        internal++;
        try {
            return click.getAsBoolean();
        } finally {
            internal--;
        }
    }
}
