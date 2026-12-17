#version 450

layout(std140, set = 0, binding = 0) uniform UBO {
    mat4 MVP;
} global;

layout(push_constant) uniform Push {
    vec4 SourceSize;
    vec4 OriginalSize;
    vec4 OutputSize;
    uint FrameCount;
    float RSUBPIX_R;
    float GSUBPIX_G;
    float BSUBPIX_B;
    float GAIN;
    float AMBIENT;
} params;

#pragma parameter RSUBPIX_R "Red Subpixel" 1.0 0.0 1.0 0.05
#pragma parameter GSUBPIX_G "Green Subpixel" 1.0 0.0 1.0 0.05
#pragma parameter BSUBPIX_B "Blue Subpixel" 1.0 0.0 1.0 0.05
#pragma parameter GAIN "LCD Gain" 1.08 0.5 2.0 0.05
#pragma parameter AMBIENT "Ambient Light" 0.05 0.0 0.5 0.02

#pragma stage vertex
layout(location = 0) in vec4 Position;
layout(location = 1) in vec2 TexCoord;
layout(location = 0) out vec2 vTexCoord;

void main() {
    gl_Position = global.MVP * Position;
    vTexCoord = TexCoord;
}

#pragma stage fragment
layout(location = 0) in vec2 vTexCoord;
layout(location = 0) out vec4 FragColor;
layout(set = 0, binding = 2) uniform sampler2D Source;

void main() {
    vec2 srcPos = vTexCoord * params.OriginalSize.xy;
    vec2 sub = fract(srcPos);
    vec2 scale = max(params.OutputSize.xy * params.OriginalSize.zw, vec2(1.0));
    vec3 raw = texture(Source, vTexCoord).rgb;

    // Anti-aliased pixel grid darkening that scales cleanly at 2x, 3x, 4x+
    float gridY = smoothstep(0.0, 0.14, sub.y) * (1.0 - smoothstep(0.86, 1.0, sub.y));
    float gridX = smoothstep(0.0, 0.12, sub.x) * (1.0 - smoothstep(0.88, 1.0, sub.x));
    float gridMask = mix(0.76, 1.0, gridX * gridY);

    // Only modulate individual RGB subpixels strongly when output scale >= 3x so 2x never aliases green out
    float subStrength = smoothstep(2.1, 3.2, scale.x);
    vec3 subTriad = vec3(
        smoothstep(0.00, 0.12, sub.x) * (1.0 - smoothstep(0.32, 0.44, sub.x)) * params.RSUBPIX_R,
        smoothstep(0.28, 0.40, sub.x) * (1.0 - smoothstep(0.64, 0.76, sub.x)) * params.GSUBPIX_G,
        smoothstep(0.60, 0.72, sub.x) * (1.0 - smoothstep(0.92, 1.00, sub.x)) * params.BSUBPIX_B
    );
    vec3 subMask = mix(vec3(1.0), vec3(0.58) + subTriad * 0.72, subStrength);
    vec3 blended = raw * gridMask * subMask * params.GAIN + vec3(params.AMBIENT * 0.06);
    FragColor = vec4(clamp(blended, 0.0, 1.0), 1.0);
}
