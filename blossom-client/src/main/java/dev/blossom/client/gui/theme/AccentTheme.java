package dev.blossom.client.gui.theme;

import java.util.Objects;

/** A selectable color palette. {@code id} is stable (stored in configs); {@code nameKey} is a localization key. */
public record AccentTheme(String id, String nameKey, AccentPalette palette) {
    public AccentTheme {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nameKey, "nameKey");
        Objects.requireNonNull(palette, "palette");
        if (!id.matches("[a-z0-9_-]{1,32}")) throw new IllegalArgumentException("bad accent theme id: " + id);
    }
}
