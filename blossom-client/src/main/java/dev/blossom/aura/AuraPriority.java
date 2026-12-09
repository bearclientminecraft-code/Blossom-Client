package dev.blossom.aura;

/** Target Priority: which candidate wins. Lower key is better; ties are broken by distance by the caller. Pure. */
public enum AuraPriority {
    DISTANCE("distance"), HEALTH("health"), ARMOR("armor"), ANGLE("angle");

    private final String id;

    AuraPriority(String id) { this.id = id; }

    public String id() { return id; }

    /** Unknown ids fall back to DISTANCE. */
    public static AuraPriority byId(String id) {
        for (AuraPriority p : values()) if (p.id.equals(id)) return p;
        return DISTANCE;
    }

    /**
     * @param health   health plus absorption (lowest first)
     * @param armor    armor points (lowest first)
     * @param angleDeg angle between the player's look direction and the target (smallest first)
     * @return the sort key; a non-finite input sorts last
     */
    public double key(double distance, double health, double armor, double angleDeg) {
        double v = switch (this) {
            case DISTANCE -> distance;
            case HEALTH -> health;
            case ARMOR -> armor;
            case ANGLE -> angleDeg;
        };
        return Double.isFinite(v) ? v : Double.POSITIVE_INFINITY;
    }
}
