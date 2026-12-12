package dev.blossom.aura.nursultan;

import java.util.ArrayList;
import java.util.List;

/** Port of su (aim point selection) and cW.m_super(cg, OOjo) (rotation toward a point). */
public final class NAim {
    private NAim() {}

    /** cW.m_super(OOjo): absolute yaw/pitch from {@code eye} to {@code point}. */
    public static NRot rotationTo(NVec eye, NVec point) {
        double dx = point.x() - eye.x(), dy = point.y() - eye.y(), dz = point.z() - eye.z();
        float yaw = NMath.wrapDegrees((float) (NMath.atan2.applyAsDouble(dz, dx) * NMath.RAD_TO_DEG) - 90.0f);
        float pitch = -(float) (NMath.atan2.applyAsDouble(dy, Math.sqrt(dx * dx + dz * dz)) * NMath.RAD_TO_DEG);
        return new NRot(yaw, pitch);
    }

    /** cW.m_super(cg current, OOjo point) = rotationTo(...) - current, yaw wrapped. */
    public static NRot deltaTo(NContext c, NRot current, NVec point) {
        return rotationTo(c.eye(), point).delta(current);
    }

    /** su.m_super(ORn, uy, double): the point of the contracted box nearest to the eye. */
    public static NVec nearest(NContext c, double contract) {
        NBox b = c.targetBox().contract(contract);
        NVec e = c.eye();
        return new NVec(NMath.clampD(e.x(), b.minX(), b.maxX()),
                        NMath.clampD(e.y(), b.minY(), b.maxY()),
                        NMath.clampD(e.z(), b.minZ(), b.maxZ()));
    }

    /**
     * su.m_super(Function, uy, ORn, boolean, float): grid of candidate points on the contracted box.
     * 11 height slices; per slice the axis point, 6 points on each Z face and 6 on each X face; plus the eye's nearest
     * point when the eye is inside the target's column. Candidates must be inside {@code range} and (when
     * {@code visibilityCheck}) reachable by a block-free ray. Best = least horizontal distance to the target eye,
     * then least angular distance to the current rotation; fallback = the target eye.
     */
    public static NVec pick(NContext c, double contract, boolean visibilityCheck, float range) {
        NBox b = c.targetBox().contract(contract);
        NVec eye = c.eye();
        NVec tp = c.targetPos();
        double rangeSq = (double) (range * range);
        List<NVec> pts = new ArrayList<>();
        double ys = b.sizeY() / 10.0, xs = b.sizeX() / 5.0, zs = b.sizeZ() / 5.0;
        for (int iy = 0; iy <= 10; iy++) {
            double y = b.minY() + iy * ys;
            add(pts, new NVec(tp.x(), y, tp.z()), eye, rangeSq);
            for (int ix = 0; ix <= 5; ix++) {
                double x = b.minX() + ix * xs;
                add(pts, new NVec(x, y, b.minZ()), eye, rangeSq);
                add(pts, new NVec(x, y, b.maxZ()), eye, rangeSq);
            }
            for (int iz = 0; iz <= 5; iz++) {
                double z = b.minZ() + iz * zs;
                add(pts, new NVec(b.maxX(), y, z), eye, rangeSq);
                add(pts, new NVec(b.minX(), y, z), eye, rangeSq);
            }
        }
        double ex = eye.x() - tp.x(), ez = eye.z() - tp.z();
        if (ex * ex + ez * ez < 0.25) {
            add(pts, new NVec(NMath.clampD(eye.x(), b.minX(), b.maxX()), b.minY(),
                              NMath.clampD(eye.z(), b.minZ(), b.maxZ())), eye, rangeSq);
        }
        NVec te = c.targetEye();
        NRot cur = c.playerRotation();
        NVec best = null;
        double bestH = 0, bestR = 0;
        for (NVec p : pts) {
            if (visibilityCheck && c.blockBetween(eye, p)) continue;
            double dx = p.x() - te.x(), dz = p.z() - te.z();
            double h = dx * dx + dz * dz;
            NRot d = deltaTo(c, cur, p);
            double r = Math.hypot(d.yaw(), d.pitch());
            if (best == null || h < bestH || (h == bestH && r < bestR)) { best = p; bestH = h; bestR = r; }
        }
        return best != null ? best : te;
    }

    private static void add(List<NVec> out, NVec p, NVec eye, double rangeSq) {
        if (eye.distSq(p) < rangeSq) out.add(p);
    }
}
