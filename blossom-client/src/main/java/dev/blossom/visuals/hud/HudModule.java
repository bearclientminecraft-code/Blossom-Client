package dev.blossom.visuals.hud;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.Setting;

import java.util.List;

/**
 * HUD module of the Visuals tab. Per-element settings (on/off, size, position) live in the chat editor, because the archive
 * only exposes ModeSetting; the module has no settings: panel colors always follow the client themes.
 */
public final class HudModule {
    public final Module module = new Module("hud", "HUD", "visuals.hud.desc", ModuleCategory.VISUAL,
        List.<Setting<?>>of(), on -> {});

    public boolean active() { return module.enabled(); }
}
