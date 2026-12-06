package dev.blossom.client.gui.nav;

import java.util.List;
import java.util.Objects;

/** A titled block of tabs in the sidebar. */
public record TabGroup(String id, String nameKey, List<TabDefinition> tabs) {
    public TabGroup {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nameKey, "nameKey");
        tabs = List.copyOf(tabs);
    }
}
