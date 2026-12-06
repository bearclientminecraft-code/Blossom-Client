#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <blossom_render:sdf.glsl>

in vec4 vColor;
in vec2 vLocal;
in vec2 vScreenUV;
flat in vec2 vHalf;
flat in vec4 vRadii;
flat in vec4 vParams;
flat in vec2 vArc;

out vec4 fragColor;

const float TAU = 6.28318530718;

void main() {
    float mode = vParams.z;
    float d;
    float angCov = 1.0;
    float len = length(vLocal);

    if (mode > 3.5) {
        float thick = max(vParams.x, 0.25);
        d = abs(len - (vHalf.x - 0.5 * thick)) - 0.5 * thick;
    } else {
        d = blossomRoundBox(vLocal, vHalf, vRadii);
    }
    float aa = max(fwidth(d), 1e-4);

    if (mode > 3.5) {
        float sweep = vArc.y;
        if (sweep < TAU - 0.001) {
            float ang = atan(vLocal.y, vLocal.x);
            if (ang < 0.0) ang += TAU;
            float rel = mod(ang - vArc.x, TAU);
            float relc = (rel > (sweep + TAU) * 0.5) ? rel - TAU : rel;
            float angIn = min(relc, sweep - relc) * len;
            angCov = clamp(0.5 + angIn / aa, 0.0, 1.0);
        }
    }

    float a;
    if (mode < 0.5) {
        a = blossomCoverage(d, aa);
    } else if (mode < 1.5) {
        a = blossomCoverage(d, aa) * (1.0 - blossomCoverage(d + vParams.x, aa));
    } else if (mode < 2.5) {
        float s = max(vParams.y, 0.001);
        a = 1.0 - smoothstep(-s, s, d);
    } else if (mode < 3.5) {
        float s = max(vParams.y, 0.001);
        a = (1.0 - smoothstep(-s, s, d)) * (1.0 - blossomCoverage(d, aa));
    } else {
        a = blossomCoverage(d, aa) * angCov;
    }

    vec4 col = vec4(vColor.rgb, vColor.a * a) * ColorModulator;
    if (col.a <= 0.003) discard;
    fragColor = col;
}
