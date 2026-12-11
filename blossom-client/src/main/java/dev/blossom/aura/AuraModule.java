package dev.blossom.aura;

import dev.blossom.aura.nursultan.AuraSettings;
import dev.blossom.aura.nursultan.NursGlue;
import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursPlayer;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.NursCtx;
import dev.blossom.aura.nursultan.rotation.RotationModes;
import dev.blossom.aura.nursultan.rotation.RotationProvider;
import dev.blossom.client.gui.GuiLog;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.combat.CombatEntrypoint;
import dev.blossom.combat.rotation.RotationManager;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Aura (Combat tab) — full replacement by the Nursultan AttackAura port. One client tick, two halves:
 *
 * <ol>
 *   <li>{@link #preTick} (START_CLIENT_TICK): snapshot player/target, pick the target
 *       (targets/priorityBy/detectionRadius settings), compute the rotation via the selected
 *       {@link RotationModes} provider, quantize it onto the mouse grid when the result carries the GCD flag
 *       (normalizeInput, port of cg.m_static(true) + sV) and hand it to {@code RotationManager.planSilent}.</li>
 *   <li>The vanilla player tick sends the movement packet carrying the planned (silent) rotation.</li>
 *   <li>{@link #postTick} (END_CLIENT_TICK): attack when the planned rotation really went out and points into
 *       the target hitbox within attackRadius; sprint-reset and shield-break run here (aQ/autoBreakEnemyShield).</li>
 * </ol>
 *
 * <p>Not implemented (needs hooks this project does not have, marked inert in the GUI):
 * <ul>
 *   <li>movementCorrection (FREE/FOLLOW/FOCUSED) — needs a movement-input hook (Blossom has none, same as the
 *       previous Rotation Correction).</li>
 *   <li>increaseCritAccuracy — Nursultan holds outgoing packets for 80 ms (aH queue); Blossom has no outgoing
 *       packet hook.</li>
 *   <li>bypassThroughWalls (NONE/FUNTIME/REALLYWORLD) — packet-level wall-hit bypass modes; needs an outgoing
 *       packet hook. attackThroughWalls itself works (it only removes the client-side line-of-sight check).</li>
 * </ul>
 */
public final class AuraModule {
    private static final double HIT_MARGIN = 0.02;

    private final AuraConfig cfg = new AuraConfig();
    public final Module module = cfg.build(this::onToggle);
    private final NursGlue glue = NursGlue.INSTANCE;
    private final GameAccess game = glue;

    private LivingEntity lockedTarget;
    private RotValue lastRotation;
    private boolean faultLogged;
    private int axeRestoreSlot = -1;

    private void onToggle(boolean enabled) {
        resetState();
    }

    public void resetState() {
        lockedTarget = null;
        lastRotation = null;
        glue.ticksSinceAttack = 20;
        // was: the per-mode reset of the original (pj states); the only stateful mode here is Spooky
        RotationModes.resetSpooky();
    }

    // ---------------------------------------------------------------- first half (START_CLIENT_TICK)

    public void preTick(MinecraftClient client) {
        try {
            before(client);
        } catch (RuntimeException e) {
            resetState();
            if (!faultLogged) {
                faultLogged = true;
                GuiLog.warn("Aura tick failed (logged once, Aura state was reset): " + e);
            }
        }
    }

    private void before(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || !module.enabled()) {
            lastRotation = null;
            return;
        }
        if (CombatEntrypoint.combatBusy()) {
            lastRotation = null;
            return;
        }
        if (!player.isAlive()) {
            resetState();
            if (cfg.disableOnDeath.value()) module.setEnabled(false);
            return;
        }
        if (!playable(client)) {
            lastRotation = null;
            return;
        }

        boolean armed = (!cfg.key.bound() || RawInput.keyDown(cfg.key.key()))
            && !(cfg.stopWhileEating.value() && player.isUsingItem())
            && !(cfg.onlyWhileSpaceHolding.value() && !player.isJumping());
        AuraSettings s = cfg.snapshot();
        NursPlayer p = glue.snapshotPlayer(client, player.isJumping());
        if (p == null) return;
        glue.ticksSinceAttack++;

        NursTarget target = null;
        if (armed && dontAttackAllowed(client, player)) {
            target = selectTarget(client, player, s, p);
        }
        lockedTarget = (LivingEntity) (client.world != null && target != null
            ? client.world.getEntityById(target.id()) : null);

        if (target == null) {
            // was: pj.m_super(uy, f) with no target — glide back / keep current
            lastRotation = null;
            return;
        }

        NursCtx ctx = new NursCtx(p, game, s);
        RotationProvider mode = RotationModes.byId(s.aimType()).provider(ctx);
        mode.onTick(ctx, target, s.attackRadius());
        boolean attacking = attackReady(client, player, target, s);
        RotValue result = mode.compute(ctx, target, attacking, s.attackRadius(), lastRotation);
        if (result == null) {
            lastRotation = null;
            return;
        }
        // was: cg.m_protected()/m_super() with gcd flag → sV quantization onto the mouse grid
        if (result.gcd) {
            result = new RotValue(
                NursGlueMath.gcdQuantize(player.getYaw(), result.yaw, p.sensitivity()),
                NursGlueMath.gcdQuantize(player.getYaw(), result.pitch, p.sensitivity()),
                result.flagA, result.flagB, result.flagC, true);
        }
        lastRotation = result;
        boolean planned = applySilent(player, result);
        if (!planned) {
            lastRotation = null;
        }
        if (target != null) {
            LivingEntity t = (LivingEntity) client.world.getEntityById(target.id());
            if (t != null) Visuals.targetEsp().setCombatTarget(t);
        }
    }

    // ---------------------------------------------------------------- second half (END_CLIENT_TICK)

    public void postTick(MinecraftClient client) {
        try {
            after(client);
        } catch (RuntimeException e) {
            resetState();
            if (!faultLogged) {
                faultLogged = true;
                GuiLog.warn("Aura attack tick failed (logged once): " + e);
            }
        }
    }

    private void after(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        LivingEntity target = lockedTarget;
        lockedTarget = null;
        RotValue sent = lastRotation;
        lastRotation = null;
        if (player == null || client.world == null || !module.enabled() || target == null || sent == null) return;
        if (!player.isAlive() || !target.isAlive() || target.isRemoved()) return;
        if (!playable(client) || client.interactionManager == null) return;
        if (!RotationManager.INSTANCE.applied(player)) return;   // the planned rotation did not go out

        AuraSettings s = cfg.snapshot();
        // was: reach verify fW.m_super(uy, target, slot32 rotation, attackRadius, true) — ray must reach the target
        NursPlayer p = glue.snapshotPlayer(client, player.isJumping());
        NursTarget t = glue.snapshotTarget(target);
        if (p == null || t == null) return;
        NursCtx ctx = new NursCtx(p, game, s);
        if (!dev.blossom.aura.nursultan.rotation.RotUtil.rayReaches(ctx, t, sent, s.attackRadius(), true)) return;

        if (cfg.attackOnlyWithWeapon.value() && !isWeapon(player.getMainHandStack())) return;
        if (s.attackCritsOnly() && !critFalling(player)) return;
        if (client.interactionManager == null) return;

        // was: sprint reset (aQ != LEGIT): reset sprint state and send STOP_SPRINTING before the attack
        if (player.isSprinting() && !s.sprint().equals("legit")) {
            player.setSprinting(false);
        }
        // was: ah.m_super(target) — attack + swing; autoBreakEnemyShield handled around it
        shieldBreakIfNeeded(client, player, target, s);
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        glue.ticksSinceAttack = 0;
    }

    // ---------------------------------------------------------------- attack conditions

    // the target is unused here; it stays a NursTarget to match the call site (the snapshot, not the entity)
    private boolean attackReady(MinecraftClient client, ClientPlayerEntity player, NursTarget target, AuraSettings s) {
        if (game.cannotAttackNow(glue.snapshotPlayer(client, player.isJumping()))) return false;
        if (s.attackOnlyWithWeapon() && !isWeapon(player.getMainHandStack())) return false;
        if (s.attackCritsOnly() && !critFalling(player)) return false;
        return game.attackCooldownProgress() >= 1.0f;
    }

    private static boolean critFalling(ClientPlayerEntity p) {
        return p.fallDistance > 0 && !p.isOnGround() && !p.isClimbing() && !p.isTouchingWater()
            && !p.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS)
            && !p.hasVehicle() && !p.isSprinting();
    }

    private boolean dontAttackAllowed(MinecraftClient client, ClientPlayerEntity player) {
        String d = cfg.dontAttackIf.get();
        if ("openContainer".equals(d) && client.currentScreen != null) return false;
        if ("elytraFlying".equals(d) && player.isGliding()) return false;
        if ("usingFood".equals(d) && isFood(player)) return false;
        return true;
    }

    private static boolean isFood(ClientPlayerEntity p) {
        return p.isUsingItem() && net.minecraft.component.DataComponentTypes.FOOD != null
            && p.getActiveItem().contains(net.minecraft.component.DataComponentTypes.FOOD);
    }

    private static boolean isWeapon(net.minecraft.item.ItemStack stack) {
        return stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS)
            || stack.isIn(net.minecraft.registry.tag.ItemTags.AXES)
            || stack.isOf(net.minecraft.item.Items.MACE)
            || stack.isOf(net.minecraft.item.Items.TRIDENT);
    }

    // ---------------------------------------------------------------- target selection (pU port)

    private NursTarget selectTarget(MinecraftClient client, ClientPlayerEntity player, AuraSettings s, NursPlayer p) {
        double range = s.attackRadius() + s.detectionRadius();   // was: m_goto() = radius (+detection toggle)
        NursVec3 eye = p.eyePos();
        NursTarget best = null;
        double bestKey = Double.POSITIVE_INFINITY;
        double bestDist = Double.POSITIVE_INFINITY;
        var candidates = client.world.getEntitiesByClass(LivingEntity.class,
            player.getBoundingBox().expand(range + 0.5), e -> e != player && e.isAlive() && !(e instanceof net.minecraft.entity.decoration.ArmorStandEntity));
        for (LivingEntity e : candidates) {
            if (e.isSpectator()) continue;
            NursTarget t = glue.snapshotTarget(e);
            if (!kindAllowed(t, e, s)) continue;
            double dist = eye.distance(t.box().center());
            if (dist > range) continue;
            if (!s.attackThroughWalls() && !player.canSee(e)) continue;
            Vec3d ec = player.getEyePos();
            Vec3d tc = e.getBoundingBox().getCenter();
            double yawTo = Math.toDegrees(Math.atan2(tc.z - ec.z, tc.x - ec.x)) - 90.0;
            double angle = Math.abs(MathHelper.wrapDegrees((float)(yawTo - player.getYaw())));
            double key = priorityKey(s.priorityBy(), dist, t, angle);
            if (key < bestKey || (key == bestKey && dist < bestDist)) {
                best = t;
                bestKey = key;
                bestDist = dist;
            }
        }
        return best;
    }

    /**
     * was: pU target-category filter. The original categories were a multi-select; here they are one option, so each
     * option filters to its category (SUBSTITUTION documented in NURSULTAN_AURA.md, item 10). "invisibles" targets
     * invisible entities, "naked" targets unarmored players (the naked marker inherited from the previous Aura code).
     */
    private boolean kindAllowed(NursTarget t, LivingEntity e, AuraSettings s) {
        return switch (s.targets()) {
            case "players" -> e instanceof net.minecraft.entity.player.PlayerEntity;
            case "mobs" -> e instanceof net.minecraft.entity.mob.MobEntity;
            case "villagers" -> e instanceof net.minecraft.entity.passive.MerchantEntity;
            case "invisibles" -> t.invisible();
            case "naked" -> e instanceof net.minecraft.entity.player.PlayerEntity && t.armor() <= 0;
            default -> true;
        };
    }

    /** was: Rf priority. distance → distance, health → lowest health, fov → smallest angle, armor → lowest armor, all → SMART (distance+health mix). */
    private double priorityKey(String by, double dist, NursTarget t, double angleDeg) {
        return switch (by) {
            case "health" -> t.health();                       // was: Rf HEALTH — lowest health wins
            case "armor" -> t.armor();                         // was: Rf ARMOR — lowest armor wins
            case "fov" -> angleDeg;                            // was: Rf FOV — smallest angle wins
            case "all" -> dist + t.health() * 0.5;             // was: Rf SMART — mixed distance/health
            default -> dist;                                   // was: Rf DISTANCE
        };
    }

    // ---------------------------------------------------------------- shield break (su.m_super(uy, target) port)

    private void shieldBreakIfNeeded(MinecraftClient client, ClientPlayerEntity player, LivingEntity target, AuraSettings s) {
        if (!s.autoBreakEnemyShield()) return;
        if (!(target instanceof net.minecraft.entity.player.PlayerEntity p)) return;
        boolean blocking = p.isBlocking() || p.isUsingItem();
        if (!blocking) return;
        // was: swap to an axe (sW helpers), attack, swap back; here: swap the hotbar slot to an axe for this tick
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getStack(i).isIn(net.minecraft.registry.tag.ItemTags.AXES)) {
                slot = i;
                break;
            }
        }
        if (slot >= 0 && slot != player.getInventory().getSelectedSlot()) {
            axeRestoreSlot = player.getInventory().getSelectedSlot();
            player.getInventory().setSelectedSlot(slot);
        }
    }

    private static boolean playable(MinecraftClient client) {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator()
            && client.world != null && client.interactionManager != null && client.currentScreen == null
            && !client.isPaused() && client.isWindowFocused();
    }

    /** HUD hook: the FOV circle is drawn when the module is enabled and Show FOV is on. */
    public boolean fovCircleVisible() {
        return module.enabled() && cfg.showFov.value();
    }

    /** Enabled state of the module (for the Target ESP mode resolution). */
    public boolean enabled() {
        return module.enabled();
    }

    /** The Target ESP mode of the Aura (was: the aX setting — it drives the ESP while Aura is on). */
    public String targetEspMode() {
        return cfg.showTarget.get();
    }

    /** ARGB color for the FOV circle (was: az reading the renderColor setting). */
    public int renderColor() {
        return (0xFF000000 | cfg.renderColor.get().intValue());
    }

    private boolean applySilent(ClientPlayerEntity player, RotValue r) {
        if (!Float.isFinite(r.yaw) || !Float.isFinite(r.pitch)) return false;
        RotationManager.INSTANCE.planSilent(player, new dev.blossom.combat.math.AimMath.Rot(r.yaw, r.pitch));
        return true;
    }

    /** sV port used by the module (delegates to the ported gcdQuantize). */
    private static final class NursGlueMath {
        static float gcdQuantize(float refYaw, float value, double sensitivity) {
            return dev.blossom.aura.nursultan.core.NursMath.gcdQuantize(refYaw, value, sensitivity);
        }
    }
}
