package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Micro-jitter / stuck-rotation fixer. Port of Nursultan {@code game.runtime.pk}.
 *
 * <p>State slots ({@code pk.f_super Object[3]}): [0]=nextJitterGate, [1]=jitterYaw, [2]=jitterPitch.
 * Adds small random, oracle-validated jitter to the <em>current</em> rotation when roughly aligned;
 * never moves pitch beyond ±90. All constants resolved from {@code pk.ntfClinit()}.
 */
// was: pk
final class PKFixer {
    private final NursRng rng;

    private long nextJitterGate;   // was: f_super[0]
    private float jitterYaw;       // was: f_super[1]
    private float jitterPitch;     // was: f_super[2]

    PKFixer(NursRng rng) {
        this.rng = rng;
    }

    /** was: pk.m_super() — reset. */
    void reset() {
        this.nextJitterGate = 0L;
        this.jitterYaw = 0.0f;
        this.jitterPitch = 0.0f;
    }

    /** was: pk.m_super(pa,ORn,cg,cg,b,b,b). */
    RotValue fix(SpookyContext pa, NursTarget tgt, RotValue cur, RotValue fallback,
                 boolean hardRay, boolean aggressive, boolean flagC) {
        if (!pa.validity(tgt, cur) || hardRay || flagC) {
            return fallback;
        }
        float dy = RotUtil.yawDelta(cur.yaw, fallback.yaw);
        float dp = fallback.pitch - cur.pitch;
        float ady = Math.abs(dy);
        float adp = Math.abs(dp);
        if (ady <= 0.55f && adp <= 0.28f) {
            RotValue c = scan(pa, tgt, cur, aggressive);
            return c == null ? fallback : c;
        }
        if (ady > 6.4f || adp > 3.1f) {
            return fallback;
        }
        long now = System.currentTimeMillis();
        if (now >= nextJitterGate) {
            float a = aggressive ? 1.0f : 0.0f;
            this.jitterYaw = (float) rng.uniform(-0.42 - a * 0.22, 0.52 + a * 0.28);
            this.jitterPitch = (float) rng.uniform(-0.18 - a * 0.08, 0.22 + a * 0.10);
            this.nextJitterGate = now + (long) rng.uniform(95.0, aggressive ? 210.0 : 310.0);
        }
        RotValue c1 = new RotValue(
            cur.yaw + NursMath.clamp(dy * 0.22f + jitterYaw, -0.88f, 0.94f),       // was: f_try[16]=0.22
            NursMath.clamp(cur.pitch + NursMath.clamp(dp * 0.16f + jitterPitch, -0.38f, 0.42f), -90.0f, 90.0f));
        if (pa.validity(tgt, c1)) {
            return c1;
        }
        RotValue c2 = new RotValue(
            cur.yaw + NursMath.clamp(dy * 0.16f, -0.54f, 0.56f),                   // was: f_try[24]=0.16
            cur.pitch);
        if (pa.validity(tgt, c2)) {
            return c2;
        }
        RotValue c3 = scan(pa, tgt, cur, aggressive);
        return c3 == null ? fallback : c3;
    }

    /**
     * was: pk.m_super(pa,ORn,cg,b) — 5-pair oracle scan.
     * {@code s} = aggressive ? 1.0 : 0.0.
     */
    private RotValue scan(SpookyContext pa, NursTarget tgt, RotValue base, boolean aggressive) {
        float s = aggressive ? 1.0f : 0.0f;
        float[][] pairs = {
            { rng.uniform(-0.72f - s * 0.22f, 0.82f + s * 0.28f), rng.uniform(-0.22f, 0.26f) },
            { rng.uniform(-0.46f, 0.52f),                         rng.uniform(-0.34f - s * 0.08f, 0.34f + s * 0.10f) },
            { rng.uniform(-1.05f, 1.12f),                         rng.uniform(-0.08f, 0.08f) },
            { rng.uniform(-0.22f, 0.22f),                         rng.uniform(-0.42f, 0.46f) },
            { rng.uniform(-1.38f, 1.46f),                         rng.uniform(-0.28f, 0.32f) }
        };
        for (float[] pair : pairs) {
            RotValue cand = new RotValue(base.yaw + pair[0], NursMath.clamp(base.pitch + pair[1], -90.0f, 90.0f));
            if (pa.validity(tgt, cand)) {
                return cand;
            }
        }
        return null;
    }
}
