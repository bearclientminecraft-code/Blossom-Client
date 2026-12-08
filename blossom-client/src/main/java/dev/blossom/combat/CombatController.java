package dev.blossom.combat;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.GuiLog;
import dev.blossom.combat.AttackConfig.Rotation;
import dev.blossom.combat.math.AimMath;
import dev.blossom.combat.math.AimMath.Rot;
import dev.blossom.combat.math.AimMath.V3;
import dev.blossom.combat.rotation.RotationManager;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;

import java.util.concurrent.ThreadLocalRandom;

import static dev.blossom.combat.CombatSettings.*;

/**
 * Spear Swap, Auto Mace and Auto Stun Slam on one state machine, so they cannot fight over the hotbar or the rotation.
 *
 * <p>Every client tick has two halves. {@link #preTick} (START_CLIENT_TICK) picks targets, decides whether to attack and
 * prepares the rotation; the vanilla player tick then sends the movement packet (carrying the silent rotation for
 * GrimAC Snap); {@link #postTick} (END_CLIENT_TICK) swaps slots and attacks. Per tick there is at most one plan and at
 * most one rotation.
 *
 * <p>Nothing here clicks by itself. An attack starts only from the player's own left click: {@link ClickHook} offers that
 * click to {@link #onAttackClick} (input handling, after {@code preTick} and before the movement packet); if a plan is
 * made the vanilla attack is cancelled and this controller performs one attack in {@code postTick}, otherwise the click
 * stays vanilla. The only thing that happens without a click is the second hit of a Stun Slam combo that one click
 * started (Double Tick) and the hotbar return.
 *
 * <p>With both Auto Mace and Auto Stun Slam on, a target holding a raised shield gets the Stun Slam combo (axe, then
 * mace), any other target gets the mace alone.
 */
final class CombatController {
    private enum Kind { MACE, STUN_SINGLE, STUN_FIRST, FOLLOW_UP }

    /** first = weapon of the first hit (mace, or the axe for STUN_*), second = mace slot of STUN_*, previous = slot before. */
    private record Plan(Kind kind, AttackConfig cfg, LivingEntity target, int first, int second, int previous) {}
    private record Swap(ClientPlayerEntity player, int before, int expected, long at) {}
    private record FollowUp(ClientPlayerEntity player, LivingEntity target, int previous, int axe, int mace) {}

    private final SpearSwap spear = new SpearSwap();
    private final AttackConfig mace = new AttackConfig("auto_mace", "Auto Mace",
        "On your left click, swaps to the mace and hits the target in Radius, then swaps back.", "R", false);
    private final AttackConfig stun = new AttackConfig("auto_stun_slam", "Auto Stun Slam",
        "On your left click, breaks a raised shield with the axe, then smashes with the mace.", "T", true);
    private final RotationManager rotations = RotationManager.INSTANCE;

    private Plan plan;
    private Swap returnPending;
    private FollowUp followUp;
    private boolean rotationPlanned;
    private boolean faultLogged;
    private int silentSkips;
    private boolean silentWarned;

    void register(GuiContext ctx) {
        ctx.registerModule(spear.module);
        ctx.registerModule(mace.module);
        ctx.registerModule(stun.module);
    }

    /** Attacks that were dropped because the rotation hook did not fire (0 on a healthy install). */
    int silentSkips() { return silentSkips; }

    // ---------------------------------------------------------------- tick, first half

    void preTick(MinecraftClient client) {
        try {
            beforeMovement(client);
        } catch (RuntimeException e) {
            fault(e);
        }
    }

    private void beforeMovement(MinecraftClient client) {
        rotations.clear();
        plan = null;
        rotationPlanned = false;
        ClientPlayerEntity player = client.player;
        if (!playable(client)) {
            mace.candidate = stun.candidate = null;
            Visuals.targetEsp().setCombatTarget(null);
            return;
        }
        spear.sample(player);
        mace.candidate = candidate(client, player, mace);
        stun.candidate = candidate(client, player, stun);
        Visuals.targetEsp().setCombatTarget(stun.candidate != null ? stun.candidate : mace.candidate);
        if (returnPending != null || spear.busy()) return;

        if (followUp != null) {
            FollowUp f = followUp;
            if (f.player() == player && selected(player) == f.axe() && stun.candidate == f.target() && stun.armed(player)
                && hasMace(player, f.mace())) {
                Plan p = new Plan(Kind.FOLLOW_UP, stun, f.target(), f.mace(), -1, f.previous());
                if (prepareRotation(client, player, p)) plan = p;
            }
            return;
        }
    }

    // ---------------------------------------------------------------- the player's own click

    /**
     * Called from {@code MinecraftClient.doAttack} for each physical left click. Returns true when this click was turned
     * into a planned attack (the vanilla attack is then cancelled); false leaves the click to the game, so a click
     * with no target, no cooldown, a failed Hit Chance roll or no usable rotation behaves exactly like vanilla.
     */
    boolean onAttackClick(MinecraftClient client) {
        try {
            return claimClick(client);
        } catch (RuntimeException e) {
            fault(e);
            return false;
        }
    }

    private boolean claimClick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (plan != null || !playable(client) || returnPending != null || followUp != null || spear.busy()) return false;
        Plan p = choosePlan(player, System.nanoTime());
        if (p == null) return false;
        // Without the movement-packet hook GrimAC Snap could not apply its rotation, so the click is not taken over.
        if (p.cfg().rotationMode() == Rotation.GRIM_SNAP && !rotations.hookFired()) return false;
        if (!prepareRotation(client, player, p)) return false;
        plan = p;
        return true;
    }

    private static LivingEntity candidate(MinecraftClient client, ClientPlayerEntity player, AttackConfig cfg) {
        if (!cfg.module.enabled()) return null;
        return TargetPicker.pick(client, player, cfg.radius.get(), cfg.fov.get(), cfg.fovRange.get());
    }

    private Plan choosePlan(ClientPlayerEntity player, long now) {
        if (player.getAttackCooldownProgress(0) < 1f) return null;
        LivingEntity st = stun.candidate, mt = mace.candidate;
        boolean stunArmed = st != null && stun.armed(player);
        boolean maceArmed = mt != null && mace.armed(player);
        int previous = selected(player);
        if (stunArmed) {
            boolean shield = st.isBlocking();
            if ((shield || (!mace.armed(player) && !stun.requestShield.get())) && stun.ready(player, now)) {
                int axe = index(stun.stunSlot), hammer = index(stun.maceSlot);
                if (axe != hammer && hasMace(player, hammer) && isAxe(player, axe)) {
                    if (!stun.roll(now, ThreadLocalRandom.current())) return null;
                    Kind kind = "single_tick".equals(stun.stunTiming.get()) ? Kind.STUN_SINGLE : Kind.STUN_FIRST;
                    return new Plan(kind, stun, st, axe, hammer, previous);
                }
            }
            // A raised shield would block a plain mace hit.
            if (maceArmed && mt.isBlocking()) return null;
        }
        if (maceArmed && mace.ready(player, now)) {
            int hammer = index(mace.maceSlot);
            if (!hasMace(player, hammer)) return null;
            if (!mace.roll(now, ThreadLocalRandom.current())) return null;
            return new Plan(Kind.MACE, mace, mt, hammer, -1, previous);
        }
        return null;
    }

    /**
     * Aims for the plan according to the module's Rotation mode. Returns false (no attack) if the target cannot be hit with
     * the resulting rotation, so a rotation is never spent on an attack that would miss.
     */
    private boolean prepareRotation(MinecraftClient client, ClientPlayerEntity player, Plan p) {
        LivingEntity target = p.target();
        if (target.isRemoved() || !target.isAlive()) return false;
        Box box = target.getBoundingBox();
        V3 lo = TargetPicker.min(box), hi = TargetPicker.max(box);
        V3 eye = TargetPicker.vec(player.getEyePos());
        double reach = p.cfg().radius.get();
        if (AimMath.distanceToBox(eye, lo, hi) > reach) return false;
        Rotation mode = p.cfg().rotationMode();
        Rot current = new Rot(player.getYaw(), player.getPitch());
        if (mode == Rotation.BASIC) {
            // No rotation: only attack what the crosshair is already on.
            return AimMath.rayHitsBox(eye, AimMath.lookVector(current.yaw(), current.pitch()), lo, hi, reach);
        }
        V3 look = AimMath.lookVector(current.yaw(), current.pitch());
        // Already on target (with a margin inside the hitbox): hit without turning at all, which is the least suspicious.
        V3 inLo = new V3(lo.x() + 0.05, lo.y() + 0.05, lo.z() + 0.05), inHi = new V3(hi.x() - 0.05, hi.y() - 0.05, hi.z() - 0.05);
        if (AimMath.rayHitsBox(eye, look, inLo, inHi, reach)) return true;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        V3 jitter = new V3(rnd.nextDouble(-1, 1), rnd.nextDouble(-1, 1), rnd.nextDouble(-1, 1));
        Rot want = AimMath.anglesTo(eye, AimMath.aimPointNearRay(eye, look, lo, hi, 0.5, jitter));
        if (want == null) return false;
        double step = AimMath.mouseStep(client.options.getMouseSensitivity().getValue());
        Rot have = AimMath.snapTo(current, want, step);
        if (!AimMath.rayHitsBox(eye, AimMath.lookVector(have.yaw(), have.pitch()), lo, hi, reach)) return false;
        if (mode == Rotation.GRIM_SNAP) {
            rotations.planSilent(player, have);
            rotationPlanned = true;
        } else {
            // Snap Legit: the visible camera snaps once; the mouse stays fully usable afterwards.
            player.setYaw(have.yaw());
            player.setPitch(have.pitch());
        }
        return true;
    }

    // ---------------------------------------------------------------- tick, second half

    void postTick(MinecraftClient client) {
        try {
            afterMovement(client);
        } catch (RuntimeException e) {
            fault(e);
        } finally {
            plan = null;
            rotations.clear();
        }
    }

    private void afterMovement(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (!playable(client)) {
            // Never carry actions into another world or fire an attack after a menu or focus change.
            if (player != null) {
                if (followUp != null && followUp.player() == player && stun.restore.get()) {
                    restore(player, followUp.axe(), followUp.previous());
                }
                if (returnPending != null && returnPending.player() == player) {
                    restore(player, returnPending.expected(), returnPending.before());
                }
            }
            followUp = null;
            returnPending = null;
            spear.cancel();
            return;
        }
        long now = System.nanoTime();
        if (returnPending != null) {
            Swap r = returnPending;
            if (r.player() == player && selected(player) == r.expected() && now < r.at()) return;
            returnPending = null;
            if (r.player() == player) restore(player, r.expected(), r.before());
            return;
        }
        if (followUp != null) {
            FollowUp f = followUp;
            followUp = null;
            if (f.player() != player || selected(player) != f.axe()) return;
            if (plan != null && plan.kind() == Kind.FOLLOW_UP && rotationReady(player, plan)) {
                execute(client, player, plan, now);
            } else if (stun.restore.get()) {
                restore(player, f.axe(), f.previous());
            }
            return;
        }
        if (spear.handle(client, player, now)) return;
        if (plan != null && rotationReady(player, plan)) execute(client, player, plan, now);
    }

    /** GrimAC Snap attacks only if this tick's movement packet really carried the aimed rotation. */
    private boolean rotationReady(ClientPlayerEntity player, Plan p) {
        if (p.cfg().rotationMode() != Rotation.GRIM_SNAP || !rotationPlanned || rotations.applied(player)) return true;
        silentSkips++;
        if (!silentWarned) {
            silentWarned = true;
            GuiLog.warn("GrimAC Snap: the movement packet was not sent with the planned rotation (mixin hook "
                + (rotations.hookFired() ? "fired but the rotation was not applied" : "did NOT fire")
                + "); attacks with this mode are skipped. See /blossomcombat hooks.");
        }
        return false;
    }

    private void execute(MinecraftClient client, ClientPlayerEntity player, Plan p, long now) {
        LivingEntity target = p.target();
        if (target.isRemoved() || !target.isAlive()) return;
        switch (p.kind()) {
            case MACE -> {
                hit(client, player, target, p.first());
                finish(player, p.cfg(), p.previous(), p.first(), now);
            }
            case STUN_SINGLE -> {
                hit(client, player, target, p.first());
                hit(client, player, target, p.second());
                finish(player, p.cfg(), p.previous(), p.second(), now);
            }
            case STUN_FIRST -> {
                hit(client, player, target, p.first());
                followUp = new FollowUp(player, target, p.previous(), p.first(), p.second());
            }
            case FOLLOW_UP -> {
                hit(client, player, target, p.first());
                finish(player, p.cfg(), p.previous(), p.first(), now);
            }
        }
    }

    private static void hit(MinecraftClient client, ClientPlayerEntity player, LivingEntity target, int slot) {
        select(player, slot);
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
    }

    private void finish(ClientPlayerEntity player, AttackConfig cfg, int previous, int weapon, long now) {
        if (!cfg.restore.get() || previous == weapon) return;
        if (cfg.returnDelay.get() == 0) restore(player, weapon, previous);
        else returnPending = new Swap(player, previous, weapon, after(now, cfg.returnDelay));
    }

    private static boolean playable(MinecraftClient client) {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator()
            && client.world != null && client.interactionManager != null && client.currentScreen == null
            && !client.isPaused() && client.isWindowFocused();
    }

    private static boolean hasMace(ClientPlayerEntity p, int slot) { return p.getInventory().getStack(slot).isOf(Items.MACE); }

    private static boolean isAxe(ClientPlayerEntity p, int slot) { return p.getInventory().getStack(slot).isIn(ItemTags.AXES); }

    private void fault(RuntimeException e) {
        plan = null;
        followUp = null;
        returnPending = null;
        rotations.clear();
        if (!faultLogged) {
            faultLogged = true;
            GuiLog.warn("Combat tick failed (logged once, combat state was reset): " + e);
        }
    }

    // ---------------------------------------------------------------- Fov circle

    void drawFov(DrawContext draw) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!playable(client) || client.options.hudHidden) return;
        AttackConfig active = stun.module.enabled() && stun.fov.get() && stun.armed(client.player) ? stun
            : mace.module.enabled() && mace.fov.get() && mace.armed(client.player) ? mace : null;
        if (active == null) return;
        int radius = active.fovRange.get().intValue();
        if (radius < 1) return;
        int color = "theme".equals(active.fovColor.get())
            ? 0xff000000 | BlossomClientGui.context().accentThemes().current().palette().accent() : 0xffffffff;
        int cx = draw.getScaledWindowWidth() / 2, cy = draw.getScaledWindowHeight() / 2;
        int x = radius, y = 0, error = 1 - x;
        while (x >= y) {
            pixel(draw, cx + x, cy + y, color); pixel(draw, cx + y, cy + x, color);
            pixel(draw, cx - y, cy + x, color); pixel(draw, cx - x, cy + y, color);
            pixel(draw, cx - x, cy - y, color); pixel(draw, cx - y, cy - x, color);
            pixel(draw, cx + y, cy - x, color); pixel(draw, cx + x, cy - y, color);
            if (error < 0) error += 2 * ++y + 1;
            else error += 2 * (++y - --x) + 1;
        }
    }

    private static void pixel(DrawContext draw, int x, int y, int color) { draw.fill(x, y, x + 1, y + 1, color); }
}
