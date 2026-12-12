package dev.blossom.aura.nursultan;

/** pv (FUNTIME_SNAP, id funtimeSnap). */
public final class FuntimeSnapMode implements NMode {
    private int counter;
    private volatile boolean pitchReset;

    /** AttackAura.f_static[1]: the original sets it when aimType is FUNTIME_SNAP and the global tick % 50 == 0. */
    public void requestPitchReset() { pitchReset = true; }

    @Override
    public NRot rotate(NContext c, boolean attackFlag, float range) {
        NRot cur = c.playerRotation();
        NRot delta = NAim.deltaTo(c, cur, NAim.pick(c, 0.2, !c.throughWalls(), range));
        if (counter > 0) counter--;
        if (attackFlag) {
            counter = 9;
            return cur.add(delta).withGcd(true).withFlag4(true);
        }
        float age = (float) c.playerAge();
        float base = counter != 0 ? cur.yaw() : c.serverRotation().yaw();
        if (pitchReset) {
            pitchReset = false;
            return new NRot(cur.yaw(), -90.0f).add(NMath.sin(age) * 17.0f, 0.0f).withFlag4(true);
        }
        if (counter <= 8) {
            float yawOffset = NMath.wrapDegrees(base - cur.yaw()) + NMath.sin(age) * 17.0f;
            float r = c.randomFloat(30.0f, 50.0f);
            cur = cur.add(NMath.clamp(yawOffset, -r, r), NMath.cos(age) * 4.0f + NMath.clamp(delta.pitch(), -2.0f, 2.0f));
        }
        return cur.withFlag4(true);
    }

    @Override public void reset() { counter = 0; pitchReset = false; }

    @Override public NVec aimPoint(NContext c, float range) { return NAim.pick(c, 0.2, !c.throughWalls(), range); }
}
