package dev.blossom.visuals.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Map;

/**
 * Number of boss bars currently held by the vanilla BossBarHud. The map is private, so it is found by type
 * (Map with ClientBossBar values) instead of by a mapped field name; this works the same in dev and in production.
 */
final class HudBossBars {
    private static Field field;
    private static boolean searched;

    private HudBossBars() {}

    static int count(MinecraftClient mc) {
        try {
            if (mc.inGameHud == null) return 0;
            BossBarHud hud = mc.inGameHud.getBossBarHud();
            if (!searched) {
                searched = true;
                for (Field f : BossBarHud.class.getDeclaredFields()) {
                    Type g = f.getGenericType();
                    if (Map.class.isAssignableFrom(f.getType()) && g instanceof ParameterizedType pt
                        && pt.getActualTypeArguments().length == 2 && pt.getActualTypeArguments()[1] == ClientBossBar.class) {
                        f.setAccessible(true);
                        field = f;
                        break;
                    }
                }
            }
            if (field == null) return 0;
            return field.get(hud) instanceof Map<?, ?> m ? m.size() : 0;
        } catch (ReflectiveOperationException | RuntimeException e) {
            field = null;
            return 0;
        }
    }
}
