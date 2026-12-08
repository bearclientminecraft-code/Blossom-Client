package dev.blossom.combat;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.combat.mixin.MinecraftAttackInvoker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import java.util.List;

import static dev.blossom.combat.CombatSettings.*;

/**
 * Spear Swap: select Item Slot, left click (the vanilla attack/click path), then select Spear Slot, either at once
 * (No Spear Delay) or after Delay. Click mode runs once per key press, Hold repeats while the key is down and the
 * attack cooldown is full. No rotation is involved.
 */
final class SpearSwap {
    private record Pending(ClientPlayerEntity player, int to, int expected, long at) {}

    private final ModeSetting key = CombatSettings.key("G");
    private final NumberSetting itemSlot = slot("item_slot", "Item Slot", 1);
    private final NumberSetting spearSlot = slot("spear_slot", "Spear Slot", 3);
    private final ModeSetting mode = mode("mode", "Mode", "click", opt("click", "Click"), opt("hold", "Hold"));
    private final NumberSetting delay = number("delay", "Delay (ms)", 50, 0, 150);
    private final BooleanSetting noSpearDelay = flag("no_spear_delay", "No Spear Delay", false);
    final Module module = new Module("spear_swap", "Spear Swap",
        "Left click from Item Slot, then swap to Spear Slot.", ModuleCategory.COMBAT,
        List.of(key, itemSlot, spearSlot, mode, delay, noSpearDelay), null);

    private Pending pending;
    private boolean wasDown;
    private boolean trigger;

    /** START of tick: edge detection of the key. */
    void sample(ClientPlayerEntity player) {
        boolean down = pressed(key);
        boolean edge = down && !wasDown;
        wasDown = down;
        trigger = module.enabled() && (edge || (down && "hold".equals(mode.get()) && player.getAttackCooldownProgress(0) >= 1f));
    }

    /** True while Spear Swap owns this tick (a swap is pending or a press is waiting), so attacks must not start. */
    boolean busy() { return pending != null || trigger; }

    void cancel() {
        pending = null;
        trigger = false;
        wasDown = false;
    }

    /** END of tick. Returns true if Spear Swap used this tick. */
    boolean handle(MinecraftClient client, ClientPlayerEntity player, long now) {
        boolean pressedNow = trigger;
        trigger = false;
        if (pending != null) {
            Pending p = pending;
            if (!module.enabled() || p.player() != player || selected(player) != p.expected()) pending = null;
            else if (now >= p.at()) {
                select(player, p.to());
                pending = null;
            }
            return true;
        }
        if (!pressedNow) return false;
        int from = index(itemSlot), to = index(spearSlot);
        if (from == to) return false;
        select(player, from);
        ClickHook.internal(() -> ((MinecraftAttackInvoker) (Object) client).blossom$attack());
        if (noSpearDelay.get() || delay.get() == 0) select(player, to);
        else pending = new Pending(player, to, from, after(now, delay));
        return true;
    }
}
