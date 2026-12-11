package dev.blossom.util;

import java.util.random.RandomGenerator;

/**
 * Humanize Delay: a delay with a random jitter of plus or minus {@code jitterMs}. The jitter is a whole number of
 * milliseconds drawn uniformly from [-jitterMs, +jitterMs] and the result never goes below 0, so a base delay of 0 with
 * a jitter of 10 gives 0..10 ms. Pure, no Minecraft.
 *
 * <p>The modules that use this check their delays once per client tick (50 ms), so the effective delay is rounded up to
 * the next tick; a jitter below 50 ms only changes the tick the action lands on some of the time.
 */
public final class Humanize {
    /** Upper bound of the Humanize Delay setting, in ms. */
    public static final int MAX_JITTER_MS = 100;

    private Humanize() {}

    public static long delayMs(long baseMs, int jitterMs, RandomGenerator rng) {
        long base = Math.max(0L, baseMs);
        int j = Math.max(0, Math.min(MAX_JITTER_MS, jitterMs));
        if (j == 0) return base;
        return Math.max(0L, base + rng.nextInt(2 * j + 1) - j);
    }
}
