package dev.blossom.misc;

import dev.blossom.misc.GameAdapter.ItemKind;
import dev.blossom.util.Humanize;

import java.util.Random;
import java.util.random.RandomGenerator;

/** Checks for Humanize Delay (pure) and its use in Key Pearl. main() throws on the first failure. */
public final class HumanizeSelfTest {
    private static void check(boolean c, String m) { if (!c) throw new AssertionError(m); System.out.println("ok: " + m); }

    /** Always returns the lowest (or highest) value of nextInt(bound). */
    private record Fixed(boolean high) implements RandomGenerator {
        @Override public long nextLong() { return 0L; }
        @Override public int nextInt(int bound) { return high ? bound - 1 : 0; }
    }

    private static int ticksUntilThrow(int delay, int humanize, RandomGenerator rng) {
        MiscSelfTest.FakeWorld w = new MiscSelfTest.FakeWorld();
        KeyPearlModule kp = new KeyPearlModule(w, (l, t, m) -> {});
        kp.settings.activateKey = 70;
        kp.settings.delayMs = delay;
        kp.settings.humanizeMs = humanize;
        kp.random = rng;
        kp.setEnabled(true);
        kp.onKey(70, true);
        for (int tick = 0; tick < 20; tick++) {
            kp.onTick(tick * 50L);
            if (w.log.contains("use " + ItemKind.ENDER_PEARL)) return tick;
        }
        return -1;
    }

    public static void main(String[] args) {
        Random r = new Random(7);
        long min = Long.MAX_VALUE, max = Long.MIN_VALUE, sum = 0;
        int n = 100_000;
        for (int i = 0; i < n; i++) {
            long d = Humanize.delayMs(50, 10, r);
            min = Math.min(min, d); max = Math.max(max, d); sum += d;
        }
        check(min == 40 && max == 60, "50 ms with 10 ms jitter stays within 40..60 and reaches both ends (" + min + ".." + max + ")");
        check(Math.abs(sum / (double) n - 50.0) < 0.2, "the jitter is centred on the set delay (mean " + sum / (double) n + ")");
        check(Humanize.delayMs(50, 0, r) == 50, "jitter 0 changes nothing");
        long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE;
        for (int i = 0; i < 10_000; i++) { long d = Humanize.delayMs(0, 10, r); lo = Math.min(lo, d); hi = Math.max(hi, d); }
        check(lo == 0 && hi == 10, "a 0 ms delay with 10 ms jitter never goes negative: 0..10 (" + lo + ".." + hi + ")");
        check(Humanize.delayMs(-5, 0, r) == 0, "a negative base is treated as 0");
        long big = Long.MIN_VALUE;
        for (int i = 0; i < 10_000; i++) big = Math.max(big, Humanize.delayMs(500, 1000, r));
        check(big <= 600, "jitter is capped at " + Humanize.MAX_JITTER_MS + " ms (max seen " + big + ")");

        check(ticksUntilThrow(100, 0, new Fixed(false)) == 2, "Key Pearl without jitter throws on tick 2 (100 ms)");
        check(ticksUntilThrow(100, 40, new Fixed(false)) == 2, "Key Pearl with the shortest roll (60 ms) throws on tick 2");
        check(ticksUntilThrow(100, 40, new Fixed(true)) == 3, "Key Pearl with the longest roll (140 ms) throws on tick 3");
        System.out.println("ALL OK");
    }
}
