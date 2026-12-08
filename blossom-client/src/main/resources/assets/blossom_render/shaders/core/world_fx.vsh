#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Layout: POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, repurposed (dev.blossom.visuals.render.FxVertex):
//   Color  = main color (rgb) + opacity (a)
//   UV0    = (animation time in seconds, intensity)
//   UV1    = deep color R,G | B,flags   (flags: 1 = theme sync, 2 = outline ribbon)
//   UV2    = bright color R,G | B,style
//   Normal = fill: face coordinates (u, v, 0) in 0..1; outline: (along 0..1, across -1..1, 0)
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 vColor;
out vec3 vFace;
flat out vec4 vInfo;
flat out vec3 vDeep;
flat out vec3 vBright;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vFace = Normal;
    int a = UV1.x & 0xFFFF, b = UV1.y & 0xFFFF, c = UV2.x & 0xFFFF, e = UV2.y & 0xFFFF;
    vDeep = vec3(float(a >> 8), float(a & 0xFF), float(b >> 8)) / 255.0;
    vBright = vec3(float(c >> 8), float(c & 0xFF), float(e >> 8)) / 255.0;
    vInfo = vec4(UV0.x, UV0.y, float(b & 0xFF), float(e & 0xFF));
}
