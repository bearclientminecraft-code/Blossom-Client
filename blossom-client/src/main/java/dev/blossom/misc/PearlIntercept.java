package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/** Pure math: where must a wind charge be aimed to meet a pearl that is already flying. */
public final class PearlIntercept {
    private PearlIntercept() {
    }

    /** @param flightTicks fractional ticks the charge flies after it is fired */
    public record Solution(Rotation rotation, double flightTicks, Vec3 aimPoint) {
    }

    /** Pearl positions at ticks 0..n from now; stops early at the first block collision. */
    public static List<Vec3> pearlPath(Vec3 pos, Vec3 vel, int ticks, BiPredicate<Vec3, Vec3> blocked) {
        List<Vec3> path = new ArrayList<>(ticks + 1);
        path.add(pos);
        Vec3 p = pos;
        Vec3 v = vel;
        for (int i = 0; i < ticks; i++) {
            Vec3 n = p.add(v);
            if (blocked.test(p, n)) {
                break;
            }
            path.add(n);
            p = n;
            v = new Vec3(v.x() * PearlPhysics.PEARL_DRAG,
                    v.y() * PearlPhysics.PEARL_DRAG - PearlPhysics.PEARL_GRAVITY,
                    v.z() * PearlPhysics.PEARL_DRAG);
        }
        return path;
    }

    /**
     * @param fireDelayTicks ticks from the pearl state you pass in until the charge is used (0 = this tick)
     */
    public static Optional<Solution> solve(Vec3 eye, Vec3 ownerVel, boolean onGround,
                                           Vec3 pearlPos, Vec3 pearlVel, int fireDelayTicks,
                                           BiPredicate<Vec3, Vec3> blocked) {
        if (!(eye.isFinite() && ownerVel.isFinite() && pearlPos.isFinite() && pearlVel.isFinite())) {
            return Optional.empty();
        }
        int f = Math.max(0, fireDelayTicks);
        List<Vec3> path = pearlPath(pearlPos, pearlVel, f + PearlPhysics.MAX_FLIGHT_TICKS, blocked);

        Vec3 carried = new Vec3(ownerVel.x(), onGround ? 0.0 : ownerVel.y(), ownerVel.z());
        Vec3 spawn = new Vec3(eye.x() + ownerVel.x() * f,
                eye.y() + (onGround ? 0.0 : ownerVel.y() * f) + PearlPhysics.CHARGE_SPAWN_Y_OFFSET,
                eye.z() + ownerVel.z() * f);

        double prevG = Double.NaN;
        for (int k = 1; f + k < path.size(); k++) {
            double g = required(spawn, path.get(f + k), k, carried).length() - PearlPhysics.CHARGE_SPEED;
            if (g <= 0.0) {
                double t = k;
                if (k > 1 && prevG > 0.0) {
                    t = (k - 1) + prevG / (prevG - g);
                }
                Vec3 aim = pathAt(path, f + t);
                Vec3 w = required(spawn, aim, t, carried);
                if (w.length() < 1e-6 || blocked.test(spawn, aim)) {
                    return Optional.empty();
                }
                return Optional.of(new Solution(RotationMath.toTarget(0, 0, 0, w.x(), w.y(), w.z()), t, aim));
            }
            prevG = g;
        }
        return Optional.empty();
    }

    /** Launch direction times speed needed to be at target after t ticks, with the owner's velocity already carried. */
    private static Vec3 required(Vec3 spawn, Vec3 target, double t, Vec3 carried) {
        Vec3 d = target.sub(spawn).scale(1.0 / t).sub(carried);
        return new Vec3(d.x(), d.y() + 0.5 * PearlPhysics.CHARGE_GRAVITY * t, d.z());
    }

    private static Vec3 pathAt(List<Vec3> path, double index) {
        int i = (int) Math.floor(index);
        if (i >= path.size() - 1) {
            return path.get(path.size() - 1);
        }
        return path.get(i).lerp(path.get(i + 1), index - i);
    }
}
