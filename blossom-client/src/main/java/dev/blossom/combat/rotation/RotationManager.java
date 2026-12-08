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
 * Snap Legit does not use this class: it changes the visible camera angles directly. Client thread only.
 */
public final class RotationManager {
    public static final RotationManager INSTANCE = new RotationManager();

    private ClientPlayerEntity owner;
    private Rot plan;
    private boolean applied;
    private boolean hookFired;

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
        return taken;
    }

    /** True when this tick's movement packet was sent with the planned angles. */
    public boolean applied(ClientPlayerEntity player) { return applied && owner == player; }

    public void clear() {
        owner = null;
        plan = null;
        applied = false;
    }

    /** False means the mixin target did not match in this game build, so GrimAC Snap cannot work. */
    public boolean hookFired() { return hookFired; }
}
