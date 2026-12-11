package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * The pF gate. Faithful port of Nursultan {@code game.runtime.pM} — decides whether the pipeline must
 * pause and demand a correction ({@code pF.m_while()} exposes {@link #demanding()}).
 *
 * <p>Original instance slots ({@code pM.f_while Object[8]}), all kept here:
 * <ul>
 *   <li>[0] = boolean "demanding correction" (reset f_static[0]=false; set true while the box-distance
 *       gate holds, cleared on timeout)</li>
 *   <li>[1] = boolean "drift tracking armed" (set true by every drift recording)</li>
 *   <li>[2] = boolean "distance delta stored"</li>
 *   <li>[3] = double last distance</li>
 *   <li>[4] = double stored distance delta</li>
 *   <li>[5] = double stored (player.x − target.x)</li>
 *   <li>[6] = double stored (player.z − target.z)</li>
 *   <li>[7] = long correction deadline</li>
 * </ul>
 *
 * <p>All numeric literals are resolved from {@code pM.ntfClinit} ({@code f_try}, {@code f_static},
 * {@code f_transient}, {@code f_protected}, {@code f_double}); the original array index is noted on each.
 */
// was: pM
final class PMGate {

    private static final long HOLD_MS = 420L;            // was: f_transient[1]
    private static final long SOFT_HOLD_MS = 320L;       // was: f_transient[2]
    private static final double BOX_MARGIN = 1.35;       // was: f_protected[0] / f_try[15]
    private static final double SOFT_BOX_MARGIN = 1.25;  // was: f_protected[1]
    private static final double MISS_RADIUS = 1.0;       // was: f_try[16]
    private static final double LEN_EPS = 1.0E-6;        // was: f_try[17]
    private static final double MOVE_EPS_SQ = 0.0064;    // was: f_try[4]
    private static final double DRIFT_FAR = 1.18;        // was: f_try[6]  (with vertical bias)
    private static final double DRIFT_NEAR = 1.05;       // was: f_try[7]  (without)
    private static final double DELTA_STORED_NEG = -0.025;   // was: f_try[8]
    private static final double DIST_GROWING = 0.025;    // was: f_try[9] / f_try[12]
    private static final double FLIP_DIST = 1.65;        // was: f_try[10]
    private static final double CLOSE_DIST = 0.92;       // was: f_try[11]
    private static final double PROJ_MIN = 0.0;          // was: f_try[18]
    private static final double PROJ_MAX = 1.0;          // was: f_try[19]

    private boolean demanding;                           // was: f_while[0] (f_double[0])
    private boolean driftArmed;                          // was: f_while[1] (f_double[16])
    private boolean deltaStored;                         // was: f_while[2] (f_double[26]/[37])
    private double lastDist;                             // was: f_while[3] (f_double[35]/[39])
    private double lastDistDelta;                        // was: f_while[4] (f_double[36])
    private double relX;                                 // was: f_while[5] (f_double[21]/[23]/[30]/[32]/[42])
    private double relZ;                                 // was: f_while[6] (f_double[22]/[24]/[31]/[33]/[45])
    private long correctionDeadline;                     // was: f_while[7] (f_double[10]/[12]/[14])

    /** was: pM() ctor + m_long() — all slots at their defaults. */
    PMGate() {
        reset();
    }

    /** was: pM.m_while() — full reset. */
    public void reset() {
        demanding = false;                               // f_static[0]
        driftArmed = false;                              // f_static[1]
        deltaStored = false;                             // f_static[2]
        lastDist = 0.0;                                  // f_try[0]
        lastDistDelta = 0.0;                             // f_try[1]
        relX = 0.0;                                      // f_try[2]
        relZ = 0.0;                                      // f_try[3]
        correctionDeadline = 0L;                         // f_transient[0]
    }

    /** was: pM.m_super() — is the gate currently demanding a correction? */
    public boolean demanding() {
        return demanding;                                // f_double[8] = slot 0
    }

    /**
     * was: pM.m_super(pa, ORn, cg, cg, OOCI, OOjo, OOjo, double, double, float, boolean×4) (line 301) —
     * the main gate. Arg mapping pinned by pF line 698: (ctx, target, from, to, box, point=lerped pos,
     * targetPos, dist, boxDist, reach, close, driftBias(=pF boxGate/eyeToBox), prHit, f11). Returns true when a correction
     * burst is demanded (pF then skips its rotation solve for this tick).
     */
    public boolean gate(SpookyContext ctx, NursTarget target, RotValue from, RotValue to, BoxD box,
                        NursVec3 point, NursVec3 targetPos, double dist, double boxDist, float reach,
                        boolean close, boolean driftBias, boolean prHit, boolean f11) {
        if (ctx == null || target == null || from == null || to == null || box == null
            || point == null || targetPos == null) {
            reset();                                     // this.m_while()
            return false;                                // f_static[3]
        }
        boolean valid = ctx.validity(target, to);        // var17_15 — pa.m_super(ORn, cg)
        boolean armed = f11 || valid;                    // var18_16 — f_static[4]/[5]
        boolean drift = close && detectDrift(ctx, targetPos, dist, driftBias);   // var19_17
        long now = System.currentTimeMillis();           // var20_18
        if (drift && armed) {
            if (boxDist <= (double) reach + BOX_MARGIN) {
                demanding = true;                        // f_static[8]
                correctionDeadline = now + HOLD_MS;      // f_double[10] = slot 7
            } else if (prHit && close && armed && boxDist <= (double) reach + SOFT_BOX_MARGIN) {
                demanding = true;                        // f_static[9]
                correctionDeadline = now + SOFT_HOLD_MS; // f_double[12] = slot 7
            }
        }
        if (demanding) {                                 // f_double[13] = slot 0
            if (segmentMisses(from, box, point, reach, f11)) {
                reset();                                 // this.m_while()
                recordDrift(ctx, targetPos, dist);       // this.m_super(var7_7, var8_8)
                return true;                             // f_static[10]
            }
            if (now > correctionDeadline) {              // f_double[14] = slot 7
                demanding = false;                       // f_static[11]
                recordDrift(ctx, targetPos, dist);
                return false;                            // f_static[12]
            }
            recordDrift(ctx, targetPos, dist);
            return close && armed;                       // f_static[13]/[14]
        }
        recordDrift(ctx, targetPos, dist);
        return false;                                    // f_static[15]
    }

    /** was: pM.m_super(cg, OOCI, OOjo, float, boolean) (line 260) — true when the aim segment misses the box. */
    private boolean segmentMisses(RotValue from, BoxD box, NursVec3 point, float reach, boolean f11) {
        if (f11) {
            return false;                                // f_static[29]
        }
        NursVec3 dir = NursVec3.fromRotation(from.yaw, from.pitch);   // Wq.m_super(cg.m_super(), cg.m_protected())
        NursVec3 end = point.add(dir.scale((double) reach + BOX_MARGIN));  // f_try[15]
        NursVec3 center = box.center();                  // oOCI.m_transient()
        NursVec3 closest = closestOnSegment(point, end, center);      // this.m_super(oOjo, oOjo3, center)
        NursVec3 clamped = new NursVec3(                 // oOjo5 — each axis clamped into the box
            NursMath.clamp(closest.x(), box.minX(), box.maxX()),
            NursMath.clamp(closest.y(), box.minY(), box.maxY()),
            NursMath.clamp(closest.z(), box.minZ(), box.maxZ()));
        return closest.distance(clamped) >= MISS_RADIUS ? true : false;   // f_try[16], f_static[30]/[31]
    }

    /** was: pM.m_super(OOjo, OOjo, OOjo) (line 246) — closest point of segment [start,end] to {@code to}. */
    private static NursVec3 closestOnSegment(NursVec3 start, NursVec3 end, NursVec3 to) {
        NursVec3 seg = end.subtract(start);              // oOjo2.m_try(oOjo) = end − start
        double lenSq = seg.x() * seg.x() + seg.y() * seg.y() + seg.z() * seg.z();   // OOjo.m_double()
        if (lenSq <= LEN_EPS) {                          // f_try[17]
            return start;
        }
        double t = NursMath.clamp(to.subtract(start).dot(seg) / lenSq, PROJ_MIN, PROJ_MAX);   // f_try[18]/[19]
        return start.add(seg.scale(t));
    }

    /** was: pM.m_super(OOjo, double, boolean) (line 358) — relative-motion drift detector. */
    private boolean detectDrift(SpookyContext ctx, NursVec3 pos, double dist, boolean driftBias) {
        if (!driftArmed) {                               // f_double[16] = slot 1
            return false;                                // f_static[16]
        }
        NursVec3 player = playerPos(ctx);
        double curX = player.x() - pos.x();              // var5_4 — yY.UC() − oOjo.f_while (x)
        double curZ = player.z() - pos.z();              // var7_5 — yY.Pq() − oOjo.f_try (z)
        double deltaX = curX - relX;                     // var9_6 — f_double[21] = slot 5
        double deltaZ = curZ - relZ;                     // var11_7 — f_double[22] = slot 6
        double deltaSq = deltaX * deltaX + deltaZ * deltaZ;    // var13_8
        if (deltaSq < MOVE_EPS_SQ) {                     // f_try[4]
            return false;                                // f_static[17]
        }
        boolean flipped = relX * curX + relZ * curZ <= 0.0;    // var15_9 — f_try[5]
        double miss = closestApproach(deltaX, deltaZ, deltaSq);    // var16_10
        double driftLimit = driftBias ? DRIFT_FAR : DRIFT_NEAR;    // f_try[6]/[7]
        if (miss > driftLimit) {
            return true;                                 // f_static[20]
        }
        double distDelta = dist - lastDist;              // var20_12 — f_double[25] = slot 3
        boolean condA = deltaStored && lastDistDelta < DELTA_STORED_NEG && distDelta > DIST_GROWING;
        // f_double[26]/[27] = slots 2/4, f_try[8]/[9] — f_static[21]/[22]
        boolean condB = flipped && Math.min(lastDist, dist) <= FLIP_DIST;   // f_double[28] = slot 3, f_try[10]
        boolean condC = Math.min(lastDist, dist) <= CLOSE_DIST && distDelta > DIST_GROWING;
        // f_double[29] = slot 3, f_try[11]/[12] — f_static[25]/[26]
        return condA || condB || condC;                  // f_static[27]/[28]
    }

    /** was: pM.m_super(double, double, double, double, double) (line 271) — miss distance of the rel-motion line. */
    private double closestApproach(double deltaX, double deltaZ, double deltaSq) {
        double t = NursMath.clamp(-(relX * deltaX + relZ * deltaZ) / deltaSq, PROJ_MIN, PROJ_MAX);
        // f_double[30]/[31] = slots 5/6, f_try[13]/[14]
        double px = relX + deltaX * t;                   // f_double[32] = slot 5
        double pz = relZ + deltaZ * t;                   // f_double[33] = slot 6
        return Math.hypot(px, pz);
    }

    /** was: pM.m_super(OOjo, double) (line 281) — store the drift reference frame. */
    private void recordDrift(SpookyContext ctx, NursVec3 pos, double dist) {
        if (driftArmed) {                                // f_double[34] = slot 1
            lastDistDelta = dist - lastDist;             // f_double[36] = slot 4, f_double[35] = slot 3
            deltaStored = true;                          // f_double[37] = slot 2, f_static[32]
        }
        driftArmed = true;                               // f_double[38] = slot 1, f_static[33]
        lastDist = dist;                                 // f_double[39] = slot 3
        NursVec3 player = playerPos(ctx);
        relX = player.x() - pos.x();                     // f_double[42] = slot 5 — yY.UC() − oOjo.f_while
        relZ = player.z() - pos.z();                     // f_double[45] = slot 6 — yY.Pq() − oOjo.f_try
    }

    /**
     * was: {@code pa.f_super[0]} static player → {@code yY.UC()/Pq()} entity position. The port has no
     * feet-position snapshot; {@code NursPlayer.eyePos()} is used (its x/z equal the entity position in
     * the source game, only the y offset differs, which these horizontal deltas never read).
     */
    private static NursVec3 playerPos(SpookyContext ctx) {
        return ctx.ctx() != null ? ctx.ctx().player.eyePos() : NursVec3.ZERO;
    }
}
