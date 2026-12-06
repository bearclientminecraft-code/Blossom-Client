package dev.blossom.client.gui.module.setting;

public final class BooleanSetting extends Setting<Boolean> {
    private final boolean def;
    private boolean value;

    public BooleanSetting(String id, String nameKey, boolean def) {
        super(id, nameKey);
        this.def = def;
        this.value = def;
    }

    @Override public Boolean get() { return value; }
    public boolean value() { return value; }
    public void set(boolean v) { value = v; }
    public void toggle() { value = !value; }

    @Override public String serialize() { return Boolean.toString(value); }

    @Override
    public boolean deserialize(String text) {
        if ("true".equals(text)) { value = true; return true; }
        if ("false".equals(text)) { value = false; return true; }
        return false;
    }

    @Override public void reset() { value = def; }
}
