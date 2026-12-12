package dev.blossom.aura;

import dev.blossom.aura.nursultan.NBox;
import dev.blossom.aura.nursultan.NContext;
import dev.blossom.aura.nursultan.NRot;
import dev.blossom.aura.nursultan.NVec;
import dev.blossom.combat.math.AimMath;
import dev.blossom.combat.math.AimMath.V3;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.Random;

/**
 * {@link NContext} over the live game, built once per tick. UNVERIFIED yarn names for 1.21.11 (compile errors here are
 * name drift): {@code LivingEntity.isGliding} (called isFallFlying before 1.21.2), {@code Entity.getTargetingMargin},
 * {@code RaycastContext.ShapeType/FluidHandling}, {@code ClientWorld.raycast}, {@code Entity.age}.
 * ASSUMED mappings are listed on {@link NContext}.
 */
final class NMcContext implements NContext {
    private final ClientWorld world;
    private final ClientPlayerEntity player;
    private final LivingEntity target;
    private final NRot server;
    private final int sinceAttack;
    private final long globalTick;
    private final boolean throughWalls;
    private final Random random;

    NMcContext(ClientWorld world, ClientPlayerEntity player, LivingEntity target, NRot server, int sinceAttack, long globalTick,
               boolean throughWalls, Random random) {
        this.world = world;
        this.player = player;
        this.target = target;
        this.server = server;
        this.sinceAttack = sinceAttack;
        this.globalTick = globalTick;
        this.throughWalls = throughWalls;
        this.random = random;
    }

    @Override public NRot playerRotation() { return new NRot(player.getYaw(), player.getPitch()); }
    @Override public NRot serverRotation() { return server; }
    @Override public int ticksSinceAttack() { return sinceAttack; }
    @Override public long globalTick() { return globalTick; }
    @Override public int playerAge() { return player.age; }
    @Override public boolean fallFlying() { return player.isGliding(); }
    @Override public float attackCooldown(float adjustTicks) { return player.getAttackCooldownProgress(adjustTicks); }
    @Override public NVec eye() { return vec(player.getEyePos()); }
    @Override public NVec targetEye() { return vec(target.getEyePos()); }
    @Override public NVec targetPos() { return new NVec(target.getX(), target.getY(), target.getZ()); }

    @Override public NBox targetBox() {
        Box b = target.getBoundingBox();
        return new NBox(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    }

    @Override public boolean blockBetween(NVec from, NVec to) {
        RaycastContext rc = new RaycastContext(new Vec3d(from.x(), from.y(), from.z()), new Vec3d(to.x(), to.y(), to.z()),
            RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player);
        return world.raycast(rc).getType() != HitResult.Type.MISS;
    }

    @Override public boolean throughWalls() { return throughWalls; }

    /** fW.m_super: the ray from the eye along {@code rot} meets the target's box grown by its targeting margin. */
    @Override public boolean rayHitsTarget(NRot rot, double range) {
        Box b = target.getBoundingBox().expand(target.getTargetingMargin());
        Vec3d e = player.getEyePos();
        return AimMath.rayHitsBox(new V3(e.x, e.y, e.z), AimMath.lookVector(rot.yaw(), rot.pitch()),
            new V3(b.minX, b.minY, b.minZ), new V3(b.maxX, b.maxY, b.maxZ), range);
    }

    /**
     * fW.m_super(OOjo, OOjo, OWw) with the segment eye -> eye + look(rot) * length: true when the segment misses the target's
     * box grown by its targeting margin. False when the eye is already inside that box (the original returns false there).
     */
    boolean segmentMissesTarget(NRot rot, double length) {
        Box b = target.getBoundingBox().expand(target.getTargetingMargin());
        Vec3d e = player.getEyePos();
        if (b.contains(e)) return false;
        V3 d = AimMath.lookVector(rot.yaw(), rot.pitch());
        return b.raycast(e, new Vec3d(e.x + d.x() * length, e.y + d.y() * length, e.z + d.z() * length)).isEmpty();
    }

    @Override public double gaussian() { return random.nextGaussian(); }
    @Override public float randomFloat(float a, float b) { return a + random.nextFloat() * (b - a); }

    private static NVec vec(Vec3d v) { return new NVec(v.x, v.y, v.z); }
}
