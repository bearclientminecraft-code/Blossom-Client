package dev.blossom.aura.nursultan.core;

/**
 * The only world-facing surface the pure rotation code may use. Implemented once by the glue layer
 * (Minecraft-dependent). Every query is snapshotted/validated by the implementation; pure code must
 * treat results as read-only values.
 */
public interface GameAccess {
    /** was: fW.m_super(uy, ORn, rotationPair, range, checkVisibility) — a ray from the eye along the rotation
     *  reaches the target's box within range; when {@code checkVisibility} the ray must not hit a block first. */
    boolean rayReachesTarget(NursPlayer player, NursTarget target, RotPair rotation, double range, boolean checkVisibility);

    /** was: su.m_super(uy, ORn, boolean, float, Function) — best aim point on the (expanded) target box surface:
     *  samples the box faces, keeps points within {@code range} of the eye, filters by raycast when
     *  {@code checkVisibility}, picks min horizontal distance to eye, tie-break by angle from {@code from} rotation;
     *  fallback = target center (see NursGlue for the exact port). */
    NursVec3 surfaceAimPoint(NursPlayer player, NursTarget target, boolean checkVisibility, float range,
                             double boxExpand, RotValue from);

    /** was: su.m_super(ORn, uy, double) — nearest point of the (shrunk by {@code expand}) target box to the eye. */
    NursVec3 nearestBoxPoint(NursPlayer player, NursTarget target, double expand);

    /** was: su.m_static(uy) — the player cannot attack right now (screens, riding, using item, gliding,
     *  swimming, inside block etc.). */
    boolean cannotAttackNow(NursPlayer player);

    /** was: fW.m_super(uy, OOCI) — box visible in the camera frustum (az render gate). */
    boolean boxVisible(BoxD box);

    /** was: pg.m_while(ORn, cg, float) — Spooky's rotation-validity oracle: the ray along the rotation reaches
     *  the target within {@code range} and blocks do not get in the way first (see NursGlue). */
    boolean rotationValid(NursPlayer player, NursTarget target, RotValue rotation, float range);

    /** was: pg.m_super(ORn, cg, float) — best look-point on the target for the current rotation. */
    NursVec3 rotationLookPoint(NursPlayer player, NursTarget target, RotValue rotation, float range);

    /** was: OLm.a_(player, box) — no block collides with the box (fall simulation in pp). */
    boolean boxFreeOfBlocks(BoxD box);

    /** was: OOCr block raycast — first block hit position between the points, or null. */
    NursVec3 blockRaycast(NursVec3 from, NursVec3 to);

    /** Server-side attack cooldown progress of the main-hand item, 0..1 (vanilla getAttackCooldownProgress). */
    float attackCooldownProgress();

    /** The entity the crosshair currently points at (was: wf raycast hit entity), or null. */
    NursTarget crosshairTarget(float reach);
}
