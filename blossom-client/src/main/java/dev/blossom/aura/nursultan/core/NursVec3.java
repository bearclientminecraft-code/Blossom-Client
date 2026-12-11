package dev.blossom.aura.nursultan.core;

/** 3D vector. Port of Nursultan {@code game.runtime.OOjo} (itself a mirror of Minecraft Vec3d). */
public record NursVec3(double x, double y, double z) {
    public static final NursVec3 ZERO = new NursVec3(0.0, 0.0, 0.0);

    public NursVec3 add(NursVec3 o) { return new NursVec3(x + o.x, y + o.y, z + o.z); }
    /** was: OOjo.m_super(OOjo) */
    public NursVec3 subtract(NursVec3 o) { return new NursVec3(x - o.x, y - o.y, z - o.z); }
    /** was: OOjo.m_super(double) */
    public NursVec3 scale(double s) { return new NursVec3(x * s, y * s, z * s); }
    /** was: OOjo.m_try() */
    public NursVec3 normalize() {
        double len = Math.sqrt(x * x + y * y + z * z);
        return len < 1.0E-4 ? ZERO : new NursVec3(x / len, y / len, z / len);
    }
    /** was: OOjo.m_while(OOjo) */
    public double dot(NursVec3 o) { return x * o.x + y * o.y + z * o.z; }
    /** was: OOjo.m_static(OOjo) */
    public NursVec3 cross(NursVec3 o) {
        return new NursVec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
    }
    /** was: OOjo.m_interface(OOjo) — squared distance (float precision in the original) */
    public float squaredDistance(NursVec3 o) {
        float dx = (float) (o.x - x), dy = (float) (o.y - y), dz = (float) (o.z - z);
        return dx * dx + dy * dy + dz * dz;
    }
    /** was: OOjo.m_double(OOjo) */
    public double distance(NursVec3 o) {
        double dx = o.x - x, dy = o.y - y, dz = o.z - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
    /** Component-wise lerp towards {@code o} by {@code t}. */
    public NursVec3 lerp(NursVec3 o, double t) {
        return new NursVec3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t);
    }
    /** Horizontal (xz) length. */
    public double horizontal() { return Math.sqrt(x * x + z * z); }
    /** Direction vector from (yaw, pitch) in degrees, Minecraft convention. was: OOjo.m_super(float,float) */
    public static NursVec3 fromRotation(float yaw, float pitch) {
        double yawRad = Math.toRadians(-yaw), pitchRad = Math.toRadians(-pitch);
        return new NursVec3(
            Math.cos(yawRad) * Math.cos(pitchRad),
            Math.sin(pitchRad),
            Math.sin(yawRad) * Math.cos(pitchRad));
    }
}
