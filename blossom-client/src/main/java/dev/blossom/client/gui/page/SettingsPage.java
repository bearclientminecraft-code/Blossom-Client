package dev.blossom.client.gui.page;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.config.GuiConfig;
import dev.blossom.client.gui.i18n.LocalizationManager;
import dev.blossom.client.gui.input.KeyNames;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.client.gui.theme.Appearance;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.theme.VisualSurface;
import dev.blossom.client.gui.theme.VisualTheme;
import dev.blossom.client.gui.ui.Icons;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.ScrollArea;
import dev.blossom.client.gui.ui.TabPage;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.client.gui.ui.ValueEditor;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Settings: Open Menu key bind, Visual Theme (global style), Appearance (animation speed 0..2x, panel opacity,
 * corner radius) and Language. Every change is applied at once and persisted by {@link GuiContext}. The Appearance
 * sliders move in steps of 0.01 (1.32x, 67 %); clicking the number lets you type a value (Enter applies, Esc cancels).
 */
public final class SettingsPage extends TabPage {
    private static final float TITLE = 6.4f, DESC = 4.9f, GAP = 5f, PAD = 8f, GUTTER = 5f, SCROLL_STEP = 14f, ARROW_STEP = 18f;
    private static final float BIND_H = 22f, VISUAL_H = 54f, APPEARANCE_H = 61f, LANG_H = 36f;
    private static final float SLIDER_TOP = 20.5f, SLIDER_ROW_H = 13f, LABEL = 5.4f;

    private record Hit(Rect rect, Runnable action) {}

    /** One row of the Appearance card in display units (x, %); the setters of {@link GuiContext} clamp and snap to the step. */
    private interface FloatGet { float get(); }
    private interface FloatSet { void set(float v); }
    private record Slider(String nameKey, float min, float max, FloatGet get, FloatSet set, String format, String editFormat) {
        String text(float v) { return String.format(Locale.ROOT, format, v); }
        float fraction() { return (get.get() - min) / (max - min); }
    }
    private record SliderHit(Rect row, Rect track, Rect value, Slider slider) {}

    private final GuiContext ctx;
    private final List<Hit> hits = new ArrayList<>();
    private final List<SliderHit> sliderHits = new ArrayList<>();
    private final List<Slider> sliders;
    private final ScrollArea scroll = new ScrollArea();
    private final ValueEditor editor = new ValueEditor();
    private Rect bindButton = Rect.EMPTY;
    private boolean waitingKey;
    private Slider dragging;
    private Rect dragTrack = Rect.EMPTY;

    public SettingsPage(GuiContext ctx) {
        this.ctx = ctx;
        this.sliders = List.of(
            new Slider("settings.anim_speed", Appearance.SPEED_MIN, Appearance.SPEED_MAX,
                () -> ctx.appearance().animationSpeed(), ctx::setAnimationSpeed, "%.2fx", "%.2f"),
            new Slider("settings.panel_opacity", Appearance.OPACITY_MIN * 100f, Appearance.OPACITY_MAX * 100f,
                () -> ctx.appearance().panelOpacity() * 100f, v -> ctx.setPanelOpacity(v / 100f), "%.0f%%", "%.0f"),
            new Slider("settings.corner_radius", Appearance.CORNER_MIN * 100f, Appearance.CORNER_MAX * 100f,
                () -> ctx.appearance().cornerRadius() * 100f, v -> ctx.setCornerRadius(v / 100f), "%.0f%%", "%.0f"));
    }

    @Override public boolean capturesKeys() { return waitingKey || editor.active(); }
    @Override public void blur() { waitingKey = false; dragging = null; editor.commit(); }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        hits.clear();
        sliderHits.clear();
        if (dragging != null) {
            if (!RawInput.leftMouseDown()) dragging = null; else updateDrag(f.mouseX());
        }
        float gap = GAP * u, radius = Panels.radius(t, 4.5f, u);
        float content = (BIND_H + VISUAL_H + APPEARANCE_H + LANG_H) * u + 3f * gap;
        scroll.setMetrics(content, bounds.h());
        float w = bounds.w() - (scroll.scrollable() ? GUTTER * u : 0f);
        float y = bounds.y() - scroll.offset(f);

        c.pushClip(bounds);
        Rect bind = new Rect(bounds.x(), y, w, BIND_H * u);
        drawBind(f, bind, radius);
        y += bind.h() + gap;

        Rect visual = new Rect(bounds.x(), y, w, VISUAL_H * u);
        drawVisual(f, visual, radius);
        y += visual.h() + gap;

        Rect appearance = new Rect(bounds.x(), y, w, APPEARANCE_H * u);
        drawAppearance(f, appearance, radius);
        y += appearance.h() + gap;

        Rect lang = new Rect(bounds.x(), y, w, LANG_H * u);
        drawLanguage(f, lang, radius);
        c.popClip();
        scroll.drawBar(f, bounds, u);
    }

    private void heading(UiFrame f, Rect card, String titleKey, String descKey) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float maxW = card.w() * 0.55f;
        c.textMid(c.fit(f.tr(titleKey), TITLE * u, FontStyle.BOLD, maxW), card.x() + PAD * u, card.y() + 8f * u, TITLE * u, t.textPrimary(), FontStyle.BOLD);
        c.textMid(c.fit(f.tr(descKey), DESC * u, FontStyle.REGULAR, card.w() - 2f * PAD * u), card.x() + PAD * u, card.y() + 15.5f * u, DESC * u, t.textMuted(), FontStyle.REGULAR);
    }

    // ---- Open Menu ----
    private void drawBind(UiFrame f, Rect card, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        Panels.card(c, t, card, radius, 0f, waitingKey ? 1f : 0f);
        float titleMaxW = card.w() * 0.5f;
        c.textMid(c.fit(f.tr("settings.menu_bind"), TITLE * u, FontStyle.BOLD, titleMaxW), card.x() + PAD * u, card.y() + 8f * u, TITLE * u, t.textPrimary(), FontStyle.BOLD);
        c.textMid(c.fit(f.tr("settings.menu_bind.desc"), DESC * u, FontStyle.REGULAR, card.w() * 0.55f), card.x() + PAD * u, card.y() + 15.8f * u, DESC * u, t.textMuted(), FontStyle.REGULAR);

        String label = waitingKey ? f.tr("settings.menu_bind.waiting") : KeyNames.name(ctx.menuKey());
        float size = 5.6f * u;
        float w = Math.max(34f * u, c.width(label, size, FontStyle.BOLD) + 12f * u);
        w = Math.min(w, card.w() * 0.42f);
        bindButton = new Rect(card.right() - PAD * u - w, card.centerY() - 5.5f * u, w, 11f * u);
        float hover = f.anim(this, "bind.hover", f.hovered(bindButton), 140f, Easing.CUBIC_OUT);
        float pulse = waitingKey ? 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 180.0 * t.animationSpeed()) : hover;
        int text = Panels.button(c, t, bindButton, Panels.controlRadius(t, bindButton.h(), u), pulse, Panels.ButtonStyle.SECONDARY);
        c.textCentered(c.fit(label, size, FontStyle.BOLD, w - 6f * u), bindButton, size, waitingKey ? t.accentText() : text, FontStyle.BOLD);
        hits.add(new Hit(bindButton, () -> waitingKey = !waitingKey));
    }

    // ---- Visual Theme ----
    private void drawVisual(UiFrame f, Rect card, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        Panels.card(c, t, card, radius, 0f, 0f);
        heading(f, card, "settings.visual", "settings.visual.desc");

        VisualTheme[] all = VisualTheme.values();
        float gap = 5f * u;
        float areaX = card.x() + PAD * u, areaW = card.w() - 2f * PAD * u;
        float tileW = (areaW - gap * (all.length - 1)) / all.length;
        float tileY = card.y() + 21f * u, tileH = card.bottom() - 6f * u - tileY;
        for (int i = 0; i < all.length; i++) {
            VisualTheme v = all[i];
            Rect tile = new Rect(areaX + i * (tileW + gap), tileY, tileW, tileH);
            boolean selected = ctx.visualThemes().current() == v;
            float hk = f.anim(this, "vt.hover:" + v.id(), f.hovered(tile), 140f, Easing.CUBIC_OUT);
            float sk = f.anim(this, "vt.sel:" + v.id(), selected, 200f, Easing.CUBIC_OUT);
            Rect preview = new Rect(tile.x(), tile.y(), tile.w(), tile.h() - 8f * u);
            float pr = Panels.radius(t, 3.2f, u);
            drawPreview(f, v, preview, pr);
            CornerRadii rad = CornerRadii.of(pr);
            c.border(preview, rad, c.hairline() * (1f + sk), Color.lerp(Color.mulAlpha(t.textPrimary(), 0x30 / 255f), t.accent(), Math.max(sk, hk * 0.6f)));
            String name = c.fit(f.tr(v.nameKey()), 5.4f * u, FontStyle.BOLD, tile.w());
            c.textMid(name, tile.centerX() - c.width(name, 5.4f * u, FontStyle.BOLD) / 2f, tile.bottom() - 3.2f * u, 5.4f * u,
                Color.lerp(t.textSecondary(), t.textPrimary(), Math.max(sk, hk)), FontStyle.BOLD);
            if (sk > 0.02f) {
                c.pushAlpha(sk);
                float br = 3.3f * u;
                c.circle(preview.right() - br - 2f * u, preview.y() + br + 2f * u, br, t.accent());
                Icons.draw(c, "check", preview.right() - br - 2f * u, preview.y() + br + 2f * u, 4.2f * u, t.onAccent());
                c.popAlpha();
            }
            hits.add(new Hit(tile, () -> ctx.setVisualTheme(v)));
        }
    }

    /**
     * Miniature of a Visual Theme drawn from that theme's own surface values (so it can never drift from the real
     * look). Liquid Glass gets a colorful backdrop under a translucent panel, because its look comes from
     * what shines through. The backdrop uses the active accent palette.
     */
    private void drawPreview(UiFrame f, VisualTheme v, Rect r, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        VisualSurface s = ctx.themes().styled(v);   // the theme's own surface painted with the active accent
        CornerRadii rad = CornerRadii.of(radius);
        int base = Color.withAlpha(s.base(), 255);
        if (s.glass() > 0.5f) {
            c.cornerGradient(r, rad, t.accent(), t.secondary(), t.background(), t.lightAccent());
            Rect panel = r.inset(2.2f * u);
            CornerRadii pr = CornerRadii.of(radius * 0.8f);
            c.fill(panel, pr, Color.withAlpha(s.glassTint(), 0xA0));
            c.cornerGradient(panel, pr, 0x40FFFFFF, 0x14FFFFFF, 0x00FFFFFF, 0x0AFFFFFF);
            c.border(panel, pr, c.hairline(), 0x66FFFFFF);
        } else {
            c.fill(r, rad, base);
        }
        float y = r.y() + 3f * u;
        Rect side = new Rect(r.x() + 2.2f * u, r.y() + 2.2f * u, r.w() * 0.2f, r.h() - 4.4f * u);
        c.fill(side, CornerRadii.of(radius * 0.5f), s.sidebar());
        float cx = side.right() + 2.5f * u, cw = r.right() - 3f * u - cx;
        for (int i = 0; i < 2; i++) {
            Rect bar = new Rect(cx, y + i * 6.4f * u, cw, 5f * u);
            c.fill(bar, CornerRadii.of(radius * 0.4f), s.card());
            c.fill(bar.x() + 1.5f * u, bar.y() + 1.7f * u, bar.w() * 0.5f, 1.6f * u, CornerRadii.of(0.8f * u), s.textSecondary());
            c.fill(bar.right() - 5.5f * u, bar.centerY() - 1.3f * u, 4f * u, 2.6f * u, CornerRadii.of(1.3f * u), t.accent());
        }
    }

    // ---- Appearance: animation speed, panel opacity, corner radius ----
    private void drawAppearance(UiFrame f, Rect card, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        Panels.card(c, t, card, radius, 0f, 0f);
        heading(f, card, "settings.appearance", "settings.appearance.desc");

        float size = LABEL * u;
        float areaX = card.x() + PAD * u, areaW = card.w() - 2f * PAD * u;
        float y = card.y() + SLIDER_TOP * u;
        for (Slider s : sliders) {
            Rect row = new Rect(areaX, y, areaW, SLIDER_ROW_H * u);
            boolean visible = row.bottom() > bounds.y() && row.y() < bounds.bottom();
            boolean hover = visible && f.hovered(row) && bounds.contains(f.mouseX(), f.mouseY());
            float hk = f.anim(s, "hover", hover || dragging == s, 120f, Easing.CUBIC_OUT);
            float value = s.get.get();
            String shown = s.text(value);
            float vw = c.width(shown, size, FontStyle.BOLD);
            int labelColor = Color.lerp(t.textSecondary(), t.textPrimary(), hk);
            Rect valueRect = new Rect(row.right() - Math.max(vw, 14f * u) - 3f * u, row.y(), Math.max(vw, 14f * u) + 3f * u, 7.4f * u);
            if (editor.isEditing(s)) {
                float fw = Math.max(26f * u, vw + 12f * u);
                Rect box = new Rect(row.right() - fw, row.y() - 0.1f * u, fw, 7.2f * u);
                c.textMid(c.fit(f.tr(s.nameKey()), size, FontStyle.REGULAR, row.w() - fw - 6f * u), row.x(), row.y() + 3.6f * u, size, labelColor, FontStyle.REGULAR);
                editor.place(box, u);
                editor.render(f);
                valueRect = box;
            } else {
                c.textMid(c.fit(f.tr(s.nameKey()), size, FontStyle.REGULAR, row.w() - vw - 6f * u), row.x(), row.y() + 3.6f * u, size, labelColor, FontStyle.REGULAR);
                float vk = f.anim(s, "value.hover", visible && f.hovered(valueRect), 120f, Easing.CUBIC_OUT);
                c.textMid(shown, row.right() - vw, row.y() + 3.6f * u, size, Color.lerp(t.accentText(), t.textPrimary(), vk * 0.5f), FontStyle.BOLD);
            }
            Rect track = new Rect(row.x() + 2.5f * u, row.y() + 9.4f * u, row.w() - 5f * u, 2.4f * u);
            float thumb = f.anim(s, "frac", Math.max(0f, Math.min(1f, s.fraction())), 70f, Easing.CUBIC_OUT);   // the knob glides to the snapped value
            Panels.slider(c, t, track, thumb, hk);
            sliderHits.add(new SliderHit(row, track, valueRect, s));
            y += SLIDER_ROW_H * u;
        }
    }

    private void updateDrag(double mouseX) {
        if (dragging == null || dragTrack.w() <= 0f) return;
        float frac = (float) Math.max(0.0, Math.min(1.0, (mouseX - dragTrack.x()) / dragTrack.w()));
        dragging.set.set(dragging.min + frac * (dragging.max - dragging.min));
    }

    // ---- Language ----
    private void drawLanguage(UiFrame f, Rect card, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        Panels.card(c, t, card, radius, 0f, 0f);
        heading(f, card, "settings.language", "settings.language.desc");

        List<LocalizationManager.Language> langs = LocalizationManager.LANGUAGES;
        float gap = 4f * u;
        float areaX = card.x() + PAD * u, areaW = card.w() - 2f * PAD * u;
        float segW = (areaW - gap * (langs.size() - 1)) / langs.size();
        float segY = card.bottom() - 6f * u - 10f * u;
        for (int i = 0; i < langs.size(); i++) {
            LocalizationManager.Language l = langs.get(i);
            Rect seg = new Rect(areaX + i * (segW + gap), segY, segW, 10f * u);
            boolean selected = ctx.language().code().equals(l.code());
            float hk = f.anim(this, "lang.hover:" + l.code(), f.hovered(seg), 140f, Easing.CUBIC_OUT);
            float sk = f.anim(this, "lang.sel:" + l.code(), selected, 200f, Easing.CUBIC_OUT);
            CornerRadii rad = CornerRadii.of(Panels.controlRadius(t, seg.h(), u));
            c.fill(seg, rad, Color.lerp(Color.lerp(t.fieldFill(), t.cardHover(), hk * 0.6f), t.selection(), sk));
            c.border(seg, rad, c.hairline(), Color.lerp(t.cardBorder(), t.accent(), Math.max(sk, hk * 0.5f)));
            String shown = c.fit(l.nativeName(), 5.6f * u, FontStyle.BOLD, segW - 4f * u);
            c.textCentered(shown, seg, 5.6f * u, Color.lerp(t.textSecondary(), t.textPrimary(), Math.max(sk, hk)), FontStyle.BOLD);
            hits.add(new Hit(seg, () -> ctx.setLanguage(l.code())));
        }
    }

    // ---- input ----
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (editor.mouseClicked(x, y, button)) return true;   // a click outside the field has applied the edit and falls through
        boolean wasWaiting = waitingKey;
        if (button == 0 && bounds.contains(x, y)) {
            for (SliderHit h : sliderHits) {
                if (h.value().contains(x, y)) {
                    Slider sl = h.slider();
                    dragging = null;
                    waitingKey = false;
                    editor.open(sl, String.format(Locale.ROOT, sl.editFormat(), sl.get.get()), v -> sl.set.set((float) v));
                    return true;
                }
                if (h.row().contains(x, y)) {
                    dragging = h.slider();
                    dragTrack = h.track();
                    updateDrag(x);
                    if (wasWaiting) waitingKey = false;
                    return true;
                }
            }
        }
        if (button == 0 && bounds.contains(x, y)) {
            for (Hit h : hits) {
                if (h.rect().contains(x, y)) {
                    h.action().run();
                    return true;
                }
            }
        }
        if (wasWaiting) waitingKey = false;   // any other click cancels the key capture
        return false;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (dragging == null) return false;
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!bounds.contains(x, y)) return false;
        scroll.scrollBy((float) (-vertical) * SCROLL_STEP * u);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (editor.active()) return editor.keyPressed(key, scancode, modifiers);
        if (!waitingKey) return scroll.scrollKey(key, ARROW_STEP * u, bounds.h() * 0.8f);
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            waitingKey = false;
        } else if (GuiConfig.isBindableKey(key)) {
            ctx.setMenuKey(key);
            waitingKey = false;
        }
        return true;   // everything is swallowed while waiting
    }

    @Override public boolean charTyped(int codePoint) { return editor.charTyped(codePoint); }
}
