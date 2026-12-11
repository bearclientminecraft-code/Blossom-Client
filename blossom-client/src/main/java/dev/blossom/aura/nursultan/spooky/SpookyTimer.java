package dev.blossom.aura.nursultan.spooky;

/** Millisecond stopwatch. Port of Nursultan {@code game.runtime.WF} (single Object[1] slot = start time). */
public final class SpookyTimer {
    private long start;

    public SpookyTimer() {
        this.start = System.currentTimeMillis();   // was: WF ctor
    }

    /** was: WF.m_while() — restart the stopwatch. */
    public void reset() {
        this.start = System.currentTimeMillis();
    }

    /** was: WF.m_super() — elapsed milliseconds. */
    public long elapsed() {
        return System.currentTimeMillis() - start;
    }

    /** was: WF.m_super(long) — elapsed >= ms. */
    public boolean elapsedAtLeast(long ms) {
        return elapsed() >= ms;
    }
}
