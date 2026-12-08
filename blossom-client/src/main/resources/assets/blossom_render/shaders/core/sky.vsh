#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Layout: POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, repurposed (dev.blossom.visuals.render.FxVertex):
//   Color  = main color (rgb) + opacity (a)
//   UV0    = (animation time in seconds, unused)
//   UV1    = deep color R,G | B,flags   (16-bit pairs)
//   UV2    = bright color R,G | B,style
//   Normal = world-space direction of this cube corner
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 vColor;
out vec3 vDir;
flat out vec4 vInfo;
flat out vec3 vDeep;
flat out vec3 vBright;

void main() {
    vec4 clip = ProjMat * ModelViewMat * vec4(Position, 1.0);
    clip.z = clip.w * 0.999999;   // far plane: covers only empty (sky) pixels with LEQUAL
    gl_Position = clip;
    vColor = Color;
    vDir = Normal;
    int a = UV1.x & 0xFFFF, b = UV1.y & 0xFFFF, c = UV2.x & 0xFFFF, e = UV2.y & 0xFFFF;
    vDeep = vec3(float(a >> 8), float(a & 0xFF), float(b >> 8)) / 255.0;
    vBright = vec3(float(c >> 8), float(c & 0xFF), float(e >> 8)) / 255.0;
    vInfo = vec4(UV0.x, UV0.y, float(b & 0xFF), float(e & 0xFF));
}
