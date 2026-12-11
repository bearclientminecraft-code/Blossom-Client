package dev.blossom.aura.nursultan.core;

/**
 * Snapshot of a target entity for one tick. Port of the members of Nursultan {@code ORn} the rotation code reads
 * (Of()=box, UC/Us/Pq=x/y/z, PS()=id, UK()=width, PI()=velocity, hurtTime from f_interface[10]).
 */
public record NursTarget(
    int id,
    NursVec3 pos,             // was: UC/Us/Pq
    NursVec3 lerpedPos,       // was: pW.m_while(e) — interpolated position at tick delta 1.0
    NursVec3 velocity,        // was: PI()
    BoxD box,                 // was: Of()
    BoxD shrunkBox,           // was: pW.m_try(e) — box shrunk by 0.04/0.02 insets (see NursGlue)
    float width,
    float height,
    int hurtTime,
    boolean alive,
    boolean invisible,
    float health,   // health + absorption (target priority)
    float armor
) {
    /** was: ORn.m_this(float) — position interpolated to the given tick delta (port uses the tick-1.0 lerp). */
    public NursVec3 lerpedPos() { return lerpedPos; }

    /** was: ORn.UJ()-style full box at current pos (box recomputed at lerped position). */
    public BoxD lerpedBox() { return shrunkBox; }
}
