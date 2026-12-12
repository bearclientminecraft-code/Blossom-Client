package dev.blossom.aura.nursultan;

/** The AttackAura settings the LEGIT mode reads (accessors j, B, m_final, m_int, m_break, K, m_catch, m_for). */
public interface LegitSettings {
    boolean snapOnHit();
    boolean normalizeInput();
    float yawSpeed();
    float yawSpeedClamp();
    float randomStrength();
    boolean rotatePitch();
    float pitchSpeed();
    float pitchSpeedClamp();
}
