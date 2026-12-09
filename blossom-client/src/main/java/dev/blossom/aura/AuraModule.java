package dev.blossom.aura;

import dev.blossom.aura.rotation.AuraRotationController;
import dev.blossom.aura.rotation.AuraRotationSettings;
import dev.blossom.aura.rotation.FovFilter;
import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;
import dev.blossom.aura.rotation.RotationResult;
import dev.blossom.client.gui.GuiLog;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.combat.CombatEntrypoint;
import dev.blossom.combat.math.AimMath;
import dev.blossom.combat.math.AimMath.V3;
import dev.blossom.combat.rotation.RotationManager;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;
import java.util.Random;

/**
 * Aura (Combat tab). One client tick, two halves, run by {@link AuraEntrypoint}:
 * <ol>
 *   <li>{@link #preTick} (START_CLIENT_TICK, after {@code CombatController.preTick}): picks the target, asks
 *       {@code AuraRotationController.aimRotation} for the aim rotation, then {@code tick(playerReal, toTarget, attackReady,
 *       sensitivity)} and hands the result to {@code AuraRotationBridge.applySilent}.</li>
 *   <li>The vanilla player tick sends the movement packet that carries the planned rotation.</li>
 *   <li>{@link #postTick} (END_CLIENT_TICK, before {@code CombatController.postTick}, which clears the rotation plan):
 *       attacks only if the planned rotation was really sent and the sent rotation points at the target's hitbox.</li>
 * </ol>
 *
 * <p>Conflict with Auto Mace / Auto Stun Slam: {@link RotationManager} holds one plan per tick and those modules also
 * attack. They have priority: when {@link CombatEntrypoint#combatBusy()} is true in this tick (a mace / stun plan, a
 * pending stun follow-up or weapon return, or Spear Swap owning the hotbar) Aura does nothing in that tick (no plan, no
 * attack) and resets its rotation state, so there is never a second {@code planSilent} or a second attack.
 *
 * <p>The controller is ticked every armed tick even without a target, because the rotation modes use those ticks to glide
 * back to the real rotation. The controller is reset on disable, on world change / respawn (the player or world instance
 * changed), on death, when the game is not playable (screen open, paused, unfocused) and after a tick fault.
 *
 * <p>Not implemented: Rotation Correction ({@code RotationResult.correctMovement}); the project has no movement-input hook.
 *
 * <p>UNVERIFIED yarn names for 1.21.11 (compile errors here are name drift, not logic): {@code Monster},
 * {@code MerchantEntity}, {@code AnimalEntity}, {@code ClientPlayNetworkHandler.getPlayerListEntry(UUID)},
 * {@code LivingEntity.getArmor/getAbsorptionAmount/getEquippedStack/getMainHandStack/getOffHandStack},
 * {@code ItemTags.SWORDS}, {@code Registries.ITEM.getId}, {@code PlayerEntity.isOnGround/isClimbing/isTouchingWater/
 * hasVehicle/isSprinting/hasStatusEffect}, {@code StatusEffects.BLINDNESS}, {@code ClientWorld.getEntityById/getPlayers},
 * {@code Entity.getUuid/getId/isInvisible}. Already used elsewhere in this project: {@code getAttackCooldownProgress},
 * {@code canSee}, {@code getEntitiesByClass}, {@code getEyePos}, {@code attackEntity}, {@code swingHand}, {@code ItemTags.AXES}.
 */
public final class AuraModule {
    /** The rotation starts this many ticks before the attack cooldown ends (RotationInput.attackReady: 2-3 ticks). */
    static final float LEAD_TICKS = 3f;
    /** Same lead for the 1.8 mode, as time until the next scheduled click (2 ticks). */
    static final long LEAD_NANOS = 100_000_000L;
    /** The sent rotation must hit the hitbox shrunk by this much on every side. */
    private static final double HIT_MARGIN = 0.02;

    private enum Kind { PLAYER, NPC, VILLAGER, ANIMAL, MOB, OTHER }

    private record Pending(ClientPlayerEntity player, LivingEntity target, RotationResult result, boolean planned) {}

    private final AuraConfig cfg = new AuraConfig();
    public final Module module = cfg.build(this::onToggle);

    private final AuraRotationSettings rotationSettings = new AuraRotationSettings();
    private final AuraRotationController controller = new AuraRotationController(rotationSettings);
    private final CpsClock cps = new CpsClock(new Random());
    private final RotationManager rotations = RotationManager.INSTANCE;

    private ClientPlayerEntity lastPlayer;
    private ClientWorld lastWorld;
    private int lockedId = -1;
    private Pending pending;
    private boolean faultLogged;
    private boolean silentWarned;
    private int silentSkips;

    /** Rotation planned but not applied by the movement-packet hook (0 on a healthy install). */
    public int silentSkips() { return silentSkips; }

    private void onToggle(boolean enabled) {
        resetState();   // on enable too: start from a clean state
    }

    private void resetState() {
        controller.reset();
        cps.reset();
        lockedId = -1;
        pending = null;
    }

    // ---------------------------------------------------------------- first half (START_CLIENT_TICK)

    public void preTick(MinecraftClient client) {
        try {
            before(client);
        } catch (RuntimeException e) {
            fault(e);
        }
    }

    private void before(MinecraftClient client) {
        pending = null;
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player != lastPlayer || world != lastWorld) {   // world change, respawn, disconnect
            resetState();
            lastPlayer = player;
            lastWorld = world;
        }
        if (player == null || world == null || !module.enabled()) return;
        if (!player.isAlive()) {
            resetState();
            if (cfg.disableOnDeath.value()) module.setEnabled(false);
            return;
        }
        if (!playable(client)) {
            resetState();
            return;
        }
        if (CombatEntrypoint.combatBusy()) {   // Auto Mace / Auto Stun Slam / Spear Swap own this tick
            controller.reset();
            return;
        }
        cfg.applyTo(rotationSettings);

        boolean armed = (!cfg.key.bound() || RawInput.keyDown(cfg.key.key()))
            && !(cfg.stopWhileEating.value() && eating(player));
        LivingEntity target = armed ? selectTarget(client, player) : null;

        Vec3d eye = player.getEyePos();
        Rotation toTarget = null;
        if (target != null) {
            Box b = target.getBoundingBox();
            toTarget = controller.aimRotation(target.getId(), eye.x, eye.y, eye.z, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
        }
        boolean ready = toTarget != null && attackSoon(player, System.nanoTime());
        Optional<RotationResult> result = controller.tick(AuraRotationBridge.real(player), toTarget, ready,
            AuraRotationBridge.sensitivity(client));

        boolean planned = result.isPresent() && AuraRotationBridge.applySilent(player, result.get());
        if (target != null) {
            if (!AuraConfig.ESP_NONE.equals(cfg.targetEsp.get())) Visuals.targetEsp().setCombatTarget(target);
            pending = new Pending(player, target, result.orElse(null), planned);
        }
    }

    // ---------------------------------------------------------------- second half (END_CLIENT_TICK)

    public void postTick(MinecraftClient client) {
        Pending p = pending;
        pending = null;
        if (p == null) return;
        try {
            attack(client, p);
        } catch (RuntimeException e) {
            fault(e);
        }
    }

    private void attack(MinecraftClient client, Pending p) {
        ClientPlayerEntity player = client.player;
        LivingEntity target = p.target();
        if (player != p.player() || !module.enabled() || !playable(client) || client.interactionManager == null) return;
        if (!target.isAlive() || target.isRemoved()) return;

        // A rotation that was meant to go out must really have gone out with this tick's movement packet.
        if (p.result() != null && !(p.planned() && rotations.applied(player))) {
            silentSkips++;
            if (!silentWarned) {
                silentWarned = true;
                GuiLog.warn("Aura: the movement packet was not sent with the planned rotation (mixin hook "
                    + (rotations.hookFired() ? "fired but the rotation was not applied" : "did NOT fire")
                    + "); attacks are skipped. See /blossomcombat hooks.");
            }
            return;
        }
        // Without an override the real rotation goes out; with one, the planned rotation. Either must point at the target.
        Rotation sent = p.result() != null ? p.result().rotation() : AuraRotationBridge.real(player);
        double range = cfg.range.get();
        Box box = target.getBoundingBox();
        V3 lo = new V3(box.minX + HIT_MARGIN, box.minY + HIT_MARGIN, box.minZ + HIT_MARGIN);
        V3 hi = new V3(box.maxX - HIT_MARGIN, box.maxY - HIT_MARGIN, box.maxZ - HIT_MARGIN);
        Vec3d e = player.getEyePos();
        if (!AimMath.rayHitsBox(new V3(e.x, e.y, e.z), AimMath.lookVector(sent.yaw(), sent.pitch()), lo, hi, range)) return;
        if (!cfg.throughWalls.value() && !player.canSee(target)) return;

        long now = System.nanoTime();
        if (!weaponOk(player)) return;
        if (cfg.onlyCriticals.value() && !critFalling(player)) return;
        boolean legacy = cfg.legacy();
        if (legacy ? !cps.due(now) : player.getAttackCooldownProgress(0) < 1f) return;

        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        if (legacy) cps.clicked(now, cfg.cpsMin.get(), cfg.cpsMax.get());
    }

    // ---------------------------------------------------------------- attack conditions

    /** attackReady for the rotation controller: the attack will be allowed within the next 2-3 ticks (reach already checked). */
    private boolean attackSoon(ClientPlayerEntity player, long now) {
        if (!weaponOk(player)) return false;
        if (cfg.onlyCriticals.value() && !critFalling(player)) return false;
        return cfg.legacy() ? cps.dueWithin(now, LEAD_NANOS) : player.getAttackCooldownProgress(LEAD_TICKS) >= 1f;
    }

    private boolean weaponOk(ClientPlayerEntity player) {
        return !cfg.weaponOnly.value() || isWeapon(player.getMainHandStack());
    }

    /** Vanilla crit conditions of the attacker (the cooldown is checked separately). */
    private static boolean critFalling(ClientPlayerEntity p) {
        return p.fallDistance > 0 && !p.isOnGround() && !p.isClimbing() && !p.isTouchingWater()
            && !p.hasStatusEffect(StatusEffects.BLINDNESS) && !p.hasVehicle() && !p.isSprinting();
    }

    private static boolean isWeapon(ItemStack s) {
        return s.isIn(ItemTags.SWORDS) || s.isIn(ItemTags.AXES) || s.isOf(Items.MACE) || s.isOf(Items.TRIDENT) || isSpear(s);
    }

    /** Spears are matched by item id ("..._spear") so this does not depend on a tag constant. */
    private static boolean isSpear(ItemStack s) {
        return Registries.ITEM.getId(s.getItem()).getPath().endsWith("_spear");
    }

    private static boolean eating(ClientPlayerEntity p) {
        return p.isUsingItem() && p.getActiveItem().contains(DataComponentTypes.FOOD);
    }

    private static boolean playable(MinecraftClient client) {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator()
            && client.world != null && client.interactionManager != null && client.currentScreen == null
            && !client.isPaused() && client.isWindowFocused();
    }

    // ---------------------------------------------------------------- targets

    private LivingEntity selectTarget(MinecraftClient client, ClientPlayerEntity player) {
        double range = cfg.range.get();
        Vec3d ev = player.getEyePos();
        V3 eye = new V3(ev.x, ev.y, ev.z);
        Rotation real = AuraRotationBridge.real(player);
        boolean focused = AuraConfig.TARGET_FOCUSED.equals(cfg.targetMode.get());

        if (focused && lockedId >= 0 && client.world.getEntityById(lockedId) instanceof LivingEntity locked
            && !Double.isNaN(check(client, player, locked, eye, real, range))) {
            return locked;
        }
        lockedId = -1;

        AuraPriority priority = AuraPriority.byId(cfg.priority.get());
        LivingEntity best = null;
        double bestKey = Double.POSITIVE_INFINITY, bestDistance = Double.POSITIVE_INFINITY;
        for (LivingEntity e : client.world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(range + 0.5), c -> c != player)) {
            double distance = check(client, player, e, eye, real, range);
            if (Double.isNaN(distance)) continue;
            Box b = e.getBoundingBox();
            Rotation toCenter = RotationMath.toTarget(eye.x(), eye.y(), eye.z(),
                (b.minX + b.maxX) / 2, (b.minY + b.maxY) / 2, (b.minZ + b.maxZ) / 2);
            double key = priority.key(distance, e.getHealth() + e.getAbsorptionAmount(), e.getArmor(),
                RotationMath.angleBetween(real, toCenter));
            if (key < bestKey || (key == bestKey && distance < bestDistance)) {
                best = e;
                bestKey = key;
                bestDistance = distance;
            }
        }
        if (focused && best != null) lockedId = best.getId();
        return best;
    }

    /** @return the distance from the eye to the hitbox if {@code e} is a valid target now, NaN otherwise */
    private double check(MinecraftClient client, ClientPlayerEntity player, LivingEntity e, V3 eye, Rotation real, double range) {
        if (e == player || !e.isAlive() || e.isRemoved() || e.isSpectator() || e instanceof ArmorStandEntity) return Double.NaN;
        if (!kindAllowed(client, e)) return Double.NaN;
        Box b = e.getBoundingBox();
        double distance = AimMath.distanceToBox(eye, new V3(b.minX, b.minY, b.minZ), new V3(b.maxX, b.maxY, b.maxZ));
        if (!(distance <= range)) return Double.NaN;
        if (!cfg.throughWalls.value() && !player.canSee(e)) return Double.NaN;
        if (cfg.fovEnabled.value()) {
            Rotation toCenter = RotationMath.toTarget(eye.x(), eye.y(), eye.z(),
                (b.minX + b.maxX) / 2, (b.minY + b.maxY) / 2, (b.minZ + b.maxZ) / 2);
            if (!FovFilter.allows(rotationSettings, real, toCenter)) return Double.NaN;
        }
        if (cfg.weaponCheck.value() && !(isWeapon(e.getMainHandStack()) || isWeapon(e.getOffHandStack()))) return Double.NaN;
        return distance;
    }

    private boolean kindAllowed(MinecraftClient client, LivingEntity e) {
        return switch (kind(client, e)) {
            case PLAYER -> {
                PlayerEntity p = (PlayerEntity) e;
                yield cfg.players.value()
                    && (!p.isInvisible() || cfg.invisiblePlayers.value())
                    && (cfg.nakedPlayers.value() || !naked(p))
                    && !(cfg.botCheck.value() && isBot(client, p));
            }
            case NPC -> cfg.npcs.value();
            case VILLAGER -> cfg.villagers.value();
            case ANIMAL -> cfg.animals.value();
            case MOB -> cfg.mobs.value();
            case OTHER -> false;
        };
    }

    /** Unclassified entity types (iron golems, fish, bosses that are not Monster, ...) are never targeted. */
    private static Kind kind(MinecraftClient client, LivingEntity e) {
        if (e instanceof PlayerEntity p) return isNpc(client, p) ? Kind.NPC : Kind.PLAYER;
        if (e instanceof MerchantEntity) return Kind.VILLAGER;
        if (e instanceof AnimalEntity) return Kind.ANIMAL;
        if (e instanceof Monster) return Kind.MOB;
        return Kind.OTHER;
    }

    /**
     * NPC heuristic (plugin NPCs are player entities): not in the tab list, or a version-2 UUID. The version-2 UUID is the
     * marker Citizens-style plugins are known to use; not verified here, check it on your server.
     */
    private static boolean isNpc(MinecraftClient client, PlayerEntity p) {
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        return handler == null || handler.getPlayerListEntry(p.getUuid()) == null || p.getUuid().version() == 2;
    }

    /** Bot Check heuristic on top of the NPC rule: not a valid Java username, or another player in the world has the same name. */
    private static boolean isBot(MinecraftClient client, PlayerEntity p) {
        String name = p.getName().getString();
        if (!AuraNames.looksLikePlayerName(name)) return true;
        int same = 0;
        for (PlayerEntity other : client.world.getPlayers()) if (name.equals(other.getName().getString())) same++;
        return same > 1;
    }

    private static boolean naked(PlayerEntity p) {
        return p.getEquippedStack(EquipmentSlot.HEAD).isEmpty() && p.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
            && p.getEquippedStack(EquipmentSlot.LEGS).isEmpty() && p.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }

    private void fault(RuntimeException e) {
        resetState();
        if (!faultLogged) {
            faultLogged = true;
            GuiLog.warn("Aura tick failed (logged once, Aura state was reset): " + e);
        }
    }
}
