package dev.blossom.client.gui.module.setting;

import java.util.Objects;

/**
 * One user-adjustable parameter of a module. Only the five kinds below exist; a module that has no real
 * parameters simply has an empty list (the GUI then shows no expand control).
 * {@code id} is stable and used in config files: [A-Za-z0-9_-]+. {@code nameKey} is a localization key or plain text.
 */
public abstract sealed class Setting<T> permits BooleanSetting, NumberSetting, ModeSetting, KeySetting, ColorSetting {
    public static final String ID_PATTERN = "[A-Za-z0-9_-]{1,40}";

    private final String id, nameKey;

    protected Setting(String id, String nameKey) {
        Objects.requireNonNull(nameKey, "nameKey");
        if (id == null || !id.matches(ID_PATTERN)) throw new IllegalArgumentException("bad setting id: " + id);
        this.id = id;
        this.nameKey = nameKey;
    }

    public final String id() { return id; }
    public final String nameKey() { return nameKey; }

    public abstract T get();

    /** String form for config files. */
    public abstract String serialize();

    /** Parses and applies a stored value. @return false (and keeps the current value) when the text is invalid. */
    public abstract boolean deserialize(String text);

    public abstract void reset();
}
