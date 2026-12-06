package dev.blossom.client.gui.api;

import java.util.List;

/** Supplies the modules shown on a category tab, already sorted A-Z by name. */
public interface ModuleSource {
    List<? extends ModuleDescriptor> modules(String tabId);
}
