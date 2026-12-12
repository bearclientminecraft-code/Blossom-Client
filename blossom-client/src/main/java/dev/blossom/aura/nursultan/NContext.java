package dev.blossom.aura.nursultan;

/**
 * Everything the Nursultan rotation modes read from the game. The Minecraft side implements it once per tick.
 * Each method names the Nursultan call it replaces; the ones marked ASSUMED were mapped by usage, not by a name table.
 */
public interface NContext {
    /** cW.m_while(): the player's actual yaw/pitch. */
    NRot playerRotation();
    /** cW.m_super(): rotation manager's current rotation when it is active, otherwise {@link #playerRotation()}. */
    NRot serverRotation();
    /** wf.m_class(): ticks since the last attack (reset to 0 right after an attack). */
    int ticksSinceAttack();
    /** wf.f_super: global client tick counter. */
    long globalTick();
    /** yY.f_double[39]: ASSUMED Entity.age. */
    int playerAge();
    /** ORn.mt(): ASSUMED getFlag(7) = fall flying (table ORn.f_const[82] = 7). */
    boolean fallFlying();
    /** yY.m_volatile(float): ASSUMED PlayerEntity.getAttackCooldownProgress(adjustTicks). */
    float attackCooldown(float adjustTicks);
    /** player.getCameraPosVec(1.0f). */
    NVec eye();
    /** target.getCameraPosVec(1.0f) (ORn.m_this(1.0f)); also the picker's fallback point. */
    NVec targetEye();
    /** target.getX()/getZ() are used for the vertical axis points of the picker grid; y is ignored. */
    NVec targetPos();
    /** target bounding box (ORn.Of()). */
    NBox targetBox();
    /** su visibility predicate: true when a block raycast (OUTLINE, no fluids) from {@code from} to {@code to} hits something. */
    boolean blockBetween(NVec from, NVec to);
    /** AttackAura.m_throws(): attack-through-walls is active, so the picker must not demand visibility. */
    boolean throughWalls();
    /** fW.m_super(uy, target, rot, range, false) != null: a ray along {@code rot} hits the target within range. */
    boolean rayHitsTarget(NRot rot, double range);
    /** Random.nextGaussian(). */
    double gaussian();
    /** sx.m_while(a, b): uniform float in [a, b). */
    float randomFloat(float a, float b);
}
