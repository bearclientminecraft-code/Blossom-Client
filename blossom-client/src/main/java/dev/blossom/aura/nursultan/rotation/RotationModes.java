package dev.blossom.aura.nursultan.rotation;

import java.util.function.Function;

/** Registry of the seven rotation modes. Port of Nursultan {@code game.runtime.ar}
 * (constants and provider instances in the original ntfClinit order). */
public enum RotationModes {
    GRIM("grimVulcan", ctx -> new GrimMode()),
    HOLYWORLD("holyworld", ctx -> new HolyWorldMode()),
    MATRIX("matrixVulcan", ctx -> new MatrixMode()),
    LEGIT("legit", ctx -> new LegitMode()),
    SPOOKY("spooky", SpookyModeLoader.INSTANCE),
    LEGIT_SNAP("legitSnap", ctx -> new LegitSnapMode()),
    FUNTIME_SNAP("funtimeSnap", ctx -> new FuntimeSnapMode());

    /** Display id, as in the original enum strings ("grimVulcan", "holyworld", ...). */
    public final String id;
    private final Function<NursCtx, RotationProvider> factory;
    private RotationProvider provider;

    RotationModes(String id, Function<NursCtx, RotationProvider> factory) {
        this.id = id;
        this.factory = factory;
    }

    /** was: ar.m_while() — the mode's provider (created lazily; Spooky is wired by the module layer). */
    public synchronized RotationProvider provider(NursCtx ctx) {
        if (provider == null) provider = factory.apply(ctx);
        return provider;
    }

    public static RotationModes byId(String id) {
        for (RotationModes m : values()) if (m.id.equals(id)) return m;
        return GRIM;   // default: ar.staticFields[0]
    }

    /**
     * Resets the stateful modes without a context (module toggle-off, death, fault). Only SPOOKY keeps state
     * between ticks; a mode that was never used has no instance and nothing to reset.
     */
    public static synchronized void resetSpooky() {
        if (SPOOKY.provider != null) SPOOKY.provider.reset();
    }

    /** Spooky is loaded reflectively-free by the module layer; the placeholder keeps the enum complete. */
    private static final class SpookyModeLoader implements Function<NursCtx, RotationProvider> {
        static final SpookyModeLoader INSTANCE = new SpookyModeLoader();
        @Override
        public RotationProvider apply(NursCtx ctx) {
            try {
                Class<?> c = Class.forName("dev.blossom.aura.nursultan.spooky.SpookyMode");
                return (RotationProvider) c.getDeclaredConstructor(NursCtx.class).newInstance(ctx);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("SpookyMode not on classpath", e);
            }
        }
    }
}
