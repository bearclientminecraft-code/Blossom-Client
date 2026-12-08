package dev.blossom.visuals.hud;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.Setting;

import java.util.List;

/**
 * HUD module of the Visuals tab. Per-element settings (on/off, size, position) live in the chat editor, because the archive
 * only exposes ModeSetting; the module itself has one setting, the panel style.
 */
public final class HudModule {
    public static final String STYLE_SYNC = "sync", STYLE_DARK = "dark", STYLE_LIGHT = "light", STYLE_GLASS = "glass";

    public final ModeSetting style = new ModeSetting("style", "visuals.hud.style", List.of(
        new ModeSetting.Option(STYLE_SYNC, "visuals.hud.style.sync"),
        new ModeSetting.Option(STYLE_DARK, "visuals.hud.style.dark"),
        new ModeSetting.Option(STYLE_LIGHT, "visuals.hud.style.light"),
        new ModeSetting.Option(STYLE_GLASS, "visuals.hud.style.glass")), STYLE_SYNC);

    public final Module module = new Module("hud", "HUD", "visuals.hud.desc", ModuleCategory.VISUAL,
        List.<Setting<?>>of(style), on -> {});

    public boolean active() { return module.enabled(); }
}
