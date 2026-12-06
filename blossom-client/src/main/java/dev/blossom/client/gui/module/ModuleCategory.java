package dev.blossom.client.gui.module;

import java.util.List;

/** The five main categories, in sidebar order. {@code tabId} is the id of the matching sidebar tab. */
public enum ModuleCategory {
    COMBAT("combat"), MOVEMENT("movement"), VISUAL("visual"), PLAYER("player"), MISC("misc");

    private final String tabId;

    ModuleCategory(String tabId) { this.tabId = tabId; }

    public String tabId() { return tabId; }

    /** Localization key of the category name (same as the tab name). */
    public String nameKey() { return "tab." + tabId; }

    public static ModuleCategory byTabId(String tabId) {
        for (ModuleCategory c : values()) if (c.tabId.equals(tabId)) return c;
        return null;
    }

    public static List<ModuleCategory> ordered() { return List.of(values()); }
}
