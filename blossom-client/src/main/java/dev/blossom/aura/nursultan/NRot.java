package dev.blossom.aura.nursultan;

/**
 * Nursultan {@code cg}: yaw, pitch and two flags. {@code gcd} is cg.f_super[5] (m_static(boolean)): the getters snap the
 * angle to the mouse-sensitivity step relative to the previous rotation (see {@link NGcd}). {@code flag4} is cg.f_super[4]
 * (m_super(boolean)); its consumer was not found in the analysed classes, so it is carried and not interpreted.
 * Like cg, {@link #add} and {@link #delta} return objects with both flags cleared.
 */
public record NRot(float yaw, float pitch, boolean gcd, boolean flag4) {
    public NRot(float yaw, float pitch) { this(yaw, pitch, false, false); }

    public NRot add(NRot o) { return new NRot(yaw + o.yaw, pitch + o.pitch); }
    public NRot add(float dyaw, float dpitch) { return new NRot(yaw + dyaw, pitch + dpitch); }
    /** cg.m_static(cg): this - other, yaw wrapped to (-180, 180]. */
    public NRot delta(NRot other) { return new NRot(NMath.wrapDegrees(yaw - other.yaw), pitch - other.pitch); }
    public NRot withGcd(boolean v) { return new NRot(yaw, pitch, v, flag4); }
    public NRot withFlag4(boolean v) { return new NRot(yaw, pitch, gcd, v); }
    public boolean finite() { return Float.isFinite(yaw) && Float.isFinite(pitch); }
}
