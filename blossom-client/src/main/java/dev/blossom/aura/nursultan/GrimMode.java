package dev.blossom.aura.nursultan;

/** pB (GRIM, id grimVulcan). */
public final class GrimMode implements NMode {
    @Override
    public NRot rotate(NContext c, boolean attackFlag, float range) {
        if (c.ticksSinceAttack() > 1 && !attackFlag) return c.serverRotation();
        NRot cur = c.playerRotation();
        NRot delta = NAim.deltaTo(c, cur, NAim.nearest(c, 0.01));
        float yaw = attackFlag ? delta.yaw() : 10.0f;
        float pitch = attackFlag ? delta.pitch() : (cur.pitch() > 0.0f ? -10.0f : 10.0f);
        return cur.add(yaw, pitch).withGcd(true);
    }

    @Override public NVec aimPoint(NContext c, float range) { return NAim.nearest(c, 0.01); }
}
