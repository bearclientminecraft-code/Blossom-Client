package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.rotation.NursCtx;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotationProvider;

/**
 * SPOOKY ("spooky"). Port of Nursultan {@code game.runtime.pg} — the full pipeline entry:
 * engagement gate (pp) → planner (pR) → step shaper (pN) → single-tick evaluator (WZ) → final pipeline (Wv).
 * The VQ-VAE neuro model is not shipped in the client.jar (confirmed by the analysis report); the deterministic
 * pipeline below is everything the JAR's bytecode contains, i.e. the "legacy policy" path.
 */
public final class SpookyMode extends RotationProvider {
    private SpookyContext context;
    private SpookyPlanner planner;
    private SpookyShaper shaper;
    private StepEvaluator evaluator;
    private SpookyPipeline pipeline;
    private AimPointEngine aimEngine;
    private EngagementGate gate;

    private int lastTargetId = Integer.MIN_VALUE;   // was: pg.f_super[19] (Integer, init MIN_VALUE)
    private long lastResetMs;

    /**
     * The pipeline is built once and reused (the original pg built its subsystems once); only the per-tick
     * player snapshot is refreshed. The port previously compared the NursCtx identity here, which rebuilt the
     * whole pipeline every tick (the module hands out a fresh NursCtx per tick) and lost all planner/pipeline state.
     */
    private void ensure(NursCtx ctx) {
        if (context == null) {
            context = new SpookyContext(ctx.game);
            planner = new SpookyPlanner(context, ctx.game);
            shaper = new SpookyShaper(context);
            evaluator = new StepEvaluator();
            pipeline = new SpookyPipeline(context, ctx.game);
            aimEngine = new AimPointEngine(context, new NursRng());
            gate = new EngagementGate();
        }
        context.bind(ctx);   // was: the static player slot pa.f_super[0], refreshed per tick
    }

    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range) {
        ensure(ctx);
        if (attacking) {
            return null;   // was: pg.m_super(...): if (bl) return null
        }
        return computeFull(ctx, target, range, ctx.currentRotation());
    }

    /** was: pg.m_super(uy, ORn, boolean, float, cg) — five-arg entry with the previous rotation. */
    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range, RotValue previous) {
        ensure(ctx);
        if (attacking) {
            return null;
        }
        return computeFull(ctx, target, range, previous == null ? ctx.currentRotation() : previous);
    }

    private RotValue computeFull(NursCtx ctx, NursTarget target, float range, RotValue previous) {
        context.update(range);   // was: pa.m_super(var4, bl, true)
        if (target == null) {
            return ctx.realRotation();   // was: cW.m_super()
        }
        RotValue current = ctx.currentRotation();
        if (lastTargetId != target.id()) {   // was: target.PS() != f_super[19]
            lastTargetId = target.id();
            planner.reset();
            shaper.reset();
            evaluator.reset();
            pipeline.reset();
            aimEngine.reset();
            lastResetMs = System.currentTimeMillis();   // was: pa.f_while[27] timestamp
        }
        boolean hardGate = context.auraReady(0);   // was: pa.m_super() — counter/cooldown gate
        boolean engaged = gate.engaged(context, target);   // was: pp.m_super(pa, target)
        boolean shortWindow = ctx.player.ticksSinceAttack() < 2;   // was: wf.m_class() < 2

        PiPlan plan = planner.plan(target, current, previous, hardGate, shortWindow, engaged);
        StepOut step = shaper.shape(current, plan, hardGate, shortWindow, engaged);

        // was: candidate = plan rotation + shaper offsets, pitch clamped (cg.m_interface())
        RotValue candidate = new RotValue(
            plan.rotation().yaw + step.yawOffset(),
            plan.rotation().pitch + step.pitchOffset()).clamped();

        // was: WZ.m_super(pa, target, cur, candidate, step.m_while(), step.m_try(), step.m_super(),
        //                  plan.m_long(), plan.m_static() && !plan.m_while() && !step.m_static())
        StepResult sr = evaluator.evaluate(context, target, current, candidate,
            step.yawSpeed(), step.pitchSpeed(), step.fastCorrection(),
            plan.holdPitch(),
            plan.currentHardRaycast() && !plan.overshootAim() && !step.angularFlick());

        // was: Wv.m_super(pa, target, cur, wzRot, limitA, limitB, hardGate&&engaged, shortWindow,
        //                  step.fastCorrection, plan.pullbackFlick, plan.currentHardRaycast,
        //                  plan.detachedAim || plan.overshootAim || step.angularFlick)
        FinalResult fr = pipeline.solve(target, current, sr.rotation(), sr.limitA(), sr.limitB(),
            hardGate && engaged, shortWindow, step.fastCorrection(),
            plan.pullbackFlick(), plan.currentHardRaycast(),
            plan.detachedAim() || plan.overshootAim() || step.angularFlick());

        return fr.rotation().clamped().withGcd().withFlagC();
    }

    @Override
    public NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range) {
        ensure(ctx);
        context.setParam(range, false, false);   // was: pa.m_super(f, false, false)
        if (target == null) {
            return NursVec3.ZERO;
        }
        RotValue current = ctx.currentRotation();
        boolean valid = context.validity(target, current);        // was: pa.m_super(oRn, cg2)
        boolean timerFlag = context.timer().elapsedAtLeast(0);    // was: pa.m_super() (timer gate)
        boolean engaged = gate.engaged(context, target);          // was: pp.m_super(pa, oRn)
        // was: pd.m_super(pW.m_try(oRn), oRn, bl, bl2, bl3) — shrunken box
        return aimEngine.aimPoint(target.shrunkBox(), target, valid, timerFlag, engaged);
    }

    @Override
    public void onTick(NursCtx ctx, NursTarget target, float range) {
        ensure(ctx);
        context.update(range);   // was: pg.m_super(uy, oRn, f): pa update
    }

    /** was: pg.m_super(uy, float) — reset path. */
    public void resetState(NursCtx ctx, float range) {
        ensure(ctx);
        context.update(range);
        lastTargetId = Integer.MIN_VALUE;
        reset();
        lastResetMs = System.currentTimeMillis();
    }

    @Override
    public boolean engagedFlag() {
        return pipeline != null && pipeline.active();   // was: pg.m_static() → Wv.m_super()
    }

    public void reset() {
        lastTargetId = Integer.MIN_VALUE;
        if (planner != null) planner.reset();
        if (shaper != null) shaper.reset();
        if (evaluator != null) evaluator.reset();
        if (pipeline != null) pipeline.reset();
        if (aimEngine != null) aimEngine.reset();
    }
}
