package dev.blossom.aura.nursultan.core;

import java.util.SplittableRandom;
import java.util.concurrent.ThreadLocalRandom;

/** Random toolkit. Ports of Nursultan {@code sx} (statistical helpers), {@code Wq} (uniform) and
 * {@code Wj} (seeded SplittableRandom toolkit with decaying jitter accumulators). */
public final class NursRng {
    private final SplittableRandom random;

    // Wj decaying jitter accumulators: slot1 = yaw, slot2 = pitch
    private float yawAccumulator;
    private float pitchAccumulator;

    public NursRng() {
        this.random = new SplittableRandom(seed());
        this.yawAccumulator = 0.0f;
        this.pitchAccumulator = 0.0f;
    }

    /** was: Wj.m_protected — nanoTime ^ ThreadLocalRandom ^ identityHash, run through the XXH64 finalizer. */
    private static long seed() {
        long l = System.nanoTime() ^ ThreadLocalRandom.current().nextLong()
            ^ ((long) System.identityHashCode(new Object()) << 32);
        l ^= l >>> 33;
        l *= -49064778989728563L;
        l ^= l >>> 33;
        l *= -4265267296055464877L;
        l ^= l >>> 33;
        return l;
    }

    /** was: Wj.m_super() — reset: reseed + zero jitter accumulators. */
    public void reset() {
        // SplittableRandom has no reseed; replace the instance's state by a new one held in the same field.
        this.reseeded = new SplittableRandom(seed());
        this.yawAccumulator = 0.0f;
        this.pitchAccumulator = 0.0f;
    }

    private SplittableRandom reseeded;

    private SplittableRandom rng() { return reseeded != null ? reseeded : random; }

    /** was: Wj.m_super(float,float) — uniform in [a,b], {@code a} when b<=a. */
    public float uniform(float a, float b) {
        if (b <= a) return a;
        return a + (b - a) * (float) rng().nextDouble();
    }

    public double uniform(double a, double b) {
        if (b <= a) return a;
        return a + (b - a) * rng().nextDouble();
    }

    /** was: Wj.m_while(float,float) — triangular distribution on [a,b] (mean of two uniforms * 0.5 blend). */
    public float triangular(float a, float b) {
        if (b <= a) return a;
        return a + (b - a) * (float) ((rng().nextDouble() + rng().nextDouble()) * 0.5);
    }

    /** was: Wj.m_super(float) — Bernoulli(p). */
    public boolean bernoulli(float p) {
        return rng().nextDouble() < NursMath.clamp(p, 0.0f, 1.0f);
    }

    /** was: Wj.m_while() — random sign. */
    public int sign() { return rng().nextBoolean() ? 1 : -1; }

    public float signf() { return rng().nextBoolean() ? 1.0f : -1.0f; }

    /** was: Wj.m_super(int,int) — uniform int in [n, n2] inclusive. */
    public int intInclusive(int a, int b) {
        return b <= a ? a : rng().nextInt(a, b + 1);
    }

    /** was: Wj.m_super(boolean,float) — decaying random-walk jitter for one axis. */
    public float jitterWalk(boolean yawAxis, float maxJitter) {
        float prev = yawAxis ? yawAccumulator : pitchAccumulator;
        float v = prev * uniform(0.52f, 0.76f) + uniform(-maxJitter, maxJitter) * uniform(0.24f, 0.48f);
        v = NursMath.clamp(v, -maxJitter, maxJitter);
        if (yawAxis) yawAccumulator = v; else pitchAccumulator = v;
        return v;
    }

    // ---- sx / Wq (stateless ThreadLocalRandom-based) ----

    /** was: sx.m_static(float) — gaussian * scale. */
    public static float gaussian(float scale) {
        return (float) ThreadLocalRandom.current().nextGaussian() * scale;
    }

    /** was: sx.m_while(float,float) — uniform [a,b] on ThreadLocalRandom. */
    public static float uniformLocal(float a, float b) {
        return a + (b - a) * ThreadLocalRandom.current().nextFloat();
    }

    public static boolean coin() { return ThreadLocalRandom.current().nextBoolean(); }
}
