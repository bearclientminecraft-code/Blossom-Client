package dev.blossom.visuals.hud.element;

import dev.blossom.visuals.hud.HudFrame;
import dev.blossom.visuals.hud.HudNotifications;
import dev.blossom.visuals.hud.HudNotifications.Note;
import dev.blossom.visuals.hud.HudPainter;
import dev.blossom.visuals.hud.HudText;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.Iterator;
import java.util.List;

/** Stack of notification pills that slide and fade in and out. Newest is at the bottom. */
public final class NotificationsElement extends HudElement {
    private static final float FONT = 8f, ICON = 10f, PAD = 6f, PILL_H = 18f, GAP = 4f, SLIDE = 8f;

    private List<Note> view = List.of();
    private Note sample;

    public NotificationsElement() { super("notifications", "Notifications", "Уведомления"); }

    @Override public boolean wantsDraw(HudFrame f) { return !HudNotifications.notes().isEmpty(); }

    @Override public double[] defaults(float sw0, float sh0, float sw, float sh) { return new double[] { 0.5, 0.32 }; }

    @Override
    public void update(HudFrame f) {
        List<Note> notes = HudNotifications.notes();
        for (Iterator<Note> it = notes.iterator(); it.hasNext(); ) {
            Note n = it.next();
            if (!n.dying && f.nowMs() - n.bornMs > n.lifeSec * 1000f) n.dying = true;
            float v = n.appear.update(n.dying ? 0f : 1f, f.dt(), 12f);
            if (n.dying && v <= 0.01f) it.remove();
        }
        if (notes.isEmpty() && f.editing()) {
            if (sample == null) {
                sample = HudNotifications.preview(HudText.tr("Игрок использовал яблоко", "Player used apple"), new ItemStack(Items.GOLDEN_APPLE));
            }
            view = List.of(sample);
        } else view = notes;
        float maxW = 0f, hh = 0f;
        for (Note n : view) {
            maxW = Math.max(maxW, pillW(n));
            hh += (PILL_H + GAP) * n.appear.get();
        }
        w = Math.max(maxW, 60f);
        h = Math.max(PILL_H, hh - GAP);
    }

    private static float pillW(Note n) {
        return PAD * 2f + ICON + 5f + HudText.width(n.text, FONT) + (n.tag == null ? 0f : 5f + HudText.width(n.tag, FONT));
    }

    @Override
    public void draw(HudPainter p, HudFrame f) {
        var c = p.colors();
        float y = 0f;
        for (Note n : view) {
            float v = n.appear.get();
            float pw = pillW(n), x = (w - pw) / 2f, py = y + (1f - v) * SLIDE;
            p.alpha(v);
            p.panel(x, py, pw, PILL_H, 6f);
            if (n.icon != null) p.item(n.icon, x + PAD, py + (PILL_H - ICON) / 2f, ICON);
            else p.vicon("module", x + PAD, py + (PILL_H - ICON) / 2f, ICON, c.accent());
            float tx = x + PAD + ICON + 5f;
            p.text(n.text, tx, py + (PILL_H - FONT) / 2f, FONT, c.text());
            if (n.tag != null) p.text(n.tag, tx + HudText.width(n.text, FONT) + 5f, py + (PILL_H - FONT) / 2f, FONT, n.tagOn ? c.accent() : c.sub());
            y += (PILL_H + GAP) * v;
        }
        p.alpha(1f);
    }
}
