package dev.blossom.client.gui.module;

import dev.blossom.client.gui.api.ModuleDescriptor;
import dev.blossom.client.gui.api.ModuleSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * All modules known to the GUI. Lists are kept sorted A-Z (case-insensitive by name, then id) after every
 * registration, so newly added modules appear in the right place. Client thread only.
 */
public final class ModuleRegistry implements ModuleSource {
    public static final Comparator<ModuleDescriptor> ORDER =
        Comparator.comparing(ModuleDescriptor::name, String.CASE_INSENSITIVE_ORDER).thenComparing(ModuleDescriptor::id);

    private final Map<String, ModuleDescriptor> byId = new HashMap<>();
    private final Map<ModuleCategory, List<ModuleDescriptor>> byCategory = new java.util.EnumMap<>(ModuleCategory.class);
    private List<ModuleDescriptor> all = List.of();
    private int revision;

    public ModuleRegistry() {
        for (ModuleCategory c : ModuleCategory.values()) byCategory.put(c, List.of());
    }

    public void register(ModuleDescriptor module) {
        if (byId.putIfAbsent(module.id(), module) != null) throw new IllegalArgumentException("duplicate module id: " + module.id());
        List<ModuleDescriptor> list = new ArrayList<>(byCategory.get(module.category()));
        list.add(module);
        list.sort(ORDER);
        byCategory.put(module.category(), Collections.unmodifiableList(list));
        List<ModuleDescriptor> everything = new ArrayList<>(all);
        everything.add(module);
        everything.sort(ORDER);
        all = Collections.unmodifiableList(everything);
        revision++;
    }

    /** Incremented on every registration; lets views cache filtered lists. */
    public int revision() { return revision; }

    public ModuleDescriptor find(String id) { return byId.get(id); }

    public List<ModuleDescriptor> all() { return all; }

    public List<ModuleDescriptor> modules(ModuleCategory category) { return byCategory.get(category); }

    @Override
    public List<ModuleDescriptor> modules(String tabId) {
        ModuleCategory c = ModuleCategory.byTabId(tabId);
        return c == null ? List.of() : byCategory.get(c);
    }
}
