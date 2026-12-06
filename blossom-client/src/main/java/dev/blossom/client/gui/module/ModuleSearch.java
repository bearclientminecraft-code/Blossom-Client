package dev.blossom.client.gui.module;

import dev.blossom.client.gui.api.ModuleDescriptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Name search: case-insensitive substring match on the module name, after trimming the query. */
public final class ModuleSearch {
    private ModuleSearch() {}

    public static String normalize(String query) {
        return query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean matches(ModuleDescriptor m, String normalizedQuery) {
        return normalizedQuery.isEmpty() || m.name().toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    /** Keeps the order of {@code source} (already sorted A-Z). */
    public static List<ModuleDescriptor> filter(List<? extends ModuleDescriptor> source, String query) {
        String q = normalize(query);
        List<ModuleDescriptor> out = new ArrayList<>();
        for (ModuleDescriptor m : source) if (matches(m, q)) out.add(m);
        return out;
    }
}
