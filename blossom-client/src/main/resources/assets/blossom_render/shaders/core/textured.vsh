#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;     // texture coordinates
in ivec2 UV1;    // half size, 1/8 px
in ivec2 UV2;    // local corner position, 1/8 px (signed)
in vec3 Normal;  // bytes: corner radius (fraction of min half size, /127), unused, mask flag

out vec4 vColor;
out vec2 vTex;
out vec2 vLocal;
flat out vec2 vHalf;
flat out vec2 vMask; // x: radius px, y: mask enabled

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vTex = UV0;
    vHalf = vec2(UV1) / 8.0;
    vLocal = vec2(UV2) / 8.0;
    vMask = vec2(round(Normal.x * 127.0) / 127.0 * min(vHalf.x, vHalf.y), round(Normal.z * 127.0));
}
