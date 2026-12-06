package dev.blossom.client.gui.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Maps tab ids to page factories. Tabs without a factory get an {@link EmptyTabPage}. */
public final class PageRegistry {
    private final Map<String, Supplier<? extends TabPage>> factories = new HashMap<>();

    public PageRegistry register(String tabId, Supplier<? extends TabPage> factory) {
        factories.put(tabId, factory);
        return this;
    }

    public TabPage create(String tabId) {
        Supplier<? extends TabPage> f = factories.get(tabId);
        return f != null ? f.get() : new EmptyTabPage();
    }
}
