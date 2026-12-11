package dev.blossom.render.mc.esp.nursultan;

/**
 * 500 ms ON/OFF animation state. Port of Nursultan {@code game.runtime.jQ}/{@code jl}
 * (jQ(500, 1.0, jD[1]) created by az; jl.m_static() = progress 0..1, jl.m_while(jD) = finished check,
 * jl.m_super(jD) = set state ON (jD[0]) / OFF (jD[1])).
 */
public final class NursEspAnimation {
    public static final long DURATION_MS = 500;   // was: jQ f_transient[0]=500
    private static final int ON = 0, OFF = 1;     // was: jD.staticFields[0] / [1]

    private int state = OFF;
    private long switchedAt;

    /** was: jl.m_super(jD) */
    public void set(boolean on) {
        if ((on ? ON : OFF) == state) return;
        state = on ? ON : OFF;
        switchedAt = System.currentTimeMillis();
    }

    /** was: jl.m_static().floatValue() — 0..1 progress towards the current state. */
    public float progress() {
        long dt = System.currentTimeMillis() - switchedAt;
        float t = Math.min(1f, Math.max(0f, dt / (float) DURATION_MS));
        return state == ON ? t : 1f - t;
    }

    /** was: jl.m_while(jD) — the transition to this state has finished. */
    public boolean finished(int stateId) {
        return state == stateId && progress() >= 1f;
    }

    public boolean isOn() { return state == ON; }
}
