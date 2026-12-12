package dev.blossom.aura.nursultan;

/** Minimal 3D vector (world axes: x east, y up, z south), independent of Minecraft so the core can be unit-checked. */
public record NVec(double x, double y, double z) {
    public NVec minus(NVec o) { return new NVec(x - o.x, y - o.y, z - o.z); }
    public double distSq(NVec o) {
        double dx = x - o.x, dy = y - o.y, dz = z - o.z;
        return dx * dx + dy * dy + dz * dz;
    }
    public boolean finite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
}
