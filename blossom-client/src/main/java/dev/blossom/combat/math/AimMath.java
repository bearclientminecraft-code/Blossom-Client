package dev.blossom.combat.math;

/**
 * Pure aiming math, no Minecraft types, so it runs in {@code CombatMathSelfTest}.
 * Coordinate system: Minecraft world, +Y up, yaw 0 looks toward +Z (south), yaw +90 looks toward -X (west),
 * pitch +90 looks straight down. Angles are degrees.
 */
public final class AimMath {
    private AimMath() {}

    public record V3(double x, double y, double z) {
        public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }
        public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }
        public V3 mul(double k) { return new V3(x * k, y * k, z * k); }
        public double dot(V3 o) { return x * o.x + y * o.y + z * o.z; }
        public V3 cross(V3 o) { return new V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x); }
        public double length() { return Math.sqrt(dot(this)); }
        public boolean finite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
    }

    public record Rot(float yaw, float pitch) {}

    public static float wrapDegrees(float d) {
        float r = d % 360f;
        if (r >= 180f) r -= 360f;
        if (r < -180f) r += 360f;
        return r;
    }

    /** Unit look vector of a rotation (same convention as vanilla Entity.getRotationVector). */
    public static V3 lookVector(float yaw, float pitch) {
        double p = Math.toRadians(pitch), y = Math.toRadians(-yaw);
        double cp = Math.cos(p);
        return new V3(Math.sin(y) * cp, -Math.sin(p), Math.cos(y) * cp);
    }

    /** Rotation that looks from {@code from} to {@code to}; null when the points coincide or are not finite. */
    public static Rot anglesTo(V3 from, V3 to) {
        V3 d = to.sub(from);
        if (!d.finite()) return null;
        double flat = Math.sqrt(d.x() * d.x() + d.z() * d.z());
        if (flat < 1e-9 && Math.abs(d.y()) < 1e-9) return null;
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z(), d.x())) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y(), flat));
        return new Rot(wrapDegrees(yaw), pitch);
    }

    /**
     * Smallest rotation step the mouse can produce at this sensitivity option value (0..1):
     * (0.6*s + 0.2)^3 * 8 * 0.15 degrees per mouse count (vanilla Mouse.updateMouse + Entity.changeLookDirection).
     */
    public static double mouseStep(double sensitivityOption) {
        double s = Math.max(0.0, Math.min(1.0, sensitivityOption));
        double f = s * 0.6 + 0.2;
        return f * f * f * 8.0 * 0.15;
    }

    /**
     * Moves from {@code current} toward {@code target} by a whole number of mouse steps per axis (so the resulting
     * rotation stays on the grid a real mouse produces), yaw by the short way round, pitch clamped to +-90.
     * {@code step <= 0} disables the quantisation.
     */
    public static Rot snapTo(Rot current, Rot target, double step) {
        float dYaw = wrapDegrees(target.yaw() - current.yaw());
        float dPitch = target.pitch() - current.pitch();
        if (step > 0) {
            dYaw = (float) (Math.round(dYaw / step) * step);
            dPitch = (float) (Math.round(dPitch / step) * step);
        }
        float pitch = Math.max(-90f, Math.min(90f, current.pitch() + dPitch));
        return new Rot(current.yaw() + dYaw, pitch);
    }

    /**
     * Point of a hitbox to aim at: the eye clamped into the central half of the box, so the point is well inside the box
     * (chest height for a player) and the result never sits on the surface. Falls back to the box center.
     */
    public static V3 aimPoint(V3 eye, V3 min, V3 max) {
        V3 c = new V3((min.x() + max.x()) / 2, (min.y() + max.y()) / 2, (min.z() + max.z()) / 2);
        double hx = (max.x() - min.x()) / 4, hy = (max.y() - min.y()) / 4, hz = (max.z() - min.z()) / 4;
        V3 p = new V3(clamp(eye.x(), c.x() - hx, c.x() + hx), clamp(eye.y(), c.y() - hy, c.y() + hy),
            clamp(eye.z(), c.z() - hz, c.z() + hz));
        return p.sub(eye).length() < 1e-6 ? c : p;
    }

    /**
     * Aim point that needs the smallest turn: the point of the current look ray nearest to the box center, clamped into the
     * central part of the box ({@code shrink} 0..1 of the half size, around a center moved by {@code jitter} in -1..1 per
     * axis, at most 40 % of the half size). The result is always strictly inside the box.
     */
    public static V3 aimPointNearRay(V3 eye, V3 look, V3 min, V3 max, double shrink, V3 jitter) {
        double hx = (max.x() - min.x()) / 2, hy = (max.y() - min.y()) / 2, hz = (max.z() - min.z()) / 2;
        V3 c = new V3((min.x() + max.x()) / 2 + jitter.x() * hx * 0.4, (min.y() + max.y()) / 2 + jitter.y() * hy * 0.4,
            (min.z() + max.z()) / 2 + jitter.z() * hz * 0.4);
        double t = Math.max(0.0, c.sub(eye).dot(look));
        V3 p = eye.add(look.mul(t));
        V3 q = new V3(clamp(p.x(), c.x() - hx * shrink, c.x() + hx * shrink), clamp(p.y(), c.y() - hy * shrink, c.y() + hy * shrink),
            clamp(p.z(), c.z() - hz * shrink, c.z() + hz * shrink));
        return q.sub(eye).length() < 1e-6 ? c : q;
    }

    /** Distance from a point to a box (0 inside). */
    public static double distanceToBox(V3 p, V3 min, V3 max) {
        double dx = Math.max(Math.max(min.x() - p.x(), 0), p.x() - max.x());
        double dy = Math.max(Math.max(min.y() - p.y(), 0), p.y() - max.y());
        double dz = Math.max(Math.max(min.z() - p.z(), 0), p.z() - max.z());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Slab test: does the ray origin + t*dir (0 <= t <= maxDist, dir a unit vector) hit the box. */
    public static boolean rayHitsBox(V3 origin, V3 dir, V3 min, V3 max, double maxDist) {
        double t0 = 0, t1 = maxDist;
        double[] o = {origin.x(), origin.y(), origin.z()}, d = {dir.x(), dir.y(), dir.z()};
        double[] lo = {min.x(), min.y(), min.z()}, hi = {max.x(), max.y(), max.z()};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                if (o[i] < lo[i] || o[i] > hi[i]) return false;
                continue;
            }
            double a = (lo[i] - o[i]) / d[i], b = (hi[i] - o[i]) / d[i];
            if (a > b) { double t = a; a = b; b = t; }
            t0 = Math.max(t0, a);
            t1 = Math.min(t1, b);
            if (t0 > t1) return false;
        }
        return true;
    }

    /**
     * Distance in screen pixels between the screen center and the projection of {@code point}, for a camera at
     * {@code eye} looking along (yaw, pitch). {@code screenHeightPx} is the height of the surface the circle is drawn on
     * (scaled GUI pixels), {@code fovYDeg} the vertical field of view. Returns +infinity for points behind the camera.
     */
    public static double screenOffsetPx(V3 eye, float yaw, float pitch, V3 point, double screenHeightPx, double fovYDeg) {
        V3 forward = lookVector(yaw, pitch);
        double yawRad = Math.toRadians(yaw);
        V3 right = new V3(-Math.cos(yawRad), 0, -Math.sin(yawRad));
        V3 up = right.cross(forward);
        V3 v = point.sub(eye);
        double z = v.dot(forward);
        if (!(z > 1e-6)) return Double.POSITIVE_INFINITY;
        double focal = (screenHeightPx / 2.0) / Math.tan(Math.toRadians(fovYDeg) / 2.0);
        return focal * Math.hypot(v.dot(right) / z, v.dot(up) / z);
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
}
