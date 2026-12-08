package dev.blossom.visuals.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.blossom.visuals.hud.core.HudMath;
import dev.blossom.visuals.hud.element.HudElement;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Positions, scale and on/off per element in config/blossom_hud.json. Written atomically. Invalid values are skipped.
 * Not connected to the client's own config profiles (their API is not in the archive).
 */
final class HudConfig {
    private static final int VERSION = 1;
    private static boolean dirty;
    private static long dirtyAtMs;

    private HudConfig() {}

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("blossom_hud.json"); }

    static void markDirty() { dirty = true; dirtyAtMs = System.currentTimeMillis(); }

    static void load(List<HudElement> elements) {
        Path p = path();
        if (!Files.isRegularFile(p)) return;
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            if (Files.size(p) > 1_000_000L) return;
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            if (!root.has("elements")) return;
            JsonObject els = root.getAsJsonObject("elements");
            for (HudElement e : elements) {
                if (!els.has(e.id)) continue;
                JsonObject o = els.getAsJsonObject(e.id);
                if (o.has("enabled")) e.enabled = o.get("enabled").getAsBoolean();
                if (o.has("scale")) {
                    float s = o.get("scale").getAsFloat();
                    if (Float.isFinite(s)) e.scale = HudMath.clamp(s, 0.6f, 1.6f);
                }
                e.fx = frac(o, "fx");
                e.fy = frac(o, "fy");
            }
        } catch (IOException | RuntimeException ex) {
            System.err.println("[blossom-hud] could not read " + p + ": " + ex);
        }
    }

    private static Double frac(JsonObject o, String key) {
        if (!o.has(key) || o.get(key).isJsonNull()) return null;
        double v = o.get(key).getAsDouble();
        return Double.isFinite(v) ? Math.max(-0.5, Math.min(1.5, v)) : null;
    }

    /** Saves a second after the last change and never while the mouse still drags. */
    static void flushIfDue(List<HudElement> elements, boolean dragging) {
        if (!dirty || dragging || System.currentTimeMillis() - dirtyAtMs < 1000L) return;
        dirty = false;
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        JsonObject els = new JsonObject();
        for (HudElement e : elements) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", e.enabled);
            o.addProperty("scale", e.scale);
            if (e.fx != null) o.addProperty("fx", e.fx);
            if (e.fy != null) o.addProperty("fy", e.fy);
            els.add(e.id, o);
        }
        root.add("elements", els);
        Path p = path(), tmp = p.resolveSibling("blossom_hud.json.tmp");
        try {
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) { w.write(root.toString()); }
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            System.err.println("[blossom-hud] could not write " + p + ": " + ex);
        }
    }
}
