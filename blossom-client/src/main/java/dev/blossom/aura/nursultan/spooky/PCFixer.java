package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Hold-pitch jitter / target-fix scanner. Port of Nursultan {@code game.runtime.pc}.
 *
 * <p>State slots ({@code pc.f_super Object[4]}): [0]=nextGate, [1]=yawJit, [2]=pitchJit, [3]=dir (±1;
 * the decompiled ctor/reset store shows a Boolean {@code true} — constant-table artifact for Integer 1).
 * Builds 7 small offsets around the <em>target</em> rotation and returns the first oracle-valid one.
 * All constants resolved from {@code pc.ntfClinit()}.
 */
// was: pc
final class PCFixer {
    private final NursRng rng;

    private long nextGate;       // was: f_super[0]
    private float yawJit;        // was: f_super[1]
    private float pitchJit;      // was: f_super[2]
    private int dir = 1;         // was: f_super[3]

    PCFixer(NursRng rng) {
        this.rng = rng;
        this.dir = 1;   // was: ctor — f_super[f_long[0]=3] = f_double[0] (= 1)
    }

    /** was: pc.m_super() — reset. */
    void reset() {
        this.nextGate = 0L;
        this.yawJit = 0.0f;
        this.pitchJit = 0.0f;
        this.dir = 1;
    }

    /** was: pc.m_super(pa,ORn,cg,cg,b,b,b,b). */
    RotValue fix(SpookyContext pa, NursTarget tgt, RotValue cur, RotValue tgtRot,
                 boolean hardRay, boolean flagB, boolean strong, boolean flagD) {
        if (cur == null || tgtRot == null || !hardRay || flagB || flagD) {
            return tgtRot;
        }
        long now = System.currentTimeMillis();
        refresh(now, strong);   // was: m_super(long, boolean)
        float s = strong ? 1.45f : 1.0f;
        float yaw = tgtRot.yaw;
        float pitch = tgtRot.pitch;
        float[][] rows = {
            { yawJit * s,            pitchJit * s },
            { yawJit * 0.74f * s,   -pitchJit * 0.92f },
            { -yawJit * 0.62f,       pitchJit * 0.72f * s },
            { dir * 0.38f,          -dir * 0.16f },
            { -dir * 0.31f,          dir * 0.18f },
            { yawJit * 1.38f,        pitchJit * 0.44f },
            { -yawJit * 0.92f,      -pitchJit * 1.16f }
        };
        for (float[] row : rows) {
            RotValue cand = new RotValue(yaw + row[0], NursMath.clamp(pitch + row[1], -90.0f, 90.0f));
            if (pa.validity(tgt, cand)) {
                return cand;
            }
        }
        return tgtRot;
    }

    /** was: pc.m_super(long, boolean) — refresh jitter magnitudes and flip the direction sign. */
    private void refresh(long now, boolean strong) {
        if (now < nextGate) {
            return;
        }
        this.dir = -dir;
        float a = strong ? 1.0f : 0.0f;
        this.yawJit = dir * (float) rng.uniform(0.36 + a * 0.14, 1.18 + a * 0.36);
        this.pitchJit = (rand() > 0.5 ? 1.0f : -1.0f) * (float) rng.uniform(0.12, 0.44 + a * 0.18);
        this.nextGate = now + (long) rng.uniform(38.0, strong ? 132.0 : 92.0);
    }

    /** Math.random() stand-in on the held rng (uniform [0,1)). */
    private double rand() {
        return rng.uniform(0.0, 1.0);
    }
}
