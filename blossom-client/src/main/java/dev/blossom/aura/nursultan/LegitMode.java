package dev.blossom.aura.nursultan;

/** pG (LEGIT, id legit). */
public final class LegitMode implements NMode {
    private final LegitSettings s;
    public LegitMode(LegitSettings settings) { this.s = settings; }

    @Override
    public NRot rotate(NContext c, boolean attackFlag, float range) {
        NRot cur = c.playerRotation();
        NRot delta = NAim.deltaTo(c, cur, c.targetEye());
        if (s.snapOnHit() && attackFlag) {
            NRot r = cur.add(delta);
            return s.normalizeInput() ? r.withGcd(true) : r;
        }
        float yawClamp = s.yawSpeedClamp(), pitchClamp = s.pitchSpeedClamp();
        float noise = (float) (c.gaussian() * (double) s.randomStrength());
        float cy = cur.yaw(), cp = cur.pitch();
        float ty = NMath.lerp(s.yawSpeed(), cy, cy + NMath.clamp(delta.yaw(), -yawClamp, yawClamp));
        float tp = cp;
        if (s.rotatePitch()) tp = NMath.lerp(s.pitchSpeed(), cp, cp + NMath.clamp(delta.pitch(), -pitchClamp, pitchClamp));
        NRot r = new NRot(NMath.stepToward(cy, ty, yawClamp) + noise, NMath.stepToward(cp, tp, pitchClamp) + noise);
        return s.normalizeInput() ? r.withGcd(true) : r;
    }

    @Override public NVec aimPoint(NContext c, float range) { return c.targetEye(); }
}
