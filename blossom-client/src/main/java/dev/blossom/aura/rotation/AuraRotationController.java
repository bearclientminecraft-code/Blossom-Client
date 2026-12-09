package dev.blossom.aura.rotation;

import java.util.Optional;
import java.util.Random;

/** Entry point for the Aura module. Per tick: aimRotation() for the chosen target, then tick(). */
public final class AuraRotationController {
    private final AuraRotationSettings settings;
    private final GrimSnapRotation snap;
    private final GrimFocusRotation focus;
    private final AimPointPicker picker;
    private AuraRotationSettings.Mode lastMode;

    public AuraRotationController(AuraRotationSettings settings) {
        this(settings, new Random());
    }

    public AuraRotationController(AuraRotationSettings settings, Random rng) {
        this.settings = settings;
        this.snap = new GrimSnapRotation(settings);
        this.focus = new GrimFocusRotation(settings);
        this.picker = new AimPointPicker(rng);
        this.lastMode = settings.mode;
    }

    /**
     * Rotation from the eye to a jittered spot inside the target's hitbox (Jitter hitbox), or null if the box is invalid.
     * Call it once per tick while a target is selected; targetId is any stable id (the entity id).
     */
    public Rotation aimRotation(int targetId, double eyeX, double eyeY, double eyeZ,
                                double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        settings.sanitize();
        AimPointPicker.AimPoint p = picker.pick(targetId, minX, minY, minZ, maxX, maxY, maxZ, settings.hitboxJitter);
        if (p == null) {
            return null;
        }
        return RotationMath.toTarget(eyeX, eyeY, eyeZ, p.x(), p.y(), p.z());
    }

    public Optional<RotationResult> tick(Rotation playerReal, Rotation toTarget, boolean attackReady, double sensitivity) {
        settings.sanitize();
        if (settings.mode != lastMode) {
            snap.reset();
            focus.reset();
            lastMode = settings.mode;
        }
        Rotation target = toTarget;
        if (target != null && !FovFilter.allows(settings, playerReal, target)) {
            target = null;
        }
        RotationInput in = new RotationInput(playerReal, target, attackReady, sensitivity);
        return (settings.mode == AuraRotationSettings.Mode.GRIM_SNAP ? snap : focus).update(in);
    }

    /** Call on module disable, world change and death. */
    public void reset() {
        snap.reset();
        focus.reset();
        picker.reset();
    }
}
