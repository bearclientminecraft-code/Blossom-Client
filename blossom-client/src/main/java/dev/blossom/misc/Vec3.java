package dev.blossom.misc;

public record Vec3(double x, double y, double z) {
    public static final Vec3 ZERO = new Vec3(0, 0, 0);

    public Vec3 add(Vec3 o) { return new Vec3(x + o.x, y + o.y, z + o.z); }
    public Vec3 sub(Vec3 o) { return new Vec3(x - o.x, y - o.y, z - o.z); }
    public Vec3 scale(double k) { return new Vec3(x * k, y * k, z * k); }
    public double length() { return Math.sqrt(x * x + y * y + z * z); }
    public double distanceTo(Vec3 o) { return sub(o).length(); }
    public Vec3 lerp(Vec3 b, double t) { return new Vec3(x + (b.x - x) * t, y + (b.y - y) * t, z + (b.z - z) * t); }
    public boolean isFinite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
}
