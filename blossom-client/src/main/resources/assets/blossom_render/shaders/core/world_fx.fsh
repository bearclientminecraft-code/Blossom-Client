#version 330

#moj_import <blossom_render:fx.glsl>

in vec4 vColor;
in vec3 vFace;
flat in vec4 vInfo;
flat in vec3 vDeep;
flat in vec3 vBright;

out vec4 fragColor;

// Hue-neutral helpers. Without theme sync they are the fixed white / pink / ice constants of the five styles; with theme
// sync they are derived from the theme palette, so no hard-coded hue (the old pink and ice-blue, which mixed into a
// greenish cast on most themes) leaks into the overlay.
vec3 gWhite = vec3(1.0);
vec3 gPink = vec3(1.0, 0.36, 0.74);
vec3 gIce = vec3(0.92, 0.97, 1.0);
bool gSync = false;

// Animated surface color of one face, uv in 0..1.
vec3 fillColor(int style, vec2 uv, float t, vec3 p0, vec3 p1, vec3 p2, out float alpha) {
    vec3 col;
    if (style == 0) {          // Ethereal: white glow, drifting haze, soft light sweep
        float haze = bfxFbm(vec3(uv * 3.0, t * 0.25));
        col = mix(p1, p2, 0.5 + 0.5 * sin((uv.x + uv.y) * 3.0 - t * 1.1));
        col = mix(col, gWhite, smoothstep(0.45, 0.8, haze) * 0.45);
        float sweep = 1.0 - smoothstep(0.0, 0.18, abs(fract((uv.x + uv.y) * 0.5 - t * 0.22) - 0.5));
        col += p2 * sweep * 0.35;
        alpha = 0.32 + 0.18 * haze;
    } else if (style == 1) {   // Nebula: plasma
        vec3 q = vec3(uv * 2.5, t * 0.18);
        vec3 w = vec3(bfxFbm(q), bfxFbm(q + 5.2), 0.0);
        float n = bfxFbm(q + 2.2 * w);
        vec3 pink = mix(p1, gPink, 0.55);
        col = mix(p0 + 0.08, p1, smoothstep(0.3, 0.7, n));
        col = mix(col, pink, smoothstep(0.55, 0.85, w.x) * 0.6);
        col += p2 * pow(smoothstep(0.55, 0.95, n), 2.0) * 0.9;
        alpha = 0.40 + 0.25 * n;
    } else if (style == 2) {   // Arctic: ice crystals, silver glint
        vec2 cell = floor(uv * 5.0);
        float facet = bfxHash(vec3(cell, 3.0));
        col = mix(p1, p2, facet * 0.45);
        float glint = 1.0 - smoothstep(0.0, 0.05, abs(fract(uv.x * 0.7 - uv.y * 0.7 - t * 0.35) - 0.5));
        col += gIce * glint * 0.75;
        col += gWhite * step(0.985, bfxHash(vec3(floor(uv * 24.0), floor(t * 3.0)))) * 0.5;
        alpha = 0.34 + 0.12 * facet + glint * 0.2;
    } else if (style == 3) {   // Obsidian: deep black glass, cold reflection
        col = mix(p0, p1, 0.35 + 0.25 * bfxFbm(vec3(uv * 2.0, t * 0.12)));
        float refl = 1.0 - smoothstep(0.0, 0.07, abs(fract(uv.x * 0.6 + uv.y * 0.4 - t * 0.16) - 0.5));
        col += p2 * refl * 0.35;
        if (!gSync) col = mix(vec3(bfxLuma(col)), col, 0.5);
        alpha = 0.55 + refl * 0.15;
    } else {                   // Celestial: golden rays from the center over sky blue
        vec2 c = uv - 0.5;
        float ang = atan(c.y, c.x);
        float rays = 0.5 + 0.5 * sin(ang * 10.0 + t * 0.9);
        float r = length(c);
        col = mix(p2, p1, smoothstep(0.0, 0.7, r));
        col += p2 * rays * (1.0 - smoothstep(0.1, 0.7, r)) * 0.45;
        col += gWhite * (1.0 - smoothstep(0.0, 0.2, r)) * (0.5 + 0.5 * sin(t * 2.0)) * 0.3;
        alpha = 0.34 + rays * 0.12;
    }
    return col;
}

// Color flowing along an outline edge, s in 0..1.
vec3 edgeColor(int style, float s, float t, vec3 p0, vec3 p1, vec3 p2) {
    float wave = 0.5 + 0.5 * sin(s * 6.2831 * 2.0 - t * 2.2);
    if (style == 0) return mix(p1, gWhite, 0.4 + 0.6 * wave);
    if (style == 1) {
        vec3 pink = mix(p1, gPink, 0.55);
        return mix(mix(p1, pink, wave), p2, pow(wave, 6.0));
    }
    if (style == 2) return mix(p1, p2, wave) + gIce * pow(wave, 12.0) * 0.6;
    if (style == 3) return mix(p1 * 1.6, p2, pow(wave, 8.0));
    return mix(p1, p2, wave);
}

void main() {
    float t = vInfo.x;
    float intensity = vInfo.y;
    int flags = int(vInfo.z + 0.5);
    int style = int(vInfo.w + 0.5);

    vec3 p0, p1, p2;
    bfxPalette(style, p0, p1, p2);
    if ((flags & 1) != 0) {
        p0 = vDeep;
        p1 = vColor.rgb;
        p2 = vBright;
        gSync = true;
        gWhite = mix(p2, vec3(1.0), 0.35);
        gPink = mix(p1, p2, 0.5);
        gIce = gWhite;
    }

    vec3 col;
    float a;
    if ((flags & 2) != 0) {
        float across = clamp(abs(vFace.y), 0.0, 1.0);
        float core = 1.0 - smoothstep(0.18, 0.55, across);
        float glow = (1.0 - across) * (1.0 - across);
        col = edgeColor(style, vFace.x, t, p0, p1, p2) * (0.75 + 0.45 * core) + p2 * core * 0.25;
        a = clamp(core + glow * 0.45, 0.0, 1.0);
    } else {
        vec2 uv = clamp(vFace.xy, 0.0, 1.0);
        col = fillColor(style, uv, t, p0, p1, p2, a);
        float edge = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
        float rim = 1.0 - smoothstep(0.0, 0.14, edge);
        col += p2 * rim * 0.30;
        a = clamp(a + rim * 0.30, 0.0, 1.0);
    }
    fragColor = vec4(clamp(col, 0.0, 1.0), a * vColor.a * intensity);
}
