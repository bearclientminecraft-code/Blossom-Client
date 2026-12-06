package dev.blossom.client.gui.nav;

import java.util.Objects;

/**
 * One sidebar entry. {@code id} is stable (stored in the config); {@code nameKey} is a localization key;
 * {@code icon} selects the vector icon drawn by the GUI (defaults to the id).
 */
public record TabDefinition(String id, String nameKey, String icon) {
    public TabDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nameKey, "nameKey");
        Objects.requireNonNull(icon, "icon");
        if (id.isBlank()) throw new IllegalArgumentException("tab id is blank");
    }

    public TabDefinition(String id, String nameKey) { this(id, nameKey, id); }
}
