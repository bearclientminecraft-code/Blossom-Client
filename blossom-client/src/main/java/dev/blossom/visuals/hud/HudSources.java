package dev.blossom.visuals.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Built-in notification source: "X used Y" when another player finishes eating or drinking within 48 blocks.
 * HEURISTIC: a use counts as finished when the player stops using the item while at most 3 ticks were left on the last tick
 * we saw. Cancelled uses are ignored, but a lag spike can still produce a miss or a false positive.
 */
final class HudSources {
    private record Use(String item, ItemStack stack, int left) {}

    private static final Map<UUID, Use> USING = new HashMap<>();

    private HudSources() {}

    static void reset() { USING.clear(); }

    static void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) { USING.clear(); return; }
        Iterator<Map.Entry<UUID, Use>> it = USING.entrySet().iterator();
        while (it.hasNext()) { // drop players that left the world
            if (mc.world.getPlayerByUuid(it.next().getKey()) == null) it.remove();
        }
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || mc.player.squaredDistanceTo(p) > 48.0 * 48.0) continue;
            UUID id = p.getUuid();
            if (p.isUsingItem()) {
                ItemStack s = p.getActiveItem();
                UseAction a = s.getUseAction();
                if (a == UseAction.EAT || a == UseAction.DRINK) {
                    USING.put(id, new Use(s.getName().getString(), s.copy(), p.getItemUseTimeLeft()));
                }
            } else {
                Use u = USING.remove(id);
                if (u != null && u.left() <= 3) {
                    String who = p.getName().getString();
                    HudNotifications.push(who + HudText.tr(" использовал ", " used ") + u.item(), u.stack());
                }
            }
        }
    }
}
