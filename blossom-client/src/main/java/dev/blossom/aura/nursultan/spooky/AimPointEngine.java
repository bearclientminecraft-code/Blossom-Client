package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.rotation.NursCtx;

/**
 * Aim-point engine. Port of Nursultan {@code game.runtime.pd}.
 *
 * <p>Original state slots ({@code pd.f_super Object[14]}):
 * [0]=Wj rng, [1]=next recalc time (long), [2]=zone (pI), [3..5]=x/y/z fractions,
 * [6..8]=previous x/y/z fractions (crit smoothing), [9]=phase (float), [10]=side sign (float),
 * [11..12]=baseline relative dx/dz (double), [13]=baseline-initialized flag.
 * All constants below come from the resolved {@code ntfClinit} tables.
 */
public final class AimPointEngine {
    private final NursRng rng;          // was: f_super[0] = new Wj()
    private SpookyContext ctx;          // player snapshot source (was: pa.f_super[0] static player)

    private long nextRecalcTime;        // was: f_super[1]
    private AimZone zone;               // was: f_super[2]
    private float fracX;                // was: f_super[3]
    private float fracY;                // was: f_super[4]
    private float fracZ;                // was: f_super[5]
    private float prevFracX;            // was: f_super[6]
    private float prevFracY;            // was: f_super[7]
    private float prevFracZ;            // was: f_super[8]
    private float phase;                // was: f_super[9]
    private float sideSign;             // was: f_super[10]
    private double baseRelX;            // was: f_super[11]
    private double baseRelZ;            // was: f_super[12]
    private boolean baselineInit;       // was: f_super[13]

    /** Contract ctor: no player context — relative-velocity/eye terms degrade (see below). */
    public AimPointEngine(NursRng rng) {
        this.rng = rng;
        // was: pd ctor — zone values()[1] = UPPER_CHEST; fractions f_static[0..5]; phase U(0,2π); sign f_static[6]
        this.zone = AimZone.UPPER_CHEST;
        this.fracX = 0.5f;
        this.fracY = 0.68f;
        this.fracZ = 0.5f;
        this.prevFracX = 0.5f;
        this.prevFracY = 0.68f;
        this.prevFracZ = 0.5f;
        this.phase = (float) rng.uniform(0.0, Math.PI * 2.0);
        this.sideSign = 1.0f;
        this.nextRecalcTime = 0L;
        this.baseRelX = 0.0;
        this.baseRelZ = 0.0;
        this.baselineInit = false;
    }

    /** Preferred ctor: engine wired to the SpookyContext so the player snapshot is available. */
    public AimPointEngine(SpookyContext ctx, NursRng rng) {
        this(rng);
        this.ctx = ctx;
    }

    public void setContext(SpookyContext ctx) {
        this.ctx = ctx;
    }

    /** was: pd.m_super() — reset to the reset-table state. */
    public void reset() {
        this.nextRecalcTime = 0L;
        this.zone = AimZone.UPPER_CHEST;
        this.fracX = 0.5f;
        this.fracY = 0.5f;
        this.fracZ = 0.5f;
        this.prevFracX = 0.5f;
        this.prevFracY = 0.68f;
        this.prevFracZ = 0.5f;
        this.phase = (float) rng.uniform(0.0, Math.PI * 2.0);
        this.sideSign = 1.0f;
        this.baseRelX = 0.0;
        this.baseRelZ = 0.0;
        this.baselineInit = false;
        this.rng.reset();   // was: Wj.m_super()
    }

    /**
     * was: pd.m_super(OOCI,ORn,b,b,b) — full aim point: direction-change detection, scheduled zone/fraction
     * re-roll, velocity lead (player weight 0.42), sine wobble, blend of base toward lead point, final
     * box clamp with the y band 46%..92%.
     */
    public NursVec3 aimPoint(BoxD box, NursTarget target, boolean bl, boolean bl2, boolean bl3) {
        long now = System.currentTimeMillis();
        boolean dirChange = detectDirectionChange(box);   // was: m_static(OOCI)
        if (dirChange) {
            this.nextRecalcTime = 0L;
        }
        if (now >= nextRecalcTime || !bl || dirChange) {
            reroll(now, bl, bl2, bl3);
        }
        NursVec3 center = box.center();
        NursCtx c = playerCtx();
        NursVec3 targetVel = target != null && target.velocity() != null ? target.velocity() : NursVec3.ZERO;
        NursVec3 playerVel = c != null && c.player.velocity() != null ? c.player.velocity() : NursVec3.ZERO;
        double relX = targetVel.x() - playerVel.x() * 0.42;
        double relZ = targetVel.z() - playerVel.z() * 0.42;
        double relH = Math.hypot(relX, relZ);
        double dist = eyeDistance(center);
        double lead = bl
            ? NursMath.clamp(dist * 0.18 + relH * 2.4, 0.18, 1.25)
            : NursMath.clamp(dist * 0.46 + relH * 5.8, 0.85, 5.2);
        NursVec3 base = basePoint(box);   // was: m_while(OOCI)
        NursVec3 leadPoint = new NursVec3(
            center.x() + relX * lead,
            center.y() + targetVel.y() * NursMath.clamp(lead * 0.42, 0.0, 1.45),
            center.z() + relZ * lead);
        if (target != null && target.box() != null) {
            leadPoint = target.box().clamp(leadPoint);   // was: pW.m_while(oRn, p)
        }
        float wobble = bl ? 0.014f : 0.046f;
        double sizeX = box.sizeX();
        double sizeY = box.sizeY();
        double sizeZ = box.sizeZ();
        double wobbleX = Math.sin((double) now * 0.0105 + (double) phase) * sizeX * (double) wobble;
        double wobbleY = Math.cos((double) now * 0.0073 + (double) (phase * 0.73f)) * sizeY * (double) wobble * 0.28;
        double wobbleZ = Math.sin((double) now * 0.0121 + (double) (phase * 1.31f)) * sizeZ * (double) wobble;
        double blend = bl && !dirChange
            ? (bl2 && bl3 ? 0.13 : 0.075)
            : (bl2 && bl3 ? 0.58 : 0.38);
        NursVec3 point = lerp(base, leadPoint, blend).add(new NursVec3(wobbleX, wobbleY, wobbleZ));
        return clampIntoBox(box, point);
    }

    /** was: pd.m_while(OOCI) — base point at the current zone fractions. */
    public NursVec3 basePoint(BoxD box) {
        return box.pointAt(fracX, fracY, fracZ);
    }

    /**
     * was: pd.m_super(OOCI) — base point with a per-call y re-jitter:
     * y fraction = clamp(fracY + U(-0.08, 0.08), 0.5, 0.9).
     */
    public NursVec3 jitteredBasePoint(BoxD box) {
        float fy = NursMath.clamp(fracY + rng.uniform(-0.08f, 0.08f), 0.5f, 0.9f);
        return box.pointAt(fracX, fy, fracZ);
    }

    // ---- private helpers (resolved pseudocode of pd) ----

    /**
     * was: pd.m_static(OOCI) — direction-change detector. Tracks the player position (eye snapshot)
     * relative to the box center; signals a change when the movement dot flips sign (moved &gt; 0.12)
     * or the cross term grows (|cross| &gt; 0.32, moved &gt; 0.2).
     */
    private boolean detectDirectionChange(BoxD box) {
        NursCtx c = playerCtx();
        if (c == null) {
            return false;   // no player snapshot: detector inert
        }
        NursVec3 center = box.center();
        double px = c.player.eyePos().x() - center.x();
        double pz = c.player.eyePos().z() - center.z();
        if (!baselineInit) {
            this.baseRelX = px;
            this.baseRelZ = pz;
            this.baselineInit = true;
            return false;
        }
        double dot = baseRelX * px + baseRelZ * pz;
        double cross = baseRelZ * pz - baseRelX * px;
        double dx = px - baseRelX;
        double dz = pz - baseRelZ;
        double moved = Math.hypot(dx, dz);
        boolean dotFlip = dot <= 0.0 && moved > 0.12;
        boolean crossHit = Math.abs(cross) > 0.32 && moved > 0.2;
        this.baseRelX = px;
        this.baseRelZ = pz;
        return dotFlip || crossHit;
    }

    /** was: pd.m_super(long,boolean,boolean,boolean) — zone re-roll + fraction re-draw + timer schedule. */
    private void reroll(long now, boolean bl, boolean bl2, boolean bl3) {
        AimZone prevZone = zone;
        // shift: previous fractions = current fractions
        this.prevFracX = fracX;
        this.prevFracY = fracY;
        this.prevFracZ = fracZ;
        AimZone picked = selectZone(bl, bl2, bl3);
        this.zone = picked;
        if (zone == prevZone && rng.bernoulli(bl ? 0.62f : 0.44f)) {
            this.zone = zone.next(rng);   // was: pI.m_super(Wj) — force a different zone
        }
        // side sign: 55% flip, otherwise a fresh random sign
        this.sideSign = rng.bernoulli(0.55f) ? -sideSign : rng.signf();
        switch (zone) {
            case HEAD_LINE -> {                     // ordinal 3
                this.fracX = NursMath.clamp(0.5f + rng.triangular(-0.13f, 0.13f), 0.34f, 0.66f);
                this.fracY = rng.triangular(0.78f, 0.91f);
                this.fracZ = NursMath.clamp(0.5f + rng.triangular(-0.11f, 0.11f), 0.34f, 0.66f);
            }
            case SHOULDER -> {                      // ordinal 2
                this.fracX = NursMath.clamp(0.5f + sideSign * rng.triangular(0.17f, 0.32f), 0.18f, 0.82f);
                this.fracY = rng.triangular(0.62f, bl2 ? 0.82f : 0.78f);
                this.fracZ = NursMath.clamp(0.5f + rng.triangular(-0.2f, 0.2f), 0.22f, 0.78f);
            }
            case MID_CHEST -> {                     // ordinal 0
                this.fracX = NursMath.clamp(0.5f + rng.triangular(-0.22f, 0.22f), 0.24f, 0.76f);
                this.fracY = rng.triangular(0.56f, 0.69f);
                this.fracZ = NursMath.clamp(0.5f + rng.triangular(-0.22f, 0.22f), 0.24f, 0.76f);
            }
            case UPPER_CHEST -> {                   // ordinal 1 (default branch)
                this.fracX = NursMath.clamp(0.5f + rng.triangular(-0.19f, 0.19f), 0.26f, 0.74f);
                this.fracY = rng.triangular(0.66f, bl2 && bl3 ? 0.86f : 0.82f);
                this.fracZ = NursMath.clamp(0.5f + rng.triangular(-0.2f, 0.2f), 0.24f, 0.76f);
            }
        }
        if (bl) {
            // crit smoothing: lerp previous toward the new fraction
            this.prevFracX = NursMath.lerp(0.46f, prevFracX, fracX);
            this.prevFracY = NursMath.lerp(0.58f, prevFracY, fracY);
            this.prevFracZ = NursMath.lerp(0.46f, prevFracZ, fracZ);
        }
        this.phase = (float) rng.uniform(0.0, Math.PI * 2.0);   // was: Wq.m_super(0.0, 2π)
        long lo = (long) (bl ? (bl2 ? 64.0 : 82.0) : 58.0);
        long hi = (long) (bl ? (bl2 ? 145.0 : 205.0) : 165.0);
        this.nextRecalcTime = now + rng.intInclusive((int) lo, (int) hi);
    }

    /** was: pd.m_super(boolean,boolean,boolean) → pI — zone selector with thresholds 0.42/0.74, 0.38/0.76/0.91, 0.46/0.76/0.92. */
    private AimZone selectZone(boolean bl, boolean bl2, boolean bl3) {
        float f = rng.uniform(0.0f, 1.0f);
        if (bl2 && bl3) {
            if (f < 0.42f) return AimZone.UPPER_CHEST;
            if (f < 0.74f) return AimZone.SHOULDER;
            return AimZone.HEAD_LINE;
        }
        if (bl) {
            if (f < 0.38f) return AimZone.SHOULDER;
            if (f < 0.76f) return AimZone.UPPER_CHEST;
            if (f < 0.91f) return AimZone.MID_CHEST;
            return AimZone.HEAD_LINE;
        }
        if (f < 0.46f) return AimZone.UPPER_CHEST;
        if (f < 0.76f) return AimZone.SHOULDER;
        if (f < 0.92f) return AimZone.HEAD_LINE;
        return AimZone.MID_CHEST;
    }

    /** was: pd.m_super(OOCI,OOjo) — final clamp: x/z into the box, y into the 46%..92% band. */
    private NursVec3 clampIntoBox(BoxD box, NursVec3 p) {
        double h = box.sizeY();
        return new NursVec3(
            NursMath.clamp(p.x(), box.minX(), box.maxX()),
            NursMath.clamp(p.y(), box.minY() + h * 0.46, box.minY() + h * 0.92),
            NursMath.clamp(p.z(), box.minZ(), box.maxZ()));
    }

    /** was: pd.m_super(OOjo,OOjo,double) — component-wise lerp from {@code from} to {@code to}. */
    private static NursVec3 lerp(NursVec3 from, NursVec3 to, double t) {
        return new NursVec3(
            NursMath.lerp(t, from.x(), to.x()),
            NursMath.lerp(t, from.y(), to.y()),
            NursMath.lerp(t, from.z(), to.z()));
    }

    private NursCtx playerCtx() {
        return ctx != null ? ctx.ctx() : null;
    }

    /** was: player eye at tick delta 1.0 ({@code yY.m_this(1.0f)}) distance to the box center; 0.0 without a snapshot. */
    private double eyeDistance(NursVec3 center) {
        NursCtx c = playerCtx();
        if (c == null || c.player.eyePos() == null) return 0.0;
        return c.player.eyePos().distance(center);
    }
}
