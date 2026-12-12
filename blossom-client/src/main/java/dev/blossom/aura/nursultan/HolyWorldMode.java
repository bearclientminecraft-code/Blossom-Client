package dev.blossom.aura.nursultan;

/** pb (HOLYWORLD, id holyworld). */
public final class HolyWorldMode implements NMode {
    private int counter;

    @Override
    public NRot rotate(NContext c, boolean attackFlag, float range) {
        if (counter > 0) counter--;
        if (attackFlag) counter = 2;
        if (counter == 0) return c.serverRotation();
        NRot cur = c.playerRotation();
        NRot d = NAim.deltaTo(c, cur, NAim.pick(c, 0.01, true, range));
        float hyp = (float) Math.hypot(Math.abs(d.yaw()), Math.abs(d.pitch()));
        // The original divides by hyp unguarded (NaN rotation when the delta is exactly zero); here that case keeps cur.
        if (!(hyp > 0.0f)) return cur.add(0.0f, 0.0f).withFlag4(true).withGcd(true);
        float limYaw = Math.abs(d.yaw() / hyp) * 360.0f;
        float limPitch = Math.abs(d.pitch() / hyp) * 360.0f;
        float yaw = cur.yaw() + Math.min(Math.max(d.yaw(), -limYaw), limYaw);
        float pitch = cur.pitch() + Math.min(Math.max(d.pitch(), -limPitch), limPitch);
        return new NRot(yaw, pitch).withFlag4(true).withGcd(true);
    }

    @Override public void reset() { counter = 0; }

    @Override public NVec aimPoint(NContext c, float range) { return NAim.pick(c, 0.01, true, range); }
}
