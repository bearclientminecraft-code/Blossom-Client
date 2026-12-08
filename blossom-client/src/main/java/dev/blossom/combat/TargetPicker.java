package dev.blossom.combat;

import dev.blossom.combat.math.AimMath;
import dev.blossom.combat.math.AimMath.V3;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Finds the living entity (player or mob) a combat module should act on: inside Radius (distance from the eye to the
 * hitbox), in line of sight, and, when Fov is on, whose center projects inside the Fov circle (pixels of the scaled
 * GUI, around the screen center). With Fov on the entity closest to the circle center wins, otherwise the nearest one.
 * The projection uses the Video Settings FOV option, so sprint/effect FOV changes are not included.
 */
public final class TargetPicker {
    private TargetPicker() {}

    static V3 vec(Vec3d v) { return new V3(v.x, v.y, v.z); }

    static V3 min(Box b) { return new V3(b.minX, b.minY, b.minZ); }

    static V3 max(Box b) { return new V3(b.maxX, b.maxY, b.maxZ); }

    /**
     * Visual-only pick (Target Esp): horizontal distance to the hitbox within {@code horizontal}, feet height difference
     * below {@code vertical}, line of sight; nearest wins. Combat modules keep using {@link #pick}.
     */
    public static LivingEntity pickColumn(MinecraftClient client, ClientPlayerEntity player, double horizontal, double vertical) {
        if (client.world == null || horizontal <= 0 || vertical <= 0) return null;
        V3 eye = vec(player.getEyePos());
        LivingEntity best = null;
        double bestKey = Double.POSITIVE_INFINITY;
        for (LivingEntity e : client.world.getEntitiesByClass(LivingEntity.class,
            player.getBoundingBox().expand(horizontal + 0.5, vertical + 0.5, horizontal + 0.5),
            c -> c != player && c.isAlive() && !c.isRemoved() && !c.isSpectator() && !(c instanceof ArmorStandEntity))) {
            Box box = e.getBoundingBox();
            double dx = Math.max(0, Math.max(box.minX - eye.x(), eye.x() - box.maxX));
            double dz = Math.max(0, Math.max(box.minZ - eye.z(), eye.z() - box.maxZ));
            double dy = Math.abs(e.getY() - player.getY());
            double flat = Math.hypot(dx, dz);
            if (!(flat <= horizontal) || !(dy < vertical) || !player.canSee(e)) continue;
            double key = flat * flat + dy * dy;
            if (key < bestKey) {
                bestKey = key;
                best = e;
            }
        }
        return best;
    }

    public static LivingEntity pick(MinecraftClient client, ClientPlayerEntity player, double radius, boolean fovOn, double fovPx) {
        if (client.world == null || radius <= 0) return null;
        V3 eye = vec(player.getEyePos());
        float yaw = player.getYaw(), pitch = player.getPitch();
        double height = client.getWindow().getScaledHeight();
        double fovY = client.options.getFov().getValue();
        LivingEntity best = null;
        double bestKey = Double.POSITIVE_INFINITY;
        for (LivingEntity e : client.world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(radius + 0.5),
            c -> c != player && c.isAlive() && !c.isRemoved() && !c.isSpectator() && !(c instanceof ArmorStandEntity))) {
            Box box = e.getBoundingBox();
            V3 lo = min(box), hi = max(box);
            double distance = AimMath.distanceToBox(eye, lo, hi);
            if (!Double.isFinite(distance) || distance > radius || !player.canSee(e)) continue;
            double key = distance;
            if (fovOn) {
                V3 center = new V3((lo.x() + hi.x()) / 2, (lo.y() + hi.y()) / 2, (lo.z() + hi.z()) / 2);
                double offset = AimMath.screenOffsetPx(eye, yaw, pitch, center, height, fovY);
                if (!(offset <= fovPx)) continue;
                key = offset;
            }
            if (key < bestKey) {
                bestKey = key;
                best = e;
            }
        }
        return best;
    }
}
