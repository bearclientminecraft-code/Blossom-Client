package dev.blossom.visuals.hud;

import dev.blossom.client.gui.module.Module;
import dev.blossom.visuals.Visuals;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Raises a notification when a watched module is switched on or off. It compares {@code Module.enabled()} once per tick, so it
 * does not depend on how the switch happened (GUI click, bind, config load). The first observation after joining a world only
 * records the state, so nothing is announced at startup. Client thread only.
 *
 * Covers the Visuals modules. Other client modules: call {@link #watch} with the Module instance, or call
 * {@link HudNotifications#moduleToggled} from the toggle path of Module itself (that class is not in the archive).
 */
public final class HudModuleToggles {
    private record Watched(String name, Module module) {}

    private static final List<Watched> WATCHED = new ArrayList<>();
    private static final Map<Module, Boolean> LAST = new IdentityHashMap<>();
    private static boolean defaultsAdded;

    private HudModuleToggles() {}

    /** Adds a module to the watch list (idempotent per instance). */
    public static synchronized void watch(String displayName, Module module) {
        if (displayName == null || displayName.isEmpty() || module == null) return;
        for (Watched w : WATCHED) if (w.module() == module) return;
        WATCHED.add(new Watched(displayName, module));
    }

    static void reset() { LAST.clear(); }

    private static void addDefaults() {
        defaultsAdded = true;
        // Names come from the Visuals entry point description; the Module constructors of the first five are not in the archive.
        watch("Ambience", Visuals.ambience().module);
        watch("Block Overlay", Visuals.blockOverlay().module);
        watch("Custom Fog", Visuals.fog().module);
        watch("Animations", Visuals.animations().module);
        watch("Custom Hand", Visuals.hand().module);
        watch("Target Esp", Visuals.targetEsp().module);
        watch("HUD", Visuals.hud().module);
    }

    static synchronized void tick() {
        if (!defaultsAdded) addDefaults();
        boolean announce = Visuals.hud().active(); // false right after the HUD itself was switched off: nothing could draw it
        for (Watched w : WATCHED) {
            boolean now = w.module().enabled();
            Boolean before = LAST.put(w.module(), now);
            if (before != null && before != now && announce) HudNotifications.moduleToggled(w.name(), now);
        }
    }
}
