#include "storm_internal.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace storm {

namespace {

inline uint8_t clamp_u8(float v) {
    if (v <= 0.0f) return 0;
    if (v >= 255.0f) return 255;
    return static_cast<uint8_t>(v + 0.5f);
}

struct ColorLutTables {
    float pow_16[256];
    float pow_22[256];
    float pow_32[256];
    float inv_16[4097];
    float inv_22[4097];

    ColorLutTables() {
        for (int i = 0; i < 256; ++i) {
            const double x = static_cast<double>(i) / 255.0;
            pow_16[i] = static_cast<float>(std::pow(x, 1.6));
            pow_22[i] = static_cast<float>(std::pow(x, 2.2));
            pow_32[i] = static_cast<float>(std::pow(x, 3.2));
        }
        for (int i = 0; i <= 4096; ++i) {
            const double x = std::clamp(static_cast<double>(i) / 4095.0, 0.0, 1.0);
            inv_16[i] = static_cast<float>(std::pow(x, 1.0 / 1.6) * 255.0);
            inv_22[i] = static_cast<float>(std::pow(x, 1.0 / 2.2) * 255.0);
        }
    }
};

const ColorLutTables& get_color_luts() {
    static const ColorLutTables kLuts;
    return kLuts;
}

inline float lookup_inv_lut(const float* inv_lut, float x) {
    const float clamped = std::clamp(x, 0.0f, 1.0f) * 4095.0f;
    const int idx = static_cast<int>(clamped);
    const float frac = clamped - static_cast<float>(idx);
    return inv_lut[idx] + (inv_lut[idx + 1] - inv_lut[idx]) * frac;
}

inline uint32_t pack_px(uint8_t r, uint8_t g, uint8_t b, int pixel_format) {
    if (pixel_format == STORM_PIXEL_FORMAT_BGRA8888) {
        return (0xFFu << 24) | (static_cast<uint32_t>(r) << 16) |
               (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(b);
    }
    return (0xFFu << 24) | (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
}

inline void unpack_rgba(uint32_t px, uint8_t& r, uint8_t& g, uint8_t& b) {
    r = static_cast<uint8_t>(px & 0xFFu);
    g = static_cast<uint8_t>((px >> 8) & 0xFFu);
    b = static_cast<uint8_t>((px >> 16) & 0xFFu);
}

inline size_t rgb555_key(uint32_t px) {
    return static_cast<size_t>(((px & 0xF8u) >> 3) | (((px >> 8) & 0xF8u) << 2) | (((px >> 16) & 0xF8u) << 7));
}

void apply_color_correction(uint8_t& r, uint8_t& g, uint8_t& b, int mode, bool is_gba) {
    if (mode == STORM_COLOR_CORRECTION_DISABLED) {
        return;
    }

    const ColorLutTables& luts = get_color_luts();

    if (mode == STORM_COLOR_CORRECTION_GBA_AGB_AGS || (is_gba && mode != STORM_COLOR_CORRECTION_CORRECT_CURVES)) {
        const float* in_lut = is_gba ? luts.pow_32 : luts.pow_22;
        const float luminance = (mode == STORM_COLOR_CORRECTION_LOW_CONTRAST) ? 0.85f : 0.94f;
        const float lr = in_lut[r] * luminance;
        const float lg = in_lut[g] * luminance;
        const float lb = in_lut[b] * luminance;

        const float cr = 0.82f * lr + 0.125f * lg + 0.195f * lb;
        const float cg = 0.24f * lr + 0.665f * lg + 0.075f * lb;
        const float cb = -0.06f * lr + 0.21f * lg + 0.73f * lb;

        r = clamp_u8(lookup_inv_lut(luts.inv_22, cr));
        g = clamp_u8(lookup_inv_lut(luts.inv_22, cg));
        b = clamp_u8(lookup_inv_lut(luts.inv_22, cb));
        return;
    }

    static const uint8_t curve_cgb[32] = {
        0,6,12,20,28,36,45,56,66,76,88,100,113,125,137,149,
        161,172,182,192,202,210,218,225,232,238,243,247,250,252,254,255
    };
    static const uint8_t curve_agb[32] = {
        0,3,8,14,20,26,33,40,47,54,62,70,78,86,94,103,
        112,120,129,138,147,157,166,176,185,195,205,215,225,235,245,255
    };
    const uint8_t* curve = is_gba ? curve_agb : curve_cgb;
    const uint8_t cr = curve[r >> 3];
    const uint8_t cg = curve[g >> 3];
    const uint8_t cb = curve[b >> 3];

    if (mode == STORM_COLOR_CORRECTION_CORRECT_CURVES) {
        r = cr; g = cg; b = cb;
        return;
    }

    const bool use_16 = (mode < STORM_COLOR_CORRECTION_REDUCE_CONTRAST);
    const float* pow_lut = use_16 ? luts.pow_16 : luts.pow_22;
    const float* inv_lut = use_16 ? luts.inv_16 : luts.inv_22;
    float new_g = lookup_inv_lut(inv_lut, (pow_lut[cg] * 3.0f + pow_lut[cb]) * 0.25f);
    float new_r = static_cast<float>(cr);
    float new_b = static_cast<float>(cb);

    if (mode == STORM_COLOR_CORRECTION_REDUCE_CONTRAST) {
        const float nr = new_r * (15.0f / 16.0f) + (new_g + new_b) / 32.0f;
        const float ng = new_g * (15.0f / 16.0f) + (new_r + new_b) / 32.0f;
        const float nb = new_b * (15.0f / 16.0f) + (new_r + new_g) / 32.0f;
        new_r = nr * (220.0f - 40.0f) / 255.0f + 40.0f;
        new_g = ng * (224.0f - 36.0f) / 255.0f + 36.0f;
        new_b = nb * (216.0f - 32.0f) / 255.0f + 32.0f;
    } else if (mode == STORM_COLOR_CORRECTION_LOW_CONTRAST) {
        const float nr = new_r * (13.0f / 16.0f) + (new_g + new_b) * (3.0f / 32.0f);
        const float ng = new_g * (13.0f / 16.0f) + (new_r + new_b) * (3.0f / 32.0f);
        const float nb = new_b * (13.0f / 16.0f) + (new_r + new_g) * (3.0f / 32.0f);
        new_r = nr * (205.0f - 48.0f) / 255.0f + 48.0f;
        new_g = ng * (208.0f - 44.0f) / 255.0f + 44.0f;
        new_b = nb * (200.0f - 40.0f) / 255.0f + 40.0f;
    } else if (mode == STORM_COLOR_CORRECTION_MODERN_BOOST) {
        new_r = std::min(255.0f, new_r * 1.08f);
        new_g = std::min(255.0f, new_g * 1.08f);
        new_b = std::min(255.0f, new_b * 1.08f);
    } else if (mode == STORM_COLOR_CORRECTION_MODERN_ACCURATE) {
        new_r = new_r * 0.92f + new_g * 0.08f;
        new_g = new_g * 0.88f + new_b * 0.12f;
        new_b = new_b * 0.90f + new_g * 0.10f;
    }

    r = clamp_u8(new_r);
    g = clamp_u8(new_g);
    b = clamp_u8(new_b);
}

} // namespace

void VideoPostProcessor::reset() {
    prev_frame.clear();
    prev_w = 0;
    prev_h = 0;
}

void VideoPostProcessor::ensure_lut(int cc_mode, bool is_gba, int pixel_format) {
    if (!rgb555_lut.empty() &&
        lut_cc_mode == cc_mode &&
        lut_is_gba == is_gba &&
        lut_pixel_format == pixel_format) {
        return;
    }
    lut_cc_mode = cc_mode;
    lut_is_gba = is_gba;
    lut_pixel_format = pixel_format;
    rgb555_lut.resize(32768);
    for (int b5 = 0; b5 < 32; ++b5) {
        const uint8_t b8 = static_cast<uint8_t>((b5 << 3) | (b5 >> 2));
        for (int g5 = 0; g5 < 32; ++g5) {
            const uint8_t g8 = static_cast<uint8_t>((g5 << 3) | (g5 >> 2));
            for (int r5 = 0; r5 < 32; ++r5) {
                uint8_t r = static_cast<uint8_t>((r5 << 3) | (r5 >> 2));
                uint8_t g = g8;
                uint8_t b = b8;
                apply_color_correction(r, g, b, cc_mode, is_gba);
                const size_t key = static_cast<size_t>(r5 | (g5 << 5) | (b5 << 10));
                rgb555_lut[key] = pack_px(r, g, b, pixel_format);
            }
        }
    }
}

void VideoPostProcessor::process_frame(const uint32_t* src_rgba, int w, int h,
                                       int color_correction_mode,
                                       int ghosting_pct,
                                       int video_filter,
                                       bool is_gba,
                                       uint32_t* dst, int dst_stride_px, int pixel_format,
                                       bool use_simd) {
    if (!src_rgba || !dst || w <= 0 || h <= 0) return;
    if (dst_stride_px < w) dst_stride_px = w;

    const int ghost_alpha = std::clamp(ghosting_pct, 0, 100) * 140 / 100;
    const bool sw_scan = (video_filter == STORM_VIDEO_FILTER_CRT_SCANLINES);
    const bool sw_bilin = (video_filter == STORM_VIDEO_FILTER_BILINEAR);

    // Fast Path 1: Zero ghosting, no color correction, GPU handles shader pass
    if (ghost_alpha == 0 && color_correction_mode == STORM_COLOR_CORRECTION_DISABLED && !sw_scan && !sw_bilin) {
        if (pixel_format == STORM_PIXEL_FORMAT_RGBA8888) {
            if (dst_stride_px == w) {
                std::memcpy(dst, src_rgba, static_cast<size_t>(w) * static_cast<size_t>(h) * sizeof(uint32_t));
            } else {
                for (int y = 0; y < h; ++y) {
                    std::memcpy(dst + static_cast<size_t>(y) * dst_stride_px,
                                src_rgba + static_cast<size_t>(y) * w,
                                static_cast<size_t>(w) * sizeof(uint32_t));
                }
            }
        } else {
            if (dst_stride_px == w) {
                StormCompiler::swizzle_rgba_to_bgra(src_rgba, dst, w * h, use_simd);
            } else {
                for (int y = 0; y < h; ++y) {
                    StormCompiler::swizzle_rgba_to_bgra(src_rgba + static_cast<size_t>(y) * w,
                                                        dst + static_cast<size_t>(y) * dst_stride_px,
                                                        w, use_simd);
                }
            }
        }
        return;
    }

    // Fast Path 2: Zero ghosting + Color Correction via 128 KiB cached RGB555 LUT (single pass)
    if (ghost_alpha == 0 && !sw_scan && !sw_bilin) {
        ensure_lut(color_correction_mode, is_gba, pixel_format);
        const uint32_t* lut = rgb555_lut.data();
        if (dst_stride_px == w) {
            StormCompiler::apply_rgb555_lut_row(src_rgba, dst, w * h, lut, use_simd);
        } else {
            for (int y = 0; y < h; ++y) {
                StormCompiler::apply_rgb555_lut_row(src_rgba + static_cast<size_t>(y) * w,
                                                    dst + static_cast<size_t>(y) * dst_stride_px,
                                                    w, lut, use_simd);
            }
        }
        return;
    }

    const size_t total = static_cast<size_t>(w) * static_cast<size_t>(h);
    if (ghost_alpha > 0 && (prev_w != w || prev_h != h || prev_frame.size() != total)) {
        prev_frame.assign(src_rgba, src_rgba + total);
        prev_w = w;
        prev_h = h;
    }

    // Fast Path 3: SIMD LCD ghosting without color correction / software filter
    if (ghost_alpha > 0 && color_correction_mode == STORM_COLOR_CORRECTION_DISABLED && !sw_scan && !sw_bilin) {
        const bool bgra_out = (pixel_format == STORM_PIXEL_FORMAT_BGRA8888);
        if (dst_stride_px == w) {
            StormCompiler::blend_ghosting_row(src_rgba, prev_frame.data(), dst, static_cast<int>(total),
                                              ghost_alpha, bgra_out, use_simd);
        } else {
            for (int y = 0; y < h; ++y) {
                StormCompiler::blend_ghosting_row(src_rgba + static_cast<size_t>(y) * w,
                                                  prev_frame.data() + static_cast<size_t>(y) * w,
                                                  dst + static_cast<size_t>(y) * dst_stride_px,
                                                  w, ghost_alpha, bgra_out, use_simd);
            }
        }
        return;
    }

    // General Path (LCD ghosting + Color Correction / software scanline or bilinear fallback)
    const bool use_lut = (color_correction_mode != STORM_COLOR_CORRECTION_DISABLED);
    if (use_lut) {
        ensure_lut(color_correction_mode, is_gba, STORM_PIXEL_FORMAT_RGBA8888);
    }
    const uint32_t* lut = use_lut ? rgb555_lut.data() : nullptr;

    for (int y = 0; y < h; ++y) {
        const uint32_t* srow = src_rgba + static_cast<size_t>(y) * w;
        uint32_t* prow = (ghost_alpha > 0) ? (prev_frame.data() + static_cast<size_t>(y) * w) : nullptr;
        uint32_t* drow = dst + static_cast<size_t>(y) * dst_stride_px;

        for (int x = 0; x < w; ++x) {
            uint32_t c = srow[x];
            if (ghost_alpha > 0) {
                uint8_t r, g, b, pr, pg, pb;
                unpack_rgba(c, r, g, b);
                unpack_rgba(prow[x], pr, pg, pb);
                r = static_cast<uint8_t>((r * (256 - ghost_alpha) + pr * ghost_alpha) >> 8);
                g = static_cast<uint8_t>((g * (256 - ghost_alpha) + pg * ghost_alpha) >> 8);
                b = static_cast<uint8_t>((b * (256 - ghost_alpha) + pb * ghost_alpha) >> 8);
                c = 0xFF000000u | (static_cast<uint32_t>(b) << 16) | (static_cast<uint32_t>(g) << 8) | r;
                prow[x] = c;
            }
            if (lut) {
                c = lut[rgb555_key(c)];
            }
            uint8_t r, g, b;
            unpack_rgba(c, r, g, b);
            if (sw_scan && (y & 1)) {
                r = static_cast<uint8_t>((r * 224) >> 8);
                g = static_cast<uint8_t>((g * 224) >> 8);
                b = static_cast<uint8_t>((b * 224) >> 8);
            } else if (sw_bilin && x + 1 < w) {
                uint32_t nc = srow[x + 1];
                if (lut) nc = lut[rgb555_key(nc)];
                uint8_t nr, ng, nb;
                unpack_rgba(nc, nr, ng, nb);
                r = static_cast<uint8_t>((r * 3 + nr) >> 2);
                g = static_cast<uint8_t>((g * 3 + ng) >> 2);
                b = static_cast<uint8_t>((b * 3 + nb) >> 2);
            }
            drow[x] = pack_px(r, g, b, pixel_format);
        }
    }
}

} // namespace storm

extern "C" STORM_N64_API int storm_n64_render_postprocess_preview(
    const int32_t* src_argb, int src_w, int src_h,
    int display_mode, int color_correction_mode, float cc_strength,
    int fsr_mode, float rcas_sharpness, int fsr_quality,
    int depth_3d_mode, float depth_3d_strength,
    int32_t* dst_argb, int dst_w, int dst_h) {
    (void)fsr_mode;
    (void)rcas_sharpness;
    (void)fsr_quality;
    (void)depth_3d_strength;
    if (!src_argb || !dst_argb || src_w <= 0 || src_h <= 0 || dst_w <= 0 || dst_h <= 0) return -1;

    const float eff_cc = (color_correction_mode == STORM_COLOR_CORRECTION_DISABLED)
        ? 0.0f : std::clamp(cc_strength, 0.0f, 1.0f);
    const bool use_linear = (display_mode == STORM_VIDEO_FILTER_BILINEAR ||
                             display_mode == STORM_VIDEO_FILTER_SHARP_BILINEAR ||
                             display_mode == STORM_VIDEO_FILTER_FSR1 ||
                             display_mode == STORM_VIDEO_FILTER_FSR3);

    for (int y = 0; y < dst_h; ++y) {
        const float fy = (static_cast<float>(y) + 0.5f) * static_cast<float>(src_h) / static_cast<float>(dst_h) - 0.5f;
        const int y0 = std::clamp(static_cast<int>(std::floor(fy)), 0, src_h - 1);
        const int y1 = std::min(y0 + 1, src_h - 1);
        const float wy = std::clamp(fy - static_cast<float>(y0), 0.0f, 1.0f);

        for (int x = 0; x < dst_w; ++x) {
            const float fx = (static_cast<float>(x) + 0.5f) * static_cast<float>(src_w) / static_cast<float>(dst_w) - 0.5f;
            uint32_t argb = 0;
            if (!use_linear) {
                const int sx = std::clamp(static_cast<int>(fx + 0.5f), 0, src_w - 1);
                const int sy = std::clamp(static_cast<int>(fy + 0.5f), 0, src_h - 1);
                argb = static_cast<uint32_t>(src_argb[sy * src_w + sx]);
            } else {
                const int x0 = std::clamp(static_cast<int>(std::floor(fx)), 0, src_w - 1);
                const int x1 = std::min(x0 + 1, src_w - 1);
                const float wx = std::clamp(fx - static_cast<float>(x0), 0.0f, 1.0f);
                const uint32_t c00 = static_cast<uint32_t>(src_argb[y0 * src_w + x0]);
                const uint32_t c10 = static_cast<uint32_t>(src_argb[y0 * src_w + x1]);
                const uint32_t c01 = static_cast<uint32_t>(src_argb[y1 * src_w + x0]);
                const uint32_t c11 = static_cast<uint32_t>(src_argb[y1 * src_w + x1]);
                auto lerp_ch = [&](int shift) -> uint32_t {
                    const float p00 = static_cast<float>((c00 >> shift) & 0xFFu);
                    const float p10 = static_cast<float>((c10 >> shift) & 0xFFu);
                    const float p01 = static_cast<float>((c01 >> shift) & 0xFFu);
                    const float p11 = static_cast<float>((c11 >> shift) & 0xFFu);
                    const float top = p00 + (p10 - p00) * wx;
                    const float bot = p01 + (p11 - p01) * wx;
                    return static_cast<uint32_t>(std::clamp(static_cast<int>(top + (bot - top) * wy + 0.5f), 0, 255));
                };
                argb = 0xFF000000u | (lerp_ch(16) << 16) | (lerp_ch(8) << 8) | lerp_ch(0);
            }

            uint8_t r = static_cast<uint8_t>((argb >> 16) & 0xFFu);
            uint8_t g = static_cast<uint8_t>((argb >> 8) & 0xFFu);
            uint8_t b = static_cast<uint8_t>(argb & 0xFFu);
            if (eff_cc > 0.001f) {
                uint8_t cr = r, cg = g, cb = b;
                storm::apply_color_correction(cr, cg, cb, color_correction_mode, false);
                r = storm::clamp_u8(r + (cr - r) * eff_cc);
                g = storm::clamp_u8(g + (cg - g) * eff_cc);
                b = storm::clamp_u8(b + (cb - b) * eff_cc);
            }
            if (display_mode == STORM_VIDEO_FILTER_CRT_SCANLINES && (y & 1) == 1) {
                r = static_cast<uint8_t>((r * 185u) >> 8);
                g = static_cast<uint8_t>((g * 185u) >> 8);
                b = static_cast<uint8_t>((b * 185u) >> 8);
            } else if (depth_3d_mode == 2) {
                g = static_cast<uint8_t>((g * 210u) >> 8);
            }
            dst_argb[y * dst_w + x] = static_cast<int32_t>(
                0xFF000000u | (static_cast<uint32_t>(r) << 16) | (static_cast<uint32_t>(g) << 8) | b);
        }
    }
    return 0;
}
