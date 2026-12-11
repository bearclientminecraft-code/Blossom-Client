package dev.blossom.aura.nursultan.core;

/**
 * Rotation value. Port of Nursultan {@code game.runtime.cg}.
 * Field mapping (Object[] f_super of the original): [0]=yaw, [1]=pitch, [2]=flagA (m_double/m_try(bool)),
 * [3]=flagB (m_while/m_while(bool)), [4]=flagC (m_static()/m_super(bool), default true), [5]=gcd (m_const/m_static(bool)),
 * [6]=type (cp), [7]=kind (cK). The type/kind slots carry Nursultan's rotation-source metadata; in this port they are
 * collapsed into {@link #gcd} plus the three flags, which is everything the seven rotation modes and the pipeline read.
 */
public final class RotValue {
    public float yaw;
    public float pitch;
    /** f_super[2]; set by m_try(boolean). */
    public boolean flagA;
    /** f_super[3]; set by m_while(boolean). */
    public boolean flagB;
    /** f_super[4]; set by m_super(boolean); default false in the parameterless constructor path of the original. */
    public boolean flagC;
    /** f_super[5]; set by m_static(boolean): quantize yaw/pitch onto the mouse grid (normalizeInput). */
    public boolean gcd;

    public RotValue(float yaw, float pitch) {
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalStateException(yaw + " " + pitch);   // was: cg constructor IllegalStateException
        }
        this.yaw = yaw;
        this.pitch = pitch;
        this.flagA = false;   // was: f_while[0]
        this.flagB = false;   // was: f_while[1]
        this.flagC = false;   // was: f_while[2]
        this.gcd = false;
    }

    public RotValue(float yaw, float pitch, boolean flagA, boolean flagB, boolean flagC, boolean gcd) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.flagA = flagA;
        this.flagB = flagB;
        this.flagC = flagC;
        this.gcd = gcd;
    }

    /** was: cg.m_interface() — copy with pitch clamped to ±90. */
    public RotValue clamped() {
        return new RotValue(yaw, NursMath.clamp(pitch, -90.0f, 90.0f), flagA, flagB, flagC, gcd);
    }

    /** was: cg.m_super(cg) — add. */
    public RotValue add(RotValue o) { return new RotValue(yaw + o.yaw, pitch + o.pitch, flagA, flagB, flagC, gcd); }

    /** was: cg.m_static(cg) — subtract (yaw delta wrapped). */
    public RotValue subtract(RotValue o) {
        return new RotValue(NursMath.wrapDegrees(yaw - o.yaw), pitch - o.pitch, flagA, flagB, flagC, gcd);
    }

    /** was: cg.m_super(float,float) */
    public RotValue add(float dyaw, float dpitch) { return new RotValue(yaw + dyaw, pitch + dpitch, flagA, flagB, flagC, gcd); }

    /** was: cg.m_while(cg) — both axes within 0.01. */
    public boolean closeTo(RotValue o) {
        return Math.abs(pitch - o.pitch) < 0.01
            && Math.abs(NursMath.wrapDegrees(yaw) - NursMath.wrapDegrees(o.yaw)) < 0.01;
    }

    /** was: cg.m_while(float) — pitch within 0.01 of a value. */
    public boolean pitchCloseTo(float f) { return Math.abs(pitch - f) < 0.01; }

    /** was: cg.m_super(float) — yaw considered equal (within 0.01 or wrapped past 359.99). */
    public boolean yawCloseTo(float f) {
        float d = Math.abs(NursMath.wrapDegrees(yaw) - NursMath.wrapDegrees(f));
        if (d < 0.01 || d > 359.99) return true;
        return false;
    }

    /** was: cg.m_super(OOjo) — angle in degrees between this rotation's look vector and the given direction. */
    public float angleTo(NursVec3 dir) {
        NursVec3 look = NursVec3.fromRotation(yaw, pitch);
        double d = NursMath.clamp(look.dot(dir.normalize()), -1.0, 1.0);
        return (float) Math.toDegrees(Math.acos(d));
    }

    /** was: cg.m_try() — rotation vector (OOjq equivalent). */
    public RotPair pair() { return new RotPair(yaw, pitch); }

    /** Copy with gcd=true — was: cg.m_static(true). */
    public RotValue withGcd() { return new RotValue(yaw, pitch, flagA, flagB, flagC, true); }

    /** Copy with flagC=true — was: cg.m_super(true). */
    public RotValue withFlagC() { return new RotValue(yaw, pitch, flagA, flagB, true, gcd); }

    @Override
    public String toString() { return "Yaw: " + yaw + ", Pitch: " + pitch; }
}
