package dev.blossom.aura.nursultan;


/** ar: the seven rotation algorithms in the original ordinal order (verified against ar.<clinit>). */
public enum NRotationType {
    GRIM("grimVulcan", "Grim"),
    HOLYWORLD("holyworld", "HolyWorld"),
    MATRIX("matrixVulcan", "Matrix"),
    LEGIT("legit", "Legit"),
    SPOOKY("spooky", "Spooky"),
    LEGIT_SNAP("legitSnap", "Legit Snap"),
    FUNTIME_SNAP("funtimeSnap", "Funtime Snap");

    public final String id;
    public final String label;
    NRotationType(String id, String label) { this.id = id; this.label = label; }

    public NMode create(LegitSettings legit) {
        return switch (this) {
            case GRIM -> new GrimMode();
            case HOLYWORLD -> new HolyWorldMode();
            case MATRIX -> new MatrixMode();
            case LEGIT -> new LegitMode(legit);
            case SPOOKY -> new SpookyMode();
            case LEGIT_SNAP -> new LegitSnapMode();
            case FUNTIME_SNAP -> new FuntimeSnapMode();
        };
    }

    public static NRotationType byId(String id, NRotationType fallback) {
        for (NRotationType t : values()) if (t.id.equalsIgnoreCase(id) || t.name().equalsIgnoreCase(id)) return t;
        return fallback;
    }
}
