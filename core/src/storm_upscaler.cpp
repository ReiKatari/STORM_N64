#include "storm_internal.hpp"
#include <algorithm>
#include <cstdint>
#include <cstring>

#if defined(__AVX2__)
#include <immintrin.h>
#elif defined(__ARM_NEON) || defined(__aarch64__)
#include <arm_neon.h>
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
#include <emmintrin.h>
#endif

namespace storm {

namespace {

inline int y_luma(uint32_t c) {
    const int r = static_cast<int>(c & 0xFFu);
    const int g = static_cast<int>((c >> 8) & 0xFFu);
    const int b = static_cast<int>((c >> 16) & 0xFFu);
    return (r * 306 + g * 601 + b * 117) >> 10;
}

inline int color_dist(uint32_t a, uint32_t b) {
    if (a == b) return 0;
    const int dr = static_cast<int>(a & 0xFFu) - static_cast<int>(b & 0xFFu);
    const int dg = static_cast<int>((a >> 8) & 0xFFu) - static_cast<int>((b >> 8) & 0xFFu);
    const int db = static_cast<int>((a >> 16) & 0xFFu) - static_cast<int>((b >> 16) & 0xFFu);
    const int dy = (dr * 306 + dg * 601 + db * 117) >> 10;
    const int dcb = (db - dy) >> 1;
    const int dcr = (dr - dy) >> 1;
    return (std::abs(dy) << 2) + ((std::abs(dcb) + std::abs(dcr)) << 1);
}

inline bool similar(uint32_t a, uint32_t b, int thresh = 68) {
    return (a == b) || (color_dist(a, b) <= thresh);
}

inline uint32_t blend_rgba(uint32_t a, uint32_t b, int w_b_256) {
    const int w_a = 256 - w_b_256;
    const uint32_t r = (((a & 0xFFu) * w_a + (b & 0xFFu) * w_b_256) >> 8) & 0xFFu;
    const uint32_t g = ((((a >> 8) & 0xFFu) * w_a + ((b >> 8) & 0xFFu) * w_b_256) >> 8) & 0xFFu;
    const uint32_t bl = ((((a >> 16) & 0xFFu) * w_a + ((b >> 16) & 0xFFu) * w_b_256) >> 8) & 0xFFu;
    return 0xFF000000u | (bl << 16) | (g << 8) | r;
}

inline uint32_t scale_rgb_mul(uint32_t c, int mr, int mg, int mb) {
    const int r = std::min(255, ((static_cast<int>(c & 0xFFu) * mr) >> 8));
    const int g = std::min(255, ((static_cast<int>((c >> 8) & 0xFFu) * mg) >> 8));
    const int b = std::min(255, ((static_cast<int>((c >> 16) & 0xFFu) * mb) >> 8));
    return 0xFF000000u | (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
}

inline uint32_t sample_clamped(const uint32_t* src, int w, int h, int x, int y) {
    x = std::clamp(x, 0, w - 1);
    y = std::clamp(y, 0, h - 1);
    return src[y * w + x];
}

void upscale_nearest_scalar(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px) {
    const int dw = sw * scale;
    const size_t row_bytes = static_cast<size_t>(dw) * sizeof(uint32_t);
    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        uint32_t* drow0 = dst + (y * scale) * dst_stride_px;
        for (int x = 0; x < sw; ++x) {
            const uint32_t c = srow[x];
            uint32_t* block = drow0 + x * scale;
            for (int sx = 0; sx < scale; ++sx) {
                block[sx] = c;
            }
        }
        for (int sy = 1; sy < scale; ++sy) {
            std::memcpy(drow0 + static_cast<size_t>(sy) * dst_stride_px, drow0, row_bytes);
        }
    }
}

void upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, bool use_simd = true) {
    if (!use_simd) {
        upscale_nearest_scalar(src, sw, sh, scale, dst, dst_stride_px);
        return;
    }
    const int dw = sw * scale;
    const size_t row_bytes = static_cast<size_t>(dw) * sizeof(uint32_t);
    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        uint32_t* drow0 = dst + (y * scale) * dst_stride_px;
        if (scale == 2) {
            int x = 0;
#if defined(__AVX2__)
            for (; x + 8 <= sw; x += 8) {
                const __m256i v = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(srow + x));
                const __m256i p = _mm256_permute4x64_epi64(v, 0xD8);
                _mm256_storeu_si256(reinterpret_cast<__m256i*>(drow0 + x * 2 + 0), _mm256_unpacklo_epi32(p, p));
                _mm256_storeu_si256(reinterpret_cast<__m256i*>(drow0 + x * 2 + 8), _mm256_unpackhi_epi32(p, p));
            }
#elif defined(__ARM_NEON) || defined(__aarch64__)
            for (; x + 4 <= sw; x += 4) {
                const uint32x4_t v = vld1q_u32(srow + x);
                const uint32x4x2_t z = vzipq_u32(v, v);
                vst1q_u32(drow0 + x * 2 + 0, z.val[0]);
                vst1q_u32(drow0 + x * 2 + 4, z.val[1]);
            }
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
            for (; x + 4 <= sw; x += 4) {
                const __m128i v = _mm_loadu_si128(reinterpret_cast<const __m128i*>(srow + x));
                _mm_storeu_si128(reinterpret_cast<__m128i*>(drow0 + x * 2 + 0), _mm_unpacklo_epi32(v, v));
                _mm_storeu_si128(reinterpret_cast<__m128i*>(drow0 + x * 2 + 4), _mm_unpackhi_epi32(v, v));
            }
#endif
            for (; x < sw; ++x) {
                const uint32_t c = srow[x];
                drow0[x * 2 + 0] = c;
                drow0[x * 2 + 1] = c;
            }
            std::memcpy(drow0 + dst_stride_px, drow0, row_bytes);
        } else if (scale == 3) {
            for (int x = 0; x < sw; ++x) {
                const uint32_t c = srow[x];
                drow0[x * 3 + 0] = c;
                drow0[x * 3 + 1] = c;
                drow0[x * 3 + 2] = c;
            }
            std::memcpy(drow0 + dst_stride_px, drow0, row_bytes);
            std::memcpy(drow0 + dst_stride_px * 2, drow0, row_bytes);
        } else if (scale == 4) {
            int x = 0;
#if defined(__AVX2__)
            for (; x + 2 <= sw; x += 2) {
                const __m256i a = _mm256_set1_epi32(static_cast<int>(srow[x]));
                const __m256i b = _mm256_set1_epi32(static_cast<int>(srow[x + 1]));
                const __m256i pair = _mm256_permute2x128_si256(a, b, 0x20);
                _mm256_storeu_si256(reinterpret_cast<__m256i*>(drow0 + x * 4), pair);
            }
#elif defined(__ARM_NEON) || defined(__aarch64__)
            for (; x < sw; ++x) {
                vst1q_u32(drow0 + x * 4, vdupq_n_u32(srow[x]));
            }
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
            for (; x < sw; ++x) {
                _mm_storeu_si128(reinterpret_cast<__m128i*>(drow0 + x * 4), _mm_set1_epi32(static_cast<int>(srow[x])));
            }
#endif
            for (; x < sw; ++x) {
                const uint32_t c = srow[x];
                drow0[x * 4 + 0] = c;
                drow0[x * 4 + 1] = c;
                drow0[x * 4 + 2] = c;
                drow0[x * 4 + 3] = c;
            }
            std::memcpy(drow0 + dst_stride_px, drow0, row_bytes);
            std::memcpy(drow0 + dst_stride_px * 2, drow0, row_bytes);
            std::memcpy(drow0 + dst_stride_px * 3, drow0, row_bytes);
        } else {
            for (int x = 0; x < sw; ++x) {
                const uint32_t c = srow[x];
                uint32_t* block = drow0 + x * scale;
                for (int sx = 0; sx < scale; ++sx) {
                    block[sx] = c;
                }
            }
            for (int sy = 1; sy < scale; ++sy) {
                std::memcpy(drow0 + static_cast<size_t>(sy) * dst_stride_px, drow0, row_bytes);
            }
        }
    }
}

void upscale_epx_scale(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst) {
    const int dw = sw * scale;
    for (int y = 0; y < sh; ++y) {
        for (int x = 0; x < sw; ++x) {
            const uint32_t E = sample_clamped(src, sw, sh, x, y);
            const uint32_t B = sample_clamped(src, sw, sh, x, y - 1);
            const uint32_t H = sample_clamped(src, sw, sh, x, y + 1);
            const uint32_t D = sample_clamped(src, sw, sh, x - 1, y);
            const uint32_t F = sample_clamped(src, sw, sh, x + 1, y);

            const bool bh_diff = !similar(B, H, 28);
            const bool df_diff = !similar(D, F, 28);
            const uint32_t tl = (bh_diff && df_diff && similar(D, B, 28)) ? blend_rgba(D, B, 128) : E;
            const uint32_t tr = (bh_diff && df_diff && similar(B, F, 28)) ? blend_rgba(B, F, 128) : E;
            const uint32_t bl = (bh_diff && df_diff && similar(D, H, 28)) ? blend_rgba(D, H, 128) : E;
            const uint32_t br = (bh_diff && df_diff && similar(H, F, 28)) ? blend_rgba(H, F, 128) : E;

            if (scale == 2) {
                dst[(y * 2 + 0) * dw + (x * 2 + 0)] = tl;
                dst[(y * 2 + 0) * dw + (x * 2 + 1)] = tr;
                dst[(y * 2 + 1) * dw + (x * 2 + 0)] = bl;
                dst[(y * 2 + 1) * dw + (x * 2 + 1)] = br;
            } else {
                for (int sy = 0; sy < scale; ++sy) {
                    uint32_t* drow = dst + (y * scale + sy) * dw + x * scale;
                    for (int sx = 0; sx < scale; ++sx) {
                        uint32_t outc = E;
                        if (sy == 0 && sx == 0) outc = tl;
                        else if (sy == 0 && sx == scale - 1) outc = tr;
                        else if (sy == scale - 1 && sx == 0) outc = bl;
                        else if (sy == scale - 1 && sx == scale - 1) outc = br;
                        drow[sx] = outc;
                    }
                }
            }
        }
    }
}

void upscale_xbrz_edge(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, bool mmpx_sharp) {
    const int dw = sw * scale;
    const int thresh = mmpx_sharp ? 44 : 84;

    // Precompute integer corner blend weights (0..256) outside the pixel loop
    int w_nw[4][4]{}, w_ne[4][4]{}, w_sw[4][4]{}, w_se[4][4]{};
    for (int sy = 0; sy < scale; ++sy) {
        const float fy = (static_cast<float>(sy) + 0.5f) / static_cast<float>(scale);
        for (int sx = 0; sx < scale; ++sx) {
            const float fx = (static_cast<float>(sx) + 0.5f) / static_cast<float>(scale);
            auto calc_w = [](float d) -> int {
                if (d >= 0.72f) return 0;
                return static_cast<int>(std::clamp((0.72f - d) / 0.42f, 0.0f, 1.0f) * 256.0f);
            };
            w_nw[sy][sx] = calc_w(fx + fy);
            w_ne[sy][sx] = calc_w((1.0f - fx) + fy);
            w_sw[sy][sx] = calc_w(fx + (1.0f - fy));
            w_se[sy][sx] = calc_w((1.0f - fx) + (1.0f - fy));
        }
    }

    for (int y = 0; y < sh; ++y) {
        for (int x = 0; x < sw; ++x) {
            const uint32_t B = sample_clamped(src, sw, sh, x, y - 1);
            const uint32_t D = sample_clamped(src, sw, sh, x - 1, y);
            const uint32_t E = sample_clamped(src, sw, sh, x, y);
            const uint32_t F = sample_clamped(src, sw, sh, x + 1, y);
            const uint32_t H = sample_clamped(src, sw, sh, x, y + 1);

            const bool orth_diff = (!similar(B, H, thresh) || !similar(D, F, thresh));
            bool diagNW = orth_diff && similar(B, D, thresh) && !similar(B, E, thresh) && !similar(D, E, thresh);
            bool diagNE = orth_diff && similar(B, F, thresh) && !similar(B, E, thresh) && !similar(F, E, thresh);
            bool diagSW = orth_diff && similar(H, D, thresh) && !similar(H, E, thresh) && !similar(D, E, thresh);
            bool diagSE = orth_diff && similar(H, F, thresh) && !similar(H, E, thresh) && !similar(F, E, thresh);

            if (mmpx_sharp && (diagNW || diagNE || diagSW || diagSE)) {
                const uint32_t A = sample_clamped(src, sw, sh, x - 1, y - 1);
                const uint32_t C = sample_clamped(src, sw, sh, x + 1, y - 1);
                const uint32_t G = sample_clamped(src, sw, sh, x - 1, y + 1);
                const uint32_t I = sample_clamped(src, sw, sh, x + 1, y + 1);
                if (similar(A, E, thresh) && similar(C, E, thresh) && similar(G, E, thresh) && similar(I, E, thresh)) {
                    diagNW = diagNE = diagSW = diagSE = false;
                }
            }

            if (!(diagNW || diagNE || diagSW || diagSE)) {
                for (int sy = 0; sy < scale; ++sy) {
                    uint32_t* drow = dst + (y * scale + sy) * dw + x * scale;
                    for (int sx = 0; sx < scale; ++sx) drow[sx] = E;
                }
                continue;
            }

            const uint32_t nwCol = diagNW ? blend_rgba(B, D, 128) : E;
            const uint32_t neCol = diagNE ? blend_rgba(B, F, 128) : E;
            const uint32_t swCol = diagSW ? blend_rgba(H, D, 128) : E;
            const uint32_t seCol = diagSE ? blend_rgba(H, F, 128) : E;

            for (int sy = 0; sy < scale; ++sy) {
                uint32_t* drow = dst + (y * scale + sy) * dw + x * scale;
                for (int sx = 0; sx < scale; ++sx) {
                    uint32_t outc = E;
                    if (diagNW && w_nw[sy][sx] > 0) {
                        outc = blend_rgba(E, nwCol, w_nw[sy][sx]);
                    } else if (diagNE && w_ne[sy][sx] > 0) {
                        outc = blend_rgba(E, neCol, w_ne[sy][sx]);
                    } else if (diagSW && w_sw[sy][sx] > 0) {
                        outc = blend_rgba(E, swCol, w_sw[sy][sx]);
                    } else if (diagSE && w_se[sy][sx] > 0) {
                        outc = blend_rgba(E, seCol, w_se[sy][sx]);
                    }
                    drow[sx] = outc;
                }
            }
        }
    }
}

void upscale_lcd_hd(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px) {
    // Precompute subpixel RGB multipliers (scale 2..4, 4x4 max table)
    int mr_tbl[4][4]{}, mg_tbl[4][4]{}, mb_tbl[4][4]{};
    for (int sy = 0; sy < scale; ++sy) {
        const bool y_gap = (scale >= 2 && sy == scale - 1);
        const int y_mul = y_gap ? 204 : 264;
        for (int sx = 0; sx < scale; ++sx) {
            int mr = y_mul, mg = y_mul, mb = y_mul;
            if (scale == 3) {
                if (sx == 0) { mr = (y_mul * 276) >> 8; mg = (y_mul * 236) >> 8; mb = (y_mul * 224) >> 8; }
                else if (sx == 1) { mr = (y_mul * 232) >> 8; mg = (y_mul * 276) >> 8; mb = (y_mul * 232) >> 8; }
                else { mr = (y_mul * 224) >> 8; mg = (y_mul * 236) >> 8; mb = (y_mul * 276) >> 8; }
            } else if (scale == 4) {
                if (sx == 0) { mr = (y_mul * 278) >> 8; mg = (y_mul * 232) >> 8; mb = (y_mul * 220) >> 8; }
                else if (sx == 1) { mr = (y_mul * 232) >> 8; mg = (y_mul * 278) >> 8; mb = (y_mul * 232) >> 8; }
                else if (sx == 2) { mr = (y_mul * 220) >> 8; mg = (y_mul * 232) >> 8; mb = (y_mul * 278) >> 8; }
                else { mr = (y_mul * 196) >> 8; mg = (y_mul * 196) >> 8; mb = (y_mul * 196) >> 8; }
            } else if (scale == 2 && sx == 1) {
                mr = (y_mul * 228) >> 8; mg = (y_mul * 228) >> 8; mb = (y_mul * 228) >> 8;
            }
            mr_tbl[sy][sx] = mr;
            mg_tbl[sy][sx] = mg;
            mb_tbl[sy][sx] = mb;
        }
    }

    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        for (int sy = 0; sy < scale; ++sy) {
            uint32_t* drow = dst + (y * scale + sy) * dst_stride_px;
            for (int x = 0; x < sw; ++x) {
                const uint32_t c = srow[x];
                for (int sx = 0; sx < scale; ++sx) {
                    drow[x * scale + sx] = scale_rgb_mul(c, mr_tbl[sy][sx], mg_tbl[sy][sx], mb_tbl[sy][sx]);
                }
            }
        }
    }
}

void upscale_crt_hd(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px) {
    int scan_tbl[4] = {256, 256, 256, 256};
    for (int sy = 0; sy < scale; ++sy) {
        if (scale == 2) scan_tbl[sy] = (sy == 0) ? 276 : 178;
        else if (scale == 3) scan_tbl[sy] = (sy == 1) ? 280 : (sy == 0 ? 236 : 162);
        else if (scale == 4) scan_tbl[sy] = (sy == 1 || sy == 2) ? 278 : (sy == 0 ? 210 : 148);
    }

    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        for (int sy = 0; sy < scale; ++sy) {
            const int scan_mul = scan_tbl[sy];
            uint32_t* drow = dst + (y * scale + sy) * dst_stride_px;
            for (int x = 0; x < sw; ++x) {
                const uint32_t c = srow[x];
                const int dyn_mul = scan_mul + ((y_luma(c) * 24) >> 8);
                const uint32_t sc = scale_rgb_mul(c, dyn_mul, dyn_mul, dyn_mul);
                for (int sx = 0; sx < scale; ++sx) {
                    drow[x * scale + sx] = sc;
                }
            }
        }
    }
}

} // namespace

void upscale_rgba_frame(const uint32_t* src, int sw, int sh,
                        int scale, int mode,
                        std::vector<uint32_t>& out, int& out_w, int& out_h) {
    scale = std::clamp(scale, 1, 4);
    out_w = sw * scale;
    out_h = sh * scale;
    out.resize(static_cast<size_t>(out_w) * static_cast<size_t>(out_h));
    if (scale <= 1) {
        std::memcpy(out.data(), src, out.size() * sizeof(uint32_t));
        return;
    }
    switch (mode) {
        case STORM_UPSCALE_XBRZ:
            upscale_xbrz_edge(src, sw, sh, scale, out.data(), false);
            break;
        case STORM_UPSCALE_SCALE_EPX:
            upscale_epx_scale(src, sw, sh, scale, out.data());
            break;
        case STORM_UPSCALE_MMPX:
            upscale_xbrz_edge(src, sw, sh, scale, out.data(), true);
            break;
        case STORM_UPSCALE_LCD_HD:
            upscale_lcd_hd(src, sw, sh, scale, out.data(), out_w);
            break;
        case STORM_UPSCALE_CRT_HD:
            upscale_crt_hd(src, sw, sh, scale, out.data(), out_w);
            break;
        case STORM_UPSCALE_NONE:
        default:
            upscale_nearest(src, sw, sh, scale, out.data(), out_w);
            break;
    }
}

void upscale_rgba_frame_to(const uint32_t* src, int sw, int sh,
                           int scale, int mode,
                           uint32_t* dst, int dst_stride_px, int pixel_format,
                           bool use_simd, std::vector<uint32_t>& scratch) {
    if (!src || !dst || sw <= 0 || sh <= 0) return;
    scale = std::clamp(scale, 1, 4);
    const int dw = sw * scale;
    const int dh = sh * scale;
    if (dst_stride_px < dw) dst_stride_px = dw;

    // Direct RGBA8888 fast paths avoiding scratch allocation when destination stride matches or is direct
    if (pixel_format == STORM_PIXEL_FORMAT_RGBA8888) {
        if (scale <= 1) {
            for (int y = 0; y < dh; ++y) {
                std::memcpy(dst + static_cast<size_t>(y) * dst_stride_px,
                            src + static_cast<size_t>(y) * sw,
                            static_cast<size_t>(dw) * sizeof(uint32_t));
            }
            return;
        }
        if (mode == STORM_UPSCALE_NONE) {
            upscale_nearest(src, sw, sh, scale, dst, dst_stride_px, use_simd);
            return;
        }
        if (mode == STORM_UPSCALE_LCD_HD) {
            upscale_lcd_hd(src, sw, sh, scale, dst, dst_stride_px);
            return;
        }
        if (mode == STORM_UPSCALE_CRT_HD) {
            upscale_crt_hd(src, sw, sh, scale, dst, dst_stride_px);
            return;
        }
        if (dst_stride_px == dw) {
            if (mode == STORM_UPSCALE_XBRZ) { upscale_xbrz_edge(src, sw, sh, scale, dst, false); return; }
            if (mode == STORM_UPSCALE_SCALE_EPX) { upscale_epx_scale(src, sw, sh, scale, dst); return; }
            if (mode == STORM_UPSCALE_MMPX) { upscale_xbrz_edge(src, sw, sh, scale, dst, true); return; }
        }
    }

    int uw = 0, uh = 0;
    upscale_rgba_frame(src, sw, sh, scale, mode, scratch, uw, uh);
    if (pixel_format == STORM_PIXEL_FORMAT_BGRA8888) {
        if (dst_stride_px == uw) {
            StormCompiler::swizzle_rgba_to_bgra(scratch.data(), dst, uw * uh, use_simd);
        } else {
            for (int y = 0; y < uh; ++y) {
                StormCompiler::swizzle_rgba_to_bgra(scratch.data() + static_cast<size_t>(y) * uw,
                                                    dst + static_cast<size_t>(y) * dst_stride_px,
                                                    uw, use_simd);
            }
        }
    } else {
        for (int y = 0; y < uh; ++y) {
            std::memcpy(dst + static_cast<size_t>(y) * dst_stride_px,
                        scratch.data() + static_cast<size_t>(y) * uw,
                        static_cast<size_t>(uw) * sizeof(uint32_t));
        }
    }
}

} // namespace storm
