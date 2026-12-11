package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.NursCtx;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Step evaluator: quantized stuck detection, scheduled offset refresh, anti-freeze perturbation and
 * the jittered candidate generator with the validity oracle. Port of Nursultan {@code game.runtime.WZ}.
 *
 * <p>Original state slots ({@code WZ.f_super Object[8]}):
 * [0]=next offset-refresh time (long), [1]=yaw offset (float), [2]=pitch offset (float),
 * [3]=last quantized yaw step, [4]=last quantized pitch step, [5]=repeated yaw step counter,
 * [6]=repeated pitch step counter, [7]=stuck counter.
 */
public final class StepEvaluator {
    private final NursRng rng;

    private long nextRefreshTime;    // was: f_super[0]
    private float offsetYaw;         // was: f_super[1]
    private float offsetPitch;       // was: f_super[2]
    private int lastQuantYaw;        // was: f_super[3]
    private int lastQuantPitch;      // was: f_super[4]
    private int repeatYaw;           // was: f_super[5]
    private int repeatPitch;         // was: f_super[6]
    private int stuck;               // was: f_super[7]

    public StepEvaluator() {
        this(new NursRng());
    }

    public StepEvaluator(NursRng rng) {
        this.rng = rng;
    }

    /** was: WZ.m_super(cg) — reset (the cg argument is ignored in the original). */
    public void reset() {
        this.nextRefreshTime = 0L;
        this.offsetYaw = 0.0f;
        this.offsetPitch = 0.0f;
        this.lastQuantYaw = 0;
        this.lastQuantPitch = 0;
        this.repeatYaw = 0;
        this.repeatPitch = 0;
        this.stuck = 0;
    }

    /**
     * was: WZ.m_super(pa,ORn,cg,cg,float,float,b,b,b) — main entry.
     *
     * @param ctx         spooky context (validity oracle)
     * @param target      the engaged target
     * @param cur         current rotation
     * @param targetRot   desired rotation
     * @param f5          yaw limit input
     * @param f6          pitch limit input
     * @param smooth      smooth mode
     * @param silentPitch suppress pitch movement
     * @param tinySkip    allow skipping micro-corrections
     */
    public StepResult evaluate(SpookyContext ctx, NursTarget target, RotValue cur, RotValue targetRot,
                               float f5, float f6, boolean smooth, boolean silentPitch, boolean tinySkip) {
        NursCtx c = ctx != null ? ctx.ctx() : null;
        float g = (float) Math.max(smoothFactor(c), 0.035);   // was: Wo.m_super() max f_transient[0]
        long now = System.currentTimeMillis();
        refresh(now, g, smooth);                              // was: m_super(long,float,boolean)

        float yawDelta = RotUtil.yawDelta(cur.yaw, targetRot.yaw);   // was: Wo.m_super(cgA,cgB)
        float pitchDelta = silentPitch ? 0.0f : targetRot.pitch - cur.pitch;
        int quantYaw = quantize(yawDelta, g);                 // was: m_super(float,float)
        int quantPitch = quantize(pitchDelta, g);

        int stuckCount;
        if (quantYaw == lastQuantYaw && quantPitch == lastQuantPitch && (quantYaw != 0 || quantPitch != 0)) {
            stuckCount = this.stuck + 1;
        } else {
            stuckCount = 0;
        }
        this.stuck = stuckCount;

        RotValue result = targetRot;
        // jitter path when: stuck >= 4, or (smooth && stuck >= 2), or (smooth && random < 0.16)
        if (stuckCount >= 4 || (smooth && stuckCount >= 2) || (smooth && rng.bernoulli(0.16f))) {
            result = candidate(ctx, target, cur, targetRot, yawDelta, pitchDelta, g, silentPitch, tinySkip, smooth);
            yawDelta = RotUtil.yawDelta(cur.yaw, result.yaw);
            pitchDelta = silentPitch ? 0.0f : result.pitch - cur.pitch;
            quantYaw = quantize(yawDelta, g);
            quantPitch = quantize(pitchDelta, g);
        }

        float limitYaw = limit(f5, g, true, smooth);   // was: m_super(float,float,b,b) axis=yaw
        float limitPitch = silentPitch ? g : limit(f6, g, false, smooth);
        this.lastQuantYaw = quantYaw;
        this.lastQuantPitch = quantPitch;
        return new StepResult(result, limitYaw, limitPitch);
    }

    /**
     * was: WZ.m_super(pa,ORn,cg,cg,float,float,float,b,b,b) — jittered candidate generator.
     * Args map: bl=silentPitch, bl2=tinySkip, bl3=smooth.
     */
    private RotValue candidate(SpookyContext ctx, NursTarget target, RotValue cur, RotValue targetRot,
                               float yawDelta, float pitchDelta, float g,
                               boolean silentPitch, boolean tinySkip, boolean smooth) {
        if (tinySkip && Math.abs(yawDelta) + Math.abs(pitchDelta) < g * 0.8f) {
            return targetRot;
        }
        float signYaw = Math.abs(yawDelta) > 1.0e-4f
            ? Math.signum(yawDelta)
            : (rng.bernoulli(0.5f) ? -1.0f : 1.0f);
        float signPitch = Math.abs(pitchDelta) > 1.0e-4f
            ? Math.signum(pitchDelta)
            : (rng.bernoulli(0.5f) ? -1.0f : 1.0f);
        float addYaw = signYaw * g * (float) rng.uniform(0.54, smooth ? 3.25 : 1.72) + offsetYaw;
        float addPitch = silentPitch
            ? 0.0f
            : signPitch * g * (float) rng.uniform(0.22, smooth ? 1.08 : 0.58) + offsetPitch;
        RotValue cand = new RotValue(
            cur.yaw + clampStep(yawDelta + addYaw, yawDelta, g),
            NursMath.clamp(cur.pitch + clampStep(pitchDelta + addPitch, pitchDelta, g), -90.0f, 90.0f));
        if (ctx.validity(target, cand)) {
            return cand;
        }
        return tinySkip && ctx.validity(target, cur) ? cur : targetRot;
    }

    /**
     * was: WZ.m_super(float,float,float) — clamp the candidate delta near the original delta:
     * unchanged when the original delta is tiny (≤ g·2), otherwise bounded by
     * {@code max(g, |delta| - g·U(0.9, 2.6))}.
     */
    private float clampStep(float total, float delta, float g) {
        if (Math.abs(delta) <= g * 2.0f) {
            return total;
        }
        float bound = Math.max(g, Math.abs(delta) - g * (float) rng.uniform(0.9, 2.6));
        return NursMath.clamp(total, -bound, bound);
    }

    /**
     * was: WZ.m_super(float,float) — quantize a delta into g-sized steps (0 when tiny).
     */
    private int quantize(float delta, float g) {
        if (Math.abs(delta) <= 1.0e-4f) {
            return 0;
        }
        return Math.round(delta / g);
    }

    /**
     * was: WZ.m_super(long,float,boolean) — scheduled offset refresh: while the refresh gate is open,
     * redraw the yaw/pitch offsets and schedule the next refresh at +U(70..190 / 180..420) ms.
     */
    private void refresh(long now, float g, boolean smooth) {
        if (now < nextRefreshTime) {
            return;
        }
        this.offsetYaw = (float) rng.uniform(
            (double) (-g * (smooth ? 1.55f : 0.9f)),
            (double) (g * (smooth ? 1.85f : 0.92f)));
        this.offsetPitch = (float) rng.uniform(
            (double) (-g * (smooth ? 0.48f : 0.32f)),
            (double) (g * (smooth ? 0.48f : 0.32f)));
        this.nextRefreshTime = now + (long) rng.uniform(smooth ? 70.0 : 180.0, smooth ? 190.0 : 420.0);
    }

    /**
     * was: WZ.m_super(float,float,boolean,boolean) — per-axis limit quantized to g-steps with the
     * repeated-step anti-freeze: when the step count equals the previous one (and {@code smooth}),
     * with probability 0.46 perturb it by ±1..3 steps.
     */
    private float limit(float f, float g, boolean yawAxis, boolean smooth) {
        int n = Math.max(1, Math.round(f / g));
        int prev = yawAxis ? repeatYaw : repeatPitch;
        if (n == prev && smooth) {
            if (rng.bernoulli(0.46f)) {
                int sign = rng.bernoulli(0.5f) ? -1 : 1;
                int span = smooth ? 3 : 0;
                n = Math.max(1, n + sign * Math.max(1, (int) Math.round(rng.uniform(1.0, span))));
            }
        }
        if (yawAxis) {
            this.repeatYaw = n;
        } else {
            this.repeatPitch = n;
        }
        return (float) n * g;
    }

    /**
     * was: Wo.m_super() — mouse-sensitivity smooth factor
     * {@code (sens·0.6 + 0.2)³ · 8 · 0.15}, 0.035 when no player snapshot is available.
     * UNRECOVERABLE (native): the original additionally required the hand/mouse wrapper
     * ({@code uy.f_while[21]}) to be non-null before using the formula; the port always uses the
     * formula when a player snapshot exists.
     */
    private static double smoothFactor(NursCtx c) {
        if (c == null || c.player == null) {
            return 0.035;
        }
        double d = c.player.sensitivity() * 0.6 + 0.2;
        return d * d * d * 8.0 * 0.15;
    }
}
