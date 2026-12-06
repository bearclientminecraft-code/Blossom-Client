package dev.blossom.client.gui.module;

/** The current module search query, shared by the search field and the module pages. */
public final class SearchState {
    public static final int MAX_LENGTH = 48;
    private String query = "";

    public String query() { return query; }

    public void set(String q) {
        String v = q == null ? "" : q;
        query = v.length() > MAX_LENGTH * 2 ? v.substring(0, MAX_LENGTH * 2) : v;
    }

    public void clear() { query = ""; }

    public boolean active() { return !ModuleSearch.normalize(query).isEmpty(); }
}
