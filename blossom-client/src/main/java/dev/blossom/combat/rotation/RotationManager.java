package dev.blossom.combat.rotation;

import dev.blossom.combat.math.AimMath.Rot;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * The one place that owns "silent" rotation (GrimAC Snap). Lifecycle of a plan, all inside one client tick:
 * <ol>
 *   <li>START_CLIENT_TICK: the combat controller calls {@link #planSilent}.</li>
 *   <li>The vanilla player tick runs {@code ClientPlayerEntity.sendMovementPackets}; the mixin calls {@link #takePlan},
 *       swaps the planned angles in for the duration of that method (so the outgoing movement packet carries them) and
 *       puts the real camera angles back when the method returns. The camera never moves.</li>
 *   <li>END_CLIENT_TICK: the controller checks {@link #applied} and only then attacks, so the server has the aimed
 *       rotation before the attack packet. The next tick the vanilla code sees that its last sent angles differ from the
 *       real ones and sends the real rotation again, so client and server are back in sync.</li>
 *   <li>{@link #clear} at the start of the next tick; a plan can never outlive its tick, so losing the target or
 *       disabling the module leaves nothing behind.</li>
 * </ol>
 * Snap Legit does not use this class: it changes the visible camera angles directly.
 *
 * <p>Third person: the camera and the first person view never move, but the player's own model should show the snap. When
 * the movement packet really carried a planned rotation, {@link #takePlan} also remembers it for rendering: the model keeps
 * it for {@link #HOLD_NANOS} and then blends back to the real angles over {@link #FADE_NANOS}. The render mixin reads
 * {@link #visualWeight} / {@link #visualYaw} / {@link #visualPitch} and applies them only outside first person. This is
 * display only and survives {@link #clear} (it expires by time). Client thread only.
 */
public final class RotationManager {
    public static final RotationManager INSTANCE = new RotationManager();

    private ClientPlayerEntity owner;
    private Rot plan;
    private boolean applied;
    private boolean hookFired;
    private boolean renderHookFired;

    public static final long HOLD_NANOS = 220_000_000L, FADE_NANOS = 200_000_000L;
    private float visualYaw, visualPitch;
    private long visualAt;
    private boolean visualSet;

    private RotationManager() {}

    public void planSilent(ClientPlayerEntity player, Rot rotation) {
        owner = player;
        plan = rotation;
        applied = false;
    }

    /** Called by the mixin at the start of sendMovementPackets. Returns the plan once, or null. */
    public Rot takePlan(ClientPlayerEntity player) {
        hookFired = true;
        if (plan == null || owner != player) return null;
        Rot taken = plan;
        plan = null;
        applied = true;
        visualYaw = taken.yaw();
        visualPitch = taken.pitch();
        visualAt = System.nanoTime();
        visualSet = true;
        return taken;
    }

    /** True when this tick's movement packet was sent with the planned angles. */
    public boolean applied(ClientPlayerEntity player) { return applied && owner == player; }

    public void clear() {
        owner = null;
        plan = null;
        applied = false;
    }

    /** 0..1: how much of the last silent rotation the player's model should still show (1 while held, then fades to 0). */
    public float visualWeight(long nowNanos) {
        if (!visualSet) return 0f;
        long age = nowNanos - visualAt;
        if (age < 0L) return 0f;
        if (age <= HOLD_NANOS) return 1f;
        long fade = age - HOLD_NANOS;
        if (fade >= FADE_NANOS) {
            visualSet = false;
            return 0f;
        }
        float k = 1f - (float) fade / FADE_NANOS;
        return k * k * (3f - 2f * k);
    }

    public float visualYaw() { return visualYaw; }

    public float visualPitch() { return visualPitch; }

    /** Drops the display rotation (world change, disconnect). */
    public void clearVisual() { visualSet = false; }

    /** Set by the render mixin when it ran for the local player; false after joining a world means it did not match this build. */
    public void markRenderHook() { renderHookFired = true; }

    public boolean renderHookFired() { return renderHookFired; }

    /** False means the mixin target did not match in this game build, so GrimAC Snap cannot work. */
    public boolean hookFired() { return hookFired; }
}
