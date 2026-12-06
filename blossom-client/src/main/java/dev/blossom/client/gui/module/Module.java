package dev.blossom.client.gui.module;

import dev.blossom.client.gui.GuiLog;
import dev.blossom.client.gui.api.ModuleDescriptor;
import dev.blossom.client.gui.module.setting.Setting;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Ready-made {@link ModuleDescriptor}: holds the enabled flag and settings and reports toggles to a callback
 * (the client's real module logic). The callback runs on the client thread; an exception in it is logged and
 * does not break the GUI. Does not override equals (identity is used as animation key).
 */
public final class Module implements ModuleDescriptor {
    private final String id, name, description;
    private final ModuleCategory category;
    private final List<Setting<?>> settings;
    private final Consumer<Boolean> onToggle;
    private boolean enabled;

    public Module(String id, String name, String description, ModuleCategory category,
                  List<Setting<?>> settings, Consumer<Boolean> onToggle) {
        if (id == null || !id.matches(Setting.ID_PATTERN)) throw new IllegalArgumentException("bad module id: " + id);
        if (name == null || name.isBlank()) throw new IllegalArgumentException("module name is blank: " + id);
        if (category == null) throw new IllegalArgumentException("category: " + id);
        Set<String> seen = new HashSet<>();
        for (Setting<?> s : settings) {
            if (!seen.add(s.id())) throw new IllegalArgumentException("duplicate setting id " + s.id() + " in " + id);
        }
        this.id = id;
        this.name = name;
        this.description = description == null ? "" : description;
        this.category = category;
        this.settings = List.copyOf(new ArrayList<>(settings));
        this.onToggle = onToggle == null ? v -> {} : onToggle;
    }

    @Override public String id() { return id; }
    @Override public String name() { return name; }
    @Override public String description() { return description; }
    @Override public ModuleCategory category() { return category; }
    @Override public boolean enabled() { return enabled; }
    @Override public List<Setting<?>> settings() { return settings; }

    @Override
    public void setEnabled(boolean value) {
        if (value == enabled) return;
        enabled = value;
        try {
            onToggle.accept(value);
        } catch (RuntimeException e) {
            GuiLog.warn("Module " + id + " toggle callback failed: " + e);
        }
    }
}
