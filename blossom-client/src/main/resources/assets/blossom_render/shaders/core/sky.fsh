#version 330

#moj_import <blossom_render:fx.glsl>

in vec4 vColor;
in vec3 vDir;
flat in vec4 vInfo;
flat in vec3 vDeep;
flat in vec3 vBright;

out vec4 fragColor;

vec3 skyEthereal(vec3 d, float t, vec3 p0, vec3 p1, vec3 p2) {
    float h = d.y;
    vec3 col = mix(p1, p0, smoothstep(0.0, 0.95, h));
    col = mix(p2, col, smoothstep(0.0, 0.32, abs(h)));               // white glow band on the horizon
    vec3 sun = normalize(vec3(0.30, 0.42, -0.85));
    float s = max(dot(d, sun), 0.0);
    col += p2 * (pow(s, 14.0) * 0.55 + pow(s, 3.0) * 0.16);
    float rays = bfxRays(d, sun, t, 13.0) * smoothstep(0.15, 0.95, s);
    col += p2 * rays * 0.20;
    float haze = bfxFbm(d * 3.0 + vec3(t * 0.030, t * 0.010, t * 0.020));
    col = mix(col, p2, smoothstep(0.45, 0.85, haze) * 0.30 * (1.0 - abs(h) * 0.6));
    return col;
}

vec3 skyNebula(vec3 d, float t, vec3 p0, vec3 p1, vec3 p2) {
    vec3 q = d * 2.2;
    vec3 w = vec3(bfxFbm(q + vec3(0.0, t * 0.05, 0.0)),
                  bfxFbm(q + vec3(5.2, 1.3, t * 0.04)),
                  bfxFbm(q + vec3(1.7, 9.2, -t * 0.03)));
    float n = bfxFbm(q + 2.6 * w + vec3(t * 0.02));
    float n2 = bfxFbm(q * 1.7 - 1.6 * w + 3.1);
    vec3 pink = mix(p1, vec3(1.0, 0.36, 0.74), 0.55);
    vec3 col = p0;
    col = mix(col, p1, smoothstep(0.35, 0.78, n));
    col = mix(col, pink, smoothstep(0.55, 0.92, n2) * 0.65);
    col += p2 * pow(smoothstep(0.55, 1.0, n * n2 * 1.7), 2.0) * 0.75;   // plasma filaments
    col += vec3(bfxStars(d, t, 0.06, 140.0)) * (1.0 - smoothstep(0.4, 0.8, n)) * 0.95;
    col += vec3(bfxStars(d, t * 0.7, 0.02, 60.0)) * 0.6;
    return col;
}

vec3 skyArctic(vec3 d, float t, vec3 p0, vec3 p1, vec3 p2) {
    float h = d.y;
    vec3 col = mix(p1, p0, smoothstep(-0.05, 0.85, h));
    float a = smoothstep(0.12, 0.45, h) * (1.0 - smoothstep(0.55, 0.95, h));
    float band = bfxFbm(vec3(d.x * 2.0, d.z * 2.0, t * 0.05));
    float curtain = pow(0.5 + 0.5 * sin((d.x * 3.0 + d.z * 2.0 + band * 4.0) * 3.0 + t * 0.30), 6.0);
    col += mix(p2, vec3(0.75, 0.95, 1.0), 0.4) * curtain * a * 0.45;     // silver curtains
    col += vec3(bfxStars(d, t, 0.03, 160.0)) * 0.85 * smoothstep(0.08, 0.5, h);
    float g = bfxHash(floor(d * 70.0));
    col += vec3(0.9, 0.97, 1.0) * step(0.9965, g) * (0.5 + 0.5 * sin(t * 4.0 + g * 100.0)) * 0.7;   // crystal glints
    col = mix(col, p2, (1.0 - smoothstep(0.0, 0.18, abs(h))) * 0.45);  // frosty horizon
    return col;
}

vec3 skyObsidian(vec3 d, float t, vec3 p0, vec3 p1, vec3 p2) {
    float h = d.y;
    vec3 col = mix(p1, p0, smoothstep(-0.2, 0.6, h));
    float n = bfxFbm(d * 2.5 + vec3(t * 0.020, 0.0, -t * 0.015));
    vec3 axis = normalize(vec3(0.6, 0.25, 0.75));
    float arc = pow(max(0.0, 1.0 - abs(dot(d, axis) - 0.15) * 3.0), 8.0);
    float sweep = 0.5 + 0.5 * sin(dot(d, vec3(1.0, 0.3, 0.6)) * 4.0 - t * 0.35);
    col += p2 * (smoothstep(0.55, 0.82, n) * 0.08 + arc * 0.10 * sweep);   // cold reflections
    col += vec3(bfxStars(d, t, 0.015, 180.0)) * 0.35;
    return mix(vec3(bfxLuma(col)), col, 0.55);                              // minimal saturation
}

vec3 skyCelestial(vec3 d, float t, vec3 p0, vec3 p1, vec3 p2) {
    float h = d.y;
    vec3 col = mix(p1, p0, smoothstep(0.0, 0.85, h));
    vec3 sun = normalize(vec3(-0.35, 0.30, -0.88));
    float s = max(dot(d, sun), 0.0);
    col = mix(col, p2, pow(s, 4.0) * 0.55);
    col += p2 * pow(s, 64.0) * 1.1 + vec3(1.0, 0.96, 0.86) * pow(s, 500.0) * 2.0;
    col += p2 * bfxRays(d, sun, t, 11.0) * smoothstep(0.25, 0.97, s) * 0.25;
    float c = bfxFbm(vec3(d.xz / (max(h, 0.0) + 0.25) * 1.2 + vec2(t * 0.02, t * 0.013), t * 0.01));
    col = mix(col, mix(vec3(1.0), p2, 0.3), smoothstep(0.55, 0.82, c) * 0.45 * smoothstep(0.02, 0.25, h));
    col = mix(col, mix(p2, vec3(1.0), 0.4), (1.0 - smoothstep(0.0, 0.25, abs(h))) * 0.35);
    return col;
}

void main() {
    vec3 d = normalize(vDir);
    float t = vInfo.x;
    int flags = int(vInfo.z + 0.5);
    int style = int(vInfo.w + 0.5);

    vec3 p0, p1, p2;
    bfxPalette(style, p0, p1, p2);
    if ((flags & 1) != 0) {   // theme sync: Background-ish / Accent / Highlight of the GUI accent theme
        p0 = vDeep;
        p1 = vColor.rgb;
        p2 = vBright;
    }

    vec3 col;
    if (style == 0) col = skyEthereal(d, t, p0, p1, p2);
    else if (style == 1) col = skyNebula(d, t, p0, p1, p2);
    else if (style == 2) col = skyArctic(d, t, p0, p1, p2);
    else if (style == 3) col = skyObsidian(d, t, p0, p1, p2);
    else col = skyCelestial(d, t, p0, p1, p2);

    col *= mix(1.0, 0.72, smoothstep(0.0, 0.6, -d.y));   // a little darker below the horizon
    fragColor = vec4(clamp(col, 0.0, 1.0), vColor.a);
}
