package dev.blossom.misc;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.GuiLog;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.util.Humanize;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;

/**
 * The Misc tab modules: Key Pearl, PearlCatch, Auto Respawn. Each logic class keeps its own Settings (or none); this class
 * owns the Blossom {@link Module} (GUI, config) and copies the setting values into the logic once per tick before it runs.
 * Activate Key is polled from GLFW and turned into press/release events for the logic. Client thread only.
 */
public final class MiscModules {
    private static final class Entry {
        final MiscModule logic;
        final KeySetting key;      // null when the module has no Activate Key
        final Runnable sync;
        boolean keyWasDown;

        Entry(MiscModule logic, KeySetting key, Runnable sync) {
            this.logic = logic;
            this.key = key;
            this.sync = sync;
        }

        void tick(long nowMs) {
            sync.run();
            if (key != null) {
                boolean down = key.bound() && RawInput.keyDown(key.key());
                if (down != keyWasDown) {
                    keyWasDown = down;
                    logic.onKey(key.key(), down);
                }
            }
            logic.onTick(nowMs);
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static boolean registered;
    private static boolean faultLogged;

    private MiscModules() {}

    /** Adds the modules to the Misc tab; their saved state is applied by the GUI. Idempotent. */
    public static synchronized void register(GuiContext ctx) {
        if (registered) return;
        registered = true;
        GameAdapter game = new MinecraftGameAdapter();
        Notifier notifier = new HudNotifier();
        ctx.registerModule(keyPearl(game, notifier));
        ctx.registerModule(pearlCatch(game, notifier));
        ctx.registerModule(autoRespawn(game, notifier));
    }

    public static void tick(MinecraftClient client) {
        long now = nowMs();
        try {
            for (Entry e : ENTRIES) e.tick(now);
        } catch (RuntimeException ex) {
            fault(ex);
        }
    }

    /** Once per rendered frame (PearlCatch moves the camera here). */
    public static void frame() {
        long now = nowMs();
        try {
            for (Entry e : ENTRIES) e.logic.onFrame(now);
        } catch (RuntimeException ex) {
            fault(ex);
        }
    }

    private static long nowMs() { return System.nanoTime() / 1_000_000L; }

    private static void fault(RuntimeException e) {
        if (!faultLogged) {
            faultLogged = true;
            GuiLog.warn("Misc module tick failed (logged once; the modules keep running): " + e);
        }
    }

    // ---------------------------------------------------------------- modules

    private static Module keyPearl(GameAdapter game, Notifier notifier) {
        KeyPearlModule logic = new KeyPearlModule(game, notifier);
        KeySetting key = activateKey();
        NumberSetting pearl = slotOrAuto("pearl_slot", "Pearl Slot (0 = auto)");
        NumberSetting hand = slotOrAuto("hand_slot", "Hand Slot (0 = stay)");
        NumberSetting delay = new NumberSetting("delay_ms", "Delay (ms)", 50, 0, 1000, 1);
        NumberSetting humanize = new NumberSetting("humanize_delay", "Humanize Delay (ms)", 0, 0, Humanize.MAX_JITTER_MS, 1);
        BooleanSetting back = new BooleanSetting("return_to_previous", "Return To Previous", true);
        Module m = new Module("key_pearl", "Key Pearl",
            "On the Activate Key: selects the pearl, throws it, then switches back to the previous slot (or the Hand Slot).",
            ModuleCategory.MISC, List.<Setting<?>>of(key, pearl, hand, delay, humanize, back), logic::setEnabled);
        KeyPearlModule.Settings s = logic.settings;
        ENTRIES.add(new Entry(logic, key, () -> {
            s.activateKey = key.key();
            s.pearlKey = pearl.get().intValue();
            s.handSlot = hand.get().intValue();
            s.delayMs = delay.get().intValue();
            s.humanizeMs = humanize.get().intValue();
            s.returnToPrevious = back.value();
        }));
        return m;
    }

    private static Module pearlCatch(GameAdapter game, Notifier notifier) {
        PearlCatchModule logic = new PearlCatchModule(game, notifier);
        KeySetting key = activateKey();
        NumberSetting pearl = slotOrAuto("pearl_slot", "Pearl Slot (0 = auto)");
        NumberSetting wind = slotOrAuto("wind_charge_slot", "Wind Charge Slot (0 = auto)");
        NumberSetting delay = new NumberSetting("delay_ms", "Delay (ms)", 50, 0, 1000, 1);
        NumberSetting flick = new NumberSetting("flick_delay_ms", "Flick Duration (ms, minimum)", 120, 0, 1000, 1);
        NumberSetting flickSpeed = new NumberSetting("flick_speed", "Flick Max Speed (deg/s)", 600, 60, 3600, 10);
        BooleanSetting back = new BooleanSetting("return_to_previous", "Return Slot And View", true);
        Module m = new Module("pearl_catch", "PearlCatch",
            "On the Activate Key: throws a pearl, switches to a wind charge, flicks the camera so the charge meets the pearl in flight, fires, then returns.",
            ModuleCategory.MISC, List.<Setting<?>>of(key, pearl, wind, delay, flick, flickSpeed, back), logic::setEnabled);
        PearlCatchModule.Settings s = logic.settings;
        ENTRIES.add(new Entry(logic, key, () -> {
            s.activateKey = key.key();
            s.pearlSlot = pearl.get().intValue();
            s.windChargeSlot = wind.get().intValue();
            s.delayMs = delay.get().intValue();
            s.flickDelayMs = flick.get().intValue();
            s.flickSpeedDegPerSec = flickSpeed.get().intValue();
            s.returnToPrevious = back.value();
        }));
        return m;
    }

    private static Module autoRespawn(GameAdapter game, Notifier notifier) {
        AutoRespawnModule logic = new AutoRespawnModule(game, notifier);
        Module m = new Module("auto_respawn", "Auto Respawn", "Sends the respawn request as soon as you die (retries every second).",
            ModuleCategory.MISC, List.of(), logic::setEnabled);
        ENTRIES.add(new Entry(logic, null, () -> { }));
        return m;
    }

    /** Unset by default: no key is invented for the user. KeySetting.NONE (-1) is the same "unset" value the logic uses. */
    private static KeySetting activateKey() { return new KeySetting("activate_key", "Activate Key", KeySetting.NONE); }

    private static NumberSetting slotOrAuto(String id, String label) { return new NumberSetting(id, label, 0, 0, 9, 1); }
}
