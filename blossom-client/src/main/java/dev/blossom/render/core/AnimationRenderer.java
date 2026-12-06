package dev.blossom.render.core;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Keyed animation store. Entries not touched for STALE_FRAMES frames are dropped so UI that
 * disappears does not leak animations. Keys must have stable equals/hashCode.
 */
public final class AnimationRenderer {
    private static final long STALE_FRAMES = 600;
    private static final int SWEEP_INTERVAL = 120;

    private static final class Entry {
        final Animation anim;
        long lastFrame;
        Entry(float initial) { anim = new Animation(initial); }
    }

    private final Map<Object, Entry> entries = new HashMap<>();
    private long now;
    private long frame;

    public void beginFrame(long nowNanos, long frameId) {
        this.now = nowNanos;
        this.frame = frameId;
        if (frameId % SWEEP_INTERVAL == 0) sweep();
    }

    /** First use starts at target (no animation); later changes of target animate. */
    public float animate(Object key, float target, float durationMs, Easing easing) {
        return animateFrom(key, target, target, durationMs, easing);
    }

    /** First use starts at {@code initial} and animates toward target. */
    public float animateFrom(Object key, float initial, float target, float durationMs, Easing easing) {
        Entry e = entries.get(key);
        if (e == null) {
            e = new Entry(initial);
            entries.put(key, e);
        }
        e.lastFrame = frame;
        e.anim.setTarget(target, now, durationMs, easing);
        return e.anim.value(now);
    }

    public float animate(Object key, boolean on, float durationMs, Easing easing) {
        return animate(key, on ? 1f : 0f, durationMs, easing);
    }

    public int size() { return entries.size(); }

    public void clear() { entries.clear(); }

    private void sweep() {
        for (Iterator<Map.Entry<Object, Entry>> it = entries.entrySet().iterator(); it.hasNext(); ) {
            if (frame - it.next().getValue().lastFrame > STALE_FRAMES) it.remove();
        }
    }
}
