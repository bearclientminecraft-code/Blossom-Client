package dev.blossom.render.mc;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Extra world passes run by {@link WorldHook} at the end of the main world pass, before {@link WorldRenderer#flush}.
 * Used by the Visuals modules (shader sky, block overlay). A pass that throws is logged once and skipped for that frame.
 */
public final class WorldPasses {
    /** Same contract as {@link WorldRenderer#flush}: camera-relative coordinates through {@code matrices}. */
    @FunctionalInterface
    public interface Pass {
        void render(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera);
    }

    private static final List<Pass> PASSES = new CopyOnWriteArrayList<>();
    private static final Set<Pass> FAILED = ConcurrentHashMap.newKeySet();

    private WorldPasses() {}

    public static void add(Pass pass) { PASSES.add(pass); }

    static boolean isEmpty() { return PASSES.isEmpty(); }

    static void run(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera) {
        for (Pass p : PASSES) {
            try {
                p.render(matrices, consumers, camera);
            } catch (RuntimeException e) {
                if (FAILED.add(p)) BlossomLog.LOG.error("Blossom world pass {} failed (logged once)", p, e);
            }
        }
    }
}
