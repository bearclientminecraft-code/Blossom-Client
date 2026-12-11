package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;

/**
 * Movement planner. Faithful port of Nursultan {@code game.runtime.pJ} (produces the {@code pX} record
 * consumed by {@code pF.fullSolve}).
 *
 * <p>Original state slots ({@code pJ.f_super Object[38]}), all kept here:
 * <ul>
 *   <li>[0] = {@code Wj} noise toolkit — held as a {@link NursRng}</li>
 *   <li>[1..4] = {@code int[12]} quantized step ring buffers (yaw, pitch, adjusted yaw, adjusted pitch)</li>
 *   <li>[5..9] = longs: [5] refresh deadline (never written, stays 0), [6]/[7] = window A anchor/end,
 *       [8]/[9] = window B anchor/end</li>
 *   <li>[10..26] = float noise/gain channels (refreshed by the per-frame refresh pass)</li>
 *   <li>[27] = pattern index 0..4, [28] = previous pattern, [29] = ring index, [30] = ring count,
 *       [31..34] = last quantized/adjusted steps, [35] = "has reference step" flag,
 *       [36]/[37] = boolean flags (Bernoulli-derived)</li>
 * </ul>
 *
 * <p>All numeric literals are resolved from {@code pJ.ntfClinit} ({@code f_transient}, {@code f_try},
 * {@code f_long}, {@code f_static}, {@code f_protected}); the original array index is noted on each.
 *
 * <p>Assumption (class not present in the decompile batch): {@code py(f7, f8)} exposes
 * {@code m_while()} = first ctor arg (yaw) and {@code m_super()} = second (pitch); the obfuscator's
 * accessor-to-field mapping for {@code pX} itself is pinned by {@code pF.fullSolve} (see
 * {@link PipelineStageRecords}). The {@code BlockText} string decoder and the {@code int}/{@code long}
 * hash scramblers of the original are omitted (dead obfuscation scaffolding).
 */
// was: pJ
final class PJPlanner {

    private static final int RING_SIZE = 12;             // was: f_long[0..3] (arrays), [12], [13]
    private static final int PATTERN_COUNT = 5;          // was: f_long[9]
    private static final int RELAX_ITERATIONS = 7;       // was: f_long[10]
    private static final int COLLIDE_STEP_SUM = 3;       // was: f_long[11]

    private final NursRng rng = new NursRng();           // was: f_super[0] = Wj
    private final int[] yawHist = new int[RING_SIZE];        // was: f_super[1]
    private final int[] pitchHist = new int[RING_SIZE];      // was: f_super[2]
    private final int[] yawAdjHist = new int[RING_SIZE];     // was: f_super[3]
    private final int[] pitchAdjHist = new int[RING_SIZE];   // was: f_super[4]

    private long refreshDeadline;                        // was: f_super[5] (never written — gate always open)
    private long windowAnchorA;                          // was: f_super[6]
    private long windowEndA;                             // was: f_super[7]
    private long windowAnchorB;                          // was: f_super[8]
    private long windowEndB;                             // was: f_super[9]

    private float gainYawBase;                           // was: f_super[10]
    private float gainPitchBase;                         // was: f_super[11]
    private float noiseYawMic;                           // was: f_super[12]
    private float noisePitchMic;                         // was: f_super[13]
    private float noiseYawLow;                           // was: f_super[14]
    private float noisePitchLow;                         // was: f_super[15]
    private float noiseYawWide;                          // was: f_super[16]
    private float noisePitchWide;                        // was: f_super[17]
    private float accelYaw;                              // was: f_super[18]
    private float accelPitch;                            // was: f_super[19]
    private float accelYawWide;                          // was: f_super[20]
    private float accelPitchWide;                        // was: f_super[21]
    private float spiralGain;                            // was: f_super[22] (reset 1.0, never refreshed)
    private float spiralCouple;                          // was: f_super[23] (reset 1.0, never refreshed)
    private float windowNoise;                           // was: f_super[24]
    private float biasKick;                              // was: f_super[25]
    private float phase;                                 // was: f_super[26]

    private int pattern;                                 // was: f_super[27]
    private int prevPattern = -1;                        // was: f_super[28] (ctor preset f_long[4] = (byte)255 = -1)
    private int ringIndex;                               // was: f_super[29]
    private int ringCount;                               // was: f_super[30]
    private int lastYawQ;                                // was: f_super[31]
    private int lastPitchQ;                              // was: f_super[32]
    private int lastYawAdj;                              // was: f_super[33]
    private int lastPitchAdj;                            // was: f_super[34]
    private boolean hasRef;                              // was: f_super[35]
    private boolean flipFlag;                            // was: f_super[36]
    private boolean burstFlag;                           // was: f_super[37]

    /** was: pJ() ctor — arrays + presets f_super[10]=[11]=[23]=[24]=[25]=1.0, f_super[28]=-1. */
    PJPlanner() {
        gainYawBase = 1.0f;                              // f_transient[0]
        gainPitchBase = 1.0f;                            // f_transient[1]
        spiralCouple = 1.0f;                             // f_transient[2]
        windowNoise = 1.0f;                              // f_transient[3]
        biasKick = 1.0f;                                 // f_transient[4]
    }

    /** was: pJ.m_super() — full reset. */
    public void reset() {
        refreshDeadline = 0L;                            // f_protected[0]
        windowAnchorA = 0L;                              // f_protected[1]
        windowEndA = 0L;                                 // f_protected[2]
        windowAnchorB = 0L;                              // f_protected[3]
        windowEndB = 0L;                                 // f_protected[4]
        gainYawBase = 1.0f;                              // f_transient[5]
        gainPitchBase = 1.0f;                            // f_transient[6]
        noiseYawMic = 0.0f; noisePitchMic = 0.0f;        // f_transient[7], [8]
        noiseYawLow = 0.0f; noisePitchLow = 0.0f;        // f_transient[9], [10]
        noiseYawWide = 0.0f; noisePitchWide = 0.0f;      // f_transient[11], [12]
        accelYaw = 0.0f; accelPitch = 0.0f;              // f_transient[13], [14]
        accelYawWide = 0.0f; accelPitchWide = 0.0f;      // f_transient[15], [16]
        spiralGain = 0.0f;                               // f_transient[17]
        spiralCouple = 1.0f;                             // f_transient[18]
        windowNoise = 1.0f;                              // f_transient[19]
        biasKick = 1.0f;                                 // f_transient[20]
        phase = 0.0f;                                    // f_transient[21]
        pattern = 0;                                     // f_static[0]
        prevPattern = -1;                                // f_long[5] = (byte)255
        ringIndex = 0; ringCount = 0;                    // f_static[1], [2]
        lastYawQ = 0; lastPitchQ = 0;                    // f_static[3], [4]
        lastYawAdj = 0; lastPitchAdj = 0;                // f_static[5], [6]
        hasRef = false; flipFlag = false; burstFlag = false;   // f_static[7..9]
        for (int i = 0; i < RING_SIZE; ++i) {            // f_long[6]
            yawHist[i] = 0; pitchHist[i] = 0;            // f_static[11], [12]
            yawAdjHist[i] = 0; pitchAdjHist[i] = 0;      // f_static[13], [14]
        }
        rng.reset();                                     // ((Wj) f_super[0]).m_super()
    }

    /**
     * was: pJ.m_super(float, float, float, float, float, float, boolean, boolean, boolean, boolean, boolean)
     * (line 955) — the main plan step.
     *
     * @param yawDiff       yaw delta to cover          (was: var1_1)
     * @param pitchDiff     pitch delta to cover        (was: var2_2)
     * @param g             clamped GCD step            (was: var3_3)
     * @param proximity     pF proximity score          (was: var4_4)
     * @param vertEnvelope  pF vertical-bias envelope   (was: var5_5)
     * @param vertBias      pF vertical bias angle      (was: var6_6)
     * @param bl            caller flag 1               (was: var7_7)
     * @param bl2           caller flag 2               (was: var8_8)
     * @param bl3           caller flag 3               (was: var9_9)
     * @param bl4           caller flag 4 ("close" A)   (was: var10_10)
     * @param bl5           caller flag 5 ("close" B)   (was: var11_11)
     */
    public PipelineStageRecords.PXResult plan(float yawDiff, float pitchDiff, float g, float proximity,
                                              float vertEnvelope, float vertBias, boolean bl, boolean bl2,
                                              boolean bl3, boolean bl4, boolean bl5) {
        long now = System.currentTimeMillis();           // var17_12
        refresh(now, proximity, vertEnvelope, vertBias, bl, bl2, bl3, bl4, bl5);
        float absYaw = Math.abs(yawDiff);                // var19_13
        float absPitch = Math.abs(pitchDiff);            // var20_14
        boolean close = bl4 || bl5;                      // var21_15 — f_static[15]/[16]
        float intensity = NursMath.clamp(                // var22_16 — f_transient[22..25]
            (absYaw + absPitch * 1.45f) / 34.0f, 0.0f, 1.0f);
        float proxBlend = NursMath.clamp(                // var23_17 — f_transient[26..31]
            proximity * 0.72f + vertEnvelope * 0.82f + (bl2 ? 0.35f : 0.0f), 0.0f, 1.65f);
        float windowA = windowProgress(now);             // var24_18
        float profileA = profileA(windowA);              // var25_19
        float profileB = profileB(windowA);              // var26_20
        float breathe = breathe(windowA);                // var27_21
        float rampB = rampB(now);                        // var28_22
        float oscNow = osc(now);                         // var29_23
        float biasA = close ? 0.64f : 1.0f;              // var30_24 — f_transient[32]/[33]

        float yawGain = gainYawBase + noiseYawMic * profileA * biasA  // var31_25 — f_double[49..52]
            + noiseYawWide * rampB - noiseYawLow * profileB;
        float pitchGain = gainPitchBase - noisePitchMic * profileA * 0.72f    // var32_26 — f_double[53..57]
            + oscNow * noisePitchMic * 0.34f + noisePitchWide * rampB - noisePitchLow * profileB;
        float yawAccel = accelYaw * g * accelPitch * proxBlend * intensity * biasA;      // var33_27 — f_double[58]/[59]
        float pitchAccel = -biasKick * g * accelPitch * proxBlend * intensity            // var34_28 — f_double[60]/[61]
            * (close ? 0.58f : 1.0f);                                                    // f_transient[36]/[37]
        float yawNoise = noiseA(now, true) * g * accelYawWide * intensity * biasA;       // var35_29 — f_double[62]
        float pitchNoise = noiseA(now, false) * g * accelPitchWide * intensity;          // var36_30 — f_double[63]
        float spiralGainTerm = g * spiralGain * proxBlend                                // var37_31 — f_double[64]
            * NursMath.clamp(0.35f + intensity, 0.0f, 1.25f) * breathe * biasA;          // f_transient[38..40]

        float radius = (float) Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff);     // var38_32
        float spiralYaw;                                 // var15_34
        float spiralPitch;                               // var16_33
        if (radius > 1.0E-4f) {                          // f_transient[41]
            spiralPitch = -pitchDiff / radius * biasKick;              // f_double[65]
            spiralYaw = yawDiff / radius * biasKick * spiralCouple;    // f_double[66]/[67]
        } else {
            spiralPitch = biasKick;                                    // f_double[68]
            spiralYaw = -biasKick * spiralCouple;                      // f_double[69]/[70]
        }
        if (absYaw > 54.0f) {                            // f_transient[42..45]
            yawAccel *= 0.42f;
            yawNoise *= 0.55f;
            spiralGainTerm *= 0.62f;
        }

        float yawStep = yawDiff * yawGain + yawAccel + yawNoise + spiralYaw * spiralGainTerm;    // var39_35
        float pitchStep = pitchDiff * pitchGain + pitchAccel + pitchNoise + spiralPitch * spiralGainTerm;  // var40_36
        float[] relaxed = relax(yawStep, pitchStep, yawDiff, pitchDiff, g, intensity, close);    // var41_37
        yawStep = relaxed[0];                            // py.m_while()
        pitchStep = relaxed[1];                          // py.m_super()
        record(yawStep, pitchStep, g);

        float minYawShare = close ? 0.94f : (bl ? 0.8f : 0.86f);        // var14_38 — f_transient[46..48]
        float minPitchShare = close ? 0.88f : (bl ? 0.7f : 0.78f);      // var13_39 — f_transient[49..51]
        float maxYawShare = close ? 1.14f : (bl ? 1.18f : 1.24f);       // var12_40 — f_transient[52..54]
        float maxPitchShare = close ? 1.1f : (bl ? 1.14f : 1.18f);      // var42_41 — f_transient[55..57]
        boolean breakSmoothing = (rampB > 0.36f && flipFlag)            // var43_42 — f_transient[58]/[59], slots 36/37
            || (breathe > 0.55f && burstFlag);
        boolean outputBurst = breakSmoothing && (close || bl3 || intensity > 0.34f);   // var44_43 — f_transient[60]
        float yawJerkScale = NursMath.clamp(                            // f_double[73], f_transient[61..65]
            windowNoise + rampB * 0.72f + Math.max(profileA, 0.0f) * 0.44f, 0.76f, 2.15f);
        float pitchJerkScale = NursMath.clamp(                          // f_double[74], f_transient[66..70]
            windowNoise * 0.88f + rampB * 0.44f + Math.abs(oscNow) * 0.28f, 0.66f, 1.75f);
        // pX ctor arg order (yawDelta, pitchDelta, minYawShare, minPitchShare, maxYawShare, maxPitchShare,
        // yawJerkScale, pitchJerkScale, breakSmoothing, outputBurst) remapped onto the pinned PXResult record.
        return new PipelineStageRecords.PXResult(minYawShare, minPitchShare, maxYawShare, maxPitchShare,
            yawStep, pitchStep, outputBurst, breakSmoothing, yawJerkScale, pitchJerkScale);
    }

    /**
     * was: pJ.m_super(long, float, float, float, boolean×5) (line 808) — per-frame refresh pass.
     * Refresh arg mapping: (now, proximity, vertEnvelope, vertBias, bl, bl2, bl3, bl4=close A, bl5=close B).
     */
    private void refresh(long now, float prox, float vertEnv, float vertBias,
                         boolean bl, boolean bl2, boolean bl3, boolean bl4, boolean bl5) {
        boolean close = bl4 || bl5;                      // var11_10 — f_static[23]/[24]
        if (now < refreshDeadline) {                     // f_double[75] = slot 5 (never written, stays 0)
            return;
        }
        prevPattern = pattern;                           // f_double[76]/[77] = slots 27/28
        pattern = choosePattern();                       // f_double[78] = slot 27
        float biasSign = Math.abs(vertBias) > 0.45f ? Math.signum(vertBias) : 0.0f;   // f_transient[71..73]
        float kick;
        if (biasSign != 0.0f) {
            if (rng.bernoulli(0.16f + vertEnv * 0.62f)) {          // f_transient[74]/[75]
                kick = -biasSign;
            } else if (rng.bernoulli(0.62f + vertEnv * 0.12f)) {   // f_transient[76]/[77]
                kick = -biasKick;
            } else {
                kick = rng.signf();
            }
        } else {
            kick = rng.bernoulli(0.62f + vertEnv * 0.12f) ? -biasKick : rng.signf();
        }
        biasKick = kick;                                 // f_double[83] = slot 25
        float load = prox * 0.62f + vertEnv * 0.92f      // var15_18 — f_transient[78..83]
            + (bl2 ? 0.42f : 0.0f) + (bl3 ? 0.26f : 0.0f);
        gainYawBase = noiseAdjust(gainYawBase,           // f_double[84]/[85] = slot 10 — f_transient[84..89]
            close ? 0.96f : (bl ? 0.82f : 0.88f), close ? 1.08f : 1.1f, 0.045f);
        gainPitchBase = noiseAdjust(gainPitchBase,       // f_double[86]/[87] = slot 11 — f_transient[90..95]
            close ? 0.9f : (bl ? 0.74f : 0.82f), 1.03f, 0.04f);
        noiseYawMic = rng.triangular(0.08f, 0.25f + load * 0.09f);      // f_double[89] — f_transient[96..98]
        noisePitchMic = rng.triangular(0.04f, 0.18f + load * 0.06f);    // f_double[91] — f_transient[99..101]
        noiseYawLow = rng.triangular(0.06f, close ? 0.13f : 0.22f);     // f_double[93] — f_transient[102..104]
        noisePitchLow = rng.triangular(0.04f, close ? 0.1f : 0.18f);    // f_double[95] — f_transient[105..107]
        noiseYawWide = rng.triangular(0.7f, 3.6f + load * 1.55f);       // f_double[97] — f_transient[108..110]
        noisePitchWide = rng.triangular(0.26f, 1.65f + load * 0.84f);   // f_double[99] — f_transient[111..113]
        accelYaw = rng.triangular(0.42f, 1.55f + load * 0.58f);         // f_double[101] — f_transient[114..116]
        accelPitch = rng.triangular(0.14f, 0.82f + load * 0.28f);       // f_double[103] — f_transient[117..119]
        accelYawWide = rng.triangular(1.15f, 4.7f + load * 2.3f);       // f_double[105] — f_transient[120..122]
        accelPitchWide = rng.triangular(0.35f, 1.18f + load * 1.08f);   // f_double[107] — f_transient[123..125]
        // f_super[22] is intentionally NOT refreshed (reset-only, cf. original).
        windowNoise = rng.triangular((bl3 || close) ? 1.08f : 0.82f,    // f_double[109] — f_transient[125..128]
            (bl3 || close) ? 1.72f : 1.36f);
        phase = rng.uniform(0.0f, (float) Math.PI * 2);                 // f_double[111] — f_transient[129]/[130]
        flipFlag = rng.bernoulli((bl3 || close) ? 0.46f : 0.3f);        // f_double[113] — f_transient[131]/[132]
        windowAnchorA = now;                                            // f_double[114] = slot 6
        windowEndA = now + (long) rng.triangular(bl3 ? 62.0f : 84.0f,   // f_double[116] — f_transient[133..136]
            close ? 145.0f : 230.0f);
        windowAnchorB = now + (long) rng.triangular(bl3 ? 54.0f : 78.0f,  // f_double[118] — f_transient[137..140]
            close ? 155.0f : 250.0f);
        if (now >= windowEndB) {                                        // f_double[119] = slot 9
            if (rng.bernoulli((bl3 || bl4) ? 0.44f : 0.26f)) {          // f_transient[141]/[142]
                boolean flip = rng.bernoulli((bl4 || bl5) ? 0.76f : 0.54f);   // f_transient[143]/[144]
                noiseYawWide = flip ? rng.triangular(0.1f, 0.28f)       // f_double[124] — f_transient[145..148]
                    : -rng.triangular(0.07f, 0.18f);
                noisePitchWide = flip ? rng.triangular(0.05f, 0.16f)    // f_double[127] — f_transient[149..152]
                    : -rng.triangular(0.04f, 0.13f);
                flipFlag = flip && rng.bernoulli(0.62f);                // f_double[129] — f_transient[153]
                windowAnchorB = now;                                    // f_double[130] = slot 8
                windowEndB = now + (long) rng.triangular(0.62f,         // f_double[132] — f_transient[154..156]
                    bl4 ? 86.0f : 118.0f);
            }
        }
    }

    /** was: pJ.m_while() (line 1134) — pick a pattern 0..4 avoiding an immediate repeat. */
    private int choosePattern() {
        int n = rng.intInclusive(0, 4);                  // f_static[27], f_long[7]
        if (n == prevPattern) {                          // f_double[134] = slot 28
            n = (n + rng.intInclusive(1, 4)) % PATTERN_COUNT;   // f_static[28], f_long[8]/[9]
        }
        return n;
    }

    /** was: pJ.m_static(long) (line 1256) — window A progress in [0,1] (1.0 before the window opens). */
    private float windowProgress(long now) {
        if (windowEndA <= windowAnchorA) {               // f_double[139]/[140] = slots 7/6
            return 1.0f;                                 // f_transient[158]
        }
        return NursMath.clamp((float) (now - windowAnchorA)    // f_double[141..143]
            / (float) (windowEndA - windowAnchorA), 0.0f, 1.0f);   // f_transient[159]/[160]
    }

    /** was: pJ.m_static(float) (line 1237) — gain profile A, switched by the pattern index. */
    private float profileA(float f) {
        float x = NursMath.clamp(f, 0.0f, 1.0f);         // f_transient[161]/[162]
        switch (pattern) {                               // f_double[144] = slot 27
            case 0:
                return 0.78f * (1.0f - (float) Math.pow(x, 0.42))    // f_transient[163..165], f_try[0]/[1]
                    - 0.22f * (float) Math.sin(x * Math.PI);
            case 1:
                return -0.34f * (1.0f - x) + 0.92f * (float) Math.pow(x, 2.2);   // f_transient[166..168], f_try[2]
            case 2:
                return (float) Math.sin(x * Math.PI * 2.15 + phase) * 0.58f;     // f_try[3]/[4], f_transient[169]
            case 3:
                if (x < 0.36f) {                             // f_transient[170..175]
                    return -0.54f + x * 0.72f;
                }
                if (x < 0.72f) {
                    return 0.84f;
                }
                return -0.18f;
            default:
                return (float) Math.sin((x * 1.35f + 0.18f) * Math.PI + phase) * 0.66f;  // f_transient[176..178], f_try[5]
        }
    }

    /** was: pJ.m_while(float) (line 1164) — gain profile B, switched by the pattern index. */
    private float profileB(float f) {
        float x = NursMath.clamp(f, 0.0f, 1.0f);         // f_transient[179]/[180]
        switch (pattern) {                               // f_double[147] = slot 27
            case 1:
                return NursMath.clamp(1.0f - x * 2.7f, 0.0f, 1.0f);      // f_transient[181..184]
            case 3:
                if (x < 0.34f) {                             // f_transient[185..193]
                    return NursMath.clamp(1.0f - x * 2.1f, 0.0f, 1.0f);
                }
                return NursMath.clamp((x - 0.76f) * 3.8f, 0.0f, 1.0f);
            default:
                return NursMath.clamp((float) Math.sin(x * Math.PI * 2.0 + phase) * 0.38f,  // f_try[6]/[7]
                    0.0f, 1.0f);                             // f_transient[194..196]
        }
    }

    /** was: pJ.m_super(float) (line 1122) — breathing amplitude over the window progress. */
    private float breathe(float f) {
        float x = NursMath.clamp(f, 0.0f, 1.0f);         // f_transient[197]/[198]
        float s = (float) Math.sin(x * Math.PI);         // f_try[8]
        float amp = 1.0f + (float) Math.sin(x * Math.PI * (pattern + 1.35f) + phase) * 0.34f;  // f_transient[199..201]
        if (pattern == 0) {                              // f_double[151] = slot 27
            s = (float) Math.pow(1.0f - x, 0.62) * 0.72f + s * 0.34f;   // f_try[10], f_transient[202..204]
        } else if (pattern == 1) {
            s = (float) Math.pow(x, 1.65) * 0.84f + s * 0.22f;          // f_try[11], f_transient[205..206]
        }
        return NursMath.clamp(s * amp, 0.0f, 1.0f);      // f_transient[207]/[208]
    }

    /** was: pJ.m_while(long) (line 1152) — window B sine ramp (0 until the window closes). */
    private float rampB(long now) {
        if (now < windowAnchorB) {                       // f_double[153] = slot 8
            return 0.0f;                                 // f_transient[209]
        }
        if (now < windowEndB) {                          // f_double[154] = slot 9
            return 0.0f;
        }
        float t = NursMath.clamp((float) (now - windowAnchorB)     // f_double[155..157], f_protected[5]=1L
            / (float) Math.max(1L, windowEndB - windowAnchorB), 0.0f, 1.0f);   // f_transient[210]/[211]
        return NursMath.clamp((float) Math.sin(t * Math.PI), 0.0f, 1.0f);  // f_try[12], f_transient[212]/[213]
    }

    /** was: pJ.m_super(long) (line 1096) — dual-sine oscillator of the raw clock. */
    private float osc(long now) {
        float a = (float) Math.sin(now * 0.021f + phase);          // f_transient[214], f_double[158]
        float b = (float) Math.sin(now * 0.047f + phase * 1.7f);   // f_transient[215]/[216], f_double[159]
        return NursMath.clamp(a * 0.65f + b * 0.35f, -1.0f, 1.0f); // f_transient[217..220]
    }

    /** was: pJ.m_super(long, boolean) (line 690) — axis-selectable dual-sine noise. */
    private float noiseA(long now, boolean axisHi) {
        float freq = axisHi ? 0.067f : 0.052f;           // f_transient[221]/[222]
        float a = (float) Math.sin(now * freq + phase);            // f_double[160]
        float b = (float) Math.sin(now * (freq * 1.91f) + phase * (axisHi ? 1.43f : 0.81f));  // f_transient[223..225]
        float gate = b > 0.0f ? 0.32f : -0.32f;                    // f_transient[226..228]
        return NursMath.clamp(a * 0.58f + b * 0.28f + gate, -1.0f, 1.0f);   // f_transient[229..232]
    }

    /** was: pJ.m_super(float, float, float, float) (line 698) — re-noise a gain channel inside its band. */
    private float noiseAdjust(float current, float lo, float hi, float eps) {
        float v = rng.triangular(lo, hi);                // Wj.m_while(f2, f3)
        if (Math.abs(v - current) < eps) {
            v += rng.signf() * rng.triangular(eps, eps * 3.4f);    // Wj.m_while() × Wj.m_while(f4, f4·3.4)
        }
        return NursMath.clamp(v, lo, hi);
    }

    /**
     * was: pJ.m_super(float, float, float, float, float, float, boolean) (line 706) — relaxation loop.
     * Args: (yawStep, pitchStep, yawDiff, pitchDiff, g, intensity, close). Returns py(yaw, pitch).
     */
    private float[] relax(float yawStep, float pitchStep, float yawDiff, float pitchDiff,
                          float g, float intensity, boolean close) {
        float fy = yawStep;
        float fp = pitchStep;
        for (int i = 0; i < RELAX_ITERATIONS && collides(fy, fp, g); ++i) {
            float yawSign = signGate(fy, yawDiff);       // m_while(f7, f3)
            float pitchSign = signGate(fp, pitchDiff);   // m_while(f8, f4)
            float ramp = 0.75f + i * 0.34f + intensity * 0.75f;    // f_transient[233..235]
            float yawKick = yawSign * g * rng.triangular(0.65f, 2.15f + ramp)    // f_transient[238]/[239]
                * (close ? 0.66f : 1.0f);                        // f_transient[236]/[237]
            float pitchKick = pitchSign * g * rng.triangular(0.28f, 1.32f + ramp * 0.44f)  // f_transient[240..242]
                * (close ? 0.58f : 1.0f);                        // f_transient[243]/[244]
            if ((i & 1) == 1) {                          // (i & f_static[31]) == f_static[32] — odd i
                pitchKick = -pitchKick * rng.triangular(0.55f, 1.18f);   // f_transient[245]/[246]
            }
            fy = relaxClamp(fy + yawKick, yawDiff, g, true, close);    // f_static[33]
            fp = relaxClamp(fp + pitchKick, pitchDiff, g, false, close);   // f_static[34]
        }
        return new float[]{fy, fp};
    }

    /** was: pJ.m_while(float, float) (line 1142) — step sign from the diff, random tie-break. */
    private float signGate(float step, float diff) {
        if (Math.abs(diff) > 1.0E-4f) {                  // f_transient[263]
            return diff > 0.0f ? 1.0f : -1.0f;           // f_transient[264..266]
        }
        if (Math.abs(step) > 1.0E-4f) {                  // f_transient[267]
            return step > 0.0f ? 1.0f : -1.0f;           // f_transient[268..270]
        }
        return rng.signf();                              // Wj.m_while()
    }

    /** was: pJ.m_super(float, float, float, boolean, boolean) (line 1106) — post-kick clamp. */
    private float relaxClamp(float value, float diff, float g, boolean yawAxis, boolean close) {
        if (Math.abs(diff) <= 1.0E-4f) {                 // f_transient[247]
            float lim = g * (yawAxis ? 3.0f : 1.8f);     // f_transient[248..251]
            return NursMath.clamp(value, -lim, lim);
        }
        float sign = Math.signum(diff);
        if (Math.signum(value) != sign && Math.abs(diff) > g * 2.5f) {   // f_transient[252]
            float lim = g * (yawAxis ? 1.1f : 0.85f);    // f_transient[253..256]
            return NursMath.clamp(value, -lim, lim);
        }
        float share = close ? (yawAxis ? 1.14f : 1.1f)   // f_transient[257..260]
            : (yawAxis ? 1.24f : 1.18f);
        float pad = g * (yawAxis ? 2.4f : 1.35f);        // f_transient[261]/[262]
        return NursMath.clamp(value, -Math.abs(diff) * share - pad, Math.abs(diff) * share + pad);
    }

    /** was: pJ.m_super(float, float) (line 1089) — quantize a step onto the GCD grid. */
    private int quantize(float step, float grid) {
        if (Math.abs(step) <= 1.0E-4f) {                 // f_transient[271]
            return 0;                                    // f_static[49]
        }
        return Math.round(step / grid);
    }

    /** was: pJ.m_while(float, float, float) (line 1178) — record the step into the ring buffers. */
    private void record(float yawStep, float pitchStep, float g) {
        int qy = quantize(yawStep, g);
        int qp = quantize(pitchStep, g);
        int adjY = hasRef ? qy - lastYawQ : 0;           // f_double[180]/[181], f_static[44]
        int adjP = hasRef ? qp - lastPitchQ : 0;         // f_double[182]/[183], f_static[45]
        yawHist[ringIndex] = qy;                         // f_double[184]/[185]
        pitchHist[ringIndex] = qp;                       // f_double[186]/[187]
        yawAdjHist[ringIndex] = adjY;                    // f_double[188]/[189]
        pitchAdjHist[ringIndex] = adjP;                  // f_double[190]/[191]
        ringIndex = (ringIndex + 1) % RING_SIZE;         // f_double[192]/[193], f_long[12]
        ringCount = Math.min(RING_SIZE, ringCount + 1);  // f_double[194]/[195], f_long[13]
        lastYawQ = qy;                                   // f_double[196]
        lastPitchQ = qp;                                 // f_double[197]
        lastYawAdj = adjY;                               // f_double[198]
        lastPitchAdj = adjP;                             // f_double[199]
        hasRef = true;                                   // f_double[200], f_static[48]
    }

    /** was: pJ.m_super(float, float, float) (line 1042) — does the quantized step collide with recent history? */
    private boolean collides(float yawStep, float pitchStep, float g) {
        int qy = quantize(yawStep, g);
        int qp = quantize(pitchStep, g);
        if (qy == 0 && qp == 0) {                        // f_static[35]
            return false;
        }
        int adjY = hasRef ? qy - lastYawQ : 0;           // f_double[165]/[166], f_static[36]
        int adjP = hasRef ? qp - lastPitchQ : 0;         // f_double[167]/[168], f_static[37]
        if (hasRef && qy == lastYawQ && qp == lastPitchQ) {    // f_double[169..171], f_static[38]
            return true;
        }
        if (hasRef && (adjY != 0 || adjP != 0)           // f_double[172..174], f_static[39]
            && adjY == lastYawAdj && adjP == lastPitchAdj
            && Math.abs(qy) + Math.abs(qp) > COLLIDE_STEP_SUM) {   // f_long[11]
            return true;
        }
        for (int i = 0; i < ringCount; ++i) {            // f_double[175] = slot 30
            if (yawHist[i] == qy && pitchHist[i] == qp) {          // f_double[176]/[177], f_static[41]
                return true;
            }
            if (yawAdjHist[i] == adjY && pitchAdjHist[i] == adjP   // f_double[178]/[179], f_static[42]
                && !(adjY == 0 && adjP == 0)) {
                return true;
            }
        }
        return false;                                    // f_static[43]
    }
}
