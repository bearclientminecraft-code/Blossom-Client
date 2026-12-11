package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursPlayer;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Per-tick context handed to rotation modes. Ports the roles of Nursultan {@code cW} (current/real rotation)
 * and carries the {@link GameAccess} plus the module settings snapshot reader.
 */
public final class NursCtx {
    public final NursPlayer player;
    public final GameAccess game;
    public final AuraSettingsReader settings;

    public NursCtx(NursPlayer player, GameAccess game, AuraSettingsReader settings) {
        this.player = player;
        this.game = game;
        this.settings = settings;
    }

    /** was: cW.m_while() — current client rotation (player yaw/pitch). */
    public RotValue currentRotation() { return player.rotation(); }

    /**
     * was: cW.m_super() — "real" rotation. In Nursultan this returns the server-rotation override of the
     * {@code ca} manager while it is active; Blossom has no persistent server-rotation override, so this is
     * the current client rotation. The difference only matters while ca is mid-override, which this port does not have.
     */
    public RotValue realRotation() { return player.rotation(); }

    /** was: cW.m_super(OOjo) — look-rotation from a direction vector relative to the eye. */
    public RotValue lookRotation(NursVec3 aimPoint) {
        NursVec3 dir = aimPoint.subtract(player.eyePos());
        double yaw = NursMathNurs.wrapDegrees(NursMathNurs.atan2Deg(dir.z(), dir.x()) - 90.0);
        double pitch = -NursMathNurs.atan2Deg(dir.y(), Math.hypot(dir.x(), dir.z()));
        return new RotValue((float) yaw, (float) pitch);
    }

    /** Math aliasing so modes do not import core.NursMath twice under different names. */
    private static final class NursMathNurs {
        static double wrapDegrees(double v) {
            double d = v % 360.0;
            if (d >= 180.0) d -= 360.0;
            if (d < -180.0) d += 360.0;
            return d;
        }
        static double atan2Deg(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
    }
}
