package dev.blossom.movement;

import dev.blossom.client.gui.GuiLog;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Speed (Movement tab), Entity Speed for GrimAC. While the player's hitbox overlaps other entities, a small extra horizontal
 * velocity is added in the direction the movement keys ask for. The idea: vanilla pushes entities apart on overlap, so a
 * prediction anticheat has to tolerate some unexplained horizontal velocity there; the module spends that tolerance.
 *
 * <p>Two modes: {@code grim_v1} adds {@code perEntity * count} every overlapping tick; {@code grim_v2} ramps the boost in
 * over a few ticks and scales with sqrt(count) (see {@link EntitySpeedMath}). Runs at START_CLIENT_TICK, before the player's
 * own tick, so the extra velocity is part of the movement that tick sends.
 *
 * <p>UNVERIFIED against the 1.21.11 jar (written from memory, not compiled here): {@code GameOptions.forwardKey/backKey/
 * leftKey/rightKey}, {@code KeyBinding.isPressed()}, {@code World.getOtherEntities(Entity, Box, Predicate)},
 * {@code Entity.isPushable()}, {@code PlayerEntity.getAbilities().flying}, {@code Entity.hasVehicle()},
 * {@code LivingEntity.isGliding()}, {@code Entity.isTouchingWater()}, {@code Entity.isInLava()},
 * {@code LivingEntity.isClimbing()}, {@code Entity.setVelocity(double, double, double)}.
 * UNCALIBRATED: every default below. Nothing was measured against a real Grim build.
 */
public final class SpeedModule {
    public static final String MODE_V1 = "grim_v1";
    public static final String MODE_V2 = "grim_v2";
    private static final int MAX_SCANNED = 32;

    public final Module module;

    private final ModeSetting mode;
    private final NumberSetting boostPerEntity;
    private final NumberSetting maxEntities;
    private final NumberSetting maxSpeed;
    private final NumberSetting expand;
    private final NumberSetting rampTicks;
    private final BooleanSetting players;
    private final BooleanSetting mobs;
    private final BooleanSetting onlyGround;

    private int ramp;
    private boolean faultLogged;

    public SpeedModule() {
        mode = new ModeSetting("mode", "Mode", List.of(
            new ModeSetting.Option(MODE_V1, "Grim v1"),
            new ModeSetting.Option(MODE_V2, "Grim v2")), MODE_V1);
        boostPerEntity = new NumberSetting("boost_per_entity", "Boost Per Entity (blocks/tick)", 0.05, 0.0, 0.30, 0.005);
        maxEntities = new NumberSetting("max_entities", "Max Entities Counted", 4, 1, 8, 1);
        maxSpeed = new NumberSetting("max_speed", "Max Horizontal Speed (blocks/tick)", 0.45, 0.10, 1.50, 0.01);
        expand = new NumberSetting("hitbox_expand", "Hitbox Expand (blocks)", 0.0, -0.10, 0.50, 0.01);
        rampTicks = new NumberSetting("ramp_ticks", "Ramp Ticks (v2)", 3, 1, 10, 1);
        players = new BooleanSetting("players", "Players", true);
        mobs = new BooleanSetting("mobs", "Mobs", true);
        onlyGround = new BooleanSetting("only_ground", "Only On Ground", false);
        module = new Module("speed", "Speed",
            "Entity Speed for Grim: boosts your horizontal speed while your hitbox overlaps other entities. Grim v1 = flat boost per entity, Grim v2 = ramped, diminishing boost.",
            ModuleCategory.MOVEMENT,
            List.<Setting<?>>of(mode, boostPerEntity, maxEntities, maxSpeed, expand, rampTicks, players, mobs, onlyGround),
            on -> ramp = 0);
    }

    /** START_CLIENT_TICK listener. Does nothing while the module is off. */
    public void preTick(MinecraftClient client) {
        if (!module.enabled()) return;
        try {
            tick(client);
        } catch (RuntimeException e) {
            ramp = 0;
            if (!faultLogged) {
                faultLogged = true;
                GuiLog.warn("Speed tick failed (logged once; the module keeps running): " + e);
            }
        }
    }

    private void tick(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (p == null || client.world == null || client.currentScreen != null || !canBoost(p)) {
            ramp = 0;
            return;
        }
        int count = countOverlapping(client, p);
        ramp = EntitySpeedMath.nextRamp(ramp, count > 0, rampTicks.get().intValue());
        if (count <= 0) return;

        GameOptions o = client.options;
        EntitySpeedMath.Horizontal dir = EntitySpeedMath.inputDirection(p.getYaw(),
            o.forwardKey.isPressed(), o.backKey.isPressed(), o.leftKey.isPressed(), o.rightKey.isPressed());
        if (dir.isZero()) return;

        double per = boostPerEntity.value();
        int cap = maxEntities.get().intValue();
        double boost = MODE_V2.equals(mode.get())
            ? EntitySpeedMath.v2Boost(count, per, cap, ramp, rampTicks.get().intValue())
            : EntitySpeedMath.v1Boost(count, per, cap);

        Vec3d v = p.getVelocity();
        EntitySpeedMath.Horizontal nv = EntitySpeedMath.applyBoost(v.x, v.z, dir, boost, maxSpeed.value());
        p.setVelocity(nv.x(), v.y, nv.z());
    }

    private boolean canBoost(ClientPlayerEntity p) {
        if (p.isSpectator() || p.hasVehicle() || p.isGliding() || p.getAbilities().flying) return false;
        if (p.isTouchingWater() || p.isInLava() || p.isClimbing()) return false;
        return !onlyGround.value() || p.isOnGround();
    }

    private int countOverlapping(MinecraftClient client, ClientPlayerEntity p) {
        Box box = p.getBoundingBox().expand(expand.value());
        List<Entity> hits = client.world.getOtherEntities(p, box, this::counts);
        return Math.min(hits.size(), MAX_SCANNED);
    }

    private boolean counts(Entity e) {
        if (e.isRemoved() || !e.isAlive() || e.isSpectator() || !e.isPushable()) return false;
        if (e instanceof PlayerEntity) return players.value();
        if (e instanceof LivingEntity) return mobs.value();
        return false;
    }
}
