package dev.blossom.aura;

import java.util.Random;

/** Checks for the pure Aura helpers (no Minecraft). main() throws on the first failure. */
public final class AuraPureSelfTest {
    private static void check(boolean c, String m) { if (!c) throw new AssertionError(m); System.out.println("ok: " + m); }

    private static int simulate(double min, double max, int seconds, long seed) {
        CpsClock clock = new CpsClock(new Random(seed));
        long t = 0L;
        int clicks = 0;
        for (int tick = 0; tick < seconds * 20; tick++, t += 50_000_000L) {
            if (clock.due(t)) { clock.clicked(t, min, max); clicks++; }
        }
        return clicks;
    }

    public static void main(String[] args) {
        int c10 = simulate(10, 10, 100, 1);
        check(Math.abs(c10 - 1000) <= 10, "10 CPS fixed gives ~1000 clicks in 100 s (got " + c10 + ")");
        int c12 = simulate(12, 12, 100, 2);
        check(Math.abs(c12 - 1200) <= 12, "12 CPS fixed keeps the average although ticks are 50 ms (got " + c12 + ")");
        int cr = simulate(8, 12, 100, 3);
        check(cr >= 760 && cr <= 1040, "8..12 CPS random stays inside the band (got " + cr + ")");
        int swapped = simulate(12, 8, 100, 3);
        check(swapped == cr, "min > max behaves like max > min");
        int cap = simulate(40, 40, 10, 4);
        check(cap <= 200, "never more than one click per tick (got " + cap + " in 10 s)");

        CpsClock k = new CpsClock(new Random(5));
        check(k.due(0) && k.dueWithin(0, 0), "a fresh clock is due");
        k.clicked(0, 10, 10);
        check(!k.due(50_000_000L) && k.due(100_000_000L), "10 CPS: not due at 50 ms, due at 100 ms");
        check(k.dueWithin(50_000_000L, 50_000_000L) && !k.dueWithin(10_000_000L, 20_000_000L), "dueWithin looks ahead by the window");
        k.reset();
        check(k.due(1), "reset makes the clock due again");
        k.clicked(0, Double.NaN, -5);
        check(!k.due(500_000_000L) && k.due(1_000_000_000L), "non-finite / non-positive CPS is treated as 1");

        check(AuraPriority.DISTANCE.key(3.0, 20, 10, 40) == 3.0, "distance key");
        check(AuraPriority.HEALTH.key(3.0, 20, 10, 40) == 20.0, "health key");
        check(AuraPriority.ARMOR.key(3.0, 20, 10, 40) == 10.0, "armor key");
        check(AuraPriority.ANGLE.key(3.0, 20, 10, 40) == 40.0, "angle key");
        check(AuraPriority.HEALTH.key(3.0, Double.NaN, 10, 40) == Double.POSITIVE_INFINITY, "non-finite key sorts last");
        check(AuraPriority.byId("armor") == AuraPriority.ARMOR && AuraPriority.byId("nope") == AuraPriority.DISTANCE, "byId and fallback");

        check(AuraNames.looksLikePlayerName("Steve_01") && AuraNames.looksLikePlayerName("abc"), "valid names");
        check(!AuraNames.looksLikePlayerName("ab") && !AuraNames.looksLikePlayerName("a name") && !AuraNames.looksLikePlayerName(".bedrock")
            && !AuraNames.looksLikePlayerName("12345678901234567") && !AuraNames.looksLikePlayerName(null), "invalid names");
        System.out.println("ALL OK");
    }
}
