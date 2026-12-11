package dev.blossom.aura;

import dev.blossom.aura.nursultan.AuraSettings;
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
 * Settings of the Aura module — the 27 Nursultan AttackAura settings ported 1:1 (names and defaults from the
 * AttackAura constructor string/constant tables) plus the Blossom Activate Key and the two Blossom-side toggles
 * that have no Nursultan counterpart (Disable On Death / Stop While Eating). Option ids are the original enum
 * display strings ("players", "grimVulcan", "ring", ...) so the port stays recognizable.
 *
 * <p>LEGIT-only sliders (yawSpeed..pitchSpeedClamp) are always listed: the Blossom GUI has no conditional rows.
 */
final class AuraConfig {
    // ---- enum option ids (original Nursultan strings)
    static final String[] TARGETS = {"players", "mobs", "villagers", "invisibles", "naked"};
    static final String[] PRIORITY = {"distance", "health", "fov", "armor", "all"};
    static final String[] AIM = {"grimVulcan", "holyworld", "matrixVulcan", "legit", "spooky", "legitSnap", "funtimeSnap"};
    static final String[] MOVE = {"free", "follow", "focused"};
    static final String[] ESP = {"ring", "ghosts", "rhombus", "none"};
    static final String[] SPRINT = {"legit", "funtime", "fast"};
    static final String[] DONT = {"openContainer", "elytraFlying", "usingFood"};
    static final String[] BYPASS = {"none", "funtime", "reallyworld"};

    final KeySetting key = new KeySetting("activate_key", "Activate Key", KeySetting.NONE);
    final ModeSetting targets = mode("targets", "Targets", TARGETS[0], TARGETS);
    final ModeSetting priorityBy = mode("priorityBy", "Priority By", PRIORITY[4], PRIORITY);
    final ModeSetting aimType = mode("aimType", "Rotation", AIM[0], AIM);
    final ModeSetting movementCorrection = mode("movementCorrection", "Movement Correction (no input hook, inert)", MOVE[0], MOVE);
    final ModeSetting showTarget = mode("showTarget", "Target ESP", ESP[1], ESP);
    final ModeSetting sprint = mode("sprint", "Sprint", SPRINT[1], SPRINT);
    final ModeSetting dontAttackIf = mode("dontAttackIf", "Don't Attack If", DONT[0], DONT);
    final NumberSetting attackRadius = num("attackRadius", "Attack Radius", 3.0, 2.5, 6.0, 0.1);
    final NumberSetting detectionRadius = num("detectionRadius", "Detection Radius", 1.0, 0.0, 3.0, 0.1);
    final NumberSetting yawSpeed = num("yawSpeed", "Yaw Speed", 0.9, 0.1, 0.9, 0.05);
    final NumberSetting yawSpeedClamp = num("yawSpeedClamp", "Yaw Speed Clamp", 20.0, 10.0, 40.0, 5.0);
    final NumberSetting randomStrength = num("randomStrength", "Random Strength", 1.0, 0.0, 3.0, 0.1);
    final BooleanSetting rotatePitch = flag("rotatePitch", "Rotate Pitch", false);
    final NumberSetting pitchSpeed = num("pitchSpeed", "Pitch Speed", 0.05, 0.01, 0.2, 0.01);
    final NumberSetting pitchSpeedClamp = num("pitchSpeedClamp", "Pitch Speed Clamp", 2.0, 1.0, 10.0, 1.0);
    final BooleanSetting normalizeInput = flag("normalizeInput", "Normalize Input", true);
    final BooleanSetting snapOnHit = flag("snapOnHit", "Snap On Hit", false);
    final BooleanSetting showFov = flag("showFov", "Show FOV", true);
    final NumberSetting renderColor = num("renderColor", "Render Color", 0xFFFFFF, 0x000000, 0xFFFFFF, 1);
    final BooleanSetting attackOnlyWithWeapon = flag("attackOnlyWithWeapon", "Attack Only With Weapon", false);
    final BooleanSetting attackCritsOnly = flag("attackCritsOnly", "Attack Crits Only", true);
    final BooleanSetting onlyWhileSpaceHolding = flag("onlyWhileSpaceHolding", "Only While Space Holding", false);
    final BooleanSetting increaseCritAccuracy = flag("increaseCritAccuracy", "Increase Crit Accuracy (no packet hook, inert)", false);
    final BooleanSetting attackThroughWalls = flag("attackThroughWalls", "Attack Through Walls", false);
    final ModeSetting bypassThroughWalls = mode("bypassThroughWalls", "Bypass Through Walls (no packet hook, inert)", BYPASS[0], BYPASS);
    final BooleanSetting autoBreakEnemyShield = flag("autoBreakEnemyShield", "Auto Break Enemy Shield", true);

    // Blossom-side conveniences (no Nursultan counterpart)
    final BooleanSetting disableOnDeath = flag("disable_on_death", "Disable On Death", true);
    final BooleanSetting stopWhileEating = flag("stop_while_eating", "Stop While Eating", true);

    Module build(Consumer<Boolean> onToggle) {
        List<Setting<?>> all = List.<Setting<?>>of(
            key, targets, priorityBy, aimType, movementCorrection, showTarget, sprint, dontAttackIf,
            attackRadius, detectionRadius, yawSpeed, yawSpeedClamp, randomStrength, rotatePitch,
            pitchSpeed, pitchSpeedClamp, normalizeInput, snapOnHit, showFov, renderColor,
            attackOnlyWithWeapon, attackCritsOnly, onlyWhileSpaceHolding, increaseCritAccuracy,
            attackThroughWalls, bypassThroughWalls, autoBreakEnemyShield,
            disableOnDeath, stopWhileEating);
        return new Module("aura", "Aura",
            "Nursultan AttackAura port: 7 rotation modes, hitbox-surface aiming, FOV circle and Target ESP.",
            ModuleCategory.COMBAT, all, onToggle);
    }

    AuraSettings snapshot() {
        return new AuraSettings(
            true,
            targets.get(), priorityBy.get(), aimType.get(), movementCorrection.get(),
            showTarget.get(), sprint.get(), dontAttackIf.get(), bypassThroughWalls.get(),
            attackRadius.get().floatValue(), detectionRadius.get().floatValue(),
            yawSpeed.get().floatValue(), yawSpeedClamp.get().floatValue(), randomStrength.get().floatValue(),
            rotatePitch.value(), pitchSpeed.get().floatValue(), pitchSpeedClamp.get().floatValue(),
            normalizeInput.value(), snapOnHit.value(), showFov.value(),
            (0xFF000000 | renderColor.get().intValue()),
            attackOnlyWithWeapon.value(), attackCritsOnly.value(), onlyWhileSpaceHolding.value(),
            increaseCritAccuracy.value(), attackThroughWalls.value(), autoBreakEnemyShield.value());
    }

    private static ModeSetting mode(String id, String label, String initial, String[] options) {
        List<ModeSetting.Option> list = new ArrayList<>();
        for (String o : options) list.add(new ModeSetting.Option(o, o));
        return new ModeSetting(id, label, list, initial);
    }

    private static BooleanSetting flag(String id, String label, boolean v) {
        return new BooleanSetting(id, label, v);
    }

    private static NumberSetting num(String id, String label, double def, double min, double max, double step) {
        return new NumberSetting(id, label, def, min, max, step);
    }
}
