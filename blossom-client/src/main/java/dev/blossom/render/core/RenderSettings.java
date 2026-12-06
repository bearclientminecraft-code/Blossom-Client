package dev.blossom.render.core;

/** Runtime switches for expensive effects. Mutating any value bumps {@link #revision()}. */
public final class RenderSettings {
    private Quality quality = Quality.MEDIUM;
    private boolean blur = true, glass = true, shadows = true, glow = true, textShadow = true;
    private float blurRadius = 16f;
    private int revision;

    public Quality quality() { return quality; }
    public boolean blur() { return blur; }
    public boolean glass() { return glass; }
    public boolean shadows() { return shadows; }
    public boolean glow() { return glow; }
    public boolean textShadow() { return textShadow; }
    public float blurRadius() { return blurRadius; }
    public int revision() { return revision; }

    public void quality(Quality v) { if (quality != v) { quality = v; revision++; } }
    public void blur(boolean v) { if (blur != v) { blur = v; revision++; } }
    public void glass(boolean v) { if (glass != v) { glass = v; revision++; } }
    public void shadows(boolean v) { if (shadows != v) { shadows = v; revision++; } }
    public void glow(boolean v) { if (glow != v) { glow = v; revision++; } }
    public void textShadow(boolean v) { if (textShadow != v) { textShadow = v; revision++; } }
    public void blurRadius(float v) { if (blurRadius != v) { blurRadius = Math.max(1f, v); revision++; } }

    /** Glass needs both the glass and blur switches. */
    public boolean glassActive() { return glass && blur; }
}
