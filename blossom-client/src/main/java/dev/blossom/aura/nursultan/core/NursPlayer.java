package dev.blossom.aura.nursultan.core;

/**
 * Snapshot of the local player for one tick. Port of the members of Nursultan {@code uy}/{@code yY}/{@code wf}
 * that the rotation code reads. Built once per tick by the glue layer; pure code only reads it.
 */
public record NursPlayer(
    float yaw,
    float pitch,
    NursVec3 eyePos,          // was: yY.m_this(1.0f) — fully interpolated eye position
    NursVec3 velocity,        // was: yY.PI()
    /** was: yY.m_volatile(delta). ASSUMPTION (unverifiable from bytecode): normalized horizontal speed =
     *  clamp(|v| / 0.28 blocks-per-tick sprint speed, 0..1). Used as "moving" gate (>0.9) and decay factor. */
    float speedNorm,
    int ticksSinceAttack,     // was: wf.m_class()
    boolean spaceHeld,        // was: OOUj.f_protected
    boolean usingItem,        // was: yY.m_throws()-family checks
    boolean gliding,          // was: yY.mt()
    boolean onGround,         // was: yY.PC()
    boolean sprinting,
    boolean inWater,          // was: ORx.SWIMMING / PW
    double sensitivity,       // was: mouse sensitivity option 0..1
    float fallDistance        // was: yY.f_double[29]
) {
    /** was: cW.m_while() — the rotation the client currently has. */
    public RotValue rotation() { return new RotValue(yaw, pitch); }
}
