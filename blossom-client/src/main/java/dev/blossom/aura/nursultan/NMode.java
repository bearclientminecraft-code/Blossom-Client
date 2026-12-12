package dev.blossom.aura.nursultan;

/** pj: one rotation algorithm. {@code rotate} runs once per client tick while a target exists. */
public interface NMode {
    /**
     * @param attackFlag true on the tick the attack is going to be sent (the "v3" flag of pj.m_super(uy,ORn,Z,F))
     * @param range      attack radius setting (the float of the original signature)
     * @return the rotation to apply; never null. Equal to {@code c.serverRotation()} when the mode wants no change.
     */
    NRot rotate(NContext c, boolean attackFlag, float range);

    /**
     * pj.m_while(uy, ORn, float): the point this mode aims at. The target filter (pP) rejects a candidate whose aim point is
     * farther than the attack radius or hidden behind blocks, so selection and rotation agree on the same point.
     */
    default NVec aimPoint(NContext c, float range) { return NAim.pick(c, 0.01, !c.throughWalls(), range); }

    /** False for modes that are not ported (the mode must then not be applied and must say so). */
    default boolean available() { return true; }
    default void reset() {}
}
