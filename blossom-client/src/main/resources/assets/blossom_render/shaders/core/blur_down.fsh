#version 330

uniform sampler2D InSampler;

layout(std140) uniform BlurInfo {
    vec2 HalfPixel; // 0.5 / source size
    float Offset;
    float Pad;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 hp = HalfPixel * Offset;
    vec4 sum = texture(InSampler, texCoord) * 4.0;
    sum += texture(InSampler, texCoord - hp);
    sum += texture(InSampler, texCoord + hp);
    sum += texture(InSampler, texCoord + vec2(hp.x, -hp.y));
    sum += texture(InSampler, texCoord - vec2(hp.x, -hp.y));
    fragColor = vec4(sum.rgb / 8.0, 1.0);
}
