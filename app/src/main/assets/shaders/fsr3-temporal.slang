#version 450

layout(std140, set = 0, binding = 0) uniform UBO {
    mat4 MVP;
} global;

layout(push_constant) uniform Push {
    vec4 SourceSize;
    vec4 OriginalSize;
    vec4 OutputSize;
    uint FrameCount;
} params;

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
layout(set = 0, binding = 3) uniform sampler2D OriginalHistory1;

float luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

float halton(uint index, uint base) {
    float f = 1.0;
    float r = 0.0;
    uint i = index;
    for (int step = 0; step < 6; ++step) {
        if (i == 0u) break;
        f /= float(base);
        r += f * float(i % base);
        i /= base;
    }
    return r;
}

vec3 rgb_to_ycocg(vec3 c) {
    float y  = dot(c, vec3( 0.25, 0.50,  0.25));
    float co = dot(c, vec3( 0.50, 0.00, -0.50));
    float cg = dot(c, vec3(-0.25, 0.50, -0.25));
    return vec3(y, co, cg);
}

vec3 ycocg_to_rgb(vec3 ycc) {
    float tmp = ycc.x - ycc.z;
    return clamp(vec3(tmp + ycc.y, ycc.x + ycc.z, tmp - ycc.y), 0.0, 1.0);
}

vec3 clip_aabb(vec3 aabb_min, vec3 aabb_max, vec3 hist) {
    vec3 p_clip = 0.5 * (aabb_max + aabb_min);
    vec3 e_clip = 0.5 * (aabb_max - aabb_min) + vec3(1e-5);
    vec3 v_clip = hist - p_clip;
    vec3 v_unit = v_clip / e_clip;
    vec3 a_unit = abs(v_unit);
    float ma_unit = max(a_unit.x, max(a_unit.y, a_unit.z));
    if (ma_unit > 1.0) {
        return p_clip + v_clip / ma_unit;
    }
    return hist;
}

vec4 catmull_weights(float t) {
    float t2 = t * t;
    float t3 = t2 * t;
    return vec4(
        -0.5 * t + t2 - 0.5 * t3,
         1.0 - 2.5 * t2 + 1.5 * t3,
         0.5 * t + 2.0 * t2 - 1.5 * t3,
        -0.5 * t2 + 0.5 * t3
    );
}

vec3 sample_catmull_rom_16(vec2 uv) {
    vec2 invSize = params.SourceSize.zw;
    vec2 pos = uv * params.SourceSize.xy - 0.5;
    vec2 f = fract(pos);
    vec2 base = (floor(pos) + 0.5) * invSize;
    vec4 wx = catmull_weights(f.x);
    vec4 wy = catmull_weights(f.y);
    vec3 sum = vec3(0.0);
    for (int j = -1; j <= 2; ++j) {
        vec3 row = vec3(0.0);
        for (int i = -1; i <= 2; ++i) {
            vec2 suv = clamp(base + vec2(float(i), float(j)) * invSize, vec2(0.0), vec2(1.0));
            row += texture(Source, suv).rgb * wx[i + 1];
        }
        sum += row * wy[j + 1];
    }
    return clamp(sum, 0.0, 1.0);
}

void main() {
    vec2 invSrc = params.SourceSize.zw;
    uint phase = (params.FrameCount & 15u) + 1u;
    vec2 jitter = vec2(halton(phase, 2u) - 0.5, halton(phase, 3u) - 0.5) * 0.40 * invSrc;

    vec3 curr = sample_catmull_rom_16(clamp(vTexCoord + jitter, vec2(0.0), vec2(1.0)));

    vec3 c_c  = texture(Source, clamp(vTexCoord, vec2(0.0), vec2(1.0))).rgb;
    vec3 c_l  = texture(Source, clamp(vTexCoord + vec2(-invSrc.x, 0.0), vec2(0.0), vec2(1.0))).rgb;
    vec3 c_r  = texture(Source, clamp(vTexCoord + vec2( invSrc.x, 0.0), vec2(0.0), vec2(1.0))).rgb;
    vec3 c_u  = texture(Source, clamp(vTexCoord + vec2(0.0, -invSrc.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 c_d  = texture(Source, clamp(vTexCoord + vec2(0.0,  invSrc.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 c_lu = texture(Source, clamp(vTexCoord + vec2(-invSrc.x, -invSrc.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 c_ru = texture(Source, clamp(vTexCoord + vec2( invSrc.x, -invSrc.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 c_ld = texture(Source, clamp(vTexCoord + vec2(-invSrc.x,  invSrc.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 c_rd = texture(Source, clamp(vTexCoord + vec2( invSrc.x,  invSrc.y), vec2(0.0), vec2(1.0))).rgb;

    vec3 y0 = rgb_to_ycocg(c_c),  y1 = rgb_to_ycocg(c_l),  y2 = rgb_to_ycocg(c_r);
    vec3 y3 = rgb_to_ycocg(c_u),  y4 = rgb_to_ycocg(c_d),  y5 = rgb_to_ycocg(c_lu);
    vec3 y6 = rgb_to_ycocg(c_ru), y7 = rgb_to_ycocg(c_ld), y8 = rgb_to_ycocg(c_rd);
    vec3 m1 = y0 + y1 + y2 + y3 + y4 + y5 + y6 + y7 + y8;
    vec3 m2 = y0*y0 + y1*y1 + y2*y2 + y3*y3 + y4*y4 + y5*y5 + y6*y6 + y7*y7 + y8*y8;
    vec3 mu = m1 / 9.0;
    vec3 sigma = sqrt(max(m2 / 9.0 - mu * mu, vec3(0.0)));
    vec3 aabb_min = mu - 1.15 * sigma;
    vec3 aabb_max = mu + 1.15 * sigma;

    vec3 p_c = texture(OriginalHistory1, clamp(vTexCoord, vec2(0.0), vec2(1.0))).rgb;
    float it = luma(c_c) - luma(p_c);
    vec2 mv = vec2(0.0);
    if (abs(it) > 0.018) {
        float ix = 0.5 * (luma(c_r) - luma(c_l));
        float iy = 0.5 * (luma(c_d) - luma(c_u));
        float grad2 = ix * ix + iy * iy + 0.0035;
        mv = clamp(vec2(-it * ix, -it * iy) / grad2, vec2(-3.5), vec2(3.5));
    }

    vec2 hist_uv = clamp(vTexCoord - mv * invSrc, vec2(0.0), vec2(1.0));
    vec3 hist_rgb = texture(OriginalHistory1, hist_uv).rgb;
    vec3 hist_clipped = ycocg_to_rgb(clip_aabb(aabb_min, aabb_max, rgb_to_ycocg(hist_rgb)));

    vec3 nmin = min(c_c, min(min(c_l, c_r), min(c_u, c_d)));
    vec3 nmax = max(c_c, max(max(c_l, c_r), max(c_u, c_d)));
    float local_contrast = max(nmax.r, max(nmax.g, nmax.b)) - min(nmin.r, min(nmin.g, nmin.b));
    float chroma_delta = length(c_c - p_c);
    float reactive_mask = clamp((chroma_delta * 2.4 + local_contrast * 0.30) * 0.85, 0.0, 0.92);

    float disocc = luma(abs(curr - hist_rgb));
    float hist_w = 0.72 * (1.0 - smoothstep(0.08, 0.32, disocc)) * (1.0 - reactive_mask);
    FragColor = vec4(clamp(mix(curr, hist_clipped, hist_w), 0.0, 1.0), 1.0);
}
