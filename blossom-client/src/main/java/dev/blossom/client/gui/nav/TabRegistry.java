package dev.blossom.client.gui.nav;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ordered sidebar model. Group ids and tab ids are unique across the registry. */
public final class TabRegistry {
    private final List<TabGroup> groups = new ArrayList<>();
    private final Set<String> ids = new HashSet<>();

    public TabRegistry addGroup(TabGroup group) {
        if (!ids.add("g:" + group.id())) throw new IllegalArgumentException("duplicate group id: " + group.id());
        for (TabDefinition t : group.tabs()) {
            if (!ids.add("t:" + t.id())) throw new IllegalArgumentException("duplicate tab id: " + t.id());
        }
        groups.add(group);
        return this;
    }

    public List<TabGroup> groups() { return List.copyOf(groups); }

    public List<TabDefinition> allTabs() {
        List<TabDefinition> out = new ArrayList<>();
        for (TabGroup g : groups) out.addAll(g.tabs());
        return out;
    }

    /** @return the tab, or null when no tab has this id. */
    public TabDefinition findTab(String id) {
        if (id == null) return null;
        for (TabGroup g : groups) for (TabDefinition t : g.tabs()) if (t.id().equals(id)) return t;
        return null;
    }

    /** @return the first tab, or null when the registry has no tabs. */
    public TabDefinition firstTab() {
        for (TabGroup g : groups) if (!g.tabs().isEmpty()) return g.tabs().get(0);
        return null;
    }
}
