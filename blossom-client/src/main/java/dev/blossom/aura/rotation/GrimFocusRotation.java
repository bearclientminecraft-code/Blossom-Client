package dev.blossom.aura.rotation;

import java.util.Optional;

/** GrimAC FOCUS: stays pulled toward the target for as long as it exists, easing in and out. */
public final class GrimFocusRotation implements RotationMode {
    private static final double RELEASE_DONE_EPS = 1.0;
    private static final float MAX_TARGET_VELOCITY = 30f; // deg/tick; larger jumps are treated as a target swap

    private final AuraRotationSettings s;
    private final RotationStepper stepper = new RotationStepper();
    private Rotation current;
    private Rotation prevTarget;
    private float blend;

    public GrimFocusRotation(AuraRotationSettings settings) {
        this.s = settings;
    }

    @Override
    public Optional<RotationResult> update(RotationInput in) {
        Rotation target = in.toTarget();
        Rotation base = current != null ? current : in.playerReal();
        float soft = Math.max(0.15f, 1f - s.rotationSmoothing);
        float inertia = s.rotationSmoothing * 0.6f;
        Rotation next;

        if (target != null) {
            blend = Math.min(1f, blend + (s.focusTransition <= 0.5f ? 1f : 1f / s.focusTransition));

            float vy = 0f;
            float vp = 0f;
            if (prevTarget != null) {
                vy = RotationMath.wrap(target.yaw() - prevTarget.yaw());
                vp = target.pitch() - prevTarget.pitch();
                if (Math.hypot(vy, vp) > MAX_TARGET_VELOCITY) {
                    vy = 0f;
                    vp = 0f;
                }
            }
            prevTarget = target;

            Rotation goal = new Rotation(
                    target.yaw() + vy * s.targetTracking,
                    RotationMath.clampPitch(target.pitch() + vp * s.targetTracking));
            float eased = blend * blend * (3f - 2f * blend);
            next = stepper.step(base, goal, s.focusStrength * eased * soft, s.rotationSpeed, inertia,
                    RotationStepper.accelFor(s.rotationSpeed, s.rotationSmoothing));
        } else {
            prevTarget = null;
            blend = 0f;
            if (current == null) {
                return Optional.empty();
            }
            Rotation stepped = stepper.step(base, in.playerReal(), Math.max(s.focusStrength, 0.2f) * soft,
                    s.rotationSpeed, inertia, RotationStepper.accelFor(s.rotationSpeed, s.rotationSmoothing));
            if (RotationMath.remaining(stepped, in.playerReal()) <= RELEASE_DONE_EPS) {
                reset();
                return Optional.empty();
            }
            next = stepped;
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
        prevTarget = null;
        blend = 0f;
        stepper.reset();
    }
}
