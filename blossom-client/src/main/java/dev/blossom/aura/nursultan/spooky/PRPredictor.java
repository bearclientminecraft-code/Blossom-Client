package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.rotation.NursCtx;

/**
 * Port of Nursultan {@code game.runtime.pr} — the proximity/hit predictor whose boolean feeds pF's
 * suspicion {@code prHit} (weight 0.22 in the proximity score, and gates {@code engage}).
 *
 * <p>Behavior: a counter tracks "target looks walled-in / crown covered" evidence gathered from the
 * block layout around the target's block position (face neighbours, square rings at radius 1 and 3,
 * and the 3×3 crown two blocks above). Evidence bumps the counter by 2 (cap 8); otherwise it decays
 * by 1. {@code prHit} = counter ≥ 5 while in range, or counter ≥ 2 beyond reach + 0.75. Guard
 * failures (no player snapshot/world, null target/box/point) zero the counter and return false.
 *
 * <p>Deviation: the decompiled solidity helpers read their int offsets/thresholds from a scrambled
 * boolean/byte pool ("unable to fully structure code"), so the face-neighbour count is resolved to
 * the classic 6-neighbour check (the only reading under which the {@code f_static[2]}=6 threshold is
 * reachable); ring/crown scans are transcribed directly. Block solidity is answered through
 * {@link GameAccess#boxFreeOfBlocks(BoxD)} over the unit block box (the port's only block-collision
 * oracle), in place of the original {@code OLm}/{@code FS}/{@code OOjp} blockstate lookup.
 */
// was: pr
final class PRPredictor {

    private static final float REACH_PAD = 0.75f;       // was: f_while[0]
    private static final int FAR_HIT_AT = 2;            // was: f_static[0]
    private static final int FACES_ALL = 6;             // was: f_static[2]
    private static final int RING1_HIT = 8;             // was: f_static[3]
    private static final int CROWN_MIN = 2;             // was: f_static[4]
    private static final int RING1_MID = 6;             // was: f_static[5]
    private static final int RING3_HIT = 8;             // was: f_static[6]
    private static final int RING1_SOME = 5;            // was: f_static[7]
    private static final int RING3_SOME = 8;            // was: f_static[8]
    private static final int COUNTER_CAP = 8;           // was: f_static[9]
    private static final int COUNTER_GAIN = 2;          // was: f_static[10]
    private static final int HIT_AT = 5;                // was: f_static[11]
    private static final int DECAY = 1;                 // was: f_long[4]/[17]
    private static final int RING_RADIUS_LOW = 1;       // was: f_long[7]
    private static final int RING_RADIUS_FAR = 3;       // was: f_static[1]
    private static final int RING_HEIGHT_SPAN = 1;      // was: f_long[8]/[9]
    private static final int CROWN_Y_OFFSET = 2;        // was: f_static[16]

    private int counter;                                // was: f_super[0]

    /** was: pr.m_super() — reset the counter. */
    void reset() {
        counter = 0;
    }

    /**
     * was: pr.m_super(ORn, OOCI, OOjo, double, float) (line 161) — the per-tick prediction.
     * Argument mapping pinned by pF: (target, box, lerpedPos, dist, reach); the original read the
     * global player/world from {@code pa.f_super[0]}, the port takes them from the context.
     */
    boolean predict(SpookyContext ctx, NursTarget target, BoxD box, NursVec3 point, double dist, float reach) {
        NursCtx snap = ctx == null ? null : ctx.ctx();
        GameAccess game = ctx == null ? null : ctx.game();
        if (snap == null || game == null || target == null || box == null || point == null) {
            counter = 0;
            return false;
        }
        if (dist > (double) (reach + REACH_PAD)) {
            counter = Math.max(0, counter - DECAY);                 // was: Math.max(f_long[3], counter - f_long[4])
            return counter >= FAR_HIT_AT;
        }
        NursVec3 tp = target.pos();
        int bx = floor(tp.x());
        int by = floor(tp.y());
        int bz = floor(tp.z());
        int faces = countFaces(game, bx, by, bz);
        int ring1 = countRing(game, bx, by, bz, RING_RADIUS_LOW, by, by + RING_HEIGHT_SPAN);
        int ring3 = countRing(game, bx, by, bz, RING_RADIUS_FAR, by, by + RING_HEIGHT_SPAN);
        int crown = countCrown(game, bx, by, bz);
        boolean enclosed = faces >= FACES_ALL || ring1 >= RING1_HIT;
        boolean crowned = crown >= CROWN_MIN && (ring1 >= RING1_MID || ring3 >= RING3_HIT);
        boolean tallStack = ring1 >= RING1_SOME && ring3 >= RING3_SOME;
        if (enclosed || crowned || tallStack) {
            counter = Math.min(COUNTER_CAP, counter + COUNTER_GAIN);
        } else {
            counter = Math.max(0, counter - DECAY);
        }
        return counter >= HIT_AT;
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }

    /** was: pr.m_while(OOCS) — the block at pos has a collision shape. */
    private static boolean solid(GameAccess game, int x, int y, int z) {
        return !game.boxFreeOfBlocks(new BoxD(x, y, z, x + 1.0, y + 1.0, z + 1.0));
    }

    /** was: pr.m_super(OOCS) (line 246) — solidity of the 6 face neighbours of the target block. */
    private static int countFaces(GameAccess game, int x, int y, int z) {
        int n = 0;                                                  // was: f_long[20]=0
        if (solid(game, x + 1, y, z)) n++;                          // was: f_long[21..23] offsets
        if (solid(game, x - 1, y, z)) n++;
        if (solid(game, x, y + 1, z)) n++;
        if (solid(game, x, y - 1, z)) n++;
        if (solid(game, x, y, z + 1)) n++;
        if (solid(game, x, y, z - 1)) n++;
        return n;
    }

    /** was: pr.m_super(OOCS,int,int,int) (line 231) — solid count on the square ring of radius n, heights [lo..hi]. */
    private static int countRing(GameAccess game, int x, int y, int z, int n, int lo, int hi) {
        int count = 0;                                              // was: f_long[41]=0
        for (int i = -n; i <= n; ++i) {
            for (int j = -n; j <= n; ++j) {
                if (Math.abs(i) != n && Math.abs(j) != n) continue;
                for (int k = lo; k <= hi; ++k) {
                    if (solid(game, x + i, k, z + j)) count++;
                }
            }
        }
        return count;
    }

    /** was: pr.m_static(OOCS) (line 312) — solid count in the 3×3 crown above the target block. */
    private static int countCrown(GameAccess game, int x, int y, int z) {
        int count = 0;                                              // was: f_long[42]=0
        int cy = y + CROWN_Y_OFFSET;
        for (int i = -1; i <= 1; ++i) {
            for (int j = -1; j <= 1; ++j) {
                if (solid(game, x + i, cy, z + j)) count++;
            }
        }
        return count;
    }
}
