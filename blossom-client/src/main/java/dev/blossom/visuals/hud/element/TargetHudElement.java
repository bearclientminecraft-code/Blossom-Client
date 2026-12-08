package dev.blossom.visuals.hud.element;

import dev.blossom.combat.TargetPicker;
import dev.blossom.visuals.Visuals;
import dev.blossom.visuals.hud.HudFrame;
import dev.blossom.visuals.hud.HudPainter;
import dev.blossom.visuals.hud.HudTheme;
import dev.blossom.visuals.hud.HudText;
import dev.blossom.visuals.hud.core.HudMath;
import dev.blossom.visuals.hud.core.Smooth;
import dev.blossom.visuals.module.TargetEspModule;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Target HUD: face, name, health number, health bar and equipment. Health uses the theme accent, absorption (gold hearts from a
 * totem or a golden apple) is drawn in yellow after it. Target: the one Target Esp uses (combat hint, otherwise the picker).
 */
public final class TargetHudElement extends HudElement {
    private static final float FONT = 9f, FACE = 24f, PANEL_H = 36f, ITEMS_H = 12f, ITEM = 10f, MIN_W = 132f, LINGER_MS = 1500f;
    private static final EquipmentSlot[] SLOTS = {
        EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

    private LivingEntity shown, previous;
    private long lastSeenMs, lastPickMs = Long.MIN_VALUE / 2;
    private LivingEntity picked;
    private static final long PICK_MS = 50L;
    private final Smooth hp = new Smooth(), gold = new Smooth(), width = new Smooth();
    private String name = "", number = "", extra = "";
    private final List<ItemStack> gear = new ArrayList<>();

    public TargetHudElement() { super("target_hud", "Target HUD", "Таргет HUD"); w = MIN_W; h = ITEMS_H + PANEL_H; }

    @Override public boolean wantsDraw(HudFrame f) { return shown != null && !shown.isRemoved() && f.nowMs() - lastSeenMs < LINGER_MS; }

    @Override public double[] defaults(float sw0, float sh0, float sw, float sh) { return new double[] { 0.5, 0.56 }; }

    private LivingEntity resolve(HudFrame f) {
        LivingEntity hint = Visuals.targetEsp().combatTarget();
        if (hint != null && hint.isAlive() && !hint.isRemoved() && hint != f.player()) return hint;
        if (f.nowMs() - lastPickMs >= PICK_MS) { // world scan and raycasts once per tick, not per frame
            lastPickMs = f.nowMs();
            picked = TargetPicker.pick(f.mc(), f.player(), TargetEspModule.PICK_RANGE, false, 0);
        }
        return picked != null && picked.isAlive() && !picked.isRemoved() && f.mc().world != null && f.mc().world.getEntityById(picked.getId()) == picked ? picked : null;
    }

    @Override
    public void update(HudFrame f) {
        LivingEntity t = resolve(f);
        if (t != null) { shown = t; lastSeenMs = f.nowMs(); }
        else if (f.editing()) { if (shown == null) shown = f.player(); lastSeenMs = f.nowMs(); } // preview while arranging
        if (shown == null) return;
        if (shown.isRemoved()) { // keep the last snapshot so the whole card fades out as one piece
            if (presence.get() < 0.01f) { shown = previous = picked = null; gear.clear(); }
            return;
        }
        if (shown != previous) { hp.snap(0f); gold.snap(0f); previous = shown; }

        float health = shown.getHealth(), absorb = shown.getAbsorptionAmount(), max = shown.getMaxHealth();
        float[] sp = HudMath.splitHealth(health, absorb, max);
        hp.update(sp[0], f.dt(), 9f);
        gold.update(sp[1], f.dt(), 9f);
        name = shown.getName().getString();
        number = Float.isFinite(health) ? Integer.toString(Math.round(health)) : "?";
        extra = absorb >= 0.5f ? "+" + Math.round(absorb) : "";
        gear.clear();
        for (EquipmentSlot s : SLOTS) {
            ItemStack st = shown.getEquippedStack(s);
            if (!st.isEmpty()) gear.add(st);
        }
        float nameW = HudText.width(name, FONT), numW = HudText.width(number + extra, FONT) + (extra.isEmpty() ? 0f : 3f);
        float target = Math.max(MIN_W, FACE + 20f + nameW + numW);
        w = width.update(target, f.dt(), 14f);
        h = ITEMS_H + PANEL_H;
    }

    @Override
    public void draw(HudPainter p, HudFrame f) {
        if (shown == null) return;
        HudTheme.Colors c = p.colors();
        float top = ITEMS_H;
        float ix = w - 2f;
        for (int i = gear.size() - 1; i >= 0; i--) { // equipment row above the panel, right aligned
            ix -= ITEM;
            p.item(gear.get(i), ix, 0f, ITEM);
            ix -= 2f;
        }
        p.panel(0f, top, w, PANEL_H, 8f);
        p.face(shown, 6f, top + (PANEL_H - FACE) / 2f, FACE);

        float tx = 6f + FACE + 6f, right = w - 8f;
        float numW = HudText.width(number, FONT);
        p.textRight(number, extra.isEmpty() ? right : right - HudText.width(extra, FONT) - 3f, top + 6f, FONT, c.text());
        if (!extra.isEmpty()) p.textRight(extra, right, top + 6f, FONT, c.gold());
        float room = right - tx - numW - (extra.isEmpty() ? 0f : HudText.width(extra, FONT) + 3f) - 6f;
        p.text(HudText.clip(name, FONT, Math.max(20f, room)), tx, top + 6f, FONT, c.text());

        float bx = tx, by = top + PANEL_H - 12f, bw = w - tx - 8f, bh = 4f;
        p.fill(bx, by, bw, bh, 2f, c.track());
        p.fill(bx, by, bw * hp.get(), bh, 2f, c.accent());
        p.fill(bx + bw * hp.get(), by, bw * gold.get(), bh, 2f, c.gold());
    }
}
