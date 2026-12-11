package dev.blossom.combat;

import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.util.Humanize;
import net.minecraft.client.network.ClientPlayerEntity;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Setting factories and small helpers shared by the combat modules.
 * Option ids must match [A-Za-z0-9_-]+ (Setting.ID_PATTERN): an id with a space throws when the module is built, which
 * is what made the previous combat modules disappear. Labels are free text.
 */
final class CombatSettings {
    private CombatSettings() {}

    static ModeSetting.Option opt(String id, String label) { return new ModeSetting.Option(id, label); }

    static ModeSetting mode(String id, String label, String initialId, ModeSetting.Option... options) {
        return new ModeSetting(id, label, new ArrayList<>(List.of(options)), initialId);
    }

    static BooleanSetting flag(String id, String label, boolean value) { return new BooleanSetting(id, label, value); }

    static NumberSetting number(String id, String label, int value, int min, int max) {
        return new NumberSetting(id, label, value, min, max, 1);
    }

    static NumberSetting slot(String id, String label, int value) { return number(id, label, value, 1, 9); }

    /**
     * Activate Key: any keyboard key, rebound in the menu (click the row, click the key, press a key). The id stays
     * {@code activate_key}; configs saved when this was a letter list still load (KeySetting accepts the letter).
     * @param initialLetter default key, one letter A-Z
     */
    static KeySetting key(String initialLetter) {
        if (initialLetter == null || initialLetter.length() != 1 || initialLetter.charAt(0) < 'A' || initialLetter.charAt(0) > 'Z') {
            throw new IllegalArgumentException("default Activate Key must be one letter A-Z: " + initialLetter);
        }
        return new KeySetting("activate_key", "Activate Key", GLFW.GLFW_KEY_A + initialLetter.charAt(0) - 'A');
    }

    /** Polled straight from GLFW; an unbound key is never down. */
    static boolean pressed(KeySetting key) { return key.bound() && RawInput.keyDown(key.key()); }

    static int index(NumberSetting slot) { return slot.get().intValue() - 1; }

    static long after(long nowNanos, NumberSetting millis) { return nowNanos + millis.get().longValue() * 1_000_000L; }

    /** Humanize Delay: jitter of plus or minus this many ms (0 = off) applied to the module's delays. */
    static NumberSetting humanize() { return number("humanize_delay", "Humanize Delay (ms)", 0, 0, Humanize.MAX_JITTER_MS); }

    /** Like {@link #after} but with a random jitter of plus or minus {@code humanizeMs} on the delay, never below 0 ms. */
    static long afterHumanized(long nowNanos, NumberSetting millis, NumberSetting humanizeMs) {
        return nowNanos + Humanize.delayMs(millis.get().longValue(), humanizeMs.get().intValue(), ThreadLocalRandom.current()) * 1_000_000L;
    }

    static int selected(ClientPlayerEntity p) { return p.getInventory().getSelectedSlot(); }

    static void select(ClientPlayerEntity p, int slot) { p.getInventory().setSelectedSlot(slot); }

    /** Puts the hotbar back only if nobody (the player) changed it since the module selected {@code expected}. */
    static void restore(ClientPlayerEntity p, int expected, int slot) { if (selected(p) == expected) select(p, slot); }
}
