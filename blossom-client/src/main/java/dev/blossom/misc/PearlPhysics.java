package dev.blossom.misc;

/**
 * Projectile constants used by PearlCatch. Source: the author's knowledge of vanilla Java 1.21 source,
 * NOT verified against your build in this chat. Every field marked UNVERIFIED should be checked once
 * (throw a pearl and a wind charge at a flat floor and compare the flight with these numbers).
 * Units: blocks and ticks.
 */
public final class PearlPhysics {
    private PearlPhysics() {
    }

    /** Pearl: pos += vel; vel.xyz *= PEARL_DRAG; vel.y -= PEARL_GRAVITY (UNVERIFIED for your version). */
    public static final double PEARL_GRAVITY = 0.03;
    public static final double PEARL_DRAG = 0.99;

    /** Wind charge launch speed, blocks per tick (UNVERIFIED). */
    public static final double CHARGE_SPEED = 1.5;
    /** Wind charge gravity per tick; 0 = flies straight (UNVERIFIED). Non-zero is compensated approximately. */
    public static final double CHARGE_GRAVITY = 0.0;
    /** Spawn height relative to the eye; pearls use -0.1, the wind charge item is believed to use 0.0 (UNVERIFIED). */
    public static final double CHARGE_SPAWN_Y_OFFSET = 0.0;

    /** How far ahead the solver looks for an intercept, in ticks. */
    public static final int MAX_FLIGHT_TICKS = 80;
    /** Added to every fire-delay estimate. Raise to 1 if charges consistently trail the pearl (UNCALIBRATED). */
    public static final int FIRE_LATENCY_BIAS_TICKS = 0;

    public static final double FIRE_TOLERANCE_DEG = 0.75;
    public static final long ENTITY_TIMEOUT_MS = 1000;
    public static final long NO_SOLUTION_TIMEOUT_MS = 600;
    public static final long FLICK_EXTRA_TIMEOUT_MS = 1500;
    public static final double TICK_MS = 50.0;
}
