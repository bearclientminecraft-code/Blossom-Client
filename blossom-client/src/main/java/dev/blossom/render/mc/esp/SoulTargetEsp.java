package dev.blossom.render.mc.esp;

import dev.blossom.combat.math.RangeMath;
import dev.blossom.render.core.Color;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.render.mc.WorldRenderer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;

import java.util.function.IntSupplier;

/**
 * Target ESP "Soul" (3 orbiting plasma crescents) for Minecraft 1.21.11 Fabric + blossom-render.
 */
public final class SoulTargetEsp {

    // ---------- настройки модуля ----------
    public float speed = 4.2f;          // скорость вращения и вертикальной волны
    public float radius = 0.62f;        // радиус орбиты от центра цели (блоки)
    public float arcDegrees = 132f;     // длина дуги одной души
    public float thickness = 0.34f;     // толщина души в широкой части (блоки)
    public float wave = 0.28f;          // амплитуда вертикального колебания (блоки)
    public float upperY = 1.48f;        // базовая высота верхней души
    public float lowerY = 0.52f;        // базовая высота нижней души
    public float plasmaOpacity = 0.78f; // общая полупрозрачность плазмы (0..1)
    public float glowStrength = 1.0f;   // сила мягкого свечения по всей длине души
    public boolean themeBase = false;   // true: души постоянно цвета темы; false: белые (цвет темы только при Tint On Hit)
    public boolean tintOnHit = true;    // красить ли всю душу при ударе в цвет темы
    public float tintOpacity = 0.85f;   // прозрачность/сила Tint всей души при ударе (0..1)
    public float range = 6.5f;          // максимальная дистанция отрисовки по горизонтали
    public float verticalFull = 15f;    // разница по Y, до которой эффект виден полностью
    public float verticalGone = 16f;    // с этой разницы по Y эффект не виден
    public float fadeZone = 1.5f;       // плавное затухание у границы range
    public int sparks = 7;              // мелкие плазменные частицы вокруг душ (0 = выкл)
    public float sparkSize = 0.75f;     // размер частиц
    public float holdSeconds = 4.0f;    // удержание цели после удара для autoTarget()

    /** Цвет выбранной темы клиента (ARGB). */
    public IntSupplier themeColor = () -> 0xFFFF3B5C;

    // ---------- внутренние константы и буферы ----------
    private static final int SOULS = 3;
    private static final int SEGMENTS = 128;
    private static final int PROFILE_STEPS = 19;
    private static final int WHITE = 0xFFFFFFFF;
    private static final double TWO_PI = Math.PI * 2.0;
    private static final double ANG_PER_SPEED = Math.toRadians(50.0 * 1000.0 / 700.0);
    private static final double VERT_PER_SPEED = 1000.0 / 950.0;

    private static final float[] U = new float[PROFILE_STEPS];
    private static final float[] OUTER_GLOW_ALPHA = new float[PROFILE_STEPS];
    private static final float[] PLASMA_MID_ALPHA = new float[PROFILE_STEPS];
    private static final float[] CORE_ALPHA = new float[PROFILE_STEPS];

    static {
        for (int j = 0; j < PROFILE_STEPS; j++) {
            float u = -1f + j * (2f / (PROFILE_STEPS - 1));
            U[j] = u;
            // Широкий мягкий ореол по всей длине и ширине души
            OUTER_GLOW_ALPHA[j] = 0.24f * (float) Math.exp(-2.1 * u * u);
            // Средний полупрозрачный слой плазмы
            PLASMA_MID_ALPHA[j] = 0.44f * (float) Math.exp(-3.6 * u * u);
            // Внутреннее мягкое ядро без жёстких границ
            CORE_ALPHA[j] = 0.76f * (float) Math.exp(-6.2 * u * u);
        }
    }

    private final double[] quad = new double[12];
    private final double[] pts = new double[(SEGMENTS + 1) * PROFILE_STEPS * 3];
    private final double[] path = new double[(SEGMENTS + 1) * 3];
    private final double[] wdir = new double[(SEGMENTS + 1) * 3];
    private final float[] alongAlpha = new float[SEGMENTS + 1];
    private final double[] discBasis = new double[9];

    private double clock;
    private double spin;
    private double vphase;
    private float presence;

    private Entity current;
    private double lx, ly, lz;
    private float lw = 0.6f, lh = 1.8f;
    private long lastNanos;
    private int lastHurtTime;
    private long tintStartNanos = -1L;

    private Entity lastAttacked;
    private long lastAttackNanos;

    /** Забывает цель и состояние анимации (смена мира, выключение модуля, скрытый HUD). */
    public void reset() {
        current = null;
        presence = 0f;
        lastNanos = 0L;
        lastHurtTime = 0;
        tintStartNanos = -1L;
        clock = spin = vphase = 0.0;
    }

    private boolean autoTargetRegistered;

    public void registerAutoTarget() {
        if (autoTargetRegistered) return;
        autoTargetRegistered = true;
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient() && entity instanceof LivingEntity) {
                lastAttacked = entity;
                lastAttackNanos = System.nanoTime();
            }
            return ActionResult.PASS;
        });
    }

    public Entity autoTarget() {
        if (lastAttacked == null) {
            return null;
        }
        double elapsedSec = (System.nanoTime() - lastAttackNanos) * 1e-9;
        return elapsedSec <= holdSeconds ? lastAttacked : null;
    }

    public void render(Entity target, float tickDelta, Vec3d camera) {
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0f : Math.min((now - lastNanos) * 1e-9f, 0.1f);
        lastNanos = now;

        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) {
            presence = 0f;
            current = null;
            return;
        }

        Entity desired = (target != null && target.isAlive() && !target.isRemoved() && target != player)
                ? target
                : null;

        if (current == null || presence <= 0.01f) {
            if (current != desired) {
                current = desired;
                lastHurtTime = 0;
                tintStartNanos = -1L;
            }
        }

        boolean keepTarget = desired != null && desired == current;
        float step = dt / 0.22f;
        float desiredPresence = keepTarget ? 1f : 0f;
        presence += Math.max(-step, Math.min(step, desiredPresence - presence));

        if (current == null || presence <= 0.01f) {
            return;
        }

        if (!current.isRemoved()) {
            Vec3d pos = current.getLerpedPos(tickDelta);
            lx = pos.x;
            ly = pos.y;
            lz = pos.z;
            lw = current.getWidth();
            lh = current.getHeight();
        }

        double dx = lx - player.getX();
        double dy = ly - player.getY();
        double dz = lz - player.getZ();
        float distFactor = RangeMath.fade(Math.sqrt(dx * dx + dz * dz), range - fadeZone, range)
                * RangeMath.fade(dy, verticalFull, verticalGone);
        float vis = presence * distFactor;
        if (vis <= 0.01f) {
            return;
        }

        clock += dt;
        spin = (spin + dt * speed * ANG_PER_SPEED) % TWO_PI;
        vphase = (vphase + dt * speed * VERT_PER_SPEED) % (TWO_PI * 64.0);

        float tint = 0f;
        if (current instanceof LivingEntity living) {
            if (tintOnHit && living.hurtTime > lastHurtTime) {
                tintStartNanos = now;
            }
            lastHurtTime = living.hurtTime;
            if (tintOnHit && tintStartNanos >= 0L) {
                float ageSec = (now - tintStartNanos) * 1e-9f;
                float hitFactor = 1f - smooth(ageSec / 0.60f);
                tint = Math.max(0f, Math.min(1f, tintOpacity)) * hitFactor;
            }
        }

        // При ударе красится ВСЯ душа (и ореол, и среднее тело, и ядро) согласно выставленному tintOpacity
        int theme = 0xFF000000 | themeColor.getAsInt();
        int base = themeBase ? theme : WHITE;   // Color setting: the souls are white, or carry the theme color all the time
        int outerTintColor = tint > 0.001f ? Color.lerp(base, theme, tint) : base;
        int midTintColor = tint > 0.001f ? Color.lerp(base, theme, tint * 0.92f) : base;
        int coreTintColor = tint > 0.001f ? Color.lerp(base, theme, tint * 0.82f) : base;

        float scale = 0.80f + 0.20f * vis;
        double orbitRadius = radius * Math.max(1.0, lw / 0.6) * scale;
        double halfWidth = thickness * 0.5 * scale;
        double arcRad = Math.toRadians(arcDegrees);
        double hScale = lh / 1.8;
        double midY = (upperY + lowerY) * 0.5;
        double[] baseHeights = {
                upperY * hScale,
                midY * hScale,
                lowerY * hScale
        };

        float baseVis = vis * Math.max(0.15f, Math.min(1f, plasmaOpacity));
        float glowVis = baseVis * Math.max(0.2f, glowStrength);

        WorldRenderer world = RenderCore.get().world();

        // 1-й проход: лёгкий сплошной glow по всей длине и ширине всех 3 душ
        for (int k = 0; k < SOULS; k++) {
            double headAngle = spin + k * (TWO_PI / SOULS);
            renderSoulLayer(world, camera, k, headAngle, arcRad, halfWidth * 2.25,
                    baseHeights[k], orbitRadius, outerTintColor, glowVis, OUTER_GLOW_ALPHA, true);
        }

        // 2-й проход: полупрозрачное плазменное тело
        for (int k = 0; k < SOULS; k++) {
            double headAngle = spin + k * (TWO_PI / SOULS);
            renderSoulLayer(world, camera, k, headAngle, arcRad, halfWidth * 1.38,
                    baseHeights[k], orbitRadius, midTintColor, baseVis, PLASMA_MID_ALPHA, false);
        }

        // 3-й проход: внутреннее свечение + частицы
        for (int k = 0; k < SOULS; k++) {
            double headAngle = spin + k * (TWO_PI / SOULS);
            renderSoulLayer(world, camera, k, headAngle, arcRad, halfWidth * 0.88,
                    baseHeights[k], orbitRadius, coreTintColor, baseVis, CORE_ALPHA, false);
            if (sparks > 0) {
                renderSparks(world, camera, k, halfWidth, outerTintColor, baseVis, scale);
            }
        }
    }

    private void renderSoulLayer(WorldRenderer world, Vec3d cam, int index, double headAngle,
                                 double arcRad, double halfWidth, double baseY, double orbitRadius,
                                 int color, float intensity, float[] crossAlphas, boolean uniformGlow) {
        double phaseOffset = index * (TWO_PI / SOULS);
        double tiltAngle = Math.toRadians(18.0 + index * 6.0);
        double cosTilt = Math.cos(tiltAngle);
        double sinTilt = Math.sin(tiltAngle);

        for (int i = 0; i <= SEGMENTS; i++) {
            double t = (double) i / SEGMENTS;
            double angle = headAngle - (1.0 - t) * arcRad;

            double rawX = Math.cos(angle) * orbitRadius;
            double rawZ = Math.sin(angle) * orbitRadius;
            double breath = Math.sin(vphase + phaseOffset) * wave;
            double waveAlongArc = Math.sin((1.0 - t) * Math.PI * 0.70 + vphase) * (wave * 0.24);

            double tiltedY = baseY + breath + waveAlongArc + rawX * sinTilt * 0.35;
            double radialScale = 1.0 - (1.0 - cosTilt) * 0.25;

            path[i * 3] = lx + rawX * radialScale;
            path[i * 3 + 1] = ly + tiltedY;
            path[i * 3 + 2] = lz + rawZ * radialScale;
        }

        for (int i = 0; i <= SEGMENTS; i++) {
            int prev = Math.max(0, i - 1) * 3;
            int next = Math.min(SEGMENTS, i + 1) * 3;
            int curr = i * 3;

            double tx = path[next] - path[prev];
            double ty = path[next + 1] - path[prev + 1];
            double tz = path[next + 2] - path[prev + 2];

            double vx = cam.x - path[curr];
            double vy = cam.y - path[curr + 1];
            double vz = cam.z - path[curr + 2];

            double wx = ty * vz - tz * vy;
            double wy = tz * vx - tx * vz;
            double wz = tx * vy - ty * vx;
            double len = Math.sqrt(wx * wx + wy * wy + wz * wz);
            if (len < 1e-9) {
                len = 1e-9;
            }
            wx /= len;
            wy /= len;
            wz /= len;

            wdir[curr] = wx;
            wdir[curr + 1] = wy;
            wdir[curr + 2] = wz;

            double t = (double) i / SEGMENTS;
            double shape = organicCrescentShape(t, vphase + phaseOffset);
            // Для фонового glow делаем минимальную ширину по всей длине, чтобы свечение покрывало ВСЮ душу равномерно
            double effectiveShape = uniformGlow ? (0.45 + 0.55 * shape) : shape;
            double hw = halfWidth * effectiveShape;

            for (int j = 0; j < PROFILE_STEPS; j++) {
                int out = (i * PROFILE_STEPS + j) * 3;
                pts[out] = path[curr] + wx * hw * U[j];
                pts[out + 1] = path[curr + 1] + wy * hw * U[j];
                pts[out + 2] = path[curr + 2] + wz * hw * U[j];
            }

            // Равномерная прозрачность вдоль всей души с мягким затуханием только на самых краях (4%)
            double endFade = smooth((float) (t / 0.04)) * smooth((float) ((1.0 - t) / 0.04));
            alongAlpha[i] = (float) (uniformGlow
                    ? (0.72 + 0.28 * shape) * endFade
                    : (0.68 + 0.32 * shape) * endFade);
        }

        float baseAlpha = Math.min(1f, intensity) * 255f;
        for (int i = 1; i <= SEGMENTS; i++) {
            for (int j = 0; j < PROFILE_STEPS - 1; j++) {
                copyQuad(((i - 1) * PROFILE_STEPS + j) * 3,
                        (i * PROFILE_STEPS + j) * 3,
                        (i * PROFILE_STEPS + j + 1) * 3,
                        ((i - 1) * PROFILE_STEPS + j + 1) * 3);

                int cA = Color.withAlpha(color, Math.round(baseAlpha * crossAlphas[j] * alongAlpha[i - 1]));
                int cB = Color.withAlpha(color, Math.round(baseAlpha * crossAlphas[j] * alongAlpha[i]));
                int cC = Color.withAlpha(color, Math.round(baseAlpha * crossAlphas[j + 1] * alongAlpha[i]));
                int cD = Color.withAlpha(color, Math.round(baseAlpha * crossAlphas[j + 1] * alongAlpha[i - 1]));
                world.quad(quad, cA, cB, cC, cD, false);
            }
        }
    }

    private void renderSparks(WorldRenderer world, Vec3d cam, int index, double halfWidth,
                              int color, float vis, float scale) {
        for (int d = 0; d < sparks; d++) {
            double h1 = hash(index * 57 + d * 13 + 1);
            double h2 = hash(index * 91 + d * 7 + 2);
            double h3 = hash(index * 33 + d * 29 + 3);
            double h4 = hash(index * 17 + d * 5 + 4);

            double life = (clock * 0.65 + h1) % 1.0;
            double s = 0.15 + 0.78 * h2;
            int segIdx = (int) Math.round(s * SEGMENTS);

            double twinkle = 0.65 + 0.35 * Math.sin(clock * 7.5 + h1 * 18.0);
            double alpha = Math.min(1.0, 0.72 * Math.sin(Math.PI * life) * twinkle * vis);
            if (alpha < 0.02) {
                continue;
            }

            int c = segIdx * 3;
            double ax = wdir[c];
            double ay = wdir[c + 1];
            double az = wdir[c + 2];

            double vx = cam.x - path[c];
            double vy = cam.y - path[c + 1];
            double vz = cam.z - path[c + 2];

            double bx = ay * vz - az * vy;
            double by = az * vx - ax * vz;
            double bz = ax * vy - ay * vx;
            double blen = Math.sqrt(bx * bx + by * by + bz * bz);
            if (blen < 1e-9) {
                continue;
            }
            bx /= blen;
            by /= blen;
            bz /= blen;

            double lat = (h3 - 0.5) * 2.0 * halfWidth * 1.45 * (1.0 + life * 0.45);
            double off = (h4 - 0.5) * halfWidth * 0.6 + life * 0.04;
            double rad = (0.016 + 0.024 * h4) * sparkSize * scale;

            discBasis[0] = path[c] + ax * lat + bx * off;
            discBasis[1] = path[c + 1] + ay * lat + by * off;
            discBasis[2] = path[c + 2] + az * lat + bz * off;
            discBasis[3] = ax;
            discBasis[4] = ay;
            discBasis[5] = az;
            discBasis[6] = bx;
            discBasis[7] = by;
            discBasis[8] = bz;

            renderDisc(world, rad, color, alpha);
        }
    }

    private void renderDisc(WorldRenderer world, double rad, int color, double alpha) {
        int cCenter = Color.withAlpha(color, (int) Math.round(255 * alpha));
        int cMid = Color.withAlpha(color, (int) Math.round(255 * alpha * 0.45));
        int cEdge = Color.withAlpha(color, 0);
        double innerR = rad * 0.5;

        for (int s = 0; s < 8; s++) {
            double t0 = s * Math.PI / 4.0;
            double t1 = (s + 1) * Math.PI / 4.0;
            double c0 = Math.cos(t0), s0 = Math.sin(t0);
            double c1 = Math.cos(t1), s1 = Math.sin(t1);

            setDiscVertex(0, 0.0, 1.0, 0.0);
            setDiscVertex(1, innerR, c0, s0);
            setDiscVertex(2, innerR, c1, s1);
            setDiscVertex(3, 0.0, 1.0, 0.0);
            world.quad(quad, cCenter, cMid, cMid, cCenter, false);

            setDiscVertex(0, innerR, c0, s0);
            setDiscVertex(1, rad, c0, s0);
            setDiscVertex(2, rad, c1, s1);
            setDiscVertex(3, innerR, c1, s1);
            world.quad(quad, cMid, cEdge, cEdge, cMid, false);
        }
    }

    private void setDiscVertex(int slot, double r, double cosA, double sinA) {
        for (int m = 0; m < 3; m++) {
            quad[slot * 3 + m] = discBasis[m] + (discBasis[3 + m] * cosA + discBasis[6 + m] * sinA) * r;
        }
    }

    /**
     * Органическая форма плазменной души:
     * - закруглённый узкий хвост (t = 0) без иглы;
     * - умеренное плавное расширение к головке;
     * - мягкое вытянутое скругление на конце (t = 1).
     */
    private static double organicCrescentShape(double t, double phase) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        double tailRound = clamped < 0.14
                ? 0.42 + 0.58 * Math.sin((clamped / 0.14) * (Math.PI * 0.5))
                : 1.0;
        double bodyWidth = 0.34 + 0.66 * Math.pow(clamped, 0.72);
        double ripple = 1.0 + 0.055 * Math.sin(clamped * Math.PI * 3.0 - phase * 1.4);

        double headZone = 0.76;
        double headRound = 1.0;
        if (clamped > headZone) {
            double u = (clamped - headZone) / (1.0 - headZone);
            headRound = Math.pow(Math.max(0.0, 1.0 - u * u), 0.62);
        }
        return tailRound * bodyWidth * headRound * ripple;
    }

    private void copyQuad(int a, int b, int c, int d) {
        System.arraycopy(pts, a, quad, 0, 3);
        System.arraycopy(pts, b, quad, 3, 3);
        System.arraycopy(pts, c, quad, 6, 3);
        System.arraycopy(pts, d, quad, 9, 3);
    }

    private static double hash(double x) {
        double q = Math.sin(x * 12.9898) * 43758.5453;
        return q - Math.floor(q);
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }
}
