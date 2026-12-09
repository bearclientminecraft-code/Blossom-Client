package dev.blossom.visuals.module;

import dev.blossom.client.gui.module.setting.ColorSetting;
import dev.blossom.visuals.module.AtmosphereColors.Tones;

import java.util.OptionalInt;

/** Dependency-free checks of the Atmosphere color math and of ColorSetting parsing. Run: gradlew atmosphereSelfTest. */
public final class AtmosphereSelfTest {
    private static int failed;

    private static void check(boolean ok, String what) {
        if (!ok) { failed++; System.out.println("FAIL: " + what); }
    }

    private static boolean near(int a, int b, int tol) {
        return Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF)) <= tol && Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF)) <= tol
            && Math.abs((a & 0xFF) - (b & 0xFF)) <= tol;
    }

    public static void main(String[] args) {
        // HEX / RGB parsing
        check(ColorSetting.parse("#FF7EB6").equals(OptionalInt.of(0xFF7EB6)), "hex with #");
        check(ColorSetting.parse("ff7eb6").equals(OptionalInt.of(0xFF7EB6)), "hex lower case, no #");
        check(ColorSetting.parse("0xFF7EB6").equals(OptionalInt.of(0xFF7EB6)), "hex 0x");
        check(ColorSetting.parse("#f0a").equals(OptionalInt.of(0xFF00AA)), "short hex");
        check(ColorSetting.parse(" 255, 126 ,182 ").equals(OptionalInt.of(0xFF7EB6)), "rgb with commas");
        check(ColorSetting.parse("255 126 182").equals(OptionalInt.of(0xFF7EB6)), "rgb with spaces");
        check(ColorSetting.parse("0;0;0").equals(OptionalInt.of(0)), "rgb black");
        check(ColorSetting.parse("256,0,0").isEmpty() && ColorSetting.parse("1,2").isEmpty() && ColorSetting.parse("1,2,3,4").isEmpty(), "rgb out of range / wrong count");
        check(ColorSetting.parse("#12345").isEmpty() && ColorSetting.parse("#GGGGGG").isEmpty() && ColorSetting.parse("").isEmpty()
            && ColorSetting.parse("   ").isEmpty() && ColorSetting.parse(null).isEmpty() && ColorSetting.parse("-1,0,0").isEmpty(), "invalid text refused");
        ColorSetting cs = new ColorSetting("color", "k", 0xFF7EB6);
        check(cs.serialize().equals("#FF7EB6") && cs.rgb() == 0xFF7EB6 && cs.get() == 0xFF7EB6, "default and text form");
        check(cs.deserialize("#00FF00") && cs.rgb() == 0x00FF00 && !cs.deserialize("nope") && cs.rgb() == 0x00FF00, "deserialize keeps value on garbage");
        cs.set(0x123456); cs.reset();
        check(cs.rgb() == 0xFF7EB6, "reset");
        check(new ColorSetting("c", "k", 0xFF123456).rgb() == 0x123456, "alpha bits dropped");

        // color math
        check(AtmosphereColors.mix(0x000000, 0xFFFFFF, 0.5f) == 0x808080 && AtmosphereColors.mix(0x102030, 0x405060, 0f) == 0x102030
            && AtmosphereColors.mix(0x102030, 0x405060, 2f) == 0x405060, "mix clamps t");
        check(AtmosphereColors.adjust(0xFF7EB6, 1f, 1f) == 0xFF7EB6, "neutral adjust is identity");
        check(near(AtmosphereColors.adjust(0xFF7EB6, 0f, 1f), 0xFFFFFF, 0) && ((AtmosphereColors.adjust(0xFF7EB6, 0f, 1f) >> 8) & 0xFF) == 255, "saturation 0 = gray at the same value");
        check(AtmosphereColors.adjust(0xFF7EB6, 1f, 0f) == 0x000000, "brightness 0 = black");
        check(near(AtmosphereColors.adjust(0x804020, 1f, 2f), 0xFF8040, 1), "brightness 200 % doubles the value, hue kept");
        check(AtmosphereColors.adjust(0x808080, 2f, 1f) == 0x808080, "gray stays gray at any saturation");
        int hues = 0;
        for (int c : new int[] {0xFF0000, 0xFFFF00, 0x00FF00, 0x00FFFF, 0x0000FF, 0xFF00FF}) hues += AtmosphereColors.adjust(c, 1f, 1f) == c ? 1 : 0;
        check(hues == 6, "all six hue sectors round-trip");
        check(AtmosphereColors.luminance(0xFFFFFF) > 0.999f && AtmosphereColors.luminance(0) == 0f, "luminance bounds");
        check(AtmosphereColors.dayFactor(0xBFD8FF) > 0.99f && AtmosphereColors.dayFactor(0x00000A) < 0.05f, "day factor: day 1, night ~0");
        check(AtmosphereColors.scale(0xFF8000, 0.5f) == 0x804000 && AtmosphereColors.scale(0xFF8000, 5f) == 0xFF8000, "scale clamps");
        check(AtmosphereColors.clamp01(Float.NaN) == 0f && AtmosphereColors.pack(2f, -1f, Float.NaN) == 0xFF0000, "non-finite and out-of-range floats are clamped");

        Tones custom = AtmosphereColors.fromColor(0xFF7EB6);
        check(custom.tone() == 0xFF7EB6 && custom.sky() != custom.horizon(), "custom tones: tone is the color itself");
        Tones theme = AtmosphereColors.fromTheme(0x101018, 0xFF7EB6, 0xFFB8D8, 0xFFE0EE);
        check(theme.tone() == 0xFF7EB6 && theme.horizon() == AtmosphereColors.mix(0xFF7EB6, 0xFFB8D8, 0.5f), "theme tones come from the accent colors");
        Tones dark = AtmosphereColors.adjust(theme, 1f, 0f);
        check(dark.sky() == 0 && dark.horizon() == 0 && dark.tone() == 0 && dark.edge() == 0, "adjust applies to all four tones");

        System.out.println(failed == 0 ? "AtmosphereSelfTest: all checks passed" : "AtmosphereSelfTest: " + failed + " FAILED");
        if (failed != 0) System.exit(1);
    }
}
