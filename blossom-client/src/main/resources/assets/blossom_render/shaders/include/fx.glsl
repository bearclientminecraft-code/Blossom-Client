// Blossom Visuals: shared noise and the five style palettes (Ethereal, Nebula, Arctic, Obsidian, Celestial).
// Keep the palettes in sync with dev.blossom.visuals.VisualStyle (Java uses them for fog colors).

float bfxHash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float bfxNoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = bfxHash(i);
    float b = bfxHash(i + vec3(1.0, 0.0, 0.0));
    float c = bfxHash(i + vec3(0.0, 1.0, 0.0));
    float d = bfxHash(i + vec3(1.0, 1.0, 0.0));
    float e = bfxHash(i + vec3(0.0, 0.0, 1.0));
    float g = bfxHash(i + vec3(1.0, 0.0, 1.0));
    float h = bfxHash(i + vec3(0.0, 1.0, 1.0));
    float k = bfxHash(i + vec3(1.0, 1.0, 1.0));
    return mix(mix(mix(a, b, f.x), mix(c, d, f.x), f.y), mix(mix(e, g, f.x), mix(h, k, f.x), f.y), f.z);
}

float bfxFbm(vec3 p) {
    float v = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 5; i++) {
        v += amp * bfxNoise(p);
        p = p * 2.02 + vec3(17.1, 3.7, 9.3);
        amp *= 0.5;
    }
    return v;
}

// Palettes: p0 = deep, p1 = main, p2 = bright/highlight.
void bfxPalette(int style, out vec3 p0, out vec3 p1, out vec3 p2) {
    if (style == 0) {        // Ethereal: pearl white, soft lavender haze
        p0 = vec3(0.58, 0.60, 0.74); p1 = vec3(0.86, 0.87, 0.95); p2 = vec3(1.00, 0.99, 0.97);
    } else if (style == 1) { // Nebula: deep space plasma
        p0 = vec3(0.03, 0.01, 0.08); p1 = vec3(0.47, 0.12, 0.68); p2 = vec3(0.25, 0.70, 1.00);
    } else if (style == 2) { // Arctic: ice blue, silver
        p0 = vec3(0.05, 0.17, 0.32); p1 = vec3(0.42, 0.73, 0.95); p2 = vec3(0.90, 0.97, 1.00);
    } else if (style == 3) { // Obsidian: deep black, cold glints
        p0 = vec3(0.015, 0.016, 0.022); p1 = vec3(0.10, 0.11, 0.14); p2 = vec3(0.58, 0.65, 0.76);
    } else {                 // Celestial: sky blue, gold
        p0 = vec3(0.20, 0.45, 0.85); p1 = vec3(0.56, 0.79, 0.98); p2 = vec3(1.00, 0.82, 0.45);
    }
}

float bfxLuma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

// Twinkling point stars on the unit sphere.
float bfxStars(vec3 d, float t, float density, float scale) {
    vec3 p = d * scale;
    vec3 cell = floor(p);
    float h = bfxHash(cell);
    if (h < 1.0 - density) return 0.0;
    vec3 off = vec3(bfxHash(cell + 1.3), bfxHash(cell + 7.1), bfxHash(cell + 3.7)) - 0.5;
    float dist = length(fract(p) - 0.5 - off * 0.6);
    float tw = 0.55 + 0.45 * sin(t * (1.3 + h * 3.0) + h * 40.0);
    return (1.0 - smoothstep(0.0, 0.09, dist)) * tw;
}

// Soft light rays fanning out around direction s.
float bfxRays(vec3 d, vec3 s, float t, float count) {
    vec3 r1 = normalize(cross(s, vec3(0.0, 1.0, 0.0)));
    vec3 r2 = cross(s, r1);
    float ang = atan(dot(d, r2), dot(d, r1));
    float a = 0.5 + 0.5 * sin(ang * count + t * 0.21);
    float b = 0.5 + 0.5 * sin(ang * count * 0.53 - t * 0.13 + 1.7);
    return a * b;
}
