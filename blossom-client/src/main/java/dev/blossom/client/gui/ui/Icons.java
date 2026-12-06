package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.layout.Rect;
import dev.blossom.render.core.CornerRadii;

/**
 * Vector icons built from Render2D primitives (no texture assets). Every icon fits a square of side {@code s}
 * centered on (cx, cy). Ids: combat, movement, visual, player, misc, settings, themes, config, search, collapse, clear, check.
 */
public final class Icons {
    private Icons() {}

    public static void draw(UiCanvas c, String id, float cx, float cy, float s, int col) {
        float r = s / 2f;
        float th = Math.max(0.7f, s * 0.14f);
        switch (id) {
            case "combat" -> {           // sword, pointing up-right
                float k = r * 0.82f;
                float hx = cx - k, hy = cy + k, tx = cx + k, ty = cy - k;
                float gx = hx + (tx - hx) * 0.32f, gy = hy + (ty - hy) * 0.32f;
                float px = 0.7071f * r * 0.55f, py = 0.7071f * r * 0.55f;
                c.line(hx, hy, gx, gy, th, col);
                c.line(gx, gy, tx, ty, th * 1.2f, col);
                c.line(gx - px, gy - py, gx + px, gy + py, th, col);
                c.circle(hx, hy, th * 0.8f, col);
            }
            case "movement" -> {         // two chevrons
                for (float off : new float[] {-0.34f, 0.34f}) {
                    float x = cx + off * r;
                    c.line(x - 0.22f * r, cy - 0.58f * r, x + 0.22f * r, cy, th, col);
                    c.line(x + 0.22f * r, cy, x - 0.22f * r, cy + 0.58f * r, th, col);
                }
            }
            case "visual" -> {           // lens: ring + pupil
                c.ring(cx, cy, r * 0.82f, th, col);
                c.circle(cx, cy, r * 0.32f, col);
            }
            case "player" -> {           // head + shoulders
                c.circle(cx, cy - r * 0.38f, r * 0.34f, col);
                c.arc(cx, cy + r * 0.95f, r * 0.78f, th * 1.1f, 180f, 180f, col);
            }
            case "misc" -> {             // 2 x 2 grid
                float q = r * 0.68f;
                for (int sx = -1; sx <= 1; sx += 2) {
                    for (int sy = -1; sy <= 1; sy += 2) {
                        c.fill(cx + sx * r * 0.42f - q / 2f, cy + sy * r * 0.42f - q / 2f, q, q, CornerRadii.of(q * 0.25f), col);
                    }
                }
            }
            case "settings" -> {         // gear: ring + 8 teeth
                c.ring(cx, cy, r * 0.52f, th * 1.1f, col);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45.0);
                    float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                    c.line(cx + ca * r * 0.66f, cy + sa * r * 0.66f, cx + ca * r * 0.92f, cy + sa * r * 0.92f, th * 1.25f, col);
                }
            }
            case "themes" -> {           // three color dots
                float dr = r * 0.30f;
                c.circle(cx, cy - r * 0.5f, dr, col);
                c.circle(cx - r * 0.5f, cy + r * 0.36f, dr, col);
                c.circle(cx + r * 0.5f, cy + r * 0.36f, dr, col);
            }
            case "config" -> {           // document with two text lines
                Rect page = new Rect(cx - r * 0.62f, cy - r * 0.82f, r * 1.24f, r * 1.64f);
                c.border(page, CornerRadii.of(r * 0.22f), th, col);
                c.line(cx - r * 0.28f, cy - r * 0.14f, cx + r * 0.28f, cy - r * 0.14f, th * 0.9f, col);
                c.line(cx - r * 0.28f, cy + r * 0.26f, cx + r * 0.28f, cy + r * 0.26f, th * 0.9f, col);
            }
            case "search" -> {           // magnifier; the ink (lens + handle) spans -0.76r..+0.76r, so it is centered
                c.ring(cx - r * 0.18f, cy - r * 0.18f, r * 0.58f, th, col);
                c.line(cx + r * 0.26f, cy + r * 0.26f, cx + r * 0.76f, cy + r * 0.76f, th * 1.1f, col);
            }
            case "collapse" -> {         // chevron pointing left (fold the search bar back to its circle)
                c.line(cx + r * 0.25f, cy - r * 0.55f, cx - r * 0.25f, cy, th, col);
                c.line(cx - r * 0.25f, cy, cx + r * 0.25f, cy + r * 0.55f, th, col);
            }
            case "clear" -> {
                c.line(cx - r * 0.5f, cy - r * 0.5f, cx + r * 0.5f, cy + r * 0.5f, th, col);
                c.line(cx - r * 0.5f, cy + r * 0.5f, cx + r * 0.5f, cy - r * 0.5f, th, col);
            }
            case "check" -> {
                c.line(cx - r * 0.55f, cy + r * 0.02f, cx - r * 0.12f, cy + r * 0.45f, th * 1.1f, col);
                c.line(cx - r * 0.12f, cy + r * 0.45f, cx + r * 0.6f, cy - r * 0.45f, th * 1.1f, col);
            }
            default -> c.circle(cx, cy, r * 0.3f, col);   // unknown id: a visible dot instead of nothing
        }
    }

    /** Chevron pointing down at openK = 0 and up at openK = 1 (rotates smoothly in between). */
    public static void chevron(UiCanvas c, float cx, float cy, float s, float openK, int col) {
        float r = s / 2f, th = Math.max(0.7f, s * 0.16f);
        double a = Math.PI * Math.max(0f, Math.min(1f, openK));
        float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
        float[] p = {-0.5f * r, -0.22f * r, 0f, 0.28f * r, 0.5f * r, -0.22f * r};
        float[] q = new float[6];
        for (int i = 0; i < 3; i++) {
            q[2 * i] = cx + p[2 * i] * ca - p[2 * i + 1] * sa;
            q[2 * i + 1] = cy + p[2 * i] * sa + p[2 * i + 1] * ca;
        }
        c.line(q[0], q[1], q[2], q[3], th, col);
        c.line(q[2], q[3], q[4], q[5], th, col);
    }
}
