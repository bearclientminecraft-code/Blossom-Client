#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Vertex layout: POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, repurposed (see VertexCodec.java).
in vec3 Position;
in vec4 Color;
in vec2 UV0;     // local position relative to shape center, GUI px (unrotated)
in ivec2 UV1;    // half size, 1/8 px
in ivec2 UV2;    // corner radii (4 bytes) or arc start/sweep (2 x u16)
in vec3 Normal;  // bytes: edge width (1/4 px), softness (1/2 px), mode

out vec4 vColor;
out vec2 vLocal;
out vec2 vScreenUV;
flat out vec2 vHalf;
flat out vec4 vRadii;
flat out vec4 vParams;
flat out vec2 vArc;

void main() {
    vec4 clip = ProjMat * ModelViewMat * vec4(Position, 1.0);
    gl_Position = clip;
    vScreenUV = clip.xy / clip.w * 0.5 + 0.5;
    vColor = Color;
    vLocal = UV0;
    vHalf = vec2(UV1) / 8.0;

    int lo = UV2.x & 0xFFFF;
    int hi = UV2.y & 0xFFFF;
    float maxR = min(vHalf.x, vHalf.y);
    vRadii = vec4(float(lo & 0xFF), float((lo >> 8) & 0xFF), float(hi & 0xFF), float((hi >> 8) & 0xFF)) / 255.0 * maxR;
    vArc = vec2(float(lo), float(hi)) * (6.28318530718 / 65535.0);
    vParams = vec4(round(Normal.x * 127.0) * 0.25, round(Normal.y * 127.0) * 0.5, round(Normal.z * 127.0), 0.0);
}
