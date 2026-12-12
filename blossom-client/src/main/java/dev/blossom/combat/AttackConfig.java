package dev.blossom.combat;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

import static dev.blossom.combat.CombatSettings.*;

/** Settings and per-module state of Auto Mace and Auto Stun Slam (Stun adds three settings and its own Mace Slot). */
final class AttackConfig {
    enum Rotation { GRIM_SNAP, SNAP_LEGIT, BASIC }

    final KeySetting key;
    final ModeSetting rotation = mode("rotation", "Rotation", "grim_snap",
        opt("grim_snap", "GrimAC Snap"), opt("snap_legit", "Snap Legit"), opt("basic", "Basic"));
    final ModeSetting mode = mode("mode", "Mode", "hold", opt("hold", "Hold key"), opt("auto", "Always"));
    final NumberSetting attackDelay = number("attack_delay", "Attack Delay (ms)", 50, 0, 150);
    final NumberSetting humanize = CombatSettings.humanize();
    final NumberSetting maceSlot = slot("mace_slot", "Mace Slot", 2);
    final BooleanSetting restore = flag("return", "Return", true);
    final NumberSetting returnDelay = number("return_delay", "Return Delay (ms)", 0, 0, 150);
    final NumberSetting radius = new NumberSetting("radius", "Radius", 3, 0, 10, 0.1);
    final BooleanSetting fov = flag("fov", "Fov", false);
    final NumberSetting fovRange = number("fov_range", "Fov Range", 60, 0, 240);
    final ModeSetting fovColor = mode("fov_color", "Fov Color", "white", opt("white", "White"), opt("theme", "Theme"));
    final BooleanSetting ignoreEating = flag("ignore_eating", "Ignore While Eating", true);
    final NumberSetting minFall = number("min_fall", "Min Fall Distance", 2, 0, 50);
    final NumberSetting chance = number("hit_chance", "Hit Chance (%)", 100, 0, 100);

    // Auto Stun Slam only (null in Auto Mace)
    final NumberSetting stunSlot;
    final BooleanSetting requestShield;
    final ModeSetting stunTiming;

    final Module module;

    /** Earliest time (System.nanoTime) of the next attack. */
    long readyAt;
    /** Target this module would act on, refreshed every tick by the controller (also handed to Target Esp as a hint). */
    LivingEntity candidate;

    AttackConfig(String id, String name, String description, String defaultKey, boolean stun) {
        key = CombatSettings.key(defaultKey);
        List<Setting<?>> settings = new ArrayList<>();
        settings.add(key);
        settings.add(rotation);
        settings.add(mode);
        settings.add(attackDelay);
        settings.add(humanize);
        settings.add(maceSlot);
        if (stun) {
            stunSlot = slot("stun_slot", "Stun Slot", 1);
            requestShield = flag("request_shield", "Request Shield", true);
            stunTiming = mode("stun_timing", "Stun Slam Mode", "double_tick",
                opt("double_tick", "Double Tick"), opt("single_tick", "Single Tick"));
            settings.add(stunSlot);
        } else {
            stunSlot = null;
            requestShield = null;
            stunTiming = null;
        }
        settings.addAll(List.of(restore, returnDelay, radius, fov, fovRange, fovColor, ignoreEating, minFall, chance));
        if (stun) settings.addAll(List.of(requestShield, stunTiming));
        module = new Module(id, name, description, ModuleCategory.COMBAT, settings, null);
    }

    Rotation rotationMode() {
        return switch (rotation.get()) {
            case "snap_legit" -> Rotation.SNAP_LEGIT;
            case "basic" -> Rotation.BASIC;
            default -> Rotation.GRIM_SNAP;
        };
    }

    boolean isStun() { return stunSlot != null; }

    /** Module on and (Always, or Hold key with the key down) and not eating. This only allows a click to be converted; it never attacks by itself. */
    boolean armed(ClientPlayerEntity player) {
        return module.enabled() && ("auto".equals(mode.get()) || pressed(key))
            && (!ignoreEating.get() || !player.isUsingItem() || !player.getActiveItem().contains(DataComponentTypes.FOOD));
    }

    boolean ready(ClientPlayerEntity player, long now) {
        return now >= readyAt && player.fallDistance >= minFall.get();
    }

    /** When the weapon swap-back is due: Return Delay with Humanize Delay applied (== now means restore immediately). */
    long returnAt(long now) { return afterHumanized(now, returnDelay, humanize); }

    /** Starts the Attack Delay and rolls Hit Chance; false means skip this attempt. */
    boolean roll(long now, java.util.random.RandomGenerator random) {
        readyAt = afterHumanized(now, attackDelay, humanize);
        return random.nextInt(100) < chance.get();
    }
}
