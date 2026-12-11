package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.NursCtx;

/**
 * Step shaper — the per-tick speed/offset shaping algorithm. Exact port of Nursultan
 * {@code game.runtime.pN} (main method {@code pN.m_super(pa,cg,pi,b,b,b)}).
 *
 * <p>Original state slots ({@code pN.f_super Object[16]}):
 * [0]=pH burst engine → {@link PHBurst}, [1]=ph proximity module → {@link PHSlow},
 * [2]=WP quantizer → {@link WPQuant}, [3]=WU jitter multiplier → {@link WUMulti} (ONE instance
 * shared by both axes — pN.f_transient[30] == f_transient[31] == 3), [4]=pz pitch shaper →
 * {@link PZPitch}, [5]=WY trigger → {@link WYTrigger}, [6]=last frame-factor timestamp,
 * [7]=snap-burst next-allow time, [8]=snap-burst short gate time, [9]=wobble refresh cooldown,
 * [10]=yaw EMA/accel state, [11]=pitch EMA/accel state, [12]=snap-burst amplitude,
 * [13]=wobble amplitude A, [14]=wobble amplitude B, [15]=wobble phase.
 *
 * <p>pi accessor mapping (bytecode-pinned by game.runtime/pi.java — supersedes the semantic labels
 * in shaper_subs.md §0): m_interface()=yawError, m_super()=pitchError, m_transient()=rotation,
 * m_protected()=pullbackFlick, m_const()=detachedAim, m_static()=currentHardRaycast,
 * m_long()=holdPitch, m_while()=overshootAim, m_double()=urgentCatchup.
 *
 * <p>SUBSTITUTIONS (documented per task):
 * <ul>
 *   <li>Wo.m_super() (dynamic smooth factor, {@code game.runtime.Wo}) is reproduced here as
 *       {@link #dynamicFactor()}: {@code d = 0.6·x + 0.2; d³·8.0·0.15}, with {@code x} =
 *       {@code NursPlayer.speedNorm()} in place of the original {@code uF.f_super} movement-speed
 *       wrapper read ({@code uy.f_while[21].f_super}); 0.035 when no player snapshot is bound.</li>
 *   <li>pN.m_transient() (speed multiplier) read the same {@code uF.f_super}; substituted with
 *       {@code speedNorm()} (null wrapper → 1.0, as the original).</li>
 * </ul>
 */
// was: pN
public final class SpookyShaper {
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private final SpookyContext ctx;
    private final NursRng rng = new NursRng();

    private final PHBurst pH;        // was: f_super[f_transient[20]] = f_super[0]
    private final PHSlow ph;         // was: f_super[1]
    private final WPQuant wp;        // was: f_super[2]
    private final WUMulti wu;        // was: f_super[3] — single shared instance for both axes
    private final PZPitch pz;        // was: f_super[4]
    private final WYTrigger wy;      // was: f_super[5]

    private long frameLast;          // was: f_super[6]
    private long snapNext;           // was: f_super[7]
    private long snapGate;           // was: f_super[8]
    private long wobbleRefreshAt;    // was: f_super[9]
    private float emaYaw;            // was: f_super[10]
    private float emaPitch;          // was: f_super[11]
    private float snapAmp;           // was: f_super[12]
    private float wobbleA;           // was: f_super[13]
    private float wobbleB;           // was: f_super[14]
    private float wobblePhase;       // was: f_super[15]

    public SpookyShaper(SpookyContext ctx) {
        this.ctx = ctx;
        this.pH = new PHBurst(rng);   // was: new pH()
        this.ph = new PHSlow(rng);    // was: new ph()
        this.wp = new WPQuant(rng);   // was: new WP()
        this.wu = new WUMulti(rng);   // was: new WU()
        this.pz = new PZPitch(rng);   // was: new pz()
        this.wy = new WYTrigger(rng); // was: new WY()
        // was: pN ctor tail: slots 6-11 = 0 (m_try()), slot12-14 = f_long[0..2] = 1.0, slot15 = U(0,2π)
        this.frameLast = 0L;
        this.snapNext = 0L;
        this.snapGate = 0L;
        this.wobbleRefreshAt = 0L;
        this.emaYaw = 0.0f;
        this.emaPitch = 0.0f;
        this.snapAmp = 1.0f;
        this.wobbleA = 1.0f;
        this.wobbleB = 1.0f;
        this.wobblePhase = rng.uniform(0.0f, TWO_PI);
    }

    /** was: pN.m_super() — reset (slots 6-9 = 0, 10-11 = 0, 12-14 = 1.0, 15 = U(0,2π), then the six sub-modules). */
    public void reset() {
        this.frameLast = 0L;
        this.snapNext = 0L;
        this.snapGate = 0L;
        this.wobbleRefreshAt = 0L;
        this.emaYaw = 0.0f;
        this.emaPitch = 0.0f;
        this.snapAmp = 1.0f;
        this.wobbleA = 1.0f;
        this.wobbleB = 1.0f;
        this.wobblePhase = rng.uniform(0.0f, TWO_PI);
        this.pH.reset();   // was: ((pH) f_super[0]).m_super()
        this.ph.reset();   // was: ((ph) f_super[1]).m_super()
        this.wp.reset();   // was: ((WP) f_super[2]).m_super()
        this.wu.reset();   // was: ((WU) f_super[3]).m_super()
        this.pz.reset();   // was: ((pz) f_super[4]).m_super()
        this.wy.reset();   // was: ((WY) f_super[5]).m_super()
    }

    /** was: pN.m_super(pa,cg,pi,b,b,b) — the main shaping algorithm. */
    public StepOut shape(RotValue rotation, PiPlan plan, boolean v4, boolean v5, boolean v6) {
        long now = System.currentTimeMillis();
        float frameFactor = frameFactor(now);                       // was: m_super(long) → var13_8
        refreshWobble(now, v5);                                     // was: m_super(long, boolean)
        float frame = (float) Math.max(dynamicFactor(), 0.035);     // was: max(Wo.m_super(), f_double[4]) → var16_10
        float yawDelta = plan.yawError();                           // was: pi.m_interface() → var17_11
        float pitchDelta = plan.pitchError();                       // was: pi.m_super() → var18_12

        PHBurst.PwBurst pw = pH.burst(plan, v4, v5, v6, ctx.timer().elapsed());   // was: pH.m_super(...) → var19_13
        PHSlow.PtResult pt = ph.proximity(plan, frame, v5);         // was: ph.m_super(pi, frame, v5) → var20_14

        // fastMode (var21_15): nothing active + small errors
        boolean fastMode = !plan.currentHardRaycast() && !plan.detachedAim()
            && !plan.overshootAim() && !plan.pullbackFlick()
            && !v5 && !v4
            && yawDelta <= 7.2f && pitchDelta <= 3.1f;              // f_long[8]/f_long[9]

        boolean snapBurstFlag = snapBurst(now, plan, v4, v6);       // was: var22_16
        boolean snapMode = plan.pullbackFlick() || snapBurstFlag;   // was: var23_17
        float speedMult = speedMult();                              // was: m_transient() → var24_18
        float rateMult = rateMult(ctx.rate());                      // was: m_super(int) → var25_19
        float axisGain = speedMult * rateMult;                      // var26_20

        // accel curve (was: m_super(f,f,f,b,b)); yaw bl2 = f_while[4]=true, pitch bl2 = f_while[5]=false
        float yawSpeed = accel(yawDelta, frame, axisGain, snapMode, true);                        // var27_21
        float pitchSpeed = plan.holdPitch() ? frame
            : accel(pitchDelta, frame, axisGain * 0.64f, snapMode, false);   // f_long[10] pitch multiplier

        // snap-burst boost (f_double[5..8] × snapAmp)
        if (snapMode) {
            yawSpeed = Math.max(yawSpeed, yawDelta * rng.uniform(0.54f, 0.78f) * snapAmp);
            pitchSpeed = plan.holdPitch() ? frame
                : Math.max(pitchSpeed, pitchDelta * rng.uniform(0.34f, 0.54f) * snapAmp);
        }
        // pullback flick boost (f_double[9..12])
        if (plan.pullbackFlick()) {
            yawSpeed = Math.max(yawSpeed, yawDelta * rng.uniform(0.92f, 1.06f));
            pitchSpeed = plan.holdPitch() ? frame
                : Math.max(pitchSpeed, pitchDelta * rng.uniform(0.68f, 0.9f));
        }
        // armed-burst gain bump (pw.m_long·m_double / m_interface·m_static, f_double[13..16])
        if (pw.armed()) {
            yawSpeed = Math.max(yawSpeed, yawDelta * pw.yawGain() * pw.gainA() * rng.uniform(1.06f, 1.18f));
            pitchSpeed = plan.holdPitch() ? frame
                : Math.max(pitchSpeed, pitchDelta * pw.pitchGain() * pw.gainB() * rng.uniform(1.02f, 1.12f));
        }
        // angular-flick offset kick (|pw offset|·U, f_double[17..20])
        if (pw.angularFlick()) {
            yawSpeed = Math.max(yawSpeed, Math.abs(pw.yawOffset()) * rng.uniform(0.92f, 1.18f));
            pitchSpeed = plan.holdPitch() ? frame
                : Math.max(pitchSpeed, Math.abs(pw.pitchOffset()) * rng.uniform(0.75f, 1.05f));
        }
        // proximity-trigger boost (pt multiplier = clamp(ramp, 1.0, mult), f_double[21..24])
        if (pt.active()) {
            float ptMult = NursMath.clamp(pt.factorA(), 1.0f, pt.factorB());
            yawSpeed = Math.max(yawSpeed, yawDelta * rng.uniform(0.82f, 1.04f) * ptMult);
            pitchSpeed = plan.holdPitch() ? frame
                : Math.max(pitchSpeed, pitchDelta * rng.uniform(0.54f, 0.82f) * ptMult);
        }
        if (fastMode && !pw.armed()) {
            // fastMode caps: 0.62Δ+1.4t (yaw) / 0.56Δ+1.2t (pitch)  — f_long[12..15]
            yawSpeed = Math.max(frame, Math.min(yawSpeed, yawDelta * 0.62f + frame * 1.4f));
            pitchSpeed = Math.max(frame, Math.min(pitchSpeed, pitchDelta * 0.56f + frame * 1.2f));
        } else {
            // WU jitter multiplier (f_while[6]=true yaw axis / f_while[7]=false pitch axis)
            yawSpeed = wu.apply(yawSpeed, yawDelta, frame, snapMode, plan.detachedAim(), true);
            pitchSpeed = plan.holdPitch() ? frame
                : wu.apply(pitchSpeed, pitchDelta, frame, snapMode, plan.detachedAim(), false);
        }
        // near-target damp (f_long[16]/[17] gates, f_double[25..28] ranges)
        if (plan.currentHardRaycast()) {
            if (yawDelta < 1.15f) {
                if (pitchDelta < 0.72f) {
                    yawSpeed = Math.min(yawSpeed, frame * rng.uniform(1.2f, 3.3f));
                    pitchSpeed = plan.holdPitch() ? frame
                        : Math.min(pitchSpeed, frame * rng.uniform(0.8f, 1.9f));
                }
            }
        }
        // decel limiter pass 1 (was: m_super(f,f,f,b) — 2.4 / 0.95 / 1.55)
        yawSpeed = decel(yawSpeed, yawDelta, frame, snapMode);
        pitchSpeed = decel(pitchSpeed, pitchDelta, frame, snapMode);

        // jitter scalar picks (six branches per axis; f_double[29..48])
        float jYaw = pt.active() ? rng.uniform(0.86f, 1.0f)
            : pw.armed() ? pw.wobble()
            : plan.pullbackFlick() ? rng.uniform(0.82f, 1.0f)
            : snapBurstFlag ? rng.uniform(0.82f, 1.0f)
            : plan.currentHardRaycast() ? rng.uniform(0.42f, 0.66f)
            : rng.uniform(0.66f, 0.9f);
        float jPitch = pt.active() ? rng.uniform(0.72f, 0.94f)
            : pw.armed() ? Math.max(0.78f, pw.wobble() * 0.72f)     // f_long[18]/[19]
            : plan.pullbackFlick() ? rng.uniform(0.68f, 0.92f)
            : snapBurstFlag ? rng.uniform(0.64f, 0.86f)
            : plan.currentHardRaycast() ? rng.uniform(0.28f, 0.46f)
            : rng.uniform(0.48f, 0.7f);
        if (fastMode && !pw.armed()) {
            jYaw = Math.min(jYaw, 0.34f);      // f_long[20]
            jPitch = Math.min(jPitch, 0.26f);  // f_long[21]
        }
        // pitch shaper (was: pz.m_super(pi,f,f,f,b) → WO)
        PZPitch.WoResult wo = pz.shape(plan, pitchSpeed, jPitch, frame, snapMode);
        pitchSpeed = wo.speed();
        jPitch = wo.factor();

        // EMA slots 10/11: clamp(jitter × frameFactor, 0, 1)
        emaYaw += (yawSpeed - emaYaw) * NursMath.clamp(jYaw * frameFactor, 0.0f, 1.0f);
        emaPitch += (pitchSpeed - emaPitch) * NursMath.clamp(jPitch * frameFactor, 0.0f, 1.0f);

        // accel-state raise while a burst/proximity trigger is live (f_double[49..58], f_long[26..32])
        if (pw.armed() || pt.active()) {
            float ramp = NursMath.clamp(
                rng.uniform(pt.active() ? 0.42f : 0.28f, pt.active() ? 0.68f : 0.48f) * frameFactor,
                0.0f, pt.active() ? 2.4f : 1.0f);
            emaYaw = NursMath.clamp(ramp, emaYaw, yawSpeed);
            float yawRaise = pt.active() ? rng.uniform(0.68f, 0.92f) : pw.yawGain();
            float pitchRaise = pt.active() ? rng.uniform(0.44f, 0.7f) : pw.pitchGain();
            emaYaw = Math.max(emaYaw, decel(yawDelta * yawRaise * 0.94f, yawDelta, frame, true));   // f_long[31]
            if (!plan.holdPitch()) {
                float pr = NursMath.clamp(ramp * rng.uniform(0.58f, 0.82f), 0.0f, 0.48f);   // f_double[53]/[54], f_long[30]
                emaPitch = NursMath.clamp(pr, emaPitch, pitchSpeed);
                emaPitch = Math.max(emaPitch, decel(pitchDelta * pitchRaise * 0.82f, pitchDelta, frame, true)); // f_long[32]
            }
        }

        // wobble terms (f_double[59]/[60], f_long[33..40])
        float sinWobble = (float) (Math.sin((double) now * 0.018 + (double) wobblePhase))
            * frame * 0.72f * wobbleA;
        float wobMul = plan.detachedAim() ? 1.24f : (pw.angularFlick() ? 1.12f : 1.0f);   // f_long[34..36]
        if (fastMode && !pw.armed()) {
            wobMul *= 0.14f;               // f_long[37]
            sinWobble *= 0.18f;            // f_long[38]
        }
        float cosWobble = (float) (Math.cos((double) now * 0.014 + (double) (wobblePhase * 0.61f)))
            * frame * 0.28f * wobbleB * wobMul;

        // yaw trigger (was: WY.m_super(f,f,f,b,b,b) → WT)
        float yawBase = Math.max(frame, emaYaw + sinWobble);
        WYTrigger.WtResult wt = wy.trigger(yawBase, yawDelta, frame, snapMode, fastMode, pw.armed());
        yawBase = wt.step();

        // yaw quantizer/burst amp (was: WP.m_super(pa,cg,pi,f,f,b,b,b) → Wm)
        boolean wpEnable = snapMode || wt.triggered();
        boolean wpBurst = pw.armed() || pt.active();
        WPQuant.WmResult wm = wp.quantize(ctx, rotation, plan, yawBase, frame, wpEnable, wpBurst, v6);
        yawBase = wm.turn();

        float pitchBase = Math.max(frame, emaPitch + (plan.holdPitch() ? 0.0f : cosWobble));

        boolean fastCorrection = snapMode || wt.triggered() || wm.flag();
        // final decel limiter pass (yaw limiter flag includes WT/WP like fastCorrection; pitch uses snapMode)
        float outYaw = decel(yawBase, yawDelta, frame, fastCorrection);
        float outPitch = plan.holdPitch() ? frame : decel(pitchBase, pitchDelta, frame, snapMode);
        // WC tail: offsets/flick forwarded straight from the pH result
        return new StepOut(outYaw, outPitch, fastCorrection, pw.yawOffset(), pw.pitchOffset(), pw.angularFlick());
    }

    /**
     * was: pN.m_super(long) — frame factor clamp((now − last)/50, 0.35, 1.8); first call (slot ≤ 0)
     * seeds the timestamp and returns 1.0 (f_long[42]).
     */
    private float frameFactor(long now) {
        if (frameLast <= 0L) {
            this.frameLast = now;
            return 1.0f;
        }
        float f = NursMath.clamp((now - frameLast) / 50.0f, 0.35f, 1.8f);
        this.frameLast = now;
        return f;
    }

    /**
     * was: pN.m_super(long, boolean) — refresh the wobble amplitudes/phase on a 85–210 ms
     * (fast: 160–420 ms) cooldown.
     */
    private void refreshWobble(long now, boolean bl) {
        if (now < wobbleRefreshAt) {
            return;
        }
        this.wobbleA = rng.uniform(bl ? 0.9f : 0.78f, bl ? 1.28f : 1.16f);   // f_double[61..64]
        this.wobbleB = rng.uniform(0.72f, bl ? 1.18f : 1.06f);               // f_double[65..67]
        this.wobblePhase = rng.uniform(0.0f, TWO_PI);                        // f_double[68]/[69]
        this.wobbleRefreshAt = now + (long) rng.uniform(bl ? 85.0f : 160.0f, bl ? 210.0f : 420.0f); // f_double[70..73]
    }

    /**
     * SUBSTITUTION for Wo.m_super() (game.runtime.Wo): d = 0.6·x + 0.2; d³·8.0·0.15, with
     * x = speedNorm() replacing the original uF.f_super read; 0.035 when no player snapshot.
     */
    private double dynamicFactor() {
        NursCtx c = ctx.ctx();
        if (c == null || c.player == null) {
            return 0.035;
        }
        double d = c.player.speedNorm() * 0.6 + 0.2;
        return d * d * d * 8.0 * 0.15;
    }

    /**
     * SUBSTITUTION for pN.m_transient() (speed multiplier): clamp(0.64 + (0.6·speedNorm + 0.2)²·1.72,
     * 0.62, 1.72); 1.0 when the speed wrapper was missing (original returned f_long[73]).
     */
    private float speedMult() {
        NursCtx c = ctx.ctx();
        if (c == null || c.player == null) {
            return 1.0f;
        }
        double d2 = c.player.speedNorm() * 0.6 + 0.2;
        return NursMath.clamp((float) (0.64 + d2 * d2 * 1.72), 0.62f, 1.72f);
    }

    /** was: pN.m_super(int) — rate multiplier clamp(sqrt(max(400, n)/800), 0.7, 2.0). */
    private float rateMult(int n) {
        return NursMath.clamp((float) Math.sqrt(Math.max(400.0f, (float) n) / 800.0f), 0.7f, 2.0f);
    }

    /**
     * was: pN.m_super(float,float,float,b,b) — accel curve.
     * Exponents 0.76/0.69/0.62/0.56, multipliers 2.35/1.55/1.24/0.82, floor fractions
     * 0.76/0.58/0.42/0.30 (f_long[62..65]), caps 58/28/12/6.6 (f_long[66..69]).
     */
    private float accel(float delta, float frame, float gain, boolean bl, boolean bl2) {
        if (delta <= 1.0E-4f) {              // f_long[52]
            return frame;
        }
        float ratio = delta / frame;
        float exp = bl ? (bl2 ? 0.76f : 0.69f) : (bl2 ? 0.62f : 0.56f);           // f_long[53..56]
        float v = (float) Math.pow(Math.max(1.0f, ratio), exp) * frame * gain
            * (bl ? (bl2 ? 2.35f : 1.55f) : (bl2 ? 1.24f : 0.82f));               // f_long[57..61]
        float floorV = delta * (bl ? (bl2 ? 0.76f : 0.58f) : (bl2 ? 0.42f : 0.3f)); // f_long[62..65]
        v = Math.max(v, floorV);
        float cap = bl2 ? (bl ? 58.0f : 28.0f) : (bl ? 12.0f : 6.6f);             // f_long[66..69]
        return NursMath.clamp(v, frame, cap);
    }

    /** was: pN.m_super(float,float,float,b) — decel limiter: Δ ≤ 2.4·t → max(t, v), else clamp to Δ − t·(0.95|1.55). */
    private float decel(float speed, float delta, float frame, boolean bl) {
        if (delta <= frame * 2.4f) {         // f_long[70]
            return Math.max(frame, speed);
        }
        float coef = bl ? 0.95f : 1.55f;     // f_long[71]/[72]
        return NursMath.clamp(speed, frame, Math.max(frame, delta - frame * coef));
    }

    /**
     * was: pN.m_super(long,pi,b,b) — snap-burst state machine (thresholds 8.2/3.5, 4.0/2.25, 18.0;
     * windows 55–138 ms and 230–620 ms; amplitude U(1.04, yawΔ&gt;18 ? 1.46 : 1.28)).
     *
     * <p>DEVIATION: CFR reused one local for the dead wobble-cooldown probe ({@code var8_7}, never
     * read) and the "rolled" flag; the port initializes rolled = false (a spurious true would keep
     * snapMode permanently active, which the original behavior excludes).
     */
    private boolean snapBurst(long now, PiPlan plan, boolean v4, boolean v6) {
        float yawDelta = plan.yawError();
        float pitchDelta = plan.pitchError();
        boolean settled;
        if (plan.pullbackFlick()) {                                          // was: pi.m_protected()
            settled = true;
        } else if (!plan.urgentCatchup()) {                                  // was: pi.m_double()
            settled = false;
        } else if (!plan.currentHardRaycast()                                // was: pi.m_static()
            || yawDelta > 8.2f || pitchDelta > 3.5f) {                       // f_long[46]/[47]
            settled = true;
        } else {
            settled = v6 && v4 && yawDelta <= 4.0f && pitchDelta <= 2.25f;   // f_long[48]/[49]
        }
        boolean rolled = false;
        if (settled && now >= snapNext && now >= snapGate) {
            this.snapAmp = rng.uniform(1.04f, yawDelta > 18.0f ? 1.46f : 1.28f);   // f_double[74..76]
            this.snapGate = now + (long) rng.uniform(55.0f, 138.0f);         // f_double[77]/[78]
            this.snapNext = now + (long) rng.uniform(230.0f, 620.0f);        // f_double[79]/[80]
            rolled = true;
        }
        if (!rolled) {
            this.snapAmp = 1.0f;     // was: f_long[51]
        }
        return settled || rolled;
    }
}
