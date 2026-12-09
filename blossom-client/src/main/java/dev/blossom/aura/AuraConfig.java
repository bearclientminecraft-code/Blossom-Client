package dev.blossom.aura;

import dev.blossom.aura.rotation.AuraRotationSettings;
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
 * Settings of the Aura module. Option and setting ids match [A-Za-z0-9_-]+ (Setting.ID_PATTERN). Every field of
 * {@link AuraRotationSettings} is a setting here and takes its default from a fresh {@code AuraRotationSettings}, so the
 * defaults live in one place; {@link #applyTo} copies the current values into the controller's settings once per tick.
 *
 * <p>The GUI has no conditional rows ({@link Module} takes a fixed list), so CPS Min / CPS Max are always listed and only
 * used in the 1.8 attack mode. Rotation Correction is listed because its field exists, but nothing consumes it (no input
 * hook in the project): it does nothing.
 */
final class AuraConfig {
    static final String ROT_SNAP = "grim_snap", ROT_FOCUS = "grim_focus";
    static final String TARGET_FREE = "free", TARGET_FOCUSED = "focused";
    static final String ATTACK_MODERN = "modern", ATTACK_LEGACY = "legacy";
    static final String ESP_SOUL = "soul", ESP_NONE = "none";

    private static final AuraRotationSettings D = new AuraRotationSettings();

    // ---- the settings asked for
    final KeySetting key = new KeySetting("activate_key", "Activate Key", KeySetting.NONE);
    final ModeSetting rotation = mode("rotation", "Rotation", D.mode == AuraRotationSettings.Mode.GRIM_FOCUS ? ROT_FOCUS : ROT_SNAP,
        opt(ROT_SNAP, "GrimAC Snap"), opt(ROT_FOCUS, "GrimAC Focus"));
    final ModeSetting targetMode = mode("target_mode", "Target Mode", TARGET_FREE,
        opt(TARGET_FREE, "Free"), opt(TARGET_FOCUSED, "Focused"));
    final ModeSetting priority = mode("target_priority", "Target Priority", AuraPriority.DISTANCE.id(),
        opt(AuraPriority.DISTANCE.id(), "Distance"), opt(AuraPriority.HEALTH.id(), "Health"),
        opt(AuraPriority.ARMOR.id(), "Armor"), opt(AuraPriority.ANGLE.id(), "Angle"));
    final BooleanSetting fovEnabled = flag("fov_enabled", "FOV Filter", D.fovEnabled);
    final NumberSetting fov = num("fov", "FOV", D.fov, 1, 360, 1);
    final NumberSetting range = num("attack_range", "Attack Range", 3.0, 1.0, 6.0, 0.1);

    final BooleanSetting players = flag("target_players", "Players", true);
    final BooleanSetting invisiblePlayers = flag("target_invisible", "Invisible Players", false);
    final BooleanSetting mobs = flag("target_mobs", "Mobs", true);
    final BooleanSetting animals = flag("target_animals", "Animals", false);
    final BooleanSetting nakedPlayers = flag("target_naked", "Naked Players", true);
    final BooleanSetting npcs = flag("target_npcs", "NPCs", false);
    final BooleanSetting villagers = flag("target_villagers", "Villagers", false);

    final ModeSetting attackMode = mode("attack_mode", "Attack Mode", ATTACK_MODERN,
        opt(ATTACK_MODERN, "1.21"), opt(ATTACK_LEGACY, "1.8"));
    final NumberSetting cpsMin = num("cps_min", "CPS Min (1.8 only)", 8, 1, 20, 1);
    final NumberSetting cpsMax = num("cps_max", "CPS Max (1.8 only)", 12, 1, 20, 1);
    final BooleanSetting onlyCriticals = flag("only_criticals", "Only Criticals", false);
    final BooleanSetting weaponOnly = flag("weapon_only", "Weapon Only", true);
    final BooleanSetting throughWalls = flag("through_walls", "Through Walls", false);
    final BooleanSetting botCheck = flag("bot_check", "Bot Check", false);
    final ModeSetting targetEsp = mode("target_esp", "Target ESP", ESP_SOUL, opt(ESP_SOUL, "Soul"), opt(ESP_NONE, "None"));
    final BooleanSetting weaponCheck = flag("weapon_check", "Weapon Check", false);
    final BooleanSetting disableOnDeath = flag("disable_on_death", "Disable On Death", true);
    final BooleanSetting stopWhileEating = flag("stop_while_eating", "Stop While Eating", true);

    // ---- AuraRotationSettings fields
    final NumberSetting rotationSpeed = num("rotation_speed", "Rotation Speed", D.rotationSpeed, 1, 360, 1);
    final NumberSetting rotationSmoothing = num("rotation_smoothing", "Rotation Smoothing", D.rotationSmoothing, 0, 0.95, 0.05);
    final BooleanSetting visualRotation = flag("visual_rotation", "Visual Rotation", D.visualRotation);
    final BooleanSetting rotationCorrection = flag("rotation_correction", "Rotation Correction (not implemented)", D.rotationCorrection);
    final BooleanSetting gcdFix = flag("gcd_fix", "GCD Fix", D.gcdFix);
    final BooleanSetting returnRotation = flag("return_rotation", "Return Rotation", D.returnRotation);
    final NumberSetting returnSpeed = num("return_speed", "Return Speed", D.returnSpeed, 1, 360, 1);
    final NumberSetting focusStrength = num("focus_strength", "Focus Strength", D.focusStrength, 0.01, 1, 0.01);
    final NumberSetting targetTracking = num("target_tracking", "Target Tracking", D.targetTracking, 0, 1, 0.01);
    final NumberSetting focusTransition = num("focus_transition", "Focus Transition (ticks)", D.focusTransition, 0, 40, 0.5);
    final NumberSetting hitboxJitter = num("hitbox_jitter", "Hitbox Jitter", D.hitboxJitter, 0, 1, 0.05);

    Module build(Consumer<Boolean> onToggle) {
        List<Setting<?>> all = new ArrayList<>(List.<Setting<?>>of(
            key, rotation, targetMode, priority, fovEnabled, fov, range,
            players, invisiblePlayers, mobs, animals, nakedPlayers, npcs, villagers,
            attackMode, cpsMin, cpsMax, onlyCriticals, weaponOnly, throughWalls, botCheck,
            targetEsp, weaponCheck, disableOnDeath, stopWhileEating));
        all.addAll(List.<Setting<?>>of(
            rotationSpeed, rotationSmoothing, visualRotation, rotationCorrection, gcdFix,
            returnRotation, returnSpeed, focusStrength, targetTracking, focusTransition, hitboxJitter));
        return new Module("aura", "Aura",
            "Picks a target, aims with GrimAC Snap or Focus through the silent rotation, and attacks.",
            ModuleCategory.COMBAT, all, onToggle);
    }

    /** Copies the current GUI values into the rotation controller's settings (the controller clamps them again). */
    void applyTo(AuraRotationSettings s) {
        s.mode = ROT_FOCUS.equals(rotation.get()) ? AuraRotationSettings.Mode.GRIM_FOCUS : AuraRotationSettings.Mode.GRIM_SNAP;
        s.rotationSpeed = rotationSpeed.get().floatValue();
        s.rotationSmoothing = rotationSmoothing.get().floatValue();
        s.visualRotation = visualRotation.value();
        s.rotationCorrection = rotationCorrection.value();   // stored only; RotationResult.correctMovement is never acted on
        s.gcdFix = gcdFix.value();
        s.returnRotation = returnRotation.value();
        s.returnSpeed = returnSpeed.get().floatValue();
        s.focusStrength = focusStrength.get().floatValue();
        s.targetTracking = targetTracking.get().floatValue();
        s.focusTransition = focusTransition.get().floatValue();
        s.hitboxJitter = hitboxJitter.get().floatValue();
        s.fovEnabled = fovEnabled.value();
        s.fov = fov.get().floatValue();
    }

    boolean legacy() { return ATTACK_LEGACY.equals(attackMode.get()); }

    private static ModeSetting.Option opt(String id, String label) { return new ModeSetting.Option(id, label); }

    private static ModeSetting mode(String id, String label, String initial, ModeSetting.Option... options) {
        return new ModeSetting(id, label, new ArrayList<>(List.of(options)), initial);
    }

    private static BooleanSetting flag(String id, String label, boolean value) { return new BooleanSetting(id, label, value); }

    private static NumberSetting num(String id, String label, double def, double min, double max, double step) {
        return new NumberSetting(id, label, def, min, max, step);
    }
}
