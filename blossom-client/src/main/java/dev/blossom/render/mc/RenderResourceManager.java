package dev.blossom.render.mc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ownership registry for GPU-backed resources. Everything that holds a framebuffer, buffer or
 * texture registers here, so shutdown releases it in reverse creation order and the test screen
 * can show how many resources are alive (leak check).
 */
public final class RenderResourceManager implements AutoCloseable {
    public interface ResizeListener { void onResize(int fbWidth, int fbHeight, double guiScale); }

    private final Map<String, AutoCloseable> resources = new LinkedHashMap<>();
    private final List<ResizeListener> listeners = new ArrayList<>();
    private int lastW = -1, lastH = -1;
    private double lastScale = -1;

    public <T extends AutoCloseable> T track(String name, T resource) {
        AutoCloseable old = resources.put(name, resource);
        if (old != null && old != resource) closeQuietly(old);
        return resource;
    }

    public void release(String name) {
        AutoCloseable r = resources.remove(name);
        if (r != null) closeQuietly(r);
    }

    public int liveCount() { return resources.size(); }

    public void addResizeListener(ResizeListener l) { listeners.add(l); }

    /** Call once per frame; fires listeners when framebuffer size or GUI scale changed. */
    public void checkResize(int fbW, int fbH, double scale) {
        if (fbW == lastW && fbH == lastH && scale == lastScale) return;
        boolean first = lastW < 0;
        lastW = fbW; lastH = fbH; lastScale = scale;
        if (first) return;
        for (ResizeListener l : listeners) l.onResize(fbW, fbH, scale);
    }

    @Override
    public void close() {
        List<String> names = new ArrayList<>(resources.keySet());
        for (int i = names.size() - 1; i >= 0; i--) release(names.get(i));
        listeners.clear();
    }

    private static void closeQuietly(AutoCloseable c) {
        try { c.close(); } catch (Exception e) { BlossomLog.LOG.warn("Failed to release render resource", e); }
    }
}
