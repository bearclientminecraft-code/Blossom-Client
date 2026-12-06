#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <blossom_render:sdf.glsl>

uniform sampler2D Sampler0; // blurred scene

in vec4 vColor;
in vec2 vLocal;
in vec2 vScreenUV;
flat in vec2 vHalf;
flat in vec4 vRadii;
flat in vec4 vParams;
flat in vec2 vArc;

out vec4 fragColor;

void main() {
    float d = blossomRoundBox(vLocal, vHalf, vRadii);
    float aa = max(fwidth(d), 1e-4);
    float cov = blossomCoverage(d, aa);
    float rim = cov * (1.0 - blossomCoverage(d + 1.0, aa));

    vec3 bg = texture(Sampler0, vScreenUV).rgb;
    vec3 col = mix(bg, vColor.rgb, vColor.a);
    col = mix(col, vec3(1.0), rim * 0.22);

    // the softness byte carries the fade of the whole panel (see VertexCodec.encodeGlassFade); 0 = fully opaque
    float opacity = 1.0 - clamp(vParams.y / 63.5, 0.0, 1.0);
    float outA = cov * ColorModulator.a * opacity;
    if (outA <= 0.003) discard;
    fragColor = vec4(col, outA);
}
