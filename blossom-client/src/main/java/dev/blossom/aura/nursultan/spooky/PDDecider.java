package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Port of Nursultan {@code game.runtime.pD} — the early-exit "burst" decider pF consults before its
 * full solve; the returned {@link PipelineStageRecords.PDEarly} flag gates pF's shortcut adoption.
 *
 * <p>Behavior: while cold (cooldown drained, no trigger) the target rotation passes through
 * unchanged with {@code tookShortcut=false}; a shortcut trigger (on-box with large yaw error, a yaw
 * sign flip, or a large vertical bias) seeds a jitter envelope and a burst of {@code steps} active
 * ticks during which shaped yaw/pitch steps are emitted (per-mode sine/wobble envelopes, mode
 * 0..4), anchored to the remembered last step, until the cooldown drains again.
 *
 * <p>Instance slots ({@code pD.f_super Object[17]}): [0]=Wj rng, [1]/[2]=remembered yaw/pitch step,
 * [3]/[4]=yaw/pitch drift base, [5]/[6]=yaw/pitch amplitude, [7]/[8]=yaw/pitch wobble, [9]=burst
 * direction sign, [10]=sine phase, [11]=last yaw sign, [12]=cooldown counter, [13]=step counter,
 * [14]=steps total, [15]=mode, [16]=has-remembered latch.
 *
 * <p>Deviation: CFR's block-label reconstruction of the main solve was ambiguous around the
 * cooldown decrement (breaks into nested labeled blocks); resolved here to "decrement on every
 * active tick" — the only reading under which the decider actually rests between bursts and all
 * locals stay defined on every path.
 */
// was: pD
final class PDDecider {

    /** was: f_long (float[147]) — ntfClinit-transcribed constant pool. */
    private static final float[] F_LONG = {
        // 0-9
        0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f,
        // 10-19
        0.0f, 0.0f, 54.0f, 16.0f, 22.0f, 18.0f, 18.0f, 0.0f, 0.0f, 0.48f,
        // 20-29
        0.34f, 0.12f, 0.0f, 0.1f, 0.0f, 0.0f, 1.0f, -0.08f, 0.16f, 0.03f,
        // 30-39
        0.14f, 0.62f, 0.84f, 0.55f, 0.78f, 2.35f, 4.7f, 0.41f, 0.55f, 0.45f,
        // 40-49
        -0.8f, 0.8f, 0.35f, 0.0f, 1.0f, 0.42f, 26.0f, 48.0f, 0.54f, 0.92f,
        // 50-59
        10.0f, 22.0f, 0.46f, 0.82f, 1.18f, 1.65f, 7.0f, 0.42f, 0.34f, 12.0f,
        // 60-69
        0.94f, 12.0f, 0.94f, 3.5f, 0.86f, 3.5f, 0.86f, -90.0f, 90.0f, 1.6232324f,
        // 70-79
        1.9373773f, 1.1736283f, 1.6737733f, 0.32f, 0.0f, 0.18f, 0.0f, 0.16f, 0.0f, 0.0f,
        // 80-89
        1.35f, 0.42f, 0.56f, 0.76f, 0.92f, 0.04f, 0.16f, 0.26f, 0.58f, 0.02f,
        // 90-99
        0.1f, 1.4f, 6.8f, 2.2f, 0.85f, 4.1f, 2.6f, 8.0f, 0.0f, 1.4f,
        // 100-109
        0.8f, 3.4f, 0.22f, 1.25f, 0.0f, 2.0f, 0.82f, 0.96f, 1.25f, 1.7f,
        // 110-119
        1.04f, 1.18f, 0.72f, 0.9f, 1.25f, 1.75f, 0.58f, 0.82f, 1.35f, 1.9f,
        // 120-129
        18.0f, 0.58f, 1.0E-4f, 0.52f, 1.0f, 0.0f, 1.0f, 0.0f, 1.0f, 1.0f,
        // 130-139
        0.42f, 1.0f, 0.45f, 0.72f, 0.45f, 1.7f, 0.55f, 0.0f, 0.0f, 0.0f,
        // 140-146
        0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f
    };

    /** was: f_while (double[7]). */
    private static final double[] F_WHILE = { Math.PI, Math.PI, Math.PI, 0.58, 0.72, Math.PI, Math.PI };

    /** was: f_static (boolean[28]); read as int 0/1 where numeric (helper {@link #st}). */
    private static final boolean[] F_STATIC = {
        false, false, false, false, false, false, true, false, true, false,   // 0-9
        true, false, true, true, true, false, false, true, true, true,        // 10-19
        true, false, false, false, false, false, false, false                 // 20-27
    };

    /** was: f_try (byte[29]); 255 decodes to -1. */
    private static final byte[] F_TRY = {
        (byte) 255, 2, 4, 5, 2, 4, 4, 3, 5, 7,                                // 0-9
        2, 3, 4, 17, 2, 3, 4, 5, 6, 7,                                        // 10-19
        8, 9, 10, 11, 12, 13, 14, 15, 16                                      // 20-28
    };

    /** was: boolean f_static[N] used where the original expected int N (obfuscator collapsed 0/1 into the pool). */
    private static int st(int i) {
        return F_STATIC[i] ? 1 : 0;
    }

    private final NursRng rng = new NursRng();   // was: f_super[0] = Wj

    private float lastYawStep;      // was: f_super[1]
    private float lastPitchStep;    // was: f_super[2]
    private float yawDrift;         // was: f_super[3]
    private float pitchDrift;       // was: f_super[4]
    private float yawAmp;           // was: f_super[5]
    private float pitchAmp;         // was: f_super[6]
    private float yawWobble;        // was: f_super[7]
    private float pitchWobble;      // was: f_super[8]
    private float dirSign;          // was: f_super[9]
    private float sinePhase;        // was: f_super[10]
    private int lastSign;           // was: f_super[11]
    private int cooldown;           // was: f_super[12]
    private int step;               // was: f_super[13]
    private int steps;              // was: f_super[14]
    private int mode;               // was: f_super[15]
    private boolean remembered;     // was: f_super[16]

    /**
     * was: pD.m_super(cg, cg, float, float, float, boolean, boolean, boolean, boolean, float, float)
     * (line 464) — the main solve. Argument mapping pinned by pF: (from, to, g, proximity, vertBias,
     * eyeToBox, f11, f9, f8, yawSpeedIn, pitchSpeedIn).
     */
    PipelineStageRecords.PDEarly solve(RotValue from, RotValue to, float g, float proximity,
                                       float vertBias, boolean eyeToBox, boolean f11, boolean f9,
                                       boolean f8, float yawSpeedIn, float pitchSpeedIn) {
        float yawDelta = RotUtil.yawDelta(from.yaw, to.yaw);            // was: Wo.m_super(from.m_protected(), to.m_protected())
        float pitchDelta = to.pitch - from.pitch;                       // was: to.m_super() - from.m_super()
        float absYaw = Math.abs(yawDelta);
        int sign = yawDelta > F_LONG[10] ? st(6) : (yawDelta < F_LONG[11] ? F_TRY[0] : st(7));
        boolean signFlip = lastSign != 0 && sign != 0 && sign != lastSign;
        boolean shortcut = eyeToBox
            && (absYaw > F_LONG[12] - proximity * F_LONG[13]
                || (signFlip && absYaw > F_LONG[14])
                || (Math.abs(vertBias) > F_LONG[15] && absYaw > F_LONG[16]));
        if (!shortcut) {
            if (cooldown <= 0) {
                if (sign != 0) {
                    lastSign = sign;
                }
                remember(F_LONG[17], F_LONG[18]);                       // was: m_super(0.0, 0.0)
                return new PipelineStageRecords.PDEarly(false, to, yawSpeedIn, pitchSpeedIn);
                // was: pu.m_super(to, yawSpeedIn, pitchSpeedIn)
            }
        } else if (cooldown > 0) {
            cooldown = Math.max(cooldown, rng.intInclusive(F_TRY[1], (f8 || f9) ? F_TRY[2] : F_TRY[3]));
        } else {
            rerollEnvelope(proximity, eyeToBox, f11, f9, f8, absYaw, Math.abs(pitchDelta));
        }
        cooldown -= st(12);                                             // was: block17 decrement (f_static[12]=1)

        float bias = NursMath.clamp(F_LONG[19] + proximity * F_LONG[20]
            + (f8 ? F_LONG[21] : F_LONG[22]) + (f9 ? F_LONG[23] : F_LONG[24]),
            F_LONG[25], F_LONG[26]);
        float progress = progress();
        float shaped = shape(progress);
        float yawDriftN = yawDrift + shaped * rng.triangular(F_LONG[27], F_LONG[28]);
        float pitchDriftN = pitchDrift - shaped * rng.triangular(F_LONG[29], F_LONG[30]);
        if (f11) {
            yawDriftN *= rng.uniform(F_LONG[31], F_LONG[32]);
            pitchDriftN *= rng.uniform(F_LONG[33], F_LONG[34]);
        }
        float sineA = (float) Math.sin((progress * F_LONG[35] + sinePhase) * F_WHILE[0]);
        float sineB = (float) Math.sin((progress * F_LONG[36] + sinePhase * F_LONG[37]) * F_WHILE[1]);
        float yawKick = dirSign * g * yawAmp * (F_LONG[38] + bias * F_LONG[39]) * shaped;
        float yawStep = yawDelta * yawDriftN + yawKick
            + sineA * g * yawWobble
            + sineB * g * rng.triangular(F_LONG[40], F_LONG[41]);
        float pitchStep = pitchDelta * pitchDriftN
            - g * pitchAmp * (F_LONG[42] + shaped) * (pitchDelta > F_LONG[43] ? F_LONG[44] : F_LONG[45])
            + sineA * g * pitchWobble;
        if (remembered) {
            float yawLim = Math.max(g * rng.uniform(F_LONG[46], F_LONG[47]),
                absYaw * rng.uniform(F_LONG[48], F_LONG[49]));
            float pitchLim = Math.max(g * rng.uniform(F_LONG[50], F_LONG[51]),
                Math.abs(pitchDelta) * rng.uniform(F_LONG[52], F_LONG[53]));
            if (mode == F_TRY[5]) {                                     // multiplier only for mode 4 (mode 2 skips it)
                yawLim *= rng.triangular(F_LONG[54], F_LONG[55]);
            }
            yawStep = lastYawStep + NursMath.clamp(yawStep - lastYawStep, -yawLim, yawLim);
            pitchStep = lastPitchStep + NursMath.clamp(pitchStep - lastPitchStep, -pitchLim, pitchLim);
        }
        float catchup = Math.min(absYaw,
            Math.max(g * F_LONG[56], absYaw * ((f8 || f9) ? F_LONG[57] : F_LONG[58])));
        if (absYaw > g && Math.abs(yawStep) < catchup) {
            yawStep = Math.signum(yawDelta) * catchup;
        }
        yawStep = NursMath.clamp(yawStep,
            -Math.max(g * F_LONG[59], absYaw * F_LONG[60]),
            Math.max(g * F_LONG[61], absYaw * F_LONG[62]));
        pitchStep = NursMath.clamp(pitchStep,
            -Math.max(g * F_LONG[63], Math.abs(pitchDelta) * F_LONG[64] + g),
            Math.max(g * F_LONG[65], Math.abs(pitchDelta) * F_LONG[66] + g));
        RotValue out = new RotValue(from.yaw + yawStep,
            NursMath.clamp(from.pitch + pitchStep, F_LONG[67], F_LONG[68]));
        float yawSpeed = rng.uniform(F_LONG[69], F_LONG[70]);
        float pitchSpeed = rng.uniform(F_LONG[71], F_LONG[72]);
        lastSign = sign != 0 ? sign : lastSign;
        remember(yawStep, pitchStep);
        step += st(13);
        return new PipelineStageRecords.PDEarly(true, out,
            Math.max(yawSpeedIn, Math.abs(yawStep) * yawSpeed),
            Math.max(pitchSpeedIn, Math.abs(pitchStep) * pitchSpeed));
    }

    /** was: pD.m_super() — full reset. */
    void reset() {
        lastYawStep = F_LONG[0];
        lastPitchStep = F_LONG[1];
        yawDrift = F_LONG[2];
        pitchDrift = F_LONG[3];
        yawAmp = F_LONG[4];
        pitchAmp = F_LONG[5];
        yawWobble = F_LONG[6];
        pitchWobble = F_LONG[7];
        dirSign = F_LONG[8];
        sinePhase = F_LONG[9];
        lastSign = st(0);
        cooldown = st(1);
        step = st(2);
        steps = st(3);
        mode = st(4);
        remembered = F_STATIC[5];
        rng.reset();
    }

    /** was: pD.m_transient() — burst progress in [0,1]. */
    private float progress() {
        if (steps <= st(18)) {
            return F_LONG[124];
        }
        return NursMath.clamp((float) step / (float) (steps - st(19)), F_LONG[125], F_LONG[126]);
    }

    /** was: pD.m_super(float) — per-mode envelope shaping of the burst progress. */
    private float shape(float f) {
        float v = NursMath.clamp(f, F_LONG[127], F_LONG[128]);
        return switch (mode) {
            case 0 -> (float) Math.sin(v * F_WHILE[2]);
            case 1 -> (float) Math.pow(F_LONG[129] - v, F_WHILE[3]);
            case 2 -> (float) Math.pow(v, F_WHILE[4]);
            case 3 -> v < F_LONG[130]
                ? F_LONG[131] - v * F_LONG[132]
                : (float) Math.sin(v * F_WHILE[5]) * F_LONG[133];
            default -> F_LONG[134] + (float) Math.sin((v * F_LONG[135] + sinePhase) * F_WHILE[6]) * F_LONG[136];
        };
    }

    /** was: pD.m_super(float,boolean,boolean,boolean,boolean,float,float) (line 392) — burst envelope reroll. */
    private void rerollEnvelope(float proximity, boolean eyeToBox, boolean f11, boolean f9, boolean f8,
                                float absYaw, float absPitch) {
        float boost = NursMath.clamp(proximity
            + (eyeToBox ? F_LONG[73] : F_LONG[74])
            + (f9 ? F_LONG[75] : F_LONG[76])
            + (f8 ? F_LONG[77] : F_LONG[78]), F_LONG[79], F_LONG[80]);
        mode = rng.intInclusive(st(15), F_TRY[6]);
        steps = rng.intInclusive(F_TRY[7], (f8 || f9) ? F_TRY[8] : F_TRY[9]);
        cooldown = steps;                                               // was: slot14 → slot12 copy
        step = st(16);
        yawDrift = rng.triangular(f11 ? F_LONG[81] : F_LONG[82], f11 ? F_LONG[83] : F_LONG[84])
            + boost * rng.triangular(F_LONG[85], F_LONG[86]);
        pitchDrift = rng.triangular(F_LONG[87], F_LONG[88]) + boost * rng.triangular(F_LONG[89], F_LONG[90]);
        yawAmp = rng.triangular(F_LONG[91], F_LONG[92] + boost * F_LONG[93]);
        pitchAmp = rng.triangular(F_LONG[94], eyeToBox ? F_LONG[95] : F_LONG[96])
            + NursMath.clamp(absPitch / F_LONG[97], F_LONG[98], F_LONG[99]);
        yawWobble = rng.triangular(F_LONG[100], F_LONG[101] + boost);
        pitchWobble = rng.triangular(F_LONG[102], F_LONG[103]);
        dirSign = direction(absYaw);
        sinePhase = rng.uniform(F_LONG[104], F_LONG[105]);
        if (mode == st(17)) {                                           // mode == 1
            yawDrift *= rng.triangular(F_LONG[106], F_LONG[107]);
            yawAmp *= rng.triangular(F_LONG[108], F_LONG[109]);
        } else if (mode == F_TRY[10]) {                                 // mode == 2
            yawDrift *= rng.triangular(F_LONG[110], F_LONG[111]);
            pitchDrift *= rng.triangular(F_LONG[112], F_LONG[113]);
        } else if (mode == F_TRY[11]) {                                 // mode == 3
            pitchAmp *= rng.triangular(F_LONG[114], F_LONG[115]);
            pitchDrift *= rng.triangular(F_LONG[116], F_LONG[117]);
        } else if (mode == F_TRY[12]) {                                 // mode == 4
            yawWobble *= rng.triangular(F_LONG[118], F_LONG[119]);
        }
    }

    /** was: pD.m_while(float) (line 660) — burst direction sign. */
    private float direction(float absYaw) {
        if (lastSign != 0 && absYaw > F_LONG[120] && rng.bernoulli(F_LONG[121])) {
            return -lastSign;
        }
        if (remembered && Math.abs(lastYawStep) > F_LONG[122] && rng.bernoulli(F_LONG[123])) {
            return -Math.signum(lastYawStep);
        }
        return rng.signf();
    }

    /** was: pD.m_super(float,float) (line 647) — remember the emitted step. */
    private void remember(float f, float f2) {
        lastYawStep = f;
        lastPitchStep = f2;
        remembered = true;
    }
}
