package dev.blossom.aura;

import dev.blossom.aura.nursultan.FuntimeSnapMode;
import dev.blossom.aura.nursultan.NGcd;
import dev.blossom.aura.nursultan.NAim;
import dev.blossom.aura.nursultan.NMode;
import dev.blossom.aura.nursultan.NVec;
import dev.blossom.aura.nursultan.NRot;
import dev.blossom.aura.nursultan.NRotationType;
import dev.blossom.client.gui.GuiLog;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.combat.CombatEntrypoint;
import dev.blossom.combat.rotation.RotationManager;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;
import java.util.Random;

/**
 * Aura (Combat tab), Nursultan AttackAura port. One client tick, two halves, run by {@link AuraEntrypoint}:
 * <ol>
 *   <li>{@link #preTick} (START_CLIENT_TICK, after {@code CombatController.preTick}): picks the target, builds the
 *       {@link NMcContext}, asks the selected {@link NMode} for the rotation, resolves the GCD flag against the previous
 *       sent rotation and hands the result to {@link AuraRotationBridge#applySilent}.</li>
 *   <li>The vanilla player tick sends the movement packet that carries the planned rotation.</li>
 *   <li>{@link #postTick} (END_CLIENT_TICK, before {@code CombatController.postTick}): attacks only if the planned rotation
 *       was really sent and the sent rotation points at the target's hitbox.</li>
 * </ol>
 *
 * <p>Auto Mace / Auto Stun Slam / Spear Swap have priority ({@link CombatEntrypoint#combatBusy()}): Aura then does nothing.
 *
 * <p>The flow follows AttackAura.x()/m_try: rotation with the attack flag off, then the gates (dontAttackIf, aim ray,
 * 10-tick delay plus cooldown above 0.9, sprint skip, crit check), then the rotation again with the flag on, and the attack
 * only if the ray along that rotation hits the target. Deviations: the GCD snap uses the previous <i>sent</i> rotation as
 * reference; ElytraTarget / TickRateSync / PacketCriticals interplay is not present; Spooky never rotates.
 *
 * <p>UNVERIFIED yarn names for 1.21.11 (compile errors here are name drift, not logic): {@code MobEntity},
 * {@code VillagerEntity}, {@code Box.raycast}, {@code LivingEntity.getArmor/getAbsorptionAmount/getEquippedStack/getMainHandStack},
 * {@code ItemTags.SWORDS}, {@code Registries.ITEM.getId}, {@code PlayerEntity.isOnGround/isClimbing/isTouchingWater/
 * hasVehicle/isSprinting/hasStatusEffect}, {@code StatusEffects.BLINDNESS}, {@code ClientWorld.getEntityById},
 * {@code LivingEntity.isGliding}, {@code Entity.isInvisible}.
 */
public final class AuraModule {
    private static final int SINCE_ATTACK_CAP = 1000;
    /** AttackAura.f_while[35]: minimum ticks between attacks, set to 10 after every attack. */
    private static final int ATTACK_DELAY = 10;

    private record Pending(ClientPlayerEntity player, LivingEntity target, NRot sent, boolean planned, boolean attack) {}

    private final AuraConfig cfg = new AuraConfig();
    public final Module module = cfg.build(this::onToggle);

    private final RotationManager rotations = RotationManager.INSTANCE;
    private final Random random = new Random();

    private NRotationType modeType;
    private NMode mode;
    private NRot lastSent;
    private int sinceAttack = SINCE_ATTACK_CAP;
    private long globalTick;

    private ClientPlayerEntity lastPlayer;
    private ClientWorld lastWorld;
    private Pending pending;
    private boolean faultLogged;
    private boolean silentWarned;
    private boolean unavailableWarned;
    private int silentSkips;

    /** Rotation planned but not applied by the movement-packet hook (0 on a healthy install). */
    public int silentSkips() { return silentSkips; }

    private void onToggle(boolean enabled) {
        resetState();   // on enable too: start from a clean state
    }

    private void resetState() {
        if (mode != null) mode.reset();
        lastSent = null;
        sinceAttack = SINCE_ATTACK_CAP;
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
            module.setEnabled(false);
            return;
        }
        if (!playable(client)) {
            resetState();
            return;
        }
        if (CombatEntrypoint.combatBusy()) {   // Auto Mace / Auto Stun Slam / Spear Swap own this tick
            if (mode != null) mode.reset();
            lastSent = null;
            return;
        }
        globalTick++;
        if (sinceAttack < SINCE_ATTACK_CAP) sinceAttack++;

        NRotationType type = cfg.rotationType();
        if (mode == null || type != modeType) {
            modeType = type;
            mode = type.create(cfg);
            lastSent = null;
        }
        NRot realRot = AuraRotationBridge.real(player);
        NRot serverRot = lastSent != null ? lastSent : realRot;

        boolean armed = !cfg.key.bound() || RawInput.keyDown(cfg.key.key());
        LivingEntity target = armed ? selectTarget(client, player, mode, serverRot) : null;
        if (target == null) {
            if (mode != null) mode.reset();
            lastSent = null;
            return;
        }

        if (type == NRotationType.FUNTIME_SNAP && mode instanceof FuntimeSnapMode f && globalTick % 50 == 0) {
            f.requestPitchReset();   // AttackAura sets this flag every 50 global ticks while Funtime Snap is selected
        }
        if (!mode.available() && !unavailableWarned) {
            unavailableWarned = true;
            GuiLog.warn("Aura: rotation mode " + type.label + " is not ported; no rotation is applied.");
        }

        NRot real = realRot;
        NRot server = serverRot;
        float radius = cfg.attackRadius.get().floatValue();
        NMcContext ctx = new NMcContext(world, player, target, server, sinceAttack, globalTick,
            cfg.attackThroughWalls.value(), random);
        // AttackAura.x(): rotation with the attack flag off, then m_try(target): gates, rotation again with the flag on,
        // and the attack only if the ray along that rotation hits the target.
        NRot out = mode.rotate(ctx, false, radius);
        boolean attack = false;
        if (mode.available() && gatesPass(ctx, player, target, mode, radius)) {
            NRot out2 = mode.rotate(ctx, true, radius);
            if (out2 != null && out2.finite()) {
                NRot prev = lastSent != null ? lastSent : real;
                NRot r2 = NGcd.resolve(out2, prev.yaw(), prev.pitch(), AuraRotationBridge.sensitivity(client));
                if (ctx.rayHitsTarget(r2, (double) radius)) {
                    attack = true;
                    out = out2;
                }
            }
        }

        NRot resolved = null;
        boolean planned = false;
        if (out != null && out.finite() && mode.available()) {
            NRot prev = lastSent != null ? lastSent : real;
            resolved = NGcd.resolve(out, prev.yaw(), prev.pitch(), AuraRotationBridge.sensitivity(client));
            if (differs(resolved, real) || lastSent != null) {
                planned = AuraRotationBridge.applySilent(player, resolved);
            }
            lastSent = planned ? resolved : null;
        }
        if (!AuraConfig.ESP_NONE.equals(cfg.showTarget.get())) Visuals.targetEsp().setCombatTarget(target, cfg.showTarget.get());
        pending = new Pending(player, target, planned ? resolved : null, planned, attack);
    }

    private static boolean differs(NRot a, NRot b) {
        return Math.abs(MathHelper.wrapDegrees(a.yaw() - b.yaw())) > 1e-4f || Math.abs(a.pitch() - b.pitch()) > 1e-4f;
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
        if (p.sent() != null && !(p.planned() && rotations.applied(player))) {
            silentSkips++;
            if (!silentWarned) {
                silentWarned = true;
                GuiLog.warn("Aura: the movement packet was not sent with the planned rotation (mixin hook "
                    + (rotations.hookFired() ? "fired but the rotation was not applied" : "did NOT fire")
                    + "); attacks are skipped. See /blossomcombat hooks.");
            }
            return;
        }
        if (!p.attack()) return;   // the gates and the ray check already passed in preTick with the rotation that was sent
        if (cfg.sprint.get().equals("funtime") && player.isSprinting() && critMode(player) && canCrit(player)) {
            player.setSprinting(false);   // AttackAura.m_try: stop sprinting right before a crit attack (Funtime sprint)
            player.networkHandler.sendPacket(new ClientCommandC2SPacket(player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
        }
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        sinceAttack = 0;   // wf.m_static(): resets the "ticks since attack" counter right after the attack
    }

    // ---------------------------------------------------------------- attack gates (AttackAura.m_try)

    /** I(), m_while(ORn), m_static(ORn), a(), Z() in the original order; every one must pass. */
    private boolean gatesPass(NMcContext ctx, ClientPlayerEntity player, LivingEntity target, NMode aim, float radius) {
        if (blockedByDontAttack(player)) return false;                                                // I()
        NRot toAim = NAim.rotationTo(ctx.eye(), aim.aimPoint(ctx, radius));
        if (ctx.segmentMissesTarget(toAim, (double) radius)) return false;                            // m_while(target)
        if (sinceAttack < ATTACK_DELAY || !(player.getAttackCooldownProgress(0.5f) > 0.9f)) return false; // m_static(target)
        if (sprintSkip(player)) return false;                                                         // a()
        if (cfg.attackOnlyWithWeapon.value() && !isWeapon(player.getMainHandStack())) return false;   // i(): sword or axe in hand
        return critOk(player);                                                                        // Z()
    }

    /**
     * s(): attackCritsOnly while airborne. The original reads yY's boolean at f_double[126] (ASSUMED onGround); the
     * onlyWhileSpaceHolding branch of s() rejoins the same return, so that setting has no effect there.
     */
    private boolean critMode(ClientPlayerEntity player) { return cfg.attackCritsOnly.value() && !player.isOnGround(); }

    /** su.m_static(uy), approximated: nothing that disables crits is active. ASSUMED from the checks it makes (fluid, ladder, vehicle, blindness). */
    private static boolean canCrit(ClientPlayerEntity p) {
        return !p.isTouchingWater() && !p.isClimbing() && !p.hasVehicle() && !p.hasStatusEffect(StatusEffects.BLINDNESS);
    }

    /**
     * Z(): outside crit mode (or when crits are impossible) always true; in crit mode the player must be falling
     * (fallDistance > 0). The original's remaining branch (yY boolean f_try[366], then k()) is treated as false while airborne.
     */
    private boolean critOk(ClientPlayerEntity p) {
        if (!critMode(p) || !canCrit(p)) return true;
        return p.fallDistance > 0.0f;
    }

    /**
     * a(): with sprint FAST the original drops sprint one tick before the attack becomes ready in crit mode and skips that tick.
     * FUNTIME never skips (it stops sprint at attack time instead). LEGIT's branch was not decoded.
     */
    private boolean sprintSkip(ClientPlayerEntity player) {
        if (!cfg.sprint.get().equals("fast")) return false;
        if (!critMode(player) || !canCrit(player) || !player.isSprinting()) return false;
        if (sinceAttack >= ATTACK_DELAY - 1 && player.getAttackCooldownProgress(1.5f) > 0.9f) {
            player.setSprinting(false);
            return true;
        }
        return false;
    }

    /** dontAttackIf: CONTAINER_OPEN is covered by playable() (any open screen stops Aura); ELYTRA_FLYING and EATING here. */
    private boolean blockedByDontAttack(ClientPlayerEntity player) {
        return (cfg.dontElytra.value() && player.isGliding()) || (cfg.dontEating.value() && eating(player));
    }

    /** i(): the original accepts exactly two item classes (Ooz, OeH), read as sword and axe. */
    private static boolean isWeapon(ItemStack s) {
        return s.isIn(ItemTags.SWORDS) || s.isIn(ItemTags.AXES);
    }

    private static boolean eating(ClientPlayerEntity p) {
        return p.isUsingItem() && p.getActiveItem().contains(DataComponentTypes.FOOD);
    }

    private static boolean playable(MinecraftClient client) {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator()
            && client.world != null && client.interactionManager != null && client.currentScreen == null
            && !client.isPaused() && client.isWindowFocused();
    }

    // ---------------------------------------------------------------- targets (pU selector + pP filter)

    /**
     * pU.m_while: candidates are the living entities in the player's box grown by attackRadius + 2, filtered by
     * {@link #accepts}; the winner is the minimum of (aim point out of reach, not a player, priority key), ties going to the
     * first candidate in world order (Stream.min).
     */
    private LivingEntity selectTarget(MinecraftClient client, ClientPlayerEntity player, NMode aim, NRot server) {
        float radius = cfg.attackRadius.get().floatValue();
        Box area = player.getBoundingBox().expand((double) (radius + 2.0f));
        LivingEntity best = null;
        int bestReach = 0, bestKind = 0;
        double bestKey = 0.0;
        for (LivingEntity e : client.world.getEntitiesByClass(LivingEntity.class, area, c -> c != player)) {
            NMcContext ctx = new NMcContext(client.world, player, e, server, sinceAttack, globalTick,
                cfg.attackThroughWalls.value(), random);
            if (!accepts(client, player, e, ctx, aim, radius)) continue;
            int reach = nearestPointDistance(ctx, player) <= (double) radius ? 0 : 1;
            int kindRank = e instanceof PlayerEntity ? 0 : 1;
            double key = priorityKey(player, e, server);
            if (Double.isNaN(key)) key = Double.POSITIVE_INFINITY;
            if (best == null || reach < bestReach
                || (reach == bestReach && (kindRank < bestKind || (kindRank == bestKind && key < bestKey)))) {
                best = e;
                bestReach = reach;
                bestKind = kindRank;
                bestKey = key;
            }
        }
        return best;
    }

    /** Rf: DISTANCE, HEALTH, FOV, ARMOR, SMART. SMART's constant hand-item term is the same for every target and is dropped. */
    private double priorityKey(ClientPlayerEntity player, LivingEntity e, NRot server) {
        return switch (cfg.priority.get()) {
            case AuraConfig.PRIO_HEALTH -> e.getHealth();
            case AuraConfig.PRIO_ARMOR -> -e.getArmor();   // original: -(sum of the armor points of the worn pieces)
            case AuraConfig.PRIO_FOV -> {
                NRot t = NAim.rotationTo(new NVec(player.getEyePos().x, player.getEyePos().y, player.getEyePos().z),
                    new NVec(e.getX(), e.getY(), e.getZ())).delta(server);
                yield (double) (t.yaw() * t.yaw() + t.pitch() * t.pitch());
            }
            case AuraConfig.PRIO_SMART -> (double) (player.distanceTo(e) / 3.0f + e.getHealth() / 20.0f);
            default -> Math.sqrt(Math.pow(player.getX() - e.getX(), 2) + Math.pow(player.getY() - e.getY(), 2) + Math.pow(player.getZ() - e.getZ(), 2));
        };
    }

    private static double nearestPointDistance(NMcContext ctx, ClientPlayerEntity player) {
        NVec p = NAim.nearest(ctx, 0.01);
        Vec3d eye = player.getEyePos();
        return Math.sqrt(new NVec(eye.x, eye.y, eye.z).distSq(p));
    }

    /** pP.m_super: the original target filter, rule for rule. */
    private boolean accepts(MinecraftClient client, ClientPlayerEntity player, LivingEntity e, NMcContext ctx, NMode aim, float radius) {
        if (e == player || !e.isAlive() || e.isRemoved() || e == player.getVehicle() || e instanceof ArmorStandEntity) return false;
        NVec point = aim.aimPoint(ctx, radius);
        Vec3d eye = player.getEyePos();
        if (Math.sqrt(new NVec(eye.x, eye.y, eye.z).distSq(point)) > (double) radius) return false;
        if (!cfg.attackThroughWalls.value() && blocked(client, player, eye, point, e)) return false;
        if (!cfg.villagers.value() && e instanceof VillagerEntity) return false;
        if (!cfg.mobs.value() && e instanceof MobEntity && !(e instanceof VillagerEntity)) return false;
        boolean isPlayer = e instanceof PlayerEntity;
        if (!cfg.players.value() && isPlayer) return false;
        if (isPlayer && !cfg.naked.value() && naked(e)) return false;
        if (isPlayer && !cfg.invisible.value() && e.isInvisible() && naked(e)) return false;
        return true;
    }

    /**
     * pU.m_super(OOjo, OWw): a block lies on the ray from the eye to the aim point and the target is not hit before it.
     * No block on the ray means not blocked; a block with no target hit on the segment counts as blocked.
     */
    private static boolean blocked(MinecraftClient client, ClientPlayerEntity player, Vec3d eye, NVec point, LivingEntity e) {
        Vec3d to = new Vec3d(point.x(), point.y(), point.z());
        HitResult hit = client.world.raycast(new RaycastContext(eye, to, RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) return false;
        Optional<Vec3d> entityHit = e.getBoundingBox().expand(e.getTargetingMargin()).raycast(eye, to);
        if (entityHit.isEmpty()) return true;
        return !(entityHit.get().squaredDistanceTo(eye) < hit.getPos().squaredDistanceTo(eye));
    }

    /** su.m_while(entity): every armor slot is empty. */
    private static boolean naked(LivingEntity e) {
        return e.getEquippedStack(EquipmentSlot.HEAD).isEmpty() && e.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
            && e.getEquippedStack(EquipmentSlot.LEGS).isEmpty() && e.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }

    private void fault(RuntimeException e) {
        resetState();
        if (!faultLogged) {
            faultLogged = true;
            GuiLog.warn("Aura tick failed (logged once, Aura state was reset): " + e);
        }
    }
}
