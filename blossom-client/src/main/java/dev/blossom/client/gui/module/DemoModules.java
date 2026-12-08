package dev.blossom.client.gui.module;

import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;

import dev.blossom.client.gui.api.ModuleDescriptor;

import java.util.List;
import java.util.function.Consumer;

/**
 * GUI demo entries ONLY. They carry no game logic: they exist so the menu can be checked in game before the
 * client's real modules are registered. Registered only in a development environment or with
 * -Dblossom.gui.demo=true (and never with -Dblossom.gui.demo=false). Registration order is deliberately not
 * alphabetical to exercise the A-Z sorting.
 */
public final class DemoModules {
    private DemoModules() {}

    /** @param sink where each demo module goes, e.g. {@code GuiContext::registerModule} or {@code ModuleRegistry::register} */
    public static void register(Consumer<ModuleDescriptor> sink) {
        sink.accept(demo("demo_slider", "Slider Demo", ModuleCategory.COMBAT, List.of(
            new NumberSetting("range", "demo.setting.range", 3.0, 1.0, 6.0, 0.01),
            new NumberSetting("speed", "demo.setting.speed", 50, 0, 100, 1))));
        sink.accept(demo("demo_plain", "Plain Demo", ModuleCategory.COMBAT, List.of()));
        sink.accept(demo("demo_bool", "Bool Demo", ModuleCategory.COMBAT, List.of(
            new BooleanSetting("only_players", "demo.setting.only_players", true))));
        sink.accept(demo("demo_mode", "Mode Demo", ModuleCategory.MOVEMENT, List.of(
            modeSetting())));
        sink.accept(demo("demo_mixed", "Mixed Demo", ModuleCategory.VISUAL, List.of(
            new BooleanSetting("outline", "demo.setting.outline", true),
            new NumberSetting("opacity", "demo.setting.opacity", 0.6, 0.0, 1.0, 0.01),
            modeSetting())));
        sink.accept(demo("demo_alpha", "Alpha Demo", ModuleCategory.VISUAL, List.of()));
        sink.accept(demo("demo_player", "Player Demo", ModuleCategory.PLAYER, List.of(
            new BooleanSetting("notify", "demo.setting.notify", false))));
        sink.accept(demo("demo_misc", "Misc Demo", ModuleCategory.MISC, List.of()));
    }

    private static ModeSetting modeSetting() {
        return new ModeSetting("style", "demo.setting.style", List.of(
            new ModeSetting.Option("soft", "demo.mode.soft"),
            new ModeSetting.Option("sharp", "demo.mode.sharp"),
            new ModeSetting.Option("pulse", "demo.mode.pulse")), "soft");
    }

    private static Module demo(String id, String name, ModuleCategory category, List<Setting<?>> settings) {
        return new Module(id, name, "demo.description", category, settings, null);
    }
}
