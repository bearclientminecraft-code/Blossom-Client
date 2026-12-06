package dev.blossom.client.gui.module.setting;

import java.util.Locale;

/** Bounded number on a fixed step grid (slider). All values are snapped to min + k*step and clamped. */
public final class NumberSetting extends Setting<Double> {
    private final double min, max, step, def;
    private final int decimals;
    private double value;

    public NumberSetting(String id, String nameKey, double def, double min, double max, double step) {
        super(id, nameKey);
        if (!(min < max) || !(step > 0) || !Double.isFinite(min) || !Double.isFinite(max) || !Double.isFinite(step)) {
            throw new IllegalArgumentException("bad number range for " + id);
        }
        this.min = min;
        this.max = max;
        this.step = step;
        this.decimals = decimalsOf(step);
        this.def = snap(def);
        this.value = this.def;
    }

    public double min() { return min; }
    public double max() { return max; }
    public double step() { return step; }
    public double value() { return value; }
    @Override public Double get() { return value; }

    public void set(double v) { if (Double.isFinite(v)) value = snap(v); }

    /** 0..1 position of the value inside [min, max]. */
    public float fraction() { return (float) ((value - min) / (max - min)); }

    public void setFraction(float f) {
        double c = Math.max(0.0, Math.min(1.0, f));
        set(min + c * (max - min));
    }

    /** Text shown in the UI, with the number of decimals implied by the step. */
    public String display() { return String.format(Locale.ROOT, "%." + decimals + "f", value); }

    @Override public String serialize() { return Double.toString(value); }

    @Override
    public boolean deserialize(String text) {
        if (text == null) return false;
        try {
            double v = Double.parseDouble(text.trim());
            if (!Double.isFinite(v)) return false;
            value = snap(v);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override public void reset() { value = def; }

    private double snap(double v) {
        double c = Math.max(min, Math.min(max, v));
        double k = Math.round((c - min) / step);
        double snapped = min + k * step;
        double scale = Math.pow(10, decimals);
        snapped = Math.round(snapped * scale) / scale;
        return Math.max(min, Math.min(max, snapped));
    }

    private static int decimalsOf(double step) {
        String s = new java.math.BigDecimal(Double.toString(step)).stripTrailingZeros().toPlainString();
        int dot = s.indexOf('.');
        return dot < 0 ? 0 : Math.min(6, s.length() - dot - 1);
    }
}
