package dev.blossom.render.core;

/**
 * Dual-Kawase plan. levels = number of downsample steps (each halves resolution); offset = tap
 * offset in source texels. The radius mapping is a heuristic and NOT calibrated against a true
 * Gaussian; tune visually.
 */
public record BlurPlan(int levels, float offset) {
    public static BlurPlan of(Quality q, float radiusPx) {
        float r = Math.max(1f, radiusPx);
        int levels = Math.round((float) (Math.log(r) / Math.log(2.0)));
        levels = Math.max(1, Math.min(q.maxBlurLevels, levels));
        float offset = Math.max(0.5f, Math.min(3f, r / (1 << levels)));
        return new BlurPlan(levels, offset);
    }
}
