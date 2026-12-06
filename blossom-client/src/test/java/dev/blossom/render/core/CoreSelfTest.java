package dev.blossom.render.core;

import java.util.List;
import java.util.Random;

/** Dependency-free checks for the pure core. Run: gradle selfTest (or plain java). Exit code 1 on failure. */
public final class CoreSelfTest {
    private static int failures, checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL: " + what); }
    }

    public static void main(String[] args) {
        color(); easing(); animation(); codec(); gradient(); packer(); layout(); blur(); animStore(); glassFade();
        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }

    static void color() {
        int c = Color.argb(10, 20, 30, 40);
        check(Color.a(c) == 10 && Color.r(c) == 20 && Color.g(c) == 30 && Color.b(c) == 40, "argb roundtrip");
        check(Color.lerp(0xFF000000, 0xFFFFFFFF, 0.5f) == 0xFF808080, "lerp mid");
        check(Color.lerp(0xFF000000, 0xFFFFFFFF, 2f) == 0xFFFFFFFF, "lerp clamps t");
        check(Color.lerpExtrapolated(0xFF404040, 0xFF808080, -10f) == 0xFF000000, "extrapolation clamps channels");
        check(Color.a(Color.mulAlpha(0xFF112233, 0.5f)) == 128, "mulAlpha");
    }

    static void easing() {
        for (Easing e : Easing.values()) {
            check(Math.abs(e.apply(0f)) < 1e-4f, e + " starts at 0");
            check(Math.abs(e.apply(1f) - 1f) < 1e-4f, e + " ends at 1");
        }
    }

    static void animation() {
        Animation a = new Animation(0f);
        long t0 = 1_000_000_000L;
        a.setTarget(10f, t0, 100f, Easing.LINEAR);
        check(Math.abs(a.value(t0 + 50_000_000L) - 5f) < 1e-3f, "linear half");
        check(a.value(t0 + 200_000_000L) == 10f, "finished");
        a.setTarget(0f, t0 + 50_000_000L, 100f, Easing.LINEAR);
        check(Math.abs(a.value(t0 + 50_000_000L) - 5f) < 1e-3f, "retarget starts from current value");
    }

    static void codec() {
        check(VertexCodec.decodeExtent(VertexCodec.encodeExtent(37.5f)) == 37.5f, "extent roundtrip");
        check(VertexCodec.encodeExtent(1e9f) == 32767, "extent clamps");
        CornerRadii r = new CornerRadii(4f, 8f, 0f, 16f);
        float hw = 50f, hh = 20f;
        int p = VertexCodec.packRadii(r, hw, hh);
        int x = VertexCodec.lo16(p), y = VertexCodec.hi16(p);
        float maxR = Math.min(hw, hh);
        float[] want = {4f, 8f, 0f, 16f};
        for (int i = 0; i < 4; i++) {
            float got = VertexCodec.decodeRadiusByte(VertexCodec.unpackRadiusByte(x, y, i), maxR);
            check(Math.abs(got - want[i]) <= maxR / 255f, "radius " + i + " roundtrip, got " + got);
        }
        // full circle: radius == half size must decode to full
        int pc = VertexCodec.packRadii(CornerRadii.of(25f), 25f, 25f);
        check(VertexCodec.unpackRadiusByte(VertexCodec.lo16(pc), VertexCodec.hi16(pc), 2) == 255, "circle radius byte is 255");
        // radius larger than half size is clamped (never exceeds 255)
        int pb = VertexCodec.packRadii(CornerRadii.of(999f), 10f, 10f);
        check(VertexCodec.unpackRadiusByte(VertexCodec.lo16(pb), VertexCodec.hi16(pb), 0) == 255, "oversized radius clamps");
        for (int b = 0; b <= 127; b++) {
            float n = VertexCodec.normalForByte(b);
            check(VertexCodec.byteForNormalTruncating(n) == b, "normal byte trunc " + b);
            check(VertexCodec.byteForNormalRounding(n) == b, "normal byte round " + b);
        }
        check(Math.abs(VertexCodec.decodeAngle(VertexCodec.encodeAngle(1.5f)) - 1.5f) < 1e-3f, "angle roundtrip");
        check(VertexCodec.encodeAngle(-0.5f) == VertexCodec.encodeAngle(VertexCodec.TAU - 0.5f), "negative angle wraps");
        check(VertexCodec.encodeSweep(100f) == 65535, "sweep clamps to full circle");
        check(VertexCodec.decodeBorderWidth(VertexCodec.encodeBorderWidth(2.5f)) == 2.5f, "border width roundtrip");
    }

    static void gradient() {
        int[] out = new int[4];
        Gradient.linearCorners(0xFF000000, 0xFFFFFFFF, 0f, 10f, 10f, 0f, out);
        check(out[0] == 0xFF000000 && out[3] == 0xFF000000 && out[1] == 0xFFFFFFFF && out[2] == 0xFFFFFFFF, "horizontal gradient, no expand");
        Gradient.linearCorners(0xFF000000, 0xFFFFFFFF, 90f, 10f, 10f, 0f, out);
        check(out[0] == 0xFF000000 && out[1] == 0xFF000000 && out[2] == 0xFFFFFFFF, "vertical gradient");
        // with expansion the shape edge must still map to the endpoints: interpolating between
        // extrapolated corners at x=-hw must give c0. Corner t at x=-(hw+e): channel clamps at 0.
        Gradient.linearCorners(0xFF404040, 0xFFC0C0C0, 0f, 10f, 10f, 2f, out);
        float t = 2f / 24f; // fraction of the way from the left expanded edge to the shape edge
        float left = Color.r(out[0]), right = Color.r(out[1]);
        float atShapeEdge = left + (right - left) * t;
        check(Math.abs(atShapeEdge - 0x40) <= 1.5f, "expanded gradient stays exact at shape edge: " + atShapeEdge);
    }

    static void packer() {
        ShelfPacker p = new ShelfPacker(256, 256, 1);
        Random rnd = new Random(7);
        int[][] placed = new int[400][4];
        int n = 0;
        int[] xy = new int[2];
        for (int i = 0; i < 400; i++) {
            int w = 4 + rnd.nextInt(20), h = 4 + rnd.nextInt(20);
            if (!p.pack(w, h, xy)) continue;
            check(xy[0] >= 1 && xy[1] >= 1 && xy[0] + w + 1 <= 256 && xy[1] + h + 1 <= 256, "rect in bounds");
            for (int j = 0; j < n; j++) {
                int[] q = placed[j];
                boolean overlap = xy[0] < q[0] + q[2] && q[0] < xy[0] + w && xy[1] < q[1] + q[3] && q[1] < xy[1] + h;
                check(!overlap, "no overlap " + i + " vs " + j);
            }
            placed[n++] = new int[]{xy[0], xy[1], w, h};
        }
        check(n > 20, "packed a reasonable number of rects: " + n);
        check(!new ShelfPacker(16, 16, 1).pack(20, 4, xy), "oversized rect rejected");
    }

    static void layout() {
        GlyphMetrics m = new GlyphMetrics() {
            public float advance(int cp) { return 10f; }
            public float kerning(int a, int b) { return (a == 'A' && b == 'V') ? -2f : 0f; }
            public float ascent() { return 8f; }
            public float descent() { return 2f; }
            public float leading() { return 1f; }
        };
        check(TextLayout.width("AV", m) == 18f, "kerning applied");
        check(TextLayout.width("ab\nabcd", m) == 40f, "widest line wins");
        check(TextLayout.width("Привет", m) == 60f, "cyrillic code points counted");
        check(TextLayout.width("\uD83D\uDE00x", m) == 20f, "surrogate pair is one code point");
        List<String> w = TextLayout.wrap("aaa bbb ccc", 70f, m);
        check(w.equals(List.of("aaa bbb", "ccc")), "word wrap: " + w);
        List<String> hard = TextLayout.wrap("abcdefghij", 40f, m);
        check(hard.equals(List.of("abcd", "efgh", "ij")), "hard wrap: " + hard);
        check(TextLayout.lineHeight(m) == 11f, "line height");
    }

    static void blur() {
        BlurPlan low = BlurPlan.of(Quality.LOW, 64f);
        check(low.levels() == 2, "LOW caps levels");
        BlurPlan p = BlurPlan.of(Quality.HIGH, 1f);
        check(p.levels() == 1 && p.offset() >= 0.5f, "tiny radius still valid");
    }

    static void animStore() {
        AnimationRenderer ar = new AnimationRenderer();
        ar.beginFrame(0L, 1);
        check(ar.animate("k", 5f, 100f, Easing.LINEAR) == 5f, "first use starts at target");
        ar.beginFrame(0L, 120);
        for (int f = 121; f < 1000; f++) ar.beginFrame(0L, f);
        check(ar.size() == 0, "stale animations swept");
    }

    static void glassFade() {
        check(VertexCodec.encodeGlassFade(1f) == 0 && VertexCodec.encodeGlassFade(0f) == 127, "glass fade byte: opaque = 0, invisible = 127");
        check(VertexCodec.encodeGlassFade(2f) == 0 && VertexCodec.encodeGlassFade(-1f) == 127 && VertexCodec.encodeGlassFade(Float.NaN) >= 0, "glass fade clamps");
        for (int b = 0; b <= 127; b++) {
            float o = VertexCodec.decodeGlassOpacity(b);
            check(VertexCodec.encodeGlassFade(o) == b, "glass fade round trip " + b);
            // glass.fsh reads the softness byte as b * 0.5 and divides by 63.5
            float shader = 1f - Math.max(0f, Math.min(1f, (b * 0.5f) / 63.5f));
            check(Math.abs(shader - o) < 1e-5f, "decode mirrors glass.fsh for byte " + b);
        }
        ShapeSpec sp = new ShapeSpec();
        check(sp.glassOpacity == 1f && sp.reset().glassOpacity == 1f, "a fresh glass shape is fully opaque");
        sp.glassOpacity = 0.3f;
        check(sp.reset().glassOpacity == 1f, "reset restores glass opacity");
    }
}
