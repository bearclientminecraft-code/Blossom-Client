package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursPlayer;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.rotation.NursCtx;

/**
 * Engagement gate. Port of Nursultan {@code game.runtime.pp}.
 *
 * <h2>Polarity (was: pp.m_super(pa,ORn))</h2>
 * The original returns {@code true} ("applicable") when the AttackAura module is absent or its boolean
 * setting is off — an "aura absent or disabled" early-out — and otherwise requires
 * {@code contextOk && !abort && isFallingFreely}, where {@code isFallingFreely = basicFallCriterion ||
 * twoTickFallSimulation}. The ported {@link #engaged} keeps exactly that polarity:
 * {@code auraAbsentOrDisabled || (contextOk && !abort && isFallingFreely)}.
 */
public final class EngagementGate {
    /**
     * Stand-in for the {@code Nursultan.m_super().Op()} module lookup plus its boolean setting
     * (was: {@code attackAura == null || !attackAura.m_char().m_continue()} → true).
     * {@code false} reproduces the "aura absent or disabled" branch.
     */
    private final boolean auraEnabled;

    public EngagementGate() {
        this(true);   // default: aura considered present and enabled (pipeline is running)
    }

    public EngagementGate(boolean auraEnabled) {
        this.auraEnabled = auraEnabled;
    }

    /** was: pp.m_super(pa,ORn) */
    public boolean engaged(SpookyContext ctx, NursTarget target) {
        if (!auraEnabled) {
            return true;   // was: aura == null || setting off → f_transient[0]
        }
        NursCtx c = ctx != null ? ctx.ctx() : null;
        if (c == null || c.player == null || c.game == null) {
            return false;   // was: player entity / world wrapper null → f_transient[1]
        }
        if (target == null) {
            return false;   // was: oRn == null
        }
        if (abort(c)) {
            return false;   // was: m_double()
        }
        if (!fallCriterion(c.player)
                && !fallSimulation(c.player, c.game)) {
            return false;   // was: !m_super(false, fallDist, vy) && !m_static()
        }
        return true;        // was: f_transient[3]
    }

    /**
     * was: pp.m_double() — abort conditions. Entity-state flags first, then the block-at-feet check,
     * then the final status probe. Returns true when any "problem" condition holds.
     */
    private boolean abort(NursCtx c) {
        NursPlayer p = c.player;
        // was: h_() (gliding), PW() (in water), Pf() (on ground), Up() (using item), UQ()
        if (p.gliding() || p.inWater() || p.onGround() || p.usingItem()) {
            return true;
        }
        // was: world.m_while(player.Uw()).m_super(Fk.w) — block state at the feet is water.
        // Closest available snapshot check: a small box at the feet is not free of blocks.
        if (!c.game.boxFreeOfBlocks(feetBox(p))) {
            return true;
        }
        // UNRECOVERABLE (native): yY.m_static(ONj.f_strictfp / f_package / f_void) entity-status probes
        // and AttackAura.m_public() (treated as false) are omitted — no snapshot data backs them.
        return false;
    }

    /**
     * was: pp.m_super(boolean,float,double) — basic fall criterion. With {@code bl=false} (the only
     * call sites pass {@code f_transient[2]=false} / {@code f_transient[8]=false}):
     * {@code vy < -0.008 && fallDist + 0.018 >= 0.08}.
     */
    private boolean fallCriterion(NursPlayer p) {
        double vy = p.velocity() != null ? p.velocity().y() : 0.0;
        if (vy < -0.008) {
            if (p.fallDistance() + 0.018f >= 0.08f) {
                return true;
            }
        }
        return false;
    }

    /**
     * was: pp.m_static() — two-tick free-fall simulation: while the vertical velocity is falling
     * (&lt; -0.008), move the player box down by {@code vy - 0.001} per tick, require the path to be
     * free of blocks, accumulate fall distance {@code += max(0, -vy)}, apply gravity
     * {@code vy = (vy - 0.08) * 0.98}, and return true as soon as the fall criterion holds.
     */
    private boolean fallSimulation(NursPlayer p, GameAccess game) {
        double vy = p.velocity() != null ? p.velocity().y() : 0.0;
        if (vy >= -0.008) {
            return false;
        }
        BoxD box = playerBox(p);
        float fallDist = p.fallDistance();
        double d = vy;
        for (int i = 0; i < 2; i++) {
            box = new BoxD(
                box.minX(), box.minY() + (d - 0.001), box.minZ(),
                box.maxX(), box.maxY() + (d - 0.001), box.maxZ());
            if (!game.boxFreeOfBlocks(box)) {
                return false;
            }
            fallDist += (float) Math.max(0.0, -d);
            if (fallDist + 0.018f >= 0.08f) {   // was: m_super(false, f, d) with d < -0.008 guaranteed
                return true;
            }
            d = (d - 0.08) * 0.98;
        }
        return false;
    }

    /** Small probe box around the feet (was: the block position check at {@code player.Uw()}). */
    private static BoxD feetBox(NursPlayer p) {
        NursVec3 eye = p.eyePos();
        double feetY = eye.y() - 1.62;   // ASSUMPTION: standing eye height 1.62 (not snapshotted)
        return new BoxD(eye.x() - 0.15, feetY - 0.05, eye.z() - 0.15,
                        eye.x() + 0.15, feetY + 0.05, eye.z() + 0.15);
    }

    /**
     * UNRECOVERABLE (native): the original read {@code yY.Of()} — the live player bounding box, which is
     * not part of the {@link NursPlayer} snapshot. Rebuilt from the eye position assuming the vanilla
     * 0.6 × 1.8 player dimensions and 1.62 eye height.
     */
    private static BoxD playerBox(NursPlayer p) {
        NursVec3 eye = p.eyePos();
        double feetY = eye.y() - 1.62;
        return new BoxD(eye.x() - 0.3, feetY, eye.z() - 0.3,
                        eye.x() + 0.3, feetY + 1.8, eye.z() + 0.3);
    }
}
