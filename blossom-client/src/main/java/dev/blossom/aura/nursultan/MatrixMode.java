package dev.blossom.aura.nursultan;

/** pK (MATRIX, id matrixVulcan). */
public final class MatrixMode implements NMode {
    @Override
    public NRot rotate(NContext c, boolean attackFlag, float range) {
        NVec aim = attackFlag ? NAim.nearest(c, 0.01) : NAim.pick(c, 0.01, !c.throughWalls(), range);
        NRot tgt = NAim.rotationTo(c.eye(), aim);
        NRot cur = c.playerRotation();
        float dyaw = NMath.wrapDegrees(tgt.yaw() - cur.yaw());
        float dpitch = tgt.pitch() - cur.pitch();
        double dist = Math.min(Math.hypot((double) dpitch, (double) dyaw), 45.0);
        if (!attackFlag) {
            double k = 1.0 - Math.pow((double) c.attackCooldown(3.0f), (double) c.randomFloat(3.0f, 6.0f));
            dist = NMath.reduce(k, dist, 0.0, 3.0);
        }
        double a = NMath.atan2.applyAsDouble((double) (cur.pitch() - tgt.pitch()),
                (double) NMath.wrapDegrees(cur.yaw() - tgt.yaw())) * NMath.RAD_TO_DEG - 90.0;
        double r = a * NMath.DEG_TO_RAD;
        return cur.add((float) (Math.sin(r) * dist), (float) (-Math.cos(r) * dist)).withGcd(true);
    }
}
