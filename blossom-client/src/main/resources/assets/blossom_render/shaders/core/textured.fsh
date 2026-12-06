#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <blossom_render:sdf.glsl>

uniform sampler2D Sampler0;

in vec4 vColor;
in vec2 vTex;
in vec2 vLocal;
flat in vec2 vHalf;
flat in vec2 vMask;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, vTex);
    float d = blossomRoundBox(vLocal, vHalf, vec4(vMask.x));
    float m = vMask.y > 0.5 ? blossomCoverage(d, max(fwidth(d), 1e-4)) : 1.0;
    vec4 c = tex * vColor;
    c.a *= m;
    c *= ColorModulator;
    if (c.a <= 0.003) discard;
    fragColor = c;
}
