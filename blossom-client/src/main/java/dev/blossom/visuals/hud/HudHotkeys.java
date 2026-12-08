package dev.blossom.visuals.hud;

import java.util.List;
import java.util.function.Supplier;

/**
 * Data source of the Hot-keys panel.
 * UNKNOWN: the archive has no Module bind API and no way to list registered modules (only {@code GuiContext.registerModule}
 * is visible). Set {@link #SOURCE} to return one Entry per module that has a bind, e.g. name = module display name,
 * key = InputUtil.fromKeyCode(bind, 0).getLocalizedText().getString(). Until then the panel is empty in game and shows a
 * sample only while the HUD editor (chat) is open.
 */
public final class HudHotkeys {
    public record Entry(String name, String key) {}

    public static volatile Supplier<List<Entry>> SOURCE = List::of;

    private HudHotkeys() {}
}
