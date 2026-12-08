package dev.blossom.visuals.hud.element;

import dev.blossom.visuals.hud.HudFrame;
import dev.blossom.visuals.hud.HudPainter;
import dev.blossom.visuals.hud.HudText;
import dev.blossom.visuals.hud.core.HudColors;
import dev.blossom.visuals.hud.core.HudMath;
import dev.blossom.visuals.hud.core.Smooth;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Active status effects: icon, name and level, time left and a progress line under each pill. */
public final class PotionListElement extends HudElement {
    private static final float FONT = 8f, FONT_T = 7f, ICON = 14f, PAD = 6f, PILL_H = 27f, GAP = 4f, MIN_W = 84f;

    private static final class Pot {
        final Smooth a = new Smooth(), frac = new Smooth();
        String name = "";
        int level, dur, last, max;
        boolean inf, live;
        Identifier sprite;
    }

    private final Map<String, Pot> pots = new LinkedHashMap<>();
    private Map<String, Pot> sample;
    private final Smooth mirror = new Smooth();
    private boolean right;

    public PotionListElement() { super("potion_list", "Potion List", "Список зелий"); }

    @Override public boolean wantsDraw(HudFrame f) {
        for (Pot p : pots.values()) if (p.live) return true;
        return false;
    }

    @Override public double[] defaults(float sw0, float sh0, float sw, float sh) { return new double[] { (sw0 / 2f + 4f) / sw, 0.30 }; }

    private static Pot fake(String name, int level, int dur, int max, String sprite) {
        Pot p = new Pot();
        p.name = name; p.level = level; p.dur = dur; p.max = max;
        p.sprite = Identifier.of("minecraft", "mob_effect/" + sprite);
        p.a.snap(1f); p.frac.snap(dur / (float) max); p.live = true;
        return p;
    }

    @Override
    public void update(HudFrame f) {
        for (Pot p : pots.values()) p.live = false;
        for (StatusEffectInstance e : f.player().getStatusEffects()) {
            RegistryEntry<StatusEffect> type = e.getEffectType();
            Identifier id = type.getKey().map(k -> k.getValue()).orElse(null);
            if (id == null) continue;
            Pot p = pots.computeIfAbsent(id.toString(), k -> { Pot n = new Pot(); n.max = Math.max(1, e.getDuration());
                n.sprite = Identifier.of(id.getNamespace(), "mob_effect/" + id.getPath()); return n; });
            p.live = true;
            p.name = type.value().getName().getString();
            p.level = e.getAmplifier() + 1;
            p.inf = e.isInfinite();
            p.dur = e.getDuration();
            if (p.dur > p.last) p.max = Math.max(1, p.dur); // refreshed or extended: restart the progress line
            p.last = p.dur;
        }
        Map<String, Pot> view = view(f);
        float maxW = MIN_W, hh = 0f;
        for (Iterator<Pot> it = view.values().iterator(); it.hasNext(); ) {
            Pot p = it.next();
            float v = p.a.update(p.live ? 1f : 0f, f.dt(), 12f);
            if (!p.live && v <= 0.01f && view == pots) { it.remove(); continue; }
            p.frac.update(p.inf ? 1f : HudMath.clamp(p.dur / (float) p.max, 0f, 1f), f.dt(), 10f);
            maxW = Math.max(maxW, pillW(p));
            hh += (PILL_H + GAP) * v;
        }
        w = maxW;
        h = Math.max(PILL_H, hh - GAP);
    }

    private Map<String, Pot> view(HudFrame f) {
        if (!pots.isEmpty() || !f.editing()) return pots;
        if (sample == null) {
            sample = new LinkedHashMap<>();
            sample.put("s", fake("Strength", 4, 1020, 1200, "strength"));
            sample.put("p", fake("Speed", 3, 5400, 6000, "speed"));
            sample.put("r", fake("Regeneration", 2, 280, 900, "regeneration"));
        }
        return sample;
    }

    private static float pillW(Pot p) {
        float text = Math.max(HudText.width(p.name + " " + p.level, FONT), HudText.width(timeText(p), FONT_T));
        return Math.max(MIN_W, PAD * 2f + ICON + 6f + text);
    }

    private static String timeText(Pot p) { return p.inf ? "inf" : HudMath.time(p.dur); }

    @Override
    public void draw(HudPainter p, HudFrame f) {
        var c = p.colors();
        // Right half of the screen: the list mirrors (icon, text and progress fill swap sides), animated. A small dead
        // zone around the center keeps it from flickering while the element is dragged across the middle.
        if (centerX >= 0f) {
            float mid = f.sw() / 2f;
            if (!right && centerX > mid + 6f) right = true;
            else if (right && centerX < mid - 6f) right = false;
        }
        float m = mirror.update(right ? 1f : 0f, f.dt(), 12f);
        float y = 0f;
        for (Pot e : view(f).values()) {
            float v = e.a.get(), pw = pillW(e);
            float px = (w - pw) * m;                       // pills hug the screen edge side
            p.alpha(v);
            p.panel(px, y, pw, PILL_H, 6f);
            float tx = PAD + ICON + 6f;
            String l1 = e.name + " " + e.level, l2 = timeText(e);
            float w1 = HudText.width(l1, FONT), w2 = HudText.width(l2, FONT_T);
            float ix = px + lerp(PAD, pw - PAD - ICON, m);
            p.fill(ix - 1.5f, y + 2.5f, ICON + 3f, ICON + 3f, 4f, HudColors.mulAlpha(c.accent(), 0.28f)); // theme plate
            p.guiSprite(e.sprite, ix, y + 4f, ICON);
            p.text(l1, px + lerp(tx, pw - tx - w1, m), y + 5f, FONT, c.text());
            p.text(l2, px + lerp(tx, pw - tx - w2, m), y + 15f, FONT_T, c.sub());
            float bw = pw - PAD * 2f, fw = bw * e.frac.get();
            p.fill(px + PAD, y + PILL_H - 5f, bw, 2f, 1f, c.track());
            p.fill(px + PAD + (bw - fw) * m, y + PILL_H - 5f, fw, 2f, 1f, c.accent());
            y += (PILL_H + GAP) * v;
        }
        p.alpha(1f);
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
}
