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
 * Spear Swap: attacks with the spear, swaps to Item Slot, swaps back to Spear Slot and attacks again, so the spear is
 * used between the swaps instead of the slots only being switched. One cycle is: select Spear Slot, left click (the
 * vanilla attack path, so a lunge / jab is whatever the game does for that click), select Item Slot, wait Delay,
 * select Spear Slot, left click, and so on.
 *
 * <p>Click mode performs {@code Lunges} attacks per key press; Hold repeats for as long as the key is down. The cycle
 * always ends on the Spear Slot. The slot swap away is a full tick long at least (the server learns the slot from the
 * vanilla slot sync at the start of the next tick), so Delay and No Spear Delay only add waiting on top of one tick.
 * No rotation is involved.
 */
final class SpearSwap {
    private enum Phase { IDLE, AWAY }

    private final ModeSetting key = CombatSettings.key("G");
    private final NumberSetting itemSlot = slot("item_slot", "Item Slot", 1);
    private final NumberSetting spearSlot = slot("spear_slot", "Spear Slot", 3);
    private final ModeSetting mode = mode("mode", "Mode", "click", opt("click", "Click"), opt("hold", "Hold"));
    private final NumberSetting lunges = number("lunges", "Lunges (Click)", 3, 1, 12);
    private final NumberSetting delay = number("delay", "Delay (ms)", 50, 0, 150);
    private final BooleanSetting noSpearDelay = flag("no_spear_delay", "No Spear Delay", false);
    private final BooleanSetting waitCooldown = flag("wait_cooldown", "Wait Cooldown", false);
    final Module module = new Module("spear_swap", "Spear Swap",
        "Hits with the spear between slot swaps, again and again.", ModuleCategory.COMBAT,
        List.of(key, itemSlot, spearSlot, mode, lunges, delay, noSpearDelay, waitCooldown), null);

    private Phase phase = Phase.IDLE;
    private int remaining;
    private long nextAt;
    private boolean wasDown;
    private boolean down;
    private boolean trigger;

    /** START of tick: edge detection of the key. */
    void sample(ClientPlayerEntity player) {
        down = pressed(key);
        boolean edge = down && !wasDown;
        wasDown = down;
        boolean slotsValid = index(spearSlot) != index(itemSlot);
        trigger = module.enabled() && slotsValid && phase == Phase.IDLE
            && (edge || (down && "hold".equals(mode.get())));
    }

    /** True while Spear Swap owns the hotbar (a cycle is running or a press is waiting), so attacks must not start. */
    boolean busy() { return phase != Phase.IDLE || trigger; }

    void cancel() {
        phase = Phase.IDLE;
        remaining = 0;
        trigger = false;
        wasDown = false;
        down = false;
    }

    /** END of tick (after the movement packet). Returns true if Spear Swap used this tick. */
    boolean handle(MinecraftClient client, ClientPlayerEntity player, long now) {
        boolean pressedNow = trigger;
        trigger = false;
        int spear = index(spearSlot), item = index(itemSlot);
        if (!module.enabled() || spear == item) {
            boolean was = phase != Phase.IDLE;
            cancel();
            return was;
        }
        if (phase == Phase.AWAY) {
            boolean hold = "hold".equals(mode.get());
            // The player changed the slot meanwhile, or released the key in Hold: end the cycle on the spear.
            if (selected(player) != item) {
                cancel();
                return true;
            }
            if (hold && !down) {
                select(player, spear);
                phase = Phase.IDLE;
                return true;
            }
            if (now < nextAt) return true;
            if (waitCooldown.get() && player.getAttackCooldownProgress(0) < 1f) return true;
            lunge(client, player, spear, item, hold, now);
            return true;
        }
        if (!pressedNow) return false;
        remaining = "hold".equals(mode.get()) ? Integer.MAX_VALUE : lunges.get().intValue();
        if (waitCooldown.get() && player.getAttackCooldownProgress(0) < 1f) {
            // Not ready yet: start as soon as the cooldown is full, as a cycle that is already "away" from the spear.
            phase = Phase.AWAY;
            nextAt = now;
            select(player, item);
            return true;
        }
        lunge(client, player, spear, item, "hold".equals(mode.get()), now);
        return true;
    }

    /** One attack with the spear, then (if more are due) the swap away to Item Slot. */
    private void lunge(MinecraftClient client, ClientPlayerEntity player, int spear, int item, boolean hold, long now) {
        select(player, spear);
        ClickHook.internal(() -> ((MinecraftAttackInvoker) (Object) client).blossom$attack());
        if (remaining != Integer.MAX_VALUE) remaining--;
        if (remaining <= 0 || (hold && !down)) {
            phase = Phase.IDLE;   // stays on the spear
            return;
        }
        select(player, item);
        phase = Phase.AWAY;
        nextAt = noSpearDelay.get() ? now : after(now, delay);
    }
}
