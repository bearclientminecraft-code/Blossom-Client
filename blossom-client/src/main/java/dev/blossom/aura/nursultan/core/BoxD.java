package dev.blossom.aura.nursultan.core;

/** Axis-aligned box. Port of Nursultan {@code game.runtime.OOCI} (Minecraft Box mirror).
 * Field mapping: minX=f_super, minY=f_while, minZ=f_static, maxX=f_try, maxY=f_long, maxZ=f_transient. */
public record BoxD(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {

    public BoxD expand(double d) {
        return new BoxD(minX - d, minY - d, minZ - d, maxX + d, maxY + d, maxZ + d);
    }
    /** was: OOCI.m_super(double) — shrink per side (negative expand). */
    public BoxD shrink(double d) { return expand(-d); }
    /** was: OOCI.m_while(OOjo,OOjo) — ray/segment vs box intersection, empty if no hit. */
    public java.util.Optional<NursVec3> raycast(NursVec3 from, NursVec3 to) {
        double dx = to.x() - from.x(), dy = to.y() - from.y(), dz = to.z() - from.z();
        double[] t0 = clip(from.x(), dx, minX, maxX);
        double[] t1 = clip(from.y(), dy, minY, maxY);
        double[] t2 = clip(from.z(), dz, minZ, maxZ);
        double enter = Math.max(t0[0], Math.max(t1[0], t2[0]));
        double exit = Math.min(t0[1], Math.min(t1[1], t2[1]));
        if (exit < 0.0 || enter > exit || enter > 1.0 || exit < 0.0) return java.util.Optional.empty();
        double t = Math.max(enter, 0.0);
        return java.util.Optional.of(new NursVec3(from.x() + dx * t, from.y() + dy * t, from.z() + dz * t));
    }
    private static double[] clip(double origin, double dir, double lo, double hi) {
        if (Math.abs(dir) < 1.0E-9) {
            return origin >= lo && origin <= hi ? new double[]{0.0, 1.0} : new double[]{1.0, 0.0};
        }
        double a = (lo - origin) / dir, b = (hi - origin) / dir;
        return a <= b ? new double[]{a, b} : new double[]{b, a};
    }
    /** was: OOCI.m_try(OOjo) */
    public boolean contains(NursVec3 p) {
        return p.x() >= minX && p.x() <= maxX && p.y() >= minY && p.y() <= maxY && p.z() >= minZ && p.z() <= maxZ;
    }
    /** was: OOCI.m_transient() */
    public NursVec3 center() {
        return new NursVec3((minX + maxX) * 0.5, (minY + maxY) * 0.5, (minZ + maxZ) * 0.5);
    }
    public double sizeX() { return maxX - minX; }
    public double sizeY() { return maxY - minY; }
    public double sizeZ() { return maxZ - minZ; }
    /** Point from per-axis fractions (0..1). was: lerp pattern used in pd/pR. */
    public NursVec3 pointAt(double fx, double fy, double fz) {
        return new NursVec3(minX + (maxX - minX) * fx, minY + (maxY - minY) * fy, minZ + (maxZ - minZ) * fz);
    }
    /** was: OOCI.m_while(OOjo) usage as "clamp point into box". */
    public NursVec3 clamp(NursVec3 p) {
        return new NursVec3(
            NursMath.clamp(p.x(), minX, maxX),
            NursMath.clamp(p.y(), minY, maxY),
            NursMath.clamp(p.z(), minZ, maxZ));
    }
}
