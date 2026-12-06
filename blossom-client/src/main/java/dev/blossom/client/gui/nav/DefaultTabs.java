package dev.blossom.client.gui.nav;

import java.util.List;

/**
 * Sidebar model, strictly in this order: Combat, Movement, Visual, Player, Misc (module categories), then
 * Settings, Themes, Config. Tab ids of the five categories match {@code ModuleCategory.tabId()}.
 */
public final class DefaultTabs {
    private DefaultTabs() {}

    public static TabRegistry create() {
        return new TabRegistry()
            .addGroup(new TabGroup("categories", "group.categories", List.of(
                tab("combat"), tab("movement"), tab("visual"), tab("player"), tab("misc"))))
            .addGroup(new TabGroup("sections", "group.sections", List.of(
                tab("settings"), tab("themes"), tab("config"))));
    }

    private static TabDefinition tab(String id) { return new TabDefinition(id, "tab." + id); }
}
