package dev.blossom.aura.nursultan;

/** Axis-aligned box (Nursultan OOCI: f_super=minX, f_while=minY, f_static=minZ, f_try=maxX, f_long=maxY, f_transient=maxZ). */
public record NBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
    /** OOCI.m_while(d) = expand(-d): shrinks every side by d. */
    public NBox contract(double d) {
        return new NBox(minX + d, minY + d, minZ + d, maxX - d, maxY - d, maxZ - d);
    }
    public double sizeX() { return maxX - minX; }
    public double sizeY() { return maxY - minY; }
    public double sizeZ() { return maxZ - minZ; }
}
