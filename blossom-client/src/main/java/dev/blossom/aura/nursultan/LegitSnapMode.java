package dev.blossom.aura.nursultan;

/** pV (LEGIT_SNAP, id legitSnap). */
public final class LegitSnapMode implements NMode {
    @Override
    public NRot rotate(NContext c, boolean attackFlag, float range) {
        if (!c.fallFlying() && !attackFlag) return c.serverRotation();
        NRot cur = c.playerRotation();
        NRot delta = NAim.deltaTo(c, cur, NAim.pick(c, 0.01, !c.throughWalls(), range));
        if (Math.hypot((double) delta.yaw(), (double) delta.pitch()) > 30.0) return c.serverRotation();
        if (c.rayHitsTarget(cur, (double) range)) return c.serverRotation();
        return cur.add(delta).withGcd(true);
    }
}
