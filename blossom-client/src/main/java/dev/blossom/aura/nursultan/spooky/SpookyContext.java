package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.NursCtx;

/**
 * Spooky shared context. Port of Nursultan {@code game.runtime.pa}.
 *
 * <p>Original instance slots ({@code pa.f_while Object[6]}), all kept here:
 * <ul>
 *   <li>[0] = {@code pp} auxiliary (engagement gate) — held as an {@link EngagementGate}</li>
 *   <li>[1] = {@code WF} timing — held as a {@link SpookyTimer}</li>
 *   <li>[2] = float param (also written with the creation timestamp by the ctor before the first
 *       {@code m_super(float)} call overwrites it)</li>
 *   <li>[3] = boolean flag (set by {@code m_super(float,boolean,boolean)}; second boolean ignored there)</li>
 *   <li>[4] = long timestamp (0L, never written elsewhere)</li>
 *   <li>[5] = int tick counter (incremented by {@code m_super(float)})</li>
 * </ul>
 *
 * <p>The original static slot {@code pa.f_super[0]} held {@code uy.p()} (the global player wrapper);
 * in this port the player snapshot arrives per tick through the {@link NursCtx} (bind via ctor/setter),
 * and the world-facing queries run through the {@link GameAccess} it carries.
 */
public final class SpookyContext {
    private final GameAccess game;
    private NursCtx ctx;                    // per-tick player snapshot holder (was: pa.f_super[0] static player)
    private final EngagementGate gate;      // was: f_while[0] = new pp()
    private final SpookyTimer timer;        // was: f_while[1] = new WF()
    private float param;                    // was: f_while[2]
    private boolean paramFlag;              // was: f_while[3]
    private long timestamp;                 // was: f_while[4]
    private int tickCounter;                // was: f_while[5]

    /** was: pa ctor. Blossom passes the {@link GameAccess} here; a {@link NursCtx} can be bound later. */
    public SpookyContext(GameAccess game) {
        this.game = game;
        this.gate = new EngagementGate();
        this.timer = new SpookyTimer();
        this.timestamp = System.currentTimeMillis();
        this.param = 0.0f;
        this.paramFlag = false;
        this.tickCounter = 0;
    }

    /** Convenience ctor: bind the per-tick {@link NursCtx} right away. */
    public SpookyContext(NursCtx ctx) {
        this(ctx.game);
        this.ctx = ctx;
    }

    /** Bind/refresh the per-tick player snapshot (was: static {@code pa.f_super[0]} slot). */
    public void bind(NursCtx ctx) {
        this.ctx = ctx;
    }

    public NursCtx ctx() {
        return ctx;
    }

    public GameAccess game() {
        return game;
    }

    /** was: pa.m_super(float) — store the range param, reset the timer, increment the tick counter. */
    public void update(float param) {
        this.param = param;
        this.timer.reset();   // was: ((WF) f_while[1]).m_while()
        this.tickCounter++;   // was: f_while[5] + 1
    }

    /** was: pa.m_super(float,boolean,boolean) — second boolean is read by the original bytecode but never used. */
    public void setParam(float param, boolean bl, boolean bl2) {
        this.param = param;
        this.paramFlag = bl;
    }

    /** was: pa.m_super(ORn) — the stored param float (target argument is unused in the original). */
    public float param() {
        return param;
    }

    /**
     * was: pa.m_super(ORn,cg) — rotation validity oracle: {@code pg.m_while(oRn, cg, storedFloat)}.
     * Returns false when no per-tick player snapshot is bound.
     */
    public boolean validity(NursTarget target, RotValue rot) {
        if (ctx == null || game == null) return false;
        return game.rotationValid(ctx.player, target, rot, param);
    }

    /**
     * was: pa.m_while(ORn) — best look point on the target for the current rotation
     * ({@code pg.m_super(oRn, cW.m_while(), storedFloat)}); falls back to the current rotation,
     * here wrapped as its look-direction vector (the original returned the {@code cg} itself).
     */
    public NursVec3 lookPoint(NursTarget target, RotValue rot) {
        NursCtx c = this.ctx;
        if (c != null && game != null) {
            RotValue r = rot != null ? rot : c.currentRotation();
            NursVec3 p = game.rotationLookPoint(c.player, target, r, param);
            if (p != null) return p;
        }
        RotValue cur = c != null ? c.currentRotation() : (rot != null ? rot : new RotValue(0.0f, 0.0f));
        return NursVec3.fromRotation(cur.yaw, cur.pitch);
    }

    /** was: pa.m_while() — the WF timer instance. */
    public SpookyTimer timer() {
        return timer;
    }

    /** was: pa.m_long() — the tick counter. */
    public int tickCounter() {
        return tickCounter;
    }

    /** was: pa.m_static() — constant 800. */
    public int rate() {
        return 800;
    }

    /**
     * was: pa.m_super() — attack-readiness gate. Original read the hand-item wrapper
     * ({@code wf.m_class()} = ticks-since-attack) against {@code max(1, setting - 2)}, default 9 when
     * the module was absent; the ported contract compares this context's tick counter against
     * {@code max(1, cooldownSetting - 1)} with the same default 9 for module-off
     * ({@code cooldownSetting <= 0}). Returns false when no player snapshot is bound
     * (original returned false when the player entity or hand wrapper was missing).
     */
    public boolean auraReady(int cooldownSetting) {
        if (ctx == null) return false;
        int n = cooldownSetting > 0 ? Math.max(1, cooldownSetting - 1) : 9;
        return tickCounter >= n;
    }

    /** Restore the constructor state (original had no reset; slots per {@code pa} ctor + {@code m_this()}). */
    public void reset() {
        this.param = 0.0f;
        this.paramFlag = false;
        this.timestamp = 0L;
        this.tickCounter = 0;
        this.timer.reset();
    }
}
