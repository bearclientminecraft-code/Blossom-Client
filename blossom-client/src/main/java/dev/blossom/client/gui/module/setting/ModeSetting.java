package dev.blossom.client.gui.module.setting;

import java.util.List;

/** One of a fixed list of options (left click cycles forward, right click opens a list to pick one). */
public final class ModeSetting extends Setting<String> {
    /** @param id stable option id stored in configs ([A-Za-z0-9_-]+); @param labelKey localization key or plain text */
    public record Option(String id, String labelKey) {
        public Option {
            if (id == null || !id.matches(Setting.ID_PATTERN)) throw new IllegalArgumentException("bad option id: " + id);
            if (labelKey == null) throw new IllegalArgumentException("labelKey");
        }
    }

    private final List<Option> options;
    private final int defIndex;
    private int index;

    public ModeSetting(String id, String nameKey, List<Option> options, String defaultOptionId) {
        super(id, nameKey);
        if (options.size() < 2) throw new IllegalArgumentException("a mode setting needs at least 2 options: " + id);
        this.options = List.copyOf(options);
        int d = indexOf(defaultOptionId);
        this.defIndex = Math.max(d, 0);
        this.index = this.defIndex;
    }

    public List<Option> options() { return options; }
    public int index() { return index; }
    public Option selected() { return options.get(index); }
    @Override public String get() { return selected().id(); }

    public void next() { index = (index + 1) % options.size(); }
    public void previous() { index = (index + options.size() - 1) % options.size(); }

    /** Selects the option at this position; an out-of-range index is ignored. */
    public void select(int i) { if (i >= 0 && i < options.size()) index = i; }

    @Override public String serialize() { return selected().id(); }

    @Override
    public boolean deserialize(String text) {
        int i = indexOf(text);
        if (i < 0) return false;
        index = i;
        return true;
    }

    @Override public void reset() { index = defIndex; }

    private int indexOf(String optionId) {
        for (int i = 0; i < options.size(); i++) if (options.get(i).id().equals(optionId)) return i;
        return -1;
    }
}
