package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Corridor/probe rotation stage with pattern memory. Port of Nursultan {@code game.runtime.WB}.
 *
 * <p>The "human-like final aim" stage: ring buffers of quantized rotation history (4 × int[14]),
 * corridor checks, sine-based idle drift (0.16 + sin·0.22), per-tick randomized envelopes (Wj windows
 * 70/95 → 620/980 ms), validity candidate scan (mults 0.82/0.66/0.48/0.32/0.18/0/0/0) and GCD
 * quantization. Output was: WL(yawDelta, pitchDelta, yawSpeed, pitchSpeed, flag).
 *
 * <p>Note: the original {@code f_transient[47..65]} tr-slot wiring for the envelope/retimer fields is
 * collapsed here into named fields; values and windows follow the resolved constants from the source.
 */
// was: WB
final class WBCorridor {

    private static final double MIN_GCD = 0.035;      // was: f_long[0]
    private static final float DEAD = 1e-4f;

    private final NursRng rng = new NursRng();        // was: f_super[0] = Wj

    // was: f_super[1..4] — int[14] ring buffers: yawQ, pitchQ, deltaYawQ, deltaPitchQ
    private final int[] bufYawQ = new int[14];
    private final int[] bufPitchQ = new int[14];
    private final int[] bufDYawQ = new int[14];
    private final int[] bufDPitchQ = new int[14];
    private int head;        // was: f_super[22]
    private int count;       // was: f_super[23]

    // envelope (was: tr48/tr50/tr52/tr54/tr56/tr58/tr60/tr61/tr63/tr65)
    private float envSignBase;
    private float envSign;
    private float envCorridorA;
    private float envCorridorB;
    private float envCorridorC;
    private float envCorridorD;
    private float envCorridorE;
    private long envNow;
    private long envMidDeadline;
    private long envLongDeadline;

    // retimers (was: tr97/tr98/tr99/tr100/tr103/tr106/tr108/tr110)
    private long retimGate;
    private float retimReset;
    private long retimLo;
    private long retimHi;
    private long retimDeadline;
    private float injectedYaw;
    private long injLo;
    private long injHi;

    // idle drift (was: tr73/tr74/tr75/tr76/tr77/tr78/tr79)
    private long driftGate1;
    private long driftGate2;
    private long driftStart;
    private long driftEnd;
    private float driftPhaseMul;
    private float driftPhase;
    private float driftPow;

    // pitch drift / corridor boost (was: tr113/tr114/tr115/tr116/tr117)
    private long pitchDriftGate;
    private float pitchDriftState;
    private long pitchDriftDeadline;
    private float pitchDriftMag;

    // probe (was: tr111/tr112)
    private long probeDeadline;
    private float probeMag;

    // crosshair move (was: tr66/tr67/tr69/tr70/tr71/tr72)
    private float chMag;
    private float chPhase;
    private float chDy;
    private float chDp;
    private float chDp2;
    private float chDamp;

    // pattern/record last values (was: tr121/tr122/tr124/tr126/tr127/tr129/tr130 and tr136/tr137/tr139/tr152..tr156)
    private boolean trackDelta;
    private int lastPatYawQ;
    private int lastPatPitchQ;
    private int lastPairY;
    private int lastPairP;
    private int lastPatDy;
    private int lastPatDp;
    private boolean trackA;
    private int lastRecQy;
    private int lastRecQp;
    private int recQy;
    private int recQp;
    private int recDqy;
    private int recDqp;
    private boolean recorded;

    // main outputs (was: tr40/tr41/tr42/tr43)
    private long multDeadline;
    private float multVal;
    private float speedMultYaw;
    private float speedMultPitch;

    WBCorridor() {
        driftPhaseMul = 1.0f;      // ctor preset (f_double[0..5] = 1.0 for slots 12/14/16/18/19/20)
        chDy = 1.0f;
        chDp = 1.0f;
    }

    /** was: WB.m_super() — reset. */
    public void reset() {
        head = 0;
        count = 0;
        java.util.Arrays.fill(bufYawQ, 0);
        java.util.Arrays.fill(bufPitchQ, 0);
        java.util.Arrays.fill(bufDYawQ, 0);
        java.util.Arrays.fill(bufDPitchQ, 0);
        envSignBase = 0.0f; envSign = 0.0f; envCorridorA = 0.0f; envCorridorB = 0.0f;
        envCorridorC = 0.0f; envCorridorD = 0.0f; envCorridorE = 0.0f; envNow = 0L;
        envMidDeadline = 0L; envLongDeadline = 0L;
        retimGate = 0L; retimReset = 0.0f; retimLo = 0L; retimHi = 0L; retimDeadline = 0L;
        injectedYaw = 0.0f; injLo = 0L; injHi = 0L;
        driftGate1 = 0L; driftGate2 = 0L; driftStart = 0L; driftEnd = 0L;
        driftPhaseMul = 0.0f; driftPhase = 0.0f; driftPow = 0.0f;
        pitchDriftGate = 0L; pitchDriftState = 0.0f; pitchDriftDeadline = 0L; pitchDriftMag = 0.0f;
        probeDeadline = 0L; probeMag = 0.0f;
        chMag = 0.0f; chPhase = 0.0f; chDy = 0.0f; chDp = 0.0f; chDp2 = 0.0f; chDamp = 0.0f;
        trackDelta = false; lastPatYawQ = 0; lastPatPitchQ = 0;
        lastPairY = 0; lastPairP = 0; lastPatDy = 0; lastPatDp = 0;
        trackA = false; lastRecQy = 0; lastRecQp = 0;
        recQy = 0; recQp = 0; recDqy = 0; recDqp = 0; recorded = false;
        multDeadline = 0L; multVal = 0.0f; speedMultYaw = 0.0f; speedMultPitch = 0.0f;
        rng.reset();
    }

    /**
     * was: WB.m_super(pa, ORn, cg, curYawSpd, curPitchSpd, yawDelta, pitchDelta, yawSpeedIn,
     * pitchSpeedIn, gcd, engaged, b13, b14, b15, b16) (line 821).
     */
    public PipelineStageRecords.WBResult solve(SpookyContext ctx, NursTarget target, RotValue current,
                                               float curYawSpd, float curPitchSpd,
                                               float yawDelta, float pitchDelta,
                                               float yawSpeedIn, float pitchSpeedIn, double gcd,
                                               boolean engaged, boolean b13, boolean b14, boolean b15, boolean b16) {
        if (current == null) {
            return new PipelineStageRecords.WBResult(yawDelta, pitchDelta, yawSpeedIn, pitchSpeedIn, engaged);
        }
        float g = (float) Math.max(gcd, MIN_GCD);
        long now = System.currentTimeMillis();
        envelope(now, g, b13, b14, b16);
        retimers(now, curYawSpd, g, engaged, b13, b14, b15, b16);
        float hypYaw = (float) Math.sqrt(curYawSpd * curYawSpd + yawDelta * yawDelta);
        float hypPitch = (float) Math.sqrt(curPitchSpd * curPitchSpd + pitchDelta * pitchDelta);
        if (corridorCheck(now, hypYaw, hypPitch, g, b13, b14, b15, b16)) {
            retimer(now, hypYaw, g, b13, b14, b16);
        }
        boolean engagedProbe = false;
        if (engaged) engagedProbe = probe(now, ctx, target, current, yawDelta, g, b15, b16);
        float pitchOut = engagedProbe ? pitchDelta : 0.0f;
        if (engaged && engagedProbe && Math.abs(pitchOut) <= g * 0.18f) {
            pitchOut = idleDrift(now, g, b13, b14);
        }
        if (hypPitch <= g * 0.55f || Math.abs(pitchOut) > g * 0.35f) {
            float[] pair = crosshairMove(now, curYawSpd, curPitchSpd, yawDelta, pitchOut, g, engagedProbe, b13, b14, b16);
            yawDelta = pair[0];
            pitchOut = engagedProbe ? pair[1] : 0.0f;
        }
        yawDelta = quant(clampEnv(yawDelta, curYawSpd, g, true, b16), gcd);
        pitchOut = engagedProbe
            ? quant(clampEnv(pitchOut, curPitchSpd, g, true, engaged), gcd)
            : 0.0f;
        PipelineStageRecords.WbFix fix = validitySearch(ctx, target, current, yawDelta, pitchOut,
            curYawSpd, curPitchSpd, g, gcd, engagedProbe, b15, b16);
        yawDelta = fix.yaw();
        pitchOut = engagedProbe ? fix.pitch() : 0.0f;
        RotValue out = new RotValue(current.yaw + yawDelta, NursMath.clamp(current.pitch + pitchOut, -90.0f, 90.0f));
        if (!(b15 && !b16 && target != null && ctx.validity(target, out))) {
            // was: fallbackFix (line 1135 variant) — spiral escape with pattern-avoidance
            PipelineStageRecords.WbFix fb = spiralFix(ctx, target, current,
                yawDelta, engaged ? 0.0f : pitchDelta, yawDelta, pitchOut, gcd, true, false, engagedProbe);
            yawDelta = fb.yaw();
            pitchOut = fb.pitch();
            if (engaged && Math.abs(pitchOut) > DEAD) engagedProbe = true;
        }
        record(yawDelta, pitchOut, g);
        float multYaw = now < multDeadline ? multVal : 1.0f;
        float speedYaw = Math.max(g, yawSpeedIn * speedMultYaw * multYaw);
        float speedPitch = Math.max(g, pitchSpeedIn * speedMultPitch * NursMath.lerp(0.58f, multYaw, 1.0f));
        return new PipelineStageRecords.WBResult(yawDelta, engagedProbe ? pitchOut : 0.0f,
            speedYaw, speedPitch, engaged && !engagedProbe);
    }

    /** was: WB.envelope(now, g, bl, bl2, bl3) (line 1157). */
    private void envelope(long now, float g, boolean bl, boolean bl2, boolean bl3) {
        envSign = rng.bernoulli(0.035f) ? -envSignBase : rng.signf();          // tr50 = Wj.m_super(0.035) ? −tr48 : Wj.m_while()
        float boost = (bl ? 0.22f : 0.0f) + (bl2 ? 0.12f : 0.0f) + (bl3 ? 0.14f : 0.0f);   // f_double[42..47]
        float scale = NursMath.clamp(g / Math.max(g * 0.035f, DEAD), 0.0f, 1.0f);          // f_double[48..51]
        envCorridorA = rng.triangular(0.28f + boost * 0.22f, 0.55f + boost * 0.24f + scale * 0.06f);   // f_double[52..56]
        envCorridorB = rng.triangular(0.16f, 0.38f + boost * 0.08f);                       // f_double[57..59]
        envCorridorC = rng.triangular(0.035f, bl ? 0.08f : 0.035f);                        // f_double[60..62]
        envCorridorD = rng.triangular(0.035f, 0.035f);                                     // f_double[63],[64]
        envCorridorE = rng.uniform(0.035f, 0.08f);                                         // f_double[65],[66]
        envNow = now;
        envMidDeadline = now + (long) rng.triangular(bl ? 70.0f : 95.0f, bl2 ? 170.0f : 210.0f);       // f_double[67..71]
        envLongDeadline = now + (long) rng.triangular(bl ? 245.0f : 320.0f, bl2 ? 620.0f : 980.0f);    // f_double[72..74]
    }

    /** was: WB.retimers(now, curYawSpd, g, engaged, b13, b14, b15, b16) (line 946). */
    private void retimers(long now, float curYawSpd, float g, boolean engaged, boolean b13, boolean b14,
                          boolean b15, boolean b16) {
        if (!engaged || !b15 || b16) {
            if (now >= retimGate) retimReset = 0.0f;                                       // f_double[127]
            return;
        }
        if (now < retimLo || now >= retimHi) return;
        float k = b14 ? 0.0f : (b13 ? 0.1f : 0.075f);                                      // f_double[128..130]
        if (!rng.bernoulli(k)) {
            retimDeadline = now + (long) rng.triangular(180.0f, 420.0f);                   // f_double[131],[132]
            return;
        }
        float sign = Math.abs(curYawSpd) > g * 0.45f ? Math.signum(curYawSpd) : rng.signf();   // f_double[133]
        injectedYaw = sign * g * rng.triangular(b13 ? 35.0f : 92.0f, b13 ? 120.0f : 95.0f);    // f_double[134..137]
        injLo = now + (long) rng.triangular(b13 ? 140.0f : 260.0f, b14 ? 420.0f : 420.0f);     // f_double[138..141]
        injHi = now + (long) rng.triangular(b14 ? 420.0f : 620.0f, b14 ? 980.0f : 1450.0f);    // f_double[142..145]
    }

    /** was: WB.idleDrift(now, g, bl, bl2) (line 803) — sine idle drift 0.16 + sin·0.22, clamp 0.22. */
    private float idleDrift(long now, float g, boolean bl, boolean bl2) {
        if (now < driftGate1 || now < driftGate2) return 0.0f;                             // f_double[88]
        float t = NursMath.clamp((now - driftStart) / (float) Math.max(1L, driftEnd - driftGate2), 0.0f, 1.0f);   // f_protected[7]; f_double[89],[90]
        float s = (float) Math.sin(t * Math.PI);                                           // f_long[3]
        float amp = 0.16f + (float) Math.sin(t * Math.PI * 2.0 + driftPhase) * 0.22f;      // f_long[4],[5]; f_double[91],[92]
        return NursMath.clamp((float) Math.pow(s, driftPow) * amp, 0.0f, 0.22f);           // f_double[93],[94]
    }

    /** was: WB.pitchDrift(now, pitchDelta, bl, bl2) (line 739). */
    private float pitchDrift(long now, float pitchDelta, boolean bl, boolean bl2) {
        if (now >= pitchDriftGate || pitchDriftState > 0.0f) return 0.0f;                  // f_double[149]
        float t = NursMath.clamp((pitchDriftDeadline - now) / (bl ? 0.28f : 1.0f), 0.0f, 1.0f);   // f_double[150..154]
        float s = NursMath.clamp((float) Math.sin(t * Math.PI), 0.0f, 1.0f);               // f_long[6]; f_double[155],[156]
        float k = bl2 ? 1.16f : 1.0f;                                                      // f_double[157],[158]
        return pitchDriftMag * s * k + rng.jitterWalk(false, pitchDelta * 0.34f);          // f_double[159]
    }

    /** was: WB.retimer(now, hypYaw, g, b13, b14, b16) (line 770 — corridor/pitch-drift retimer). */
    private void retimer(long now, float f, float g, boolean bl, boolean bl2, boolean bl3) {
        if (now < pitchDriftGate) return;
        float boost = (bl ? 0.22f : 0.0f) + (bl2 ? 0.12f : 0.0f) + (bl3 ? 0.14f : 0.0f);
        pitchDriftMag = rng.triangular(0.28f, 0.55f + boost * 0.24f) * Math.max(g, Math.abs(f) * 0.22f);
        pitchDriftDeadline = now + (long) rng.triangular(70.0f, 170.0f);
        pitchDriftGate = now + (long) rng.triangular(bl ? 245.0f : 320.0f, bl3 ? 620.0f : 980.0f);
    }

    /** was: WB.probe(now, pa, target, current, yawDelta, g, b15, b16) (line 753). */
    private boolean probe(long now, SpookyContext ctx, NursTarget target, RotValue current,
                          float yawDelta, float g, boolean b15, boolean b16) {
        if (target == null || !b15 || b16 || now >= probeDeadline || Math.abs(probeMag) <= DEAD) return false;   // f_double[146]
        float pitch = pitchDrift(now, yawDelta, false, false);
        RotValue cand = new RotValue(current.yaw + yawDelta, NursMath.clamp(current.pitch + pitch, -90.0f, 90.0f));
        return ctx.validity(target, cand);
    }

    /** was: WB.crosshairMove(now, curYawSpd, curPitchSpd, yawDelta, pitchDelta, g, engagedProbe, b9, b10, b11) (line 1016). */
    private float[] crosshairMove(long now, float curYawSpd, float curPitchSpd, float yawDelta,
                                  float pitchDelta, float g, boolean engagedProbe,
                                  boolean b9, boolean b10, boolean b11) {
        float wob = idleDrift(now, g, b9, b10);
        float y = yawDelta;
        float p = pitchDelta;
        float p2 = (engagedProbe && Math.abs(p) > g * 0.18f) ? p : driftAim(curPitchSpd, g, b9, b10, b11);   // f_double[75]; m_super(f,f2,f3,bl) line 980
        float r = (float) Math.sqrt(y * y + p2 * p2);                                       // m_while(y, p2) magnitude
        if (r <= DEAD) return new float[]{yawDelta, pitchDelta};                            // f_double[76]
        float k = (b9 ? 0.35f : 0.16f) + (b10 ? 0.22f : 0.58f) + (b11 ? 0.12f : 0.03f);     // f_double[77..82]
        float maxKick = g * (b9 ? 4.8f : 3.1f) * k;                                         // f_double[83],[84]
        float kick = Math.min(maxKick, Math.max(g * 0.92f, r * chMag)) * wob;               // f_double[85]
        float wob2 = (float) Math.sin(wob * Math.PI * 2.0 + chPhase) * g * rng.triangular(1.34f, 1.1f);  // f_double[86],[87]
        float dy = -p2 / r * chDy;
        float dp = y / r * chDp * chDp2;
        y += dy * kick - Math.signum(y) * Math.abs(y) * chDamp * wob;
        if (engagedProbe) p2 += dp * kick + wob2;
        return new float[]{y, p2};
    }

    /** was: WB driftAim helper (m_super(f,f2,f3,bl), line 980) — envelope-driven aim drift magnitude. */
    private float driftAim(float curPitchSpd, float g, boolean b9, boolean b10, boolean b11) {
        float boost = (b9 ? 0.22f : 0.0f) + (b10 ? 0.12f : 0.0f) + (b11 ? 0.14f : 0.0f);
        return rng.triangular(0.16f, 0.38f + boost * 0.08f) * Math.max(g, Math.abs(curPitchSpd));
    }

    /** was: WB.clampEnv(f, f2, f3, bl, bl2) (line 927). */
    private float clampEnv(float f, float f2, float f3, boolean bl, boolean bl2) {
        if (Math.abs(f) <= DEAD) return 0.0f;                                              // f_double[187],[188]
        if (Math.abs(f2) <= DEAD) {
            return NursMath.clamp(f, -f3 * (bl ? 2.4f : (bl2 ? 3.2f : 1.65f)), f3 * (bl ? 2.4f : (bl2 ? 3.2f : 1.65f)));   // f_double[190..192]
        }
        float s = Math.signum(f2);
        if (Math.signum(f) != s && Math.abs(f2) > f3 * 3.0f) {                             // f_double[193]
            float lim = f3 * (bl ? 0.85f : 1.45f);                                         // f_double[194],[195]
            return NursMath.clamp(f, -lim, lim);
        }
        float lim = Math.abs(f2) + f3 * (bl ? 2.8f : (bl2 ? 2.2f : 1.25f));                // f_double[196..198]
        return NursMath.clamp(f, -lim, lim);
    }

    /** was: WB.quantPair(f, d) (line 912) — GCD quantize with forced sign. */
    private float quant(float f, double d) {
        if (Math.abs(f) <= DEAD || d <= 1e-5) return f;
        int n = Math.round(f / (float) d);
        if (n == 0) n = f > 0.0f ? 1 : -1;                                                 // f_double[200],[201]
        return n * (float) d;
    }

    /** was: WB.corridorCheck(now, hypYaw, hypPitch, g, b5, b6, b7, b8) (line 991). */
    private boolean corridorCheck(long now, float hypYaw, float hypPitch, float g, boolean b5, boolean b6,
                                  boolean b7, boolean b8) {
        if (now < envMidDeadline || now < envLongDeadline || hypPitch <= g * 0.46f) return false;   // f_double[31]
        float lim = (b7 && !b8) ? g * 0.42f : g * 0.3f;                                    // f_double[32],[33]
        if (hypYaw < lim && !b6) return false;
        float thr = b8 ? 0.28f : (b5 ? 0.22f : (b6 ? 0.18f : 0.16f));                      // f_double[34..37]
        if (b7 && !b8) thr -= 0.06f;                                                       // f_double[38]
        return rng.bernoulli(NursMath.clamp(thr, 0.08f, 0.12f));                           // f_double[39],[40]
    }

    /** was: WB.validitySearch(...) (line 1135) — candidate scan, mults {0.82,0.66,0.48,0.32,0.18,0,0,0}. */
    private PipelineStageRecords.WbFix validitySearch(SpookyContext ctx, NursTarget target, RotValue current,
                                                      float yaw, float pitch, float curYawSpd, float curPitchSpd,
                                                      float g, double gcd, boolean engagedProbe, boolean b11, boolean b12) {
        float[] mults = {0.82f, 0.66f, 0.48f, 0.32f, 0.18f, 0.0f, 0.0f, 0.0f};             // f_double[174..180]
        for (float m : mults) {
            float dy = NursMath.clamp(yaw * m, -Math.abs(curYawSpd), Math.abs(curYawSpd));   // OOCJ.m_const(m, yaw, curYawSpd-range)
            float dp = b12 ? NursMath.clamp(pitch * m, -Math.abs(curPitchSpd), Math.abs(curPitchSpd)) : 0.0f;   // f_double[180]
            RotValue cand = new RotValue(current.yaw + dy, NursMath.clamp(current.pitch + dp, -90.0f, 90.0f));
            if (ctx.validity(target, cand)) return new PipelineStageRecords.WbFix(dy, dp);
        }
        return new PipelineStageRecords.WbFix(yaw, pitch);
    }

    /** was: WB.spiralFix(...) (line 1111) — iterated spiral escape (up to 8 iterations, f_try[7]=8). */
    private PipelineStageRecords.WbFix spiralFix(SpookyContext ctx, NursTarget target, RotValue current,
                                                 float yaw, float pitch, float curYawSpd, float curPitchSpd,
                                                 double gcd, boolean bl, boolean bl2, boolean bl3) {
        float g = (float) Math.max(gcd, MIN_GCD);
        float y = yaw;
        float p = pitch;
        for (int i = 0; i < 8 && patternHit(y, p, g); i++) {
            float dy = quant(y, curYawSpd);
            float dp = bl ? quant(p, curPitchSpd) : 0.0f;
            float grow = 0.45f + i * 0.055f;                                               // f_double[161],[162]
            float stepY = dy * g * rng.triangular(1.08f, 1.22f + grow);                    // f_double[163],[164]
            float stepP = bl ? dp * g * rng.triangular(1.08f, 1.16f + grow * 0.86f) : 0.0f; // f_double[165..168]
            if (i % 2 == 0 && bl) stepP = -stepP * rng.triangular(0.56f, 1.16f);           // f_double[169],[170]
            y = quant(clampEnv(y + stepY, curYawSpd, g, true, bl3), gcd);
            p = bl ? quant(clampEnv(p + stepP, curPitchSpd, g, true, bl3), gcd) : 0.0f;    // f_double[171]
            RotValue cand = new RotValue(current.yaw + y, NursMath.clamp(current.pitch + p, -90.0f, 90.0f));
            if (bl2 && !bl3 && target != null && !ctx.validity(target, cand)) continue;
            break;
        }
        return new PipelineStageRecords.WbFix(y, p);
    }

    /** was: WB.patternHit(f, f2, f3) (line 1057) — ring-buffer pattern detector. */
    private boolean patternHit(float f, float f2, float f3) {
        int qy = quantClass(f, f3);
        int qp = quantClass(f2, f3);
        if (qy == 0 && qp == 0) return false;                                              // f_static[41]
        int dqy = trackDelta ? qy - lastPatYawQ : 0;                                       // f_static[42]
        int dqp = trackDelta ? qp - lastPatPitchQ : 0;                                     // f_static[43]
        if (recorded && qy == lastPairY && qp == lastPairP) return true;                   // f_static[44]
        if (trackDelta && dqy == lastPatDy && dqp == lastPatDp && Math.abs(qy) + Math.abs(qp) > 3) return true;   // f_try[14]; f_static[45]
        for (int i = 0; i < count; i++) {
            if (bufYawQ[i] == qy && bufPitchQ[i] == qp) return true;                       // f_static[47]
            if (bufDYawQ[i] == dqy && bufDPitchQ[i] == dqp && !(dqy == 0 && dqp == 0)) return true;   // f_static[48]
        }
        return false;                                                                      // f_static[49]
    }

    /** was: WB.record(yawDelta, pitchDelta, g) (m_static, line 1232). */
    private void record(float yawDelta, float pitchDelta, float g) {
        int qy = quantClass(yawDelta, g);
        int qp = quantClass(pitchDelta, g);
        int dqy = trackA ? qy - lastRecQy : 0;                                             // f_static[50]
        int dqp = trackA ? qp - lastRecQp : 0;                                             // f_static[51]
        bufYawQ[head] = qy;
        bufPitchQ[head] = qp;
        bufDYawQ[head] = dqy;
        bufDPitchQ[head] = dqp;
        head = (head + 1) % 14;                                                            // f_static[52]; f_try[15]
        count = Math.min(14, count + 1);                                                   // f_try[16]; f_static[53]
        lastRecQy = qy; lastRecQp = qp; recQy = qy; recQp = qp; recDqy = dqy; recDqp = dqp;
        recorded = true;                                                                   // f_static[54]
    }

    /** was: WB.quantClass(f, f2) (line 1104). */
    private int quantClass(float f, float f2) {
        if (Math.abs(f) <= DEAD) return 0;
        return Math.round(f / f2);
    }

    /** was: WB.dirPick(f, f2) (m_static, line 1257). */
    private float dirPick(float f, float f2) {
        if (Math.abs(f2) > DEAD) return f2 > 0.0f ? 1.0f : -1.0f;                          // f_double[202..205]
        if (Math.abs(f) > DEAD) return f > 0.0f ? 1.0f : -1.0f;                            // f_double[206..209]
        return rng.signf();                                                                // Wj.m_while()
    }
}
