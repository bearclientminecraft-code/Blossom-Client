package dev.blossom.aura.nursultan;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursPlayer;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotPair;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.combat.math.AimMath;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The Minecraft-side implementation of {@link GameAccess}. Ports the world-facing helpers the Nursultan
 * rotation code uses:
 * <ul>
 *   <li>{@code su.m_super(uy, ORn, boolean, float, Function)} — surface aim-point sampler (full port,
 *       including the 10x5x5 face sampling grid, the squared-range filter, the raycast filter, the
 *       horizontal-distance ordering and the angle tie-break against the current rotation).</li>
 *   <li>{@code su.m_super(ORn, uy, double)} — nearest box point to the eye.</li>
 *   <li>{@code su.m_static(uy)} — cannot-attack state machine.</li>
 *   <li>{@code fW.m_super(uy, ORn, OOjq, d, boolean)} — ray-along-rotation reaches the target box.</li>
 *   <li>{@code fW.m_super(uy, OOCI)} — frustum/visibility gate (substituted: block raycast to the box center;
 *       the original used the render frustum via OUJ.m_super).</li>
 *   <li>{@code pg.m_while / pg.m_super} — Spooky's rotation-validity oracle and look-point.</li>
 *   <li>{@code pW.m_try} — shrunken entity box (insets 0.04/0.02 per the original).</li>
 * </ul>
 */
public final class NursGlue implements GameAccess {
    public static final NursGlue INSTANCE = new NursGlue();

    private NursGlue() {}

    // ---------------------------------------------------------------- snapshots

    public NursPlayer snapshotPlayer(MinecraftClient client, boolean spaceHeld) {
        ClientPlayerEntity p = client.player;
        if (p == null) return null;
        float speed = 0f;
        Vec3d vel = p.getVelocity();
        speed = (float) NursMath.clamp(Math.hypot(vel.x, vel.z) / 0.28, 0.0, 1.0);
        Vec3d eye = p.getEyePos();
        boolean usingItem = p.isUsingItem();
        return new NursPlayer(p.getYaw(), p.getPitch(), new NursVec3(eye.x, eye.y, eye.z),
            new NursVec3(vel.x, vel.y, vel.z), speed,
            ticksSinceAttack, spaceHeld,
            usingItem, p.isGliding(), p.isOnGround(), p.isSprinting(),
            p.isTouchingWater(), client.options.getMouseSensitivity().getValue(), (float) p.fallDistance);
    }

    /** Ticks since the last Aura-driven or manual attack (was: wf.m_class()). */
    public int ticksSinceAttack;

    public NursTarget snapshotTarget(LivingEntity e) {
        if (e == null) return null;
        Vec3d pos = e.getEntityPos();
        Vec3d lerped = e.getLerpedPos(1.0f);
        Box box = e.getBoundingBox();
        Vec3d vel = e.getVelocity();
        NursVec3 v = new NursVec3(vel.x, vel.y, vel.z);
        NursVec3 lp = new NursVec3(lerped.x, lerped.y, lerped.z);
        BoxD b = of(box);
        BoxD moved = new BoxD(b.minX() + lp.x() - pos.x, b.minY() + lp.y() - pos.y, b.minZ() + lp.z() - pos.z,
            b.maxX() + lp.x() - pos.x, b.maxY() + lp.y() - pos.y, b.maxZ() + lp.z() - pos.z);
        return new NursTarget(e.getId(), new NursVec3(pos.x, pos.y, pos.z), lp, v, b,
            shrunken(moved, e.getWidth(), e.getHeight()), e.getWidth(), e.getHeight(),
            e.hurtTime, e.isAlive() && !e.isRemoved(), e.isInvisible(),
            e.getHealth() + e.getAbsorptionAmount(), e.getArmor());
    }

    /** was: pW.m_try(OWw) — shrunken hitbox: insets min(0.04, 12% of xz size), min(0.02, 4% of y). */
    static BoxD shrunken(BoxD b, float width, float height) {
        double ix = Math.min(0.04, Math.max(0.0, b.sizeX() * 0.12));
        double iz = Math.min(0.04, Math.max(0.0, b.sizeZ() * 0.12));
        double iy = Math.min(0.02, Math.max(0.0, b.sizeY() * 0.04));
        if (b.sizeX() <= 2 * ix || b.sizeY() <= 2 * iy || b.sizeZ() <= 2 * iz) return b;
        return new BoxD(b.minX() + ix, b.minY() + iy, b.minZ() + iz, b.maxX() - ix, b.maxY() - iy, b.maxZ() - iz);
    }

    static BoxD of(Box box) {
        return new BoxD(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }

    // ---------------------------------------------------------------- GameAccess

    @Override
    public boolean rayReachesTarget(NursPlayer player, NursTarget target, RotPair rotation, double range, boolean checkVisibility) {
        // was: fW.m_super(uy, ORn, OOjq, d, bl): candidate = lookRot; ray eye → eye+dir*range must reach the
        // target box; when checkVisibility a block hit nearer than the entity blocks it. f_while[0]=false at the
        // pV call site means the block check is skipped there; here the caller decides.
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return false;
        NursVec3 eye = player.eyePos();
        NursVec3 dir = NursVec3.fromRotation(rotation.yaw(), rotation.pitch());
        NursVec3 end = eye.add(dir.scale(range));
        Optional<NursVec3> hit = target.box().raycast(eye, end);
        if (hit.isEmpty()) return false;
        if (!checkVisibility) return true;
        NursVec3 block = blockRaycast(eye, end);
        if (block == null) return true;
        return eye.distance(hit.get()) <= eye.distance(block);
    }

    @Override
    public NursVec3 surfaceAimPoint(NursPlayer player, NursTarget target, boolean checkVisibility, float range,
                                    double boxExpand, RotValue from) {
        // was: su.m_super(uy, ORn, bl, f, function): function = box.expand(0.01) (0.2 for funtimeSnap).
        BoxD box = target.box().expand(boxExpand);
        double rangeSq = (double) range * range;
        NursVec3 eye = player.eyePos();
        List<NursVec3> candidates = new ArrayList<>();
        int rows = 10, colsX = 5, colsZ = 5;   // was: n=10, n2=5, by=5
        double stepY = box.sizeY() / rows;
        double stepX = box.sizeX() / colsX;
        double stepZ = box.sizeZ() / colsZ;
        double minDistSq = Double.MAX_VALUE;
        NursVec3 best = null;
        for (int i = 0; i <= rows; i++) {
            double y = box.minY() + i * stepY;
            addIfInRange(candidates, new NursVec3(target.pos().x(), y, target.pos().z()), eye, rangeSq);
            for (int k = 0; k <= colsX; k++) {
                double x = box.minX() + k * stepX;
                addIfInRange(candidates, new NursVec3(x, y, box.maxZ()), eye, rangeSq);
                addIfInRange(candidates, new NursVec3(x, y, box.minZ()), eye, rangeSq);
            }
            for (int k = 0; k <= colsZ; k++) {
                double z = box.minZ() + k * stepZ;
                addIfInRange(candidates, new NursVec3(box.maxX(), y, z), eye, rangeSq);
                addIfInRange(candidates, new NursVec3(box.minX(), y, z), eye, rangeSq);
            }
        }
        // was: eye-above/inside-box special candidate at the nearest x/z of the eye
        double ddx = eye.x() - target.pos().x(), ddz = eye.z() - target.pos().z();
        if (ddx * ddx + ddz * ddz < 0.25) {
            addIfInRange(candidates, new NursVec3(
                NursMath.clamp(eye.x(), box.minX(), box.maxX()), box.minY(),
                NursMath.clamp(eye.z(), box.minZ(), box.maxZ())), eye, rangeSq);
        }
        NursVec3 center = box.center();
        double bestHoriz = Double.MAX_VALUE, bestAngle = Double.MAX_VALUE;
        for (NursVec3 c : candidates) {
            if (checkVisibility && !visiblePoint(client(), c, eye, center)) continue;
            double dx = c.x() - eye.x(), dz = c.z() - eye.z();
            double horiz = dx * dx + dz * dz;
            RotValue to = RotUtilStatic.lookRotation(c.subtract(eye));
            double angle = Math.hypot(
                NursMath.wrapDegrees(to.yaw - from.yaw), to.pitch - from.pitch);
            if (horiz < bestHoriz || (horiz == bestHoriz && angle < bestAngle)) {
                bestHoriz = horiz;
                bestAngle = angle;
                best = c;
            }
        }
        // fallback: target position (was: oRn.m_this(f_long[4]=1.0))
        return best != null ? best : target.lerpedPos();
    }

    private static void addIfInRange(List<NursVec3> list, NursVec3 p, NursVec3 eye, double rangeSq) {
        if (p.squaredDistance(eye) < rangeSq) list.add(p);
    }

    private boolean visiblePoint(MinecraftClient client, NursVec3 point, NursVec3 eye, NursVec3 fallback) {
        // was: OLm.m_super(new OOCr(eye, point, COLLIDER, NONE, player)).m_static() == MISS
        Vec3d hit = raycastBlocksMc(new Vec3d(eye.x(), eye.y(), eye.z()), new Vec3d(point.x(), point.y(), point.z()));
        return hit == null;
    }

    @Override
    public NursVec3 nearestBoxPoint(NursPlayer player, NursTarget target, double expand) {
        // was: su.m_super(ORn, uy, d): box shrink by d, then clamp the eye point into it
        BoxD box = target.box().shrink(expand);
        return box.clamp(player.eyePos());
    }

    @Override
    public boolean cannotAttackNow(NursPlayer player) {
        // was: su.m_static(uy) — ordered checks, all resolved from the decompiled body:
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity p = client.player;
        if (p == null || client.world == null || client.interactionManager == null) return true;
        if (client.currentScreen != null) return true;                       // screen open (fW gate + screens)
        if (p.hasVehicle()) return true;                                     // was: PC()/Up() riding checks
        if (player.usingItem()) return true;                                 // was: m_static(ONj.f_void)-family
        if (player.gliding()) return true;                                   // was: mt()
        if (player.inWater() && p.isSwimming()) return true;                 // was: ORx.SWIMMING
        if (p.isInsideWall()) return true;                                   // was: OJ() != Vec3d.ZERO inside-block
        return false;
    }

    @Override
    public boolean boxVisible(BoxD box) {
        // was: fW.m_super(uy, OOCI) — camera-frustum contains. SUBSTITUTION: block raycast from the camera to the
        // box center (the frustum object is not exposed on this Yarn build the same way; behavior differs only
        // for boxes behind the camera, which the 6-block draw range makes irrelevant).
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;
        Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
        NursVec3 center = box.center();
        Vec3d hit = raycastBlocksMc(cam, new Vec3d(center.x(), center.y(), center.z()));
        return hit == null || cam.distanceTo(hit) >= cam.distanceTo(new Vec3d(center.x(), center.y(), center.z()));
    }

    @Override
    public boolean rotationValid(NursPlayer player, NursTarget target, RotValue rotation, float range) {
        // was: pg.m_while(ORn, cg, f): ray from the eye along the rotation; the first entity intersected within
        // range must be the target, and no block may be closer (COLLIDER shape).
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return false;
        NursVec3 eye = player.eyePos();
        NursVec3 dir = NursVec3.fromRotation(rotation.yaw, rotation.pitch).normalize();
        NursVec3 end = eye.add(dir.scale(range));
        // entity scan over the ray segment box, was: OLm.m_while(player, box, predicate)
        double r2 = range * range;
        NursVec3 firstEntityHit = null;
        double best = Double.MAX_VALUE;
        Box seg = new Box(new Vec3d(eye.x(), eye.y(), eye.z()), new Vec3d(end.x(), end.y(), end.z()));
        for (Entity e : client.world.getOtherEntities(client.player, seg)) {
            if (!(e instanceof LivingEntity l) || !l.isAlive()) continue;
            BoxD eb = NursGlue.of(l.getBoundingBox().expand(Math.max(0.001, l.getWidth() * 0)));
            Optional<NursVec3> hit = eb.raycast(eye, end);
            if (hit.isEmpty()) continue;
            double d2 = eye.squaredDistance(hit.get());
            if (d2 > r2) continue;
            if (d2 < best) {
                best = d2;
                firstEntityHit = hit.get();
            }
        }
        boolean targetFirst = firstEntityHit != null
            && eye.distance(firstEntityHit) <= eye.distance(bestPoint(target));
        // block check, was: OOCr raycast with COLLIDER shape; BLOCK && dist <= d → blocked
        NursVec3 block = blockRaycast(eye, end);
        boolean blockFirst = block != null && eye.distance(block) <= (firstEntityHit == null ? Double.MAX_VALUE : eye.distance(firstEntityHit));
        return targetFirst && !blockFirst;
    }

    private NursVec3 bestPoint(NursTarget t) {
        NursVec3 c = t.box().center();
        return c;
    }

    @Override
    public NursVec3 rotationLookPoint(NursPlayer player, NursTarget target, RotValue rotation, float range) {
        // was: pg.m_super(ORn, cg, f) → pd via pa.m_while; the glue returns the nearest visible surface point.
        NursTarget t = target;
        return surfaceAimPoint(player, t, true, range, 0.01, rotation);
    }

    @Override
    public boolean boxFreeOfBlocks(BoxD box) {
        // was: OLm.a_(player, box) — no block collides with the box
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return true;
        return !client.world.getBlockCollisions(null, toMc(box)).iterator().hasNext();
    }

    private static Box toMc(BoxD b) {
        return new Box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    @Override
    public NursVec3 blockRaycast(NursVec3 from, NursVec3 to) {
        Vec3d hit = raycastBlocksMc(new Vec3d(from.x(), from.y(), from.z()), new Vec3d(to.x(), to.y(), to.z()));
        return hit == null ? null : new NursVec3(hit.x, hit.y, hit.z);
    }

    private Vec3d raycastBlocksMc(Vec3d from, Vec3d to) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return null;
        HitResult result = client.world.raycast(new RaycastContext(from, to,
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
        return result.getType() == HitResult.Type.MISS ? null : result.getPos();
    }

    @Override
    public float attackCooldownProgress() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity p = client.player;
        return p == null ? 1.0f : p.getAttackCooldownProgress(0);
    }

    @Override
    public NursTarget crosshairTarget(float reach) {
        MinecraftClient client = MinecraftClient.getInstance();
        Entity e = client.targetedEntity;
        if (e instanceof LivingEntity l && !(l instanceof ArmorStandEntity)) return snapshotTarget(l);
        return null;
    }

    private MinecraftClient client() {
        return MinecraftClient.getInstance();
    }

    /** Look-rotation helper for static contexts (mirrors NursCtx.lookRotation). */
    private static final class RotUtilStatic {
        static RotValue lookRotation(NursVec3 dir) {
            float yaw = NursMath.wrapDegrees((float) (NursMath.atan2Deg(dir.z(), dir.x()) - 90.0));
            float pitch = (float) -NursMath.atan2Deg(dir.y(), Math.hypot(dir.x(), dir.z()));
            return new RotValue(yaw, pitch);
        }
    }
}
