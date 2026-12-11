package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;

/**
 * Speed modulator (easing / time-ramp). Port of Nursultan {@code game.runtime.Ws}.
 *
 * <p>Given per-frame (yawDelta, pitchDelta, targetYawDelta, targetPitchDelta, scale) plus mode flags,
 * produces eased (yawSpeed, pitchSpeed) multipliers with a time ramp (12..52 ms ±6/14), per-axis
 * velocity smoothing, sign-change handling and an engaged window. Output was: Wf(yawSpeed, pitchSpeed).
 */
// was: Ws
final class WsSpeed {

    private static final double PI = Math.PI;                 // was: f_static[10]
    private static final float DEAD = 1e-4f;                  // was: f_long[15],[16],[48],[49],[101]

    private final NursRng rng = new NursRng();                // was: Wq static uniforms

    private long lastDtTime;      // was: f_super[0]
    private long rampStart;       // was: f_super[1]
    private long rampDuration;    // was: f_super[2]
    private float lastYawInput;   // was: f_super[3]
    private float yawVel;         // was: f_super[4]
    private float pitchVel;       // was: f_super[5]
    private float yawBlendVel;    // was: f_super[6]
    private float pitchBlendVel;  // was: f_super[7]
    private int lastSign;         // was: f_super[8]
    private boolean engaged;      // was: f_super[9]

    /** was: Ws.m_super() — reset. */
    public void reset() {
        lastDtTime = 0L; rampStart = 0L; rampDuration = 0L;
        lastYawInput = 0.0f; yawVel = 0.0f; pitchVel = 0.0f; yawBlendVel = 0.0f; pitchBlendVel = 0.0f;
        lastSign = 0;
        engaged = false;
    }

    /**
     * was: Ws.m_super(f, f2, f3, f4, f5, b6, b7, b8, b9, b10) (line 319) — main.
     * f = yaw delta, f2 = pitch delta, f3 = target yaw delta, f4 = target pitch delta,
     * f5 = scale (g), b6 = zero pitch, b7/b8/b9/b10 mode flags.
     */
    public PipelineStageRecords.WfResult solve(float f, float f2, float f3, float f4, float f5,
                                               boolean zeroPitch, boolean b7, boolean b8, boolean b9, boolean b10) {
        long now = System.currentTimeMillis();
        float ramp = rampProgress(now);                                        // was: m_try()
        int sign = signClass(f);                                               // was: m_while(float)
        float deltaSinceEngaged = engaged ? Math.abs(f - lastYawInput) : 0.0f; // state[9], state[3]
        boolean bigYaw = Math.abs(f) > Math.max(4.2f, f5 * 12.0f);             // f_long[6],[7]
        boolean skip = !engaged || sign == 0 || lastSign == 0 || sign == lastSign;
        boolean recenter = (Math.abs(f) > Math.max(7.2f, f5 * 17.0f)
                && (deltaSinceEngaged > Math.max(3.6f, f5 * 8.5f) || bigYaw))
            || Math.abs(f3) > Math.max(4.0f, f5 * 9.0f);                       // f_long[8..13]
        if (recenter && !b10) retime(now, f, deltaSinceEngaged, b7, b8, b9);
        float yawSpeed = yawSpeed(f, f3, f5, b7, b8, b10, now);
        float pitchSpeed = zeroPitch ? 0.0f : pitchSpeed(f2, f4, f5, b7, b8, b10, now);
        lastYawInput = f; yawVel = yawSpeed; pitchVel = pitchSpeed;
        if (sign != 0) lastSign = sign;
        engaged = true;
        return new PipelineStageRecords.WfResult(yawSpeed, pitchSpeed);
    }

    /** was: Ws.retime(now, f, delta, b4, b5, b6) (line 290). */
    private void retime(long now, float f, float delta, boolean b4, boolean b5, boolean b6) {
        float scale = NursMath.clamp((Math.abs(f) + delta * 0.45f) / 120.0f, 0.0f, 1.0f);   // f_long[75..78]
        float base = (b4 || b6) ? 12.0f : 16.0f;                                            // f_long[79],[80]
        float top = b6 ? 34.0f : 52.0f;                                                     // f_long[81],[82]
        rampStart = now;
        rampDuration = (long) rng.uniform(base + scale * 6.0f, top + scale * 14.0f);        // f_long[83],[84]
        lastSign = signClass(f);
        yawBlendVel *= 0.96f;                                                               // f_long[85]
        pitchBlendVel *= 0.88f;                                                             // f_long[86]
    }

    /** was: Ws.m_try() — rampProgress (line 32). */
    private float rampProgress(long now) {
        if (rampDuration <= 0) return 1.0f;                                                // f_long[91]
        return NursMath.clamp((now - rampStart) / (float) rampDuration, 0.0f, 1.0f);       // f_long[92],[93]
    }

    /** was: Ws.m_static() — engagedWindow (line 550). */
    private boolean engagedWindow(long now) {
        return rampDuration > 0 && now - rampStart < rampDuration;
    }

    /** was: Ws (1-arg long, line 421) — dt factor, clamp [0.35,1.8] over 50 ms. */
    private float dtFactor(long now) {
        if (lastDtTime <= 0) { lastDtTime = now; return 1.0f; }                            // f_long[87]
        float t = NursMath.clamp((now - lastDtTime) / 50.0f, 0.35f, 1.8f);                 // f_long[88],[89],[90]
        lastDtTime = now;
        return t;
    }

    /** was: Ws.ease(x) (line 414): 1-(1-x)^8 + sin(x·π)·0.06, clamped [0,1]. */
    private float ease(float x) {
        x = NursMath.clamp(x, 0.0f, 1.0f);                                                 // f_long[94],[95]
        float y = 1.0f - (float) Math.pow(1.0f - x, 8.0);                                  // f_long[96],[97]; f_static[9]=8.0
        float w = (float) Math.sin(x * PI) * 0.06f;                                        // f_static[10]; f_long[98]
        return NursMath.clamp(y + w, 0.0f, 1.0f);                                          // f_long[99],[100]
    }

    /** was: Ws.yawSpeed(f, f3, f5, ramp, bl, bl2, bl3) (line 494) — ramp derived internally via rampProgress(now). */
    private float yawSpeed(float f, float f3, float f5, boolean bl, boolean bl2, boolean bl3, long now) {
        if (Math.abs(f) <= DEAD || Math.abs(f3) <= DEAD) {
            yawBlendVel = yawBlendVel * 0.35f;                                             // f_long[17]
            return 0.0f;
        }
        float eased = ease(rampProgress(now));
        float norm = NursMath.clamp(Math.abs(f) / 96.0f, 0.0f, 1.0f);                      // f_long[19],[20],[21]
        float base = (bl ? 0.82f : 0.7f) + (float) Math.pow(norm, 0.28) * (bl ? 0.22f : 0.24f);   // f_long[22..25]
        if (bl2) base += 0.14f;                                                            // f_long[26]
        if (bl3) base += 0.2f;                                                             // f_long[27]
        boolean window = engagedWindow(now) && !bl3;
        float mult = window ? NursMath.lerp(eased, Math.min(base, bl ? 0.78f : 0.7f), base) : base;   // f_long[28],[29]
        float lim = Math.max(f5, Math.abs(f) * mult + f5 * rng.uniform(4.0f, bl ? 18.0f : 13.0f));    // f_static[1..3]
        float capped = NursMath.clamp(f3, -lim, lim);
        float speed = f5 * (engagedWindow(now)
            ? NursMath.lerp(eased, bl ? 22.0f : 16.0f, bl ? 46.0f : 34.0f)                 // f_long[30..33]
            : (bl ? 36.0f : 26.0f));                                                       // f_long[34],[35]
        float accel = (float) Math.pow(Math.abs(capped - yawVel) + f5, 0.94) * (bl ? 2.35f : 1.85f);  // f_static[4]; f_long[36],[37]
        float delta = (speed + accel) * NursMath.clamp(dtFactor(now), 0.45f, 1.65f);       // f_long[38],[39]
        float newVel = yawVel + NursMath.clamp(capped - yawVel, -delta, delta);
        float blend = engagedWindow(now) ? NursMath.lerp(eased, 0.88f, 0.96f) : (bl ? 1.0f : 0.84f);  // f_long[40..43]
        yawBlendVel = yawBlendVel * (1.0f - blend) + newVel * blend;                       // f_long[44]=1
        float hold = engagedWindow(now) ? 0.04f : 0.03f;                                   // f_long[45],[46]
        newVel = NursMath.lerp(hold, newVel, pitchBlendVel);                               // OOCJ.m_const(hold, newVel, state[7]) — blend toward blend-velocity
        if (Math.signum(newVel) != Math.signum(f) && Math.abs(f) > f5 * 2.0f) {            // f_long[47]
            newVel = Math.signum(f) * Math.min(Math.abs(newVel), lim);
        }
        return NursMath.clamp(newVel, -Math.abs(f), Math.abs(f));
    }

    /** was: Ws.pitchSpeed(f, f2, f3, f4, bl, bl2, bl3) (line 375). */
    private float pitchSpeed(float f, float f2, float f3, boolean bl, boolean bl2, boolean bl3, long now) {
        if (Math.abs(f) <= DEAD || Math.abs(f2) <= DEAD) {                                 // f_long[48],[49]
            pitchBlendVel = pitchBlendVel * 0.45f;                                         // f_long[50]
            return 0.0f;                                                                   // f_long[51]
        }
        float eased = ease(rampProgress(now));
        float base = (bl ? 0.0f : 0.66f)
            + (float) Math.pow(NursMath.clamp(Math.abs(f) / 28.0f, 0.0f, 1.0f), 0.34) * 0.52f;   // f_long[52..57]; f_static[5]
        if (bl2 || bl3) base += 0.24f;                                                     // f_long[58]
        boolean window = engagedWindow(now) && !bl3;
        float mult = window ? NursMath.lerp(eased, Math.min(base, 0.45f), base) : base;    // f_long[59]
        float lim = Math.max(f3 * 0.5f, Math.abs(f) * mult + f3 * rng.uniform(1.2f, 5.0f)); // f_long[60]; f_static[6],[7]
        float capped = NursMath.clamp(f2, -lim, lim);
        float speed = f3 * (engagedWindow(now)
            ? NursMath.lerp(eased, bl ? 8.0f : 5.6f, bl ? 17.0f : 11.5f)                   // f_long[61..64]
            : (bl ? 13.5f : 8.8f));                                                        // f_long[65],[66]
        float accel = (float) Math.pow(Math.abs(capped - pitchVel) + f3 * 0.5f, 0.92) * 1.35f;  // f_long[67]; f_static[8]; f_long[68]
        float delta = (speed + accel) * NursMath.clamp(dtFactor(now), 0.5f, 1.65f);        // f_long[69],[70]
        float newVel = pitchVel + NursMath.clamp(capped - pitchVel, -delta, delta);
        pitchBlendVel = pitchBlendVel * 0.18f + newVel * 0.82f;                            // f_long[71],[72]
        newVel = NursMath.lerp(engagedWindow(now) ? 0.035f : 0.02f, newVel, pitchBlendVel);   // f_long[73],[74] — blend
        if (Math.signum(newVel) != Math.signum(f) && Math.abs(f) > f3) {
            newVel = Math.signum(f) * Math.min(Math.abs(newVel), lim);
        }
        return NursMath.clamp(newVel, -Math.abs(f), Math.abs(f));
    }

    /** was: Ws.m_while(float) — sign class: |f|<=0.06→0; f>1.0→+1; else −1. */
    private int signClass(float f) {
        if (Math.abs(f) <= 0.06f) return 0;            // f_long[101],[102]
        return f > 1.0f ? 1 : -1;
    }
}
