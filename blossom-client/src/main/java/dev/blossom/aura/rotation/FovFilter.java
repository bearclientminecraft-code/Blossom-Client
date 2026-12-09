package dev.blossom.aura.rotation;

public final class FovFilter {
    private FovFilter() {
    }

    /**
     * @param fovDegrees full cone angle. Pass any value you like later, for example one derived
     *                   from the game's real field of view; the filter only compares angles.
     */
    public static boolean inFov(Rotation look, Rotation toTarget, float fovDegrees) {
        return RotationMath.angleBetween(look, toTarget) <= fovDegrees * 0.5;
    }

    public static boolean allows(AuraRotationSettings s, Rotation look, Rotation toTarget) {
        return !s.fovEnabled || inFov(look, toTarget, s.fov);
    }
}
