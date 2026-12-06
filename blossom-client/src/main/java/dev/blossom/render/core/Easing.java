package dev.blossom.render.core;

import java.util.function.DoubleUnaryOperator;

public enum Easing {
    LINEAR(t -> t),
    SINE_IN_OUT(t -> -(Math.cos(Math.PI * t) - 1.0) / 2.0),
    QUAD_IN(t -> t * t),
    QUAD_OUT(t -> 1.0 - (1.0 - t) * (1.0 - t)),
    QUAD_IN_OUT(t -> t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 2.0) / 2.0),
    CUBIC_OUT(t -> 1.0 - Math.pow(1.0 - t, 3.0)),
    CUBIC_IN_OUT(t -> t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0),
    EXPO_OUT(t -> t >= 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * t)),
    BACK_OUT(t -> {
        double c1 = 1.70158, c3 = c1 + 1.0;
        return 1.0 + c3 * Math.pow(t - 1.0, 3.0) + c1 * Math.pow(t - 1.0, 2.0);
    });

    private final DoubleUnaryOperator fn;

    Easing(DoubleUnaryOperator fn) { this.fn = fn; }

    /** Input is clamped to [0,1]. BACK_OUT intentionally overshoots above 1 mid-curve. */
    public float apply(float t) {
        double x = t < 0f ? 0.0 : Math.min(t, 1f);
        return (float) fn.applyAsDouble(x);
    }
}
