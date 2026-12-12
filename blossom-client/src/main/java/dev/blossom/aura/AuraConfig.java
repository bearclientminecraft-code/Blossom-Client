package dev.blossom.aura;

import dev.blossom.aura.nursultan.LegitSettings;
import dev.blossom.aura.nursultan.NRotationType;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Settings of the Aura module, taken from Nursultan's AttackAura constructor (names, defaults, bounds, enum order).
 * The 26 original settings keep their order. Multi-select settings are one BooleanSetting per option (the GUI has no
 * multi-select). Settings whose consumer lives in classes that were not analysed (ah, at, pO, pU) are listed so saved
 * profiles and the GUI match the original, and are labelled "(not ported)": they have no effect.
 * Option and setting ids match [A-Za-z0-9_-]+ (Setting.ID_PATTERN). The activate key is Blossom's own.
 */
final class AuraConfig implements LegitSettings {
    static final String ESP_CIRCLE = "circle", ESP_SPIRITS = "spirits", ESP_SQUARE = "square", ESP_NONE = "none";
    static final String PRIO_DISTANCE = "distance", PRIO_HEALTH = "health", PRIO_FOV = "fov", PRIO_ARMOR = "armor", PRIO_SMART = "smart";

    final KeySetting key = new KeySetting("activate_key", "Activate Key", KeySetting.NONE);

    // 0 targets (multi-select: PLAYERS, MOBS, VILLAGERS, INVISIBLE, NAKED; default PLAYERS, INVISIBLE, NAKED)
    final BooleanSetting players = flag("target_players", "Players", true);
    final BooleanSetting mobs = flag("target_mobs", "Mobs", false);
    final BooleanSetting villagers = flag("target_villagers", "Villagers", false);
    final BooleanSetting invisible = flag("target_invisible", "Invisible", true);
    final BooleanSetting naked = flag("target_naked", "Naked", true);
    // 1 priorityBy (default SMART)
    final ModeSetting priority = mode("priority_by", "Priority By", PRIO_SMART,
        opt(PRIO_DISTANCE, "Distance"), opt(PRIO_HEALTH, "Health"), opt(PRIO_FOV, "FOV"), opt(PRIO_ARMOR, "Armor"),
        opt(PRIO_SMART, "Smart"));
    // 2 aimType (default GRIM)
    final ModeSetting aimType = mode("aim_type", "Aim Type", NRotationType.GRIM.id,
        opt(NRotationType.GRIM.id, "Grim"), opt(NRotationType.HOLYWORLD.id, "HolyWorld"), opt(NRotationType.MATRIX.id, "Matrix"),
        opt(NRotationType.LEGIT.id, "Legit"), opt(NRotationType.SPOOKY.id, "Spooky (not ported)"),
        opt(NRotationType.LEGIT_SNAP.id, "Legit Snap"), opt(NRotationType.FUNTIME_SNAP.id, "Funtime Snap"));
    // 3 movementCorrection (FREE, FOLLOW, FOCUSED; default FREE)
    final ModeSetting movementCorrection = mode("movement_correction", "Movement Correction (not ported)", "free",
        opt("free", "Free"), opt("follow", "Follow"), opt("focused", "Focused"));
    // 4 showTarget (Target ESP; default SPIRITS)
    final ModeSetting showTarget = mode("show_target", "Show Target", ESP_SPIRITS,
        opt(ESP_CIRCLE, "Circle"), opt(ESP_SPIRITS, "Spirits"), opt(ESP_SQUARE, "Square"), opt(ESP_NONE, "None"));
    // 5 sprint (LEGIT, FUNTIME, FAST; default LEGIT)
    final ModeSetting sprint = mode("sprint", "Sprint (Legit: not ported)", "legit",
        opt("legit", "Legit"), opt("funtime", "Funtime"), opt("fast", "Fast"));
    // 6 dontAttackIf (multi-select: CONTAINER_OPEN, ELYTRA_FLYING, EATING)
    final BooleanSetting dontContainer = flag("dont_attack_container", "Don't Attack: Container Open", false);
    final BooleanSetting dontElytra = flag("dont_attack_elytra", "Don't Attack: Elytra Flying", false);
    final BooleanSetting dontEating = flag("dont_attack_eating", "Don't Attack: Eating", false);
    // 7..16
    final NumberSetting attackRadius = num("attack_radius", "Attack Radius", 3.0, 2.5, 6.0, 0.1);
    final NumberSetting detectionRadius = num("detection_radius", "Detection Radius (no consumer found)", 1.0, 0.0, 3.0, 0.1);
    final NumberSetting yawSpeed = num("yaw_speed", "Yaw Speed (Legit)", 0.9, 0.1, 0.9, 0.05);
    final NumberSetting yawSpeedClamp = num("yaw_speed_clamp", "Yaw Speed Clamp (Legit)", 20, 10, 40, 5);
    final NumberSetting randomStrength = num("random_strength", "Random Strength (Legit)", 1.0, 0.0, 3.0, 0.1);
    final BooleanSetting rotatePitch = flag("rotate_pitch", "Rotate Pitch (Legit)", false);
    final NumberSetting pitchSpeed = num("pitch_speed", "Pitch Speed (Legit)", 0.05, 0.01, 0.2, 0.01);
    final NumberSetting pitchSpeedClamp = num("pitch_speed_clamp", "Pitch Speed Clamp (Legit)", 2, 1, 10, 1);
    final BooleanSetting normalizeInput = flag("normalize_input", "Normalize Input (Legit)", true);
    final BooleanSetting snapOnHit = flag("snap_on_hit", "Snap On Hit (Legit)", false);
    // 17 showFov, 18 renderColor (FOV circle of the original az handler; its renderer is not ported)
    final BooleanSetting showFov = flag("show_fov", "Show FOV (not ported)", true);
    final NumberSetting renderColor = num("render_color", "Render Color (not ported)", 255, 0, 255, 1);
    // 19..25
    final BooleanSetting attackOnlyWithWeapon = flag("attack_only_with_weapon", "Attack Only With Weapon", false);
    final BooleanSetting attackCritsOnly = flag("attack_crits_only", "Attack Crits Only", true);
    final BooleanSetting onlyWhileSpaceHolding = flag("only_while_space_holding", "Only While Space Holding (no effect in original)", false);
    final BooleanSetting increaseCritAccuracy = flag("increase_crit_accuracy", "Increase Crit Accuracy (not ported)", false);
    final BooleanSetting attackThroughWalls = flag("attack_through_walls", "Attack Through Walls", false);
    final ModeSetting bypassThroughWalls = mode("bypass_through_walls", "Bypass Through Walls (not ported)", "none",
        opt("none", "None"), opt("funtime", "Funtime"), opt("reallyworld", "ReallyWorld"));
    final BooleanSetting autoBreakEnemyShield = flag("auto_break_enemy_shield", "Auto Break Enemy Shield (no effect in original)", true);

    Module build(Consumer<Boolean> onToggle) {
        List<Setting<?>> all = new ArrayList<>(List.<Setting<?>>of(
            key, players, mobs, villagers, invisible, naked, priority, aimType, movementCorrection, showTarget, sprint,
            dontContainer, dontElytra, dontEating, attackRadius, detectionRadius, yawSpeed, yawSpeedClamp, randomStrength,
            rotatePitch, pitchSpeed, pitchSpeedClamp, normalizeInput, snapOnHit, showFov, renderColor,
            attackOnlyWithWeapon, attackCritsOnly, onlyWhileSpaceHolding, increaseCritAccuracy, attackThroughWalls,
            bypassThroughWalls, autoBreakEnemyShield));
        return new Module("aura", "Aura",
            "Nursultan AttackAura: seven rotation algorithms (Spooky is not ported), target priority, Target ESP.",
            ModuleCategory.COMBAT, all, onToggle);
    }

    NRotationType rotationType() { return NRotationType.byId(aimType.get(), NRotationType.GRIM); }

    // ---- LegitSettings
    @Override public boolean snapOnHit() { return snapOnHit.value(); }
    @Override public boolean normalizeInput() { return normalizeInput.value(); }
    @Override public float yawSpeed() { return yawSpeed.get().floatValue(); }
    @Override public float yawSpeedClamp() { return yawSpeedClamp.get().floatValue(); }
    @Override public float randomStrength() { return randomStrength.get().floatValue(); }
    @Override public boolean rotatePitch() { return rotatePitch.value(); }
    @Override public float pitchSpeed() { return pitchSpeed.get().floatValue(); }
    @Override public float pitchSpeedClamp() { return pitchSpeedClamp.get().floatValue(); }

    private static ModeSetting.Option opt(String id, String label) { return new ModeSetting.Option(id, label); }

    private static ModeSetting mode(String id, String label, String initial, ModeSetting.Option... options) {
        return new ModeSetting(id, label, new ArrayList<>(List.of(options)), initial);
    }

    private static BooleanSetting flag(String id, String label, boolean value) { return new BooleanSetting(id, label, value); }

    private static NumberSetting num(String id, String label, double def, double min, double max, double step) {
        return new NumberSetting(id, label, def, min, max, step);
    }
}
