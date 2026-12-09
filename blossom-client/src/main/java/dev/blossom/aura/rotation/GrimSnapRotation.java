package dev.blossom.aura.rotation;

import java.util.Optional;

/**
 * GrimAC SNAP: smoothly turns to the target when an attack is near, then glides back to the real rotation.
 * With Return Rotation off it stays on the target for as long as one exists.
 */
public final class GrimSnapRotation implements RotationMode {
    private static final double RETURN_DONE_EPS = 1.0;

    private final AuraRotationSettings s;
    private final RotationStepper stepper = new RotationStepper();
    private Rotation current;

    public GrimSnapRotation(AuraRotationSettings settings) {
        this.s = settings;
    }

    @Override
    public Optional<RotationResult> update(RotationInput in) {
        Rotation target = in.toTarget();
        boolean aim = target != null && (in.attackReady() || !s.returnRotation);
        Rotation base = current != null ? current : in.playerReal();
        float factor = Math.max(0.15f, 1f - s.rotationSmoothing);
        float inertia = s.rotationSmoothing * 0.6f;
        Rotation next;

        if (aim) {
            next = stepper.step(base, target, factor, s.rotationSpeed, inertia,
                    RotationStepper.accelFor(s.rotationSpeed, s.rotationSmoothing));
        } else if (current != null) {
            Rotation stepped = stepper.step(base, in.playerReal(), factor, s.returnSpeed, inertia,
                    RotationStepper.accelFor(s.returnSpeed, s.rotationSmoothing));
            if (RotationMath.remaining(stepped, in.playerReal()) <= RETURN_DONE_EPS) {
                reset();
                return Optional.empty();
            }
            next = stepped;
        } else {
            return Optional.empty();
        }

        if (s.gcdFix) {
            next = RotationMath.quantize(base, next, RotationMath.gcdStep(in.sensitivity()));
        }
        current = next;
        return Optional.of(new RotationResult(next, s.visualRotation, s.rotationCorrection));
    }

    @Override
    public void reset() {
        current = null;
        stepper.reset();
    }
}
