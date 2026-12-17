#pragma once

namespace storm::gles_shaders {

inline const char* kGles2FallbackVertexShader = R"GLSL(#version 100
precision highp float;
attribute vec2 a_pos;
attribute vec2 a_uv;
varying vec2 v_uv;
void main() {
    v_uv = a_uv;
    gl_Position = vec4(a_pos, 0.0, 1.0);
}
)GLSL";

inline const char* kGles2FallbackFragmentShader = R"GLSL(#version 100
precision mediump float;
uniform sampler2D u_tex;
uniform sampler2D u_prev_tex;
uniform float u_ghosting;
uniform float u_color_correction_strength;
uniform vec3 u_red_color;
uniform vec3 u_green_color;
uniform vec3 u_blue_color;
uniform float u_input_gamma;
varying vec2 v_uv;
void main() {
    vec4 curr = texture2D(u_tex, v_uv);
    if (u_ghosting > 0.005) {
        vec4 prev = texture2D(u_prev_tex, v_uv);
        curr = mix(curr, prev, clamp(u_ghosting * 0.55, 0.0, 0.65));
    }
    if (u_color_correction_strength > 0.005) {
        vec3 lin = pow(max(curr.rgb, vec3(0.0001)), vec3(u_input_gamma));
        vec3 corrected = lin.r * u_red_color + lin.g * u_green_color + lin.b * u_blue_color;
        corrected = pow(clamp(corrected, 0.0001, 1.0), vec3(1.0 / 2.2));
        curr.rgb = mix(curr.rgb, corrected, u_color_correction_strength);
    }
    gl_FragColor = curr;
}
)GLSL";

inline const char* kGles2PostVertexShader = R"GLSL(#version 100
precision highp float;
attribute vec2 a_pos;
attribute vec2 a_uv;
varying vec2 v_uv;
void main() {
    v_uv = a_uv;
    gl_Position = vec4(a_pos, 0.0, 1.0);
}
)GLSL";

inline const char* kGles2BlitCopyFragmentShader = R"GLSL(#version 100
precision mediump float;
uniform sampler2D u_tex;
varying vec2 v_uv;
void main() {
    gl_FragColor = texture2D(u_tex, v_uv);
}
)GLSL";

inline const char* kFallbackShader = R"GLSL(
#ifdef STORM_VERTEX_SHADER
layout(location = 0) in vec2 a_pos;
layout(location = 1) in vec2 a_uv;
out vec2 v_uv;
void main() {
    v_uv = a_uv;
    gl_Position = vec4(a_pos, 0.0, 1.0);
}
#endif
#ifdef STORM_FRAGMENT_SHADER
precision highp float;
uniform sampler2D u_tex;
in vec2 v_uv;
out vec4 frag_color;
void main() {
    frag_color = texture(u_tex, v_uv);
}
#endif
)GLSL";

inline const char* kPostVertexShader = R"GLSL(#version 300 es
precision highp float;
layout(location = 0) in vec2 a_pos;
layout(location = 1) in vec2 a_uv;
out vec2 v_uv;
void main() {
    v_uv = a_uv;
    gl_Position = vec4(a_pos, 0.0, 1.0);
}
)GLSL";

inline const char* kBlitCopyFragmentShader = R"GLSL(#version 300 es
precision highp float;
uniform sampler2D u_tex;
in vec2 v_uv;
out vec4 frag_color;
void main() {
    frag_color = texture(u_tex, v_uv);
}
)GLSL";

inline const char* kFrameGenFragmentShader = R"GLSL(#version 300 es
precision highp float;
uniform sampler2D u_prev_tex;
uniform sampler2D u_cur_tex;
uniform vec2 u_texel_size;
uniform float u_alpha;
in vec2 v_uv;
out vec4 frag_color;

float luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

void main() {
    vec3 p0_center = texture(u_prev_tex, v_uv).rgb;
    vec3 p1_center = texture(u_cur_tex,  v_uv).rgb;

    float l0_c = luma(p0_center);
    float l1_c = luma(p1_center);
    float it = l1_c - l0_c;

    float l1_r = luma(texture(u_cur_tex, clamp(v_uv + vec2( u_texel_size.x, 0.0), vec2(0.0), vec2(1.0))).rgb);
    float l1_l = luma(texture(u_cur_tex, clamp(v_uv + vec2(-u_texel_size.x, 0.0), vec2(0.0), vec2(1.0))).rgb);
    float l1_d = luma(texture(u_cur_tex, clamp(v_uv + vec2(0.0,  u_texel_size.y), vec2(0.0), vec2(1.0))).rgb);
    float l1_u = luma(texture(u_cur_tex, clamp(v_uv + vec2(0.0, -u_texel_size.y), vec2(0.0), vec2(1.0))).rgb);

    vec2 mv = vec2(0.0);
    if (abs(it) > 0.02) {
        float ix = 0.5 * (l1_r - l1_l);
        float iy = 0.5 * (l1_d - l1_u);
        float grad2 = ix * ix + iy * iy + 0.004;
        mv = clamp(vec2(-it * ix, -it * iy) / grad2, vec2(-3.0), vec2(3.0));
    }

    vec2 uv0 = clamp(v_uv - mv * u_texel_size * u_alpha, vec2(0.0), vec2(1.0));
    vec2 uv1 = clamp(v_uv + mv * u_texel_size * (1.0 - u_alpha), vec2(0.0), vec2(1.0));
    vec3 w0 = texture(u_prev_tex, uv0).rgb;
    vec3 w1 = texture(u_cur_tex,  uv1).rgb;

    float warped_sad = luma(abs(w0 - w1));
    float raw_sad = luma(abs(p0_center - p1_center));

    vec3 linear_mix = mix(p0_center, p1_center, u_alpha);
    vec3 warped_mix = mix(w0, w1, u_alpha);

    float disocc_blend = smoothstep(0.12, 0.36, warped_sad);
    float cut_blend = smoothstep(0.40, 0.65, raw_sad);
    vec3 hard_cut = (u_alpha >= 0.5) ? p1_center : p0_center;
    vec3 res = mix(warped_mix, linear_mix, disocc_blend);
    res = mix(res, hard_cut, cut_blend);
    frag_color = vec4(clamp(res, 0.0, 1.0), 1.0);
}
)GLSL";

inline const char* kDepth3dFragmentShader = R"GLSL(#version 300 es
precision highp float;
uniform sampler2D u_tex;
uniform vec2 u_inv_size;
uniform int u_depth_mode;
uniform float u_strength;
uniform vec2 u_tilt;
in vec2 v_uv;
out vec4 frag_color;

float depth_luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

float estimate_depth(vec2 uv) {
    float persp = mix(0.32, -0.18, clamp(uv.y, 0.0, 1.0));
    vec2 stepUv = u_inv_size * 2.0;
    float lc = depth_luma(texture(u_tex, uv).rgb);
    float l1 = depth_luma(texture(u_tex, clamp(uv + vec2(stepUv.x, 0.0), vec2(0.001), vec2(0.999))).rgb);
    float l2 = depth_luma(texture(u_tex, clamp(uv - vec2(stepUv.x, 0.0), vec2(0.001), vec2(0.999))).rgb);
    float l3 = depth_luma(texture(u_tex, clamp(uv + vec2(0.0, stepUv.y), vec2(0.001), vec2(0.999))).rgb);
    float l4 = depth_luma(texture(u_tex, clamp(uv - vec2(0.0, stepUv.y), vec2(0.001), vec2(0.999))).rgb);
    float lBlur = 0.25 * (l1 + l2 + l3 + l4);
    float pop = clamp((lc - lBlur) * 1.45, -0.10, 0.16);
    float margin = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
    float edgeTaper = smoothstep(0.0, 0.06, margin);
    return clamp((persp + pop) * edgeTaper, -0.25, 0.42);
}

void main() {
    float s = clamp(u_strength, 0.0, 1.0);
    if (u_depth_mode == 1) {
        float d = estimate_depth(v_uv);
        vec2 localShift = vec2(u_tilt.x, -u_tilt.y) * (0.005 + 0.016 * s);
        vec2 shiftedUv = clamp(v_uv + localShift * d, vec2(0.001), vec2(0.999));
        vec3 col = texture(u_tex, shiftedUv).rgb;
        float sheen = clamp((u_tilt.x * (v_uv.x - 0.5) + u_tilt.y * (v_uv.y - 0.5)) * 0.10 * s, -0.05, 0.05) * max(d, 0.0);
        float fgBoost = 1.0 + max(d, 0.0) * 0.06 * s;
        frag_color = vec4(clamp(col * fgBoost + vec3(sheen), 0.0, 1.0), 1.0);
        return;
    }
    if (u_depth_mode == 2) {
        float d = estimate_depth(v_uv);
        float shift = (0.003 + 0.011 * s) * (d - 0.06);
        vec3 leftSrgb = texture(u_tex, clamp(v_uv - vec2(shift, 0.0), vec2(0.001), vec2(0.999))).rgb;
        vec3 rightSrgb = texture(u_tex, clamp(v_uv + vec2(shift, 0.0), vec2(0.001), vec2(0.999))).rgb;
        vec3 leftLin = pow(max(leftSrgb, vec3(0.0)), vec3(2.2));
        vec3 rightLin = pow(max(rightSrgb, vec3(0.0)), vec3(2.2));
        vec3 anaglyphLin;
        anaglyphLin.r = clamp(dot(leftLin, vec3(0.4561, 0.50048, 0.17638)) + dot(rightLin, vec3(-0.04347, -0.08794, -0.00156)), 0.0, 1.0);
        anaglyphLin.g = clamp(dot(leftLin, vec3(-0.04008, -0.03782, -0.01576)) + dot(rightLin, vec3(0.37848, 0.73364, -0.01845)), 0.0, 1.0);
        anaglyphLin.b = clamp(dot(leftLin, vec3(-0.01522, -0.02059, -0.00547)) + dot(rightLin, vec3(-0.07215, -0.11296, 1.2264)), 0.0, 1.0);
        frag_color = vec4(pow(anaglyphLin, vec3(1.0 / 2.2)), 1.0);
        return;
    }
    if (u_depth_mode == 3) {
        if (abs(v_uv.x - 0.5) < max(u_inv_size.x * 1.5, 0.0015)) {
            frag_color = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
        bool rightEye = (v_uv.x >= 0.5);
        vec2 sbsUv = vec2(rightEye ? ((v_uv.x - 0.5) * 2.0) : (v_uv.x * 2.0), v_uv.y);
        float d = estimate_depth(sbsUv);
        float shift = (0.003 + 0.011 * s) * (d - 0.06) * (rightEye ? 1.0 : -1.0);
        vec2 eyeUv = clamp(vec2(sbsUv.x + shift, sbsUv.y), vec2(0.001), vec2(0.999));
        frag_color = vec4(texture(u_tex, eyeUv).rgb, 1.0);
        return;
    }
    frag_color = texture(u_tex, v_uv);
}
)GLSL";

inline const char* kFsr1EasuFragmentShader = R"GLSL(#version 300 es
precision highp float;
uniform sampler2D u_tex;
uniform sampler2D u_prev_tex;
uniform vec2 u_src_size;
uniform vec2 u_inv_src_size;
uniform float u_ghosting;
in vec2 v_uv;
out vec4 frag_color;

vec3 fetch_src(vec2 uv) {
    vec3 c = texture(u_tex, clamp(uv, vec2(0.0), vec2(1.0))).rgb;
    if (u_ghosting > 0.001) {
        vec3 p = texture(u_prev_tex, clamp(uv, vec2(0.0), vec2(1.0))).rgb;
        c = mix(c, p, clamp(u_ghosting * 0.55, 0.0, 0.65));
    }
    return c;
}

float fsr_luma(vec3 c) { return 0.5 * c.g + 0.25 * (c.r + c.b); }

void easu_set(inout vec2 dir, inout float len, vec2 pp, bool biS, bool biT, bool biU, bool biV,
              float lA, float lB, float lC, float lD, float lE) {
    float w = 0.0;
    if (biS) w = (1.0 - pp.x) * (1.0 - pp.y);
    if (biT) w =        pp.x  * (1.0 - pp.y);
    if (biU) w = (1.0 - pp.x) *        pp.y;
    if (biV) w =        pp.x  *        pp.y;
    float dc = lD - lC;
    float cb = lC - lB;
    float lenX = max(abs(dc), abs(cb));
    float dirX = lD - lB;
    dir.x += dirX * w;
    lenX = clamp(abs(dirX) / max(lenX, 1e-5), 0.0, 1.0);
    len += (lenX * lenX) * w;
    float ec = lE - lC;
    float ca = lC - lA;
    float lenY = max(abs(ec), abs(ca));
    float dirY = lE - lA;
    dir.y += dirY * w;
    lenY = clamp(abs(dirY) / max(lenY, 1e-5), 0.0, 1.0);
    len += (lenY * lenY) * w;
}

void easu_tap(inout vec3 aC, inout float aW, vec2 off, vec2 dir, vec2 len2, float lob, float clp, vec3 c) {
    vec2 v;
    v.x = (off.x * ( dir.x)) + (off.y * dir.y);
    v.y = (off.x * (-dir.y)) + (off.y * dir.x);
    v *= len2;
    float d2 = min(dot(v, v), clp);
    float wB = (2.0 / 5.0) * d2 - 1.0;
    float wA = lob * d2 - 1.0;
    wB *= wB;
    wA *= wA;
    wB = (25.0 / 16.0) * wB - (25.0 / 16.0 - 1.0);
    float w = wB * wA;
    aC += c * w;
    aW += w;
}

void main() {
    vec2 pp = v_uv * u_src_size - 0.5;
    vec2 fp = floor(pp);
    pp -= fp;
    vec2 p0 = (fp + 0.5) * u_inv_src_size;
    vec3 b = fetch_src(p0 + vec2( 0.0, -1.0) * u_inv_src_size);
    vec3 c = fetch_src(p0 + vec2( 1.0, -1.0) * u_inv_src_size);
    vec3 e = fetch_src(p0 + vec2(-1.0,  0.0) * u_inv_src_size);
    vec3 f = fetch_src(p0 + vec2( 0.0,  0.0) * u_inv_src_size);
    vec3 g = fetch_src(p0 + vec2( 1.0,  0.0) * u_inv_src_size);
    vec3 h = fetch_src(p0 + vec2( 2.0,  0.0) * u_inv_src_size);
    vec3 i = fetch_src(p0 + vec2(-1.0,  1.0) * u_inv_src_size);
    vec3 j = fetch_src(p0 + vec2( 0.0,  1.0) * u_inv_src_size);
    vec3 k = fetch_src(p0 + vec2( 1.0,  1.0) * u_inv_src_size);
    vec3 l = fetch_src(p0 + vec2( 2.0,  1.0) * u_inv_src_size);
    vec3 n = fetch_src(p0 + vec2( 0.0,  2.0) * u_inv_src_size);
    vec3 o = fetch_src(p0 + vec2( 1.0,  2.0) * u_inv_src_size);
    vec2 dir = vec2(0.0);
    float len = 0.0;
    easu_set(dir, len, pp, true,  false, false, false, fsr_luma(b), fsr_luma(e), fsr_luma(f), fsr_luma(g), fsr_luma(j));
    easu_set(dir, len, pp, false, true,  false, false, fsr_luma(c), fsr_luma(f), fsr_luma(g), fsr_luma(h), fsr_luma(k));
    easu_set(dir, len, pp, false, false, true,  false, fsr_luma(f), fsr_luma(i), fsr_luma(j), fsr_luma(k), fsr_luma(n));
    easu_set(dir, len, pp, false, false, false, true,  fsr_luma(g), fsr_luma(j), fsr_luma(k), fsr_luma(l), fsr_luma(o));
    float dirR = dot(dir, dir);
    dir = (dirR < (1.0 / 32768.0)) ? vec2(1.0, 0.0) : (dir * inversesqrt(dirR));
    len = len * 0.5;
    len *= len;
    float stretch = 1.0 / max(abs(dir.x), abs(dir.y));
    vec2 len2 = vec2(1.0 + (stretch - 1.0) * len, 1.0 - 0.5 * len);
    float lob = 0.5 + (0.29 - 0.5) * len;
    float clp = 1.0 / lob;
    vec3 min4 = min(min(f, g), min(j, k));
    vec3 max4 = max(max(f, g), max(j, k));
    vec3 aC = vec3(0.0);
    float aW = 0.0;
    easu_tap(aC, aW, vec2( 0.0, -1.0) - pp, dir, len2, lob, clp, b);
    easu_tap(aC, aW, vec2( 1.0, -1.0) - pp, dir, len2, lob, clp, c);
    easu_tap(aC, aW, vec2(-1.0,  0.0) - pp, dir, len2, lob, clp, e);
    easu_tap(aC, aW, vec2( 0.0,  0.0) - pp, dir, len2, lob, clp, f);
    easu_tap(aC, aW, vec2( 1.0,  0.0) - pp, dir, len2, lob, clp, g);
    easu_tap(aC, aW, vec2( 2.0,  0.0) - pp, dir, len2, lob, clp, h);
    easu_tap(aC, aW, vec2(-1.0,  1.0) - pp, dir, len2, lob, clp, i);
    easu_tap(aC, aW, vec2( 0.0,  1.0) - pp, dir, len2, lob, clp, j);
    easu_tap(aC, aW, vec2( 1.0,  1.0) - pp, dir, len2, lob, clp, k);
    easu_tap(aC, aW, vec2( 2.0,  1.0) - pp, dir, len2, lob, clp, l);
    easu_tap(aC, aW, vec2( 0.0,  2.0) - pp, dir, len2, lob, clp, n);
    easu_tap(aC, aW, vec2( 1.0,  2.0) - pp, dir, len2, lob, clp, o);
    frag_color = vec4(clamp(aC / max(aW, 1e-5), min4, max4), 1.0);
}
)GLSL";

inline const char* kFsr3TemporalFragmentShader = R"GLSL(#version 300 es
precision highp float;
uniform sampler2D u_tex;
uniform sampler2D u_prev_tex;
uniform sampler2D u_history_tex;
uniform vec2 u_src_size;
uniform vec2 u_inv_src_size;
uniform vec2 u_inv_stage_size;
uniform vec2 u_jitter;
uniform float u_reset_history;
uniform float u_ghosting;
in vec2 v_uv;
out vec4 frag_color;

float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

vec3 rgb_to_ycocg(vec3 c) {
    return vec3(dot(c, vec3(0.25, 0.50, 0.25)),
                dot(c, vec3(0.50, 0.00, -0.50)),
                dot(c, vec3(-0.25, 0.50, -0.25)));
}

vec3 ycocg_to_rgb(vec3 ycc) {
    float tmp = ycc.x - ycc.z;
    return clamp(vec3(tmp + ycc.y, ycc.x + ycc.z, tmp - ycc.y), 0.0, 1.0);
}

vec3 clip_aabb(vec3 aabb_min, vec3 aabb_max, vec3 hist) {
    vec3 p_clip = 0.5 * (aabb_max + aabb_min);
    vec3 e_clip = 0.5 * (aabb_max - aabb_min) + vec3(1e-5);
    vec3 v_clip = hist - p_clip;
    vec3 a_unit = abs(v_clip / e_clip);
    float ma_unit = max(a_unit.x, max(a_unit.y, a_unit.z));
    return (ma_unit > 1.0) ? (p_clip + v_clip / ma_unit) : hist;
}

void main() {
    vec2 p = v_uv * u_src_size + u_jitter;
    vec2 pf = floor(p - 0.5) + 0.5;
    vec2 d = p - pf;
    vec2 tex_center = clamp(pf * u_inv_src_size, vec2(0.0), vec2(1.0));
    vec3 s_c  = texture(u_tex, tex_center).rgb;
    vec3 s_l  = texture(u_tex, clamp(tex_center + vec2(-u_inv_src_size.x, 0.0), vec2(0.0), vec2(1.0))).rgb;
    vec3 s_r  = texture(u_tex, clamp(tex_center + vec2( u_inv_src_size.x, 0.0), vec2(0.0), vec2(1.0))).rgb;
    vec3 s_u  = texture(u_tex, clamp(tex_center + vec2(0.0, -u_inv_src_size.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 s_d  = texture(u_tex, clamp(tex_center + vec2(0.0,  u_inv_src_size.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 s_lu = texture(u_tex, clamp(tex_center + vec2(-u_inv_src_size.x, -u_inv_src_size.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 s_ru = texture(u_tex, clamp(tex_center + vec2( u_inv_src_size.x, -u_inv_src_size.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 s_ld = texture(u_tex, clamp(tex_center + vec2(-u_inv_src_size.x,  u_inv_src_size.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 s_rd = texture(u_tex, clamp(tex_center + vec2( u_inv_src_size.x,  u_inv_src_size.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 p_c = texture(u_prev_tex, clamp(v_uv, vec2(0.0), vec2(1.0))).rgb;
    if (u_ghosting > 0.001) {
        s_c = mix(s_c, p_c, clamp(u_ghosting * 0.55, 0.0, 0.65));
    }
    vec3 wx = vec3(0.5 * d.x * (d.x - 1.0), 1.0 - d.x * d.x, 0.5 * d.x * (d.x + 1.0));
    vec3 wy = vec3(0.5 * d.y * (d.y - 1.0), 1.0 - d.y * d.y, 0.5 * d.y * (d.y + 1.0));
    vec3 nmin = min(s_c, min(min(s_l, s_r), min(s_u, s_d)));
    vec3 nmax = max(s_c, max(max(s_l, s_r), max(s_u, s_d)));
    vec3 current_rgb = clamp(s_c * (wx.y + wy.y - 1.0) + s_l * wx.x + s_r * wx.z + s_u * wy.x + s_d * wy.z, nmin, nmax);
    if (u_reset_history > 0.5) {
        frag_color = vec4(current_rgb, 1.0);
        return;
    }
    vec3 y0 = rgb_to_ycocg(s_c), y1 = rgb_to_ycocg(s_l), y2 = rgb_to_ycocg(s_r);
    vec3 y3 = rgb_to_ycocg(s_u), y4 = rgb_to_ycocg(s_d), y5 = rgb_to_ycocg(s_lu);
    vec3 y6 = rgb_to_ycocg(s_ru), y7 = rgb_to_ycocg(s_ld), y8 = rgb_to_ycocg(s_rd);
    vec3 mu = (y0 + y1 + y2 + y3 + y4 + y5 + y6 + y7 + y8) / 9.0;
    vec3 m2 = (y0*y0 + y1*y1 + y2*y2 + y3*y3 + y4*y4 + y5*y5 + y6*y6 + y7*y7 + y8*y8) / 9.0;
    vec3 sigma = sqrt(max(m2 - mu * mu, vec3(0.0)));
    float it = luma(s_c) - luma(p_c);
    vec2 mv = vec2(0.0);
    if (abs(it) > 0.018) {
        float ix = 0.5 * (luma(s_r) - luma(s_l));
        float iy = 0.5 * (luma(s_d) - luma(s_u));
        mv = clamp(vec2(-it * ix, -it * iy) / (ix * ix + iy * iy + 0.0035), vec2(-3.5), vec2(3.5));
    }
    vec2 hist_uv = v_uv - mv * u_inv_src_size;
    bool in_bounds = all(greaterThanEqual(hist_uv, vec2(0.0))) && all(lessThanEqual(hist_uv, vec2(1.0)));
    vec3 hist_rgb = texture(u_history_tex, clamp(hist_uv, vec2(0.0), vec2(1.0))).rgb;
    vec3 hist_clipped = ycocg_to_rgb(clip_aabb(mu - 1.15 * sigma, mu + 1.15 * sigma, rgb_to_ycocg(hist_rgb)));
    float local_contrast = max(nmax.r, max(nmax.g, nmax.b)) - min(nmin.r, min(nmin.g, nmin.b));
    float reactive_mask = clamp((length(s_c - p_c) * 2.4 + local_contrast * 0.30) * 0.85, 0.0, 0.92);
    float disocc = luma(abs(current_rgb - hist_rgb));
    float hist_weight = in_bounds
        ? (0.76 * (1.0 - smoothstep(0.07, 0.30, disocc)) * (1.0 - 0.35 * clamp(length(mv) * 0.25, 0.0, 1.0)) * (1.0 - reactive_mask))
        : 0.0;
    frag_color = vec4(clamp(mix(current_rgb, hist_clipped, hist_weight), 0.0, 1.0), 1.0);
}
)GLSL";

inline const char* kFsrRcasFragmentShader = R"GLSL(#version 300 es
precision highp float;
uniform sampler2D u_tex;
uniform vec2 u_inv_tex_size;
uniform float u_sharpness;
uniform float u_color_correction_strength;
uniform vec3 u_red_color;
uniform vec3 u_green_color;
uniform vec3 u_blue_color;
uniform float u_input_gamma;
in vec2 v_uv;
out vec4 frag_color;

float fsr_luma(vec3 c) { return 0.5 * c.g + 0.25 * (c.r + c.b); }

void main() {
    vec3 b = texture(u_tex, clamp(v_uv + vec2( 0.0, -u_inv_tex_size.y), vec2(0.0), vec2(1.0))).rgb;
    vec3 d = texture(u_tex, clamp(v_uv + vec2(-u_inv_tex_size.x,  0.0), vec2(0.0), vec2(1.0))).rgb;
    vec3 e = texture(u_tex, clamp(v_uv, vec2(0.0), vec2(1.0))).rgb;
    vec3 f = texture(u_tex, clamp(v_uv + vec2( u_inv_tex_size.x,  0.0), vec2(0.0), vec2(1.0))).rgb;
    vec3 h = texture(u_tex, clamp(v_uv + vec2( 0.0,  u_inv_tex_size.y), vec2(0.0), vec2(1.0))).rgb;
    float bL = fsr_luma(b), dL = fsr_luma(d), eL = fsr_luma(e), fL = fsr_luma(f), hL = fsr_luma(h);
    float mnL = min(min(bL, dL), min(fL, hL));
    float mxL = max(max(bL, dL), max(fL, hL));
    float nz = clamp(abs(0.25 * (bL + dL + fL + hL) - eL) / max(max(mxL, eL) - min(mnL, eL), 1e-5), 0.0, 1.0);
    nz = -0.5 * nz + 1.0;
    vec3 mn4 = min(min(b, d), min(f, h));
    vec3 mx4 = max(max(b, d), max(f, h));
    vec3 hitMin = min(mn4, e) / max(4.0 * mx4, vec3(1e-5));
    vec3 hitMax = (vec3(1.0) - max(mx4, e)) / max(4.0 * (vec3(1.0) - mn4), vec3(1e-5));
    vec3 lobeRGB = max(-vec3(0.1875), -min(hitMin, hitMax));
    float lobe = max(lobeRGB.r, max(lobeRGB.g, lobeRGB.b)) * clamp(u_sharpness, 0.0, 1.0) * nz;
    vec3 res = clamp((lobe * (b + d + f + h) + e) / (4.0 * lobe + 1.0), 0.0, 1.0);
    if (u_color_correction_strength > 0.001) {
        vec3 lin = pow(max(res, vec3(1e-5)), vec3(u_input_gamma));
        vec3 corrected = pow(clamp(lin.r * u_red_color + lin.g * u_green_color + lin.b * u_blue_color, 1e-5, 1.0), vec3(1.0 / 2.2));
        res = mix(res, corrected, u_color_correction_strength);
    }
    frag_color = vec4(res, 1.0);
}
)GLSL";

} // namespace storm::gles_shaders
