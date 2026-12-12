package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/**
 * {@link GameAdapter} against the Minecraft 1.21.11 client (yarn). Client thread only.
 *
 * <p>UNVERIFIED against the 1.21.11 jar (written from memory, not compiled here). Check these names first if the build
 * fails: {@code EnderPearlEntity} in {@code net.minecraft.entity.projectile.thrown}, {@code ProjectileEntity.getOwner()},
 * {@code ClientWorld.getEntities()}, {@code ClientPlayerEntity.requestRespawn()}, {@code ClientPlayerInteractionManager
 * .interactItem(PlayerEntity, Hand)} returning {@code ActionResult} with {@code isAccepted()}, {@code Items.WIND_CHARGE},
 * {@code RaycastContext(Vec3d, Vec3d, ShapeType, FluidHandling, Entity)}. The inventory calls
 * ({@code getSelectedSlot}/{@code setSelectedSlot}/{@code getStack}) and {@code setYaw}/{@code setPitch} are the same ones
 * the combat package already uses. {@link #setRotation} also writes {@code Entity.lastYaw} / {@code lastPitch} (UNVERIFIED
 * names; if they differ in 1.21.11 yarn, rename them there; the fallback is {@code changeLookDirection(dx, dy)}).
 */
public final class MinecraftGameAdapter implements GameAdapter {
    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    private static ClientPlayerEntity player() { return mc().player; }

    @Override
    public boolean inGameplay() {
        MinecraftClient c = mc();
        return c.world != null && c.player != null && c.player.isAlive() && c.currentScreen == null && c.interactionManager != null;
    }

    @Override
    public boolean isDead() {
        ClientPlayerEntity p = player();
        return p != null && !p.isAlive();
    }

    @Override
    public void respawn() {
        ClientPlayerEntity p = player();
        if (p != null) p.requestRespawn();
    }

    @Override
    public int selectedSlot() { return player().getInventory().getSelectedSlot(); }

    @Override
    public void selectSlot(int slot) {
        if (slot >= 0 && slot <= 8) player().getInventory().setSelectedSlot(slot);
    }

    @Override
    public ItemKind hotbarItem(int slot) {
        ClientPlayerEntity p = player();
        if (p == null || slot < 0 || slot > 8) return ItemKind.EMPTY;
        ItemStack s = p.getInventory().getStack(slot);
        if (s.isEmpty()) return ItemKind.EMPTY;
        if (s.isOf(Items.ENDER_PEARL)) return ItemKind.ENDER_PEARL;
        if (s.isOf(Items.WIND_CHARGE)) return ItemKind.WIND_CHARGE;
        return ItemKind.OTHER;
    }

    /**
     * Calls the interaction manager directly instead of the vanilla use-key path, so the throw does not turn into a block or
     * entity interaction when the crosshair is on a chest or a villager. The interaction manager syncs the selected slot
     * to the server first and sends the current yaw/pitch with the use packet.
     */
    @Override
    public void useMainHand() {
        MinecraftClient c = mc();
        ClientPlayerEntity p = c.player;
        if (p == null || c.interactionManager == null) return;
        ActionResult r = c.interactionManager.interactItem(p, Hand.MAIN_HAND);
        if (r.isAccepted()) p.swingHand(Hand.MAIN_HAND);
    }

    @Override
    public Rotation rotation() {
        ClientPlayerEntity p = player();
        return new Rotation(p.getYaw(), p.getPitch());
    }

    @Override
    public void setRotation(Rotation r) {
        ClientPlayerEntity p = player();
        if (p == null || !Float.isFinite(r.yaw()) || !Float.isFinite(r.pitch())) return;
        float oldYaw = p.getYaw(), oldPitch = p.getPitch();
        float newYaw = oldYaw + RotationMath.wrap(r.yaw() - oldYaw);   // the short way round, never a full spin
        float newPitch = RotationMath.clampPitch(r.pitch());
        p.setYaw(newYaw);
        p.setPitch(newPitch);
        // Move the previous angles by the same amount, as Entity.changeLookDirection does for the mouse. The camera draws
        // lerp(prev, current, tickDelta), so without this it lags a tick behind every per-frame change and then catches up.
        p.lastYaw += newYaw - oldYaw;
        p.lastPitch += newPitch - oldPitch;
    }

    @Override
    public Vec3 eyePos() { return vec(player().getEyePos()); }

    @Override
    public Vec3 velocity() { return vec(player().getVelocity()); }

    @Override
    public boolean onGround() { return player().isOnGround(); }

    @Override
    public List<PearlState> ownPearls() {
        MinecraftClient c = mc();
        List<PearlState> out = new ArrayList<>();
        if (c.world == null || c.player == null) return out;
        for (Entity e : c.world.getEntities()) {
            if (e instanceof EnderPearlEntity pearl && !pearl.isRemoved() && pearl.getOwner() == c.player) {
                out.add(new PearlState(pearl.getId(), new Vec3(pearl.getX(), pearl.getY(), pearl.getZ()), vec(pearl.getVelocity())));
            }
        }
        return out;
    }

    @Override
    public boolean blockBetween(Vec3 a, Vec3 b) {
        MinecraftClient c = mc();
        if (c.world == null || c.player == null) return false;
        RaycastContext ctx = new RaycastContext(new Vec3d(a.x(), a.y(), a.z()), new Vec3d(b.x(), b.y(), b.z()),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, c.player);
        return c.world.raycast(ctx).getType() != HitResult.Type.MISS;
    }

    private static Vec3 vec(Vec3d v) { return new Vec3(v.x, v.y, v.z); }
}
