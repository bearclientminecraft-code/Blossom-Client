package dev.blossom.client.gui.api;

import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.Setting;

import java.util.List;

/**
 * The GUI's view of a client module. The client's module system implements this interface (or uses
 * {@link dev.blossom.client.gui.module.Module}) and registers it in the ModuleRegistry.
 * {@code id} is stable and used in config files: [A-Za-z0-9_-]+. {@code name} is shown as is and used for
 * A-Z ordering and search. {@code description} may be empty, a localization key, or plain text.
 */
public interface ModuleDescriptor {
    String id();
    String name();
    String description();
    ModuleCategory category();
    boolean enabled();
    void setEnabled(boolean enabled);

    /** Real parameters only. An empty list means the module has no settings and the GUI shows no expand control. */
    default List<Setting<?>> settings() { return List.of(); }
}
