package dev.blossom.visuals.hud;

import dev.blossom.visuals.hud.core.Smooth;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Notification queue. Any module can call {@link #push}; module switches go through {@link #moduleToggled}. Client thread only. */
public final class HudNotifications {
    public static final class Note {
        public final String text;
        public final ItemStack icon; // may be null
        public long bornMs;
        public final float lifeSec;
        public final Smooth appear = new Smooth();
        public boolean dying;
        /** Replace-in-place key (module name) or null; a state word (ON/OFF) drawn after the text, or null. */
        public String key, tag;
        public boolean tagOn;

        Note(String text, ItemStack icon, long bornMs, float lifeSec) {
            this.text = text; this.icon = icon; this.bornMs = bornMs; this.lifeSec = lifeSec;
        }
    }

    private static final int MAX = 5;
    private static final List<Note> NOTES = new ArrayList<>();

    /** Live list, owned by the notifications element (it animates and removes entries). */
    public static List<Note> notes() { return NOTES; }

    /** A detached note for the editor preview; never added to the queue. */
    public static Note preview(String text, ItemStack icon) {
        Note n = new Note(text, icon, 0L, Float.MAX_VALUE);
        n.appear.snap(1f);
        return n;
    }

    private HudNotifications() {}

    private static long nowMs() { return System.nanoTime() / 1_000_000L; }

    public static void push(String text, ItemStack icon) {
        if (text == null || text.isEmpty()) return;
        long now = nowMs();
        for (Note n : NOTES) if (!n.dying && n.key == null && n.text.equals(text) && now - n.bornMs < 600) return; // duplicate burst
        NOTES.add(new Note(text, icon == null || icon.isEmpty() ? null : icon.copy(), now, 4.5f));
        while (NOTES.size() > MAX) NOTES.remove(0);
    }

    /**
     * "Module: ON/OFF". A live pill of the same module is updated in place (fast on/off clicking does not stack five pills).
     * Call from the module's toggle path; {@link HudModuleToggles} does it for the watched modules.
     */
    public static void moduleToggled(String moduleName, boolean on) {
        if (moduleName == null || moduleName.isEmpty()) return;
        long now = nowMs();
        String tag = on ? HudText.tr("ВКЛ", "ON") : HudText.tr("ВЫКЛ", "OFF");
        for (Note n : NOTES) {
            if (!n.dying && moduleName.equals(n.key)) { n.tag = tag; n.tagOn = on; n.bornMs = now; return; }
        }
        Note n = new Note(moduleName, null, now, 3f);
        n.key = moduleName; n.tag = tag; n.tagOn = on;
        NOTES.add(n);
        while (NOTES.size() > MAX) NOTES.remove(0);
    }

    public static void clear() { NOTES.clear(); }
}
