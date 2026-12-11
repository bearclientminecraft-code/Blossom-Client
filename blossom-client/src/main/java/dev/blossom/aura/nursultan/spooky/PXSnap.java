package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Snap/catch-up interpolator. Port of Nursultan {@code game.runtime.px} (result record ps → {@link SnapResult}).
 *
 * <p>State slots ({@code px.f_super Object[6]}): [0]=nextGate, [1]=startedAt, [2]=duration,
 * [3]=yawVel, [4]=pitchOff, [5]=phase. Phase enum {@code pf}: 0=IDLE, 1=SNAP, 2=UNWIND.
 * All constants resolved from {@code px.ntfClinit()}.
 */
// was: px
final class PXSnap {
    private static final int IDLE = 0;    // was: pf.staticFields[0]
    private static final int SNAP = 1;    // was: pf.staticFields[1]
    private static final int UNWIND = 2;  // was: pf.staticFields[2]

    private final NursRng rng;

    private long nextGate;      // was: f_super[0]
    private long startedAt;     // was: f_super[1]
    private long duration;      // was: f_super[2]
    private float yawVel;       // was: f_super[3]
    private float pitchOff;     // was: f_super[4]
    private int phase = IDLE;   // was: f_super[5]

    PXSnap(NursRng rng) {
        this.rng = rng;
        this.phase = IDLE;   // was: ctor — f_super[f_double[1]=5] = pf[0]
    }

    /** was: px.m_super() — reset table state. */
    void reset() {
        this.nextGate = 0L;
        this.startedAt = 0L;
        this.duration = 0L;
        this.yawVel = 0.0f;
        this.pitchOff = 0.0f;
        this.phase = IDLE;
    }

    /** was: px.m_super(pa,ORn,cg,cg,b,b,b,b). */
    SnapResult snap(SpookyContext pa, NursTarget tgt, RotValue cur, RotValue tgtRot,
                    boolean hardRay, boolean flagB, boolean flagC, boolean flagD) {
        long now = System.currentTimeMillis();
        if (!hardRay || flagC || (flagB && flagD)) {
            rearm(now);
            return new SnapResult(tgtRot, false);
        }
        if (phase == IDLE) {
            if (now >= nextGate && gate(cur, tgtRot)) {
                arm(now, cur, tgtRot);
            }
        }
        if (phase == IDLE) {
            return new SnapResult(tgtRot, false);
        }
        float t = NursMath.clamp((float) (now - startedAt) / (float) Math.max(1L, duration), 0.0f, 1.0f);
        if (t >= 1.0f) {
            if (phase == SNAP) {
                this.phase = UNWIND;
                this.startedAt = now;
                this.duration = (long) rng.uniform(95.0, 185.0);
                t = 0.0f;
            } else {
                rearm(now);
                return new SnapResult(tgtRot, false);
            }
        }
        float k = phase == SNAP ? snapEase(t) : 1.0f - smoothstep(t);
        return new SnapResult(
            new RotValue(tgtRot.yaw + yawVel * k, NursMath.clamp(tgtRot.pitch + pitchOff * k, -90.0f, 90.0f)),
            true);
    }

    /** was: px.m_super(float) — smoothstep t²(3−2t). */
    private float smoothstep(float t) {
        return t * t * (3.0f - 2.0f * t);
    }

    /** was: px.m_while(float) — snap ease-out 1−(1−t)^2.25. */
    private float snapEase(float t) {
        return 1.0f - (float) Math.pow(1.0f - t, 2.25);
    }

    /** was: px.m_super(long) — rearm. */
    private void rearm(long now) {
        this.phase = IDLE;
        this.startedAt = 0L;
        this.duration = 0L;
        this.yawVel = 0.0f;
        this.pitchOff = 0.0f;
        if (now >= nextGate) {
            this.nextGate = now + (long) rng.uniform(220.0, 520.0);
        }
    }

    /** was: px.m_super(long, cg, cg) — arm a snap. */
    private void arm(long now, RotValue cur, RotValue tgt) {
        float dy = RotUtil.yawDelta(cur.yaw, tgt.yaw);
        float sgn = Math.abs(dy) > 0.12f
            ? Math.signum(dy)
            : (rand() > 0.5 ? 1.0f : -1.0f);   // was: f_long[11] = 0.12f (spec §3 said 3.0; resolved from ntfClinit)
        this.yawVel = sgn * (float) rng.uniform(1.35, 4.65) + (float) (rand() * 8.1371e-4);
        this.pitchOff = (float) rng.uniform(-0.52, 0.52) + (float) (rand() * 2.7193e-4);
        this.phase = SNAP;
        this.startedAt = now;
        this.duration = (long) rng.uniform(70.0, 135.0);
        this.nextGate = now + (long) rng.uniform(430.0, 980.0);
    }

    /** was: px.m_super(cg, cg) — random gate. */
    private boolean gate(RotValue cur, RotValue tgt) {
        float yawErr = Math.abs(RotUtil.yawDelta(cur.yaw, tgt.yaw));
        float pitchErr = Math.abs(tgt.pitch - cur.pitch);
        if (yawErr > 2.6f || pitchErr > 1.3f) {
            return false;
        }
        return rand() < 0.42;
    }

    /** Math.random() stand-in on the held rng (uniform [0,1)). */
    private double rand() {
        return rng.uniform(0.0, 1.0);
    }
}
