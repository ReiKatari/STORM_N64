#include "storm_compiler.hpp"
#include <algorithm>
#include <cstddef>
#include <cstdio>
#include <cstring>
#if defined(_MSC_VER) && (defined(_M_X64) || defined(_M_IX86))
#include <intrin.h>
#elif (defined(__GNUC__) || defined(__clang__)) && (defined(__x86_64__) || defined(__i386__))
#include <cpuid.h>
#endif

#if defined(__AVX2__)
#include <immintrin.h>
#define STORM_HAS_AVX2 1
#define STORM_HAS_SSE2 1
#elif defined(__ARM_NEON) || defined(__aarch64__)
#include <arm_neon.h>
#define STORM_HAS_NEON 1
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
#include <emmintrin.h>
#define STORM_HAS_SSE2 1
#endif

namespace storm {

bool FastMemCache::try_read(int slot, uint32_t offset, uint8_t* dst, size_t len, size_t* out_copied) const {
    if (slot < 0 || slot >= FASTMEM_SLOT_COUNT || !dst || len == 0) return false;
    const Region& r = regions_[slot];
    if (!r.ptr || offset >= r.size) {
        ++misses_;
        return false;
    }
    const size_t avail = r.size - static_cast<size_t>(offset);
    const size_t n = std::min(len, avail);
    std::memcpy(dst, r.ptr + offset, n);
    if (out_copied) *out_copied = n;
    ++hits_;
    return true;
}

const char* StormCompiler::detect_simd_backend(bool* out_hw_simd) {
#if defined(__aarch64__)
    if (out_hw_simd) *out_hw_simd = true;
    return "ARM64 NEON";
#elif defined(STORM_HAS_NEON)
    if (out_hw_simd) *out_hw_simd = true;
    return "ARM NEON";
#elif defined(_M_X64) || defined(__x86_64__)
    bool has_avx2 = false;
    bool has_ssse3 = false;
    bool has_sse2 = true;
#if defined(_MSC_VER)
    int info[4] = {0, 0, 0, 0};
    __cpuid(info, 0);
    const int max_leaf = info[0];
    if (max_leaf >= 1) {
        __cpuid(info, 1);
        has_sse2 = (info[3] & (1 << 26)) != 0;
        has_ssse3 = (info[2] & (1 << 9)) != 0;
        const bool has_osxsave = (info[2] & (1 << 27)) != 0;
        const bool has_avx = (info[2] & (1 << 28)) != 0;
        if (has_osxsave && has_avx && max_leaf >= 7) {
            unsigned long long xcr0 = _xgetbv(0);
            if ((xcr0 & 0x6ULL) == 0x6ULL) {
                int ext[4] = {0, 0, 0, 0};
                __cpuidex(ext, 7, 0);
                has_avx2 = (ext[1] & (1 << 5)) != 0;
            }
        }
    }
#elif defined(__GNUC__) || defined(__clang__)
    unsigned int eax = 0, ebx = 0, ecx = 0, edx = 0;
    if (__get_cpuid(1, &eax, &ebx, &ecx, &edx)) {
        has_sse2 = (edx & (1u << 26)) != 0;
        has_ssse3 = (ecx & (1u << 9)) != 0;
        const bool has_osxsave = (ecx & (1u << 27)) != 0;
        const bool has_avx = (ecx & (1u << 28)) != 0;
        if (has_osxsave && has_avx) {
            unsigned int lo = 0, hi = 0;
            __asm__ __volatile__("xgetbv" : "=a"(lo), "=d"(hi) : "c"(0));
            if ((lo & 0x6u) == 0x6u && __get_cpuid_count(7, 0, &eax, &ebx, &ecx, &edx)) {
                has_avx2 = (ebx & (1u << 5)) != 0;
            }
        }
    }
#endif
    if (out_hw_simd) *out_hw_simd = has_sse2;
    if (has_avx2) return "x86_64 AVX2";
    if (has_ssse3) return "x86_64 SSSE3";
    if (has_sse2) return "x86_64 SSE2";
    return "Scalar";
#elif defined(STORM_HAS_SSE2)
    if (out_hw_simd) *out_hw_simd = true;
    return "x86_64 SSE2";
#else
    if (out_hw_simd) *out_hw_simd = false;
    return "Scalar";
#endif
}

StormCompiler::StormCompiler() {
    detect_simd_backend(&has_hw_simd_);
}

void StormCompiler::configure(bool enabled, int mode) {
    enabled_ = enabled;
    if (!enabled) {
        mode_ = STORM_COMPILER_LOW_LATENCY;
    } else if (mode == STORM_COMPILER_AUTO) {
        bool hw_simd = false;
        detect_simd_backend(&hw_simd);
        mode_ = hw_simd ? STORM_COMPILER_MAXIMUM : STORM_COMPILER_BALANCED;
    } else {
        mode_ = std::clamp<int>(mode, STORM_COMPILER_LOW_LATENCY, STORM_COMPILER_ACCURACY);
    }
}

const char* StormCompiler::idle_opt_policy() const {
    if (!enabled_) return "ignore";
    switch (mode_) {
        case STORM_COMPILER_LOW_LATENCY: return "low_latency";
        case STORM_COMPILER_BALANCED:    return "balanced";
        case STORM_COMPILER_PERFORMANCE: return "performance";
        case STORM_COMPILER_MAXIMUM:     return "maximum";
        case STORM_COMPILER_ACCURACY:    return "accuracy";
        default:                         return "balanced";
    }
}

R4300Profile StormCompiler::r4300_profile(int cpu_core, int cpu_overclock_pct, int opt_profile) const {
    R4300Profile p;
#if defined(__aarch64__) || defined(__arm__)
    p.dynarec_active = (cpu_core != STORM_N64_CPU_PURE_INTERP && cpu_core != STORM_N64_CPU_CACHED_INTERP);
#else
    p.dynarec_active = false;
    (void)cpu_core;
#endif
    if (cpu_overclock_pct >= 200) {
        p.count_per_op = "1";
        p.count_per_op_denom_pot = "1";
    } else if (cpu_overclock_pct > 115) {
        p.count_per_op = "1";
        p.count_per_op_denom_pot = "0";
    } else if (cpu_overclock_pct < 85) {
        p.count_per_op = "3";
        p.count_per_op_denom_pot = "0";
    } else if (enabled_ && (mode_ == STORM_COMPILER_PERFORMANCE || mode_ == STORM_COMPILER_MAXIMUM)) {
        p.count_per_op = "1";
        p.count_per_op_denom_pot = "0";
    } else {
        p.count_per_op = "0";
        p.count_per_op_denom_pot = "0";
    }

    p.framerate = (enabled_ && mode_ == STORM_COMPILER_MAXIMUM && opt_profile >= STORM_OPT_PERFORMANCE)
        ? "Fullspeed" : "Original";
    p.vi_refresh = (enabled_ && (mode_ == STORM_COMPILER_MAXIMUM || mode_ == STORM_COMPILER_PERFORMANCE))
        ? "2200" : "1500";
    if (opt_profile == STORM_OPT_HIGH_ACCURACY || mode_ == STORM_COMPILER_ACCURACY) {
        p.copy_color_to_rdram = "Sync";
    } else if (opt_profile == STORM_OPT_LITE) {
        p.copy_color_to_rdram = "Off";
    } else {
        p.copy_color_to_rdram = "Async";
    }
    return p;
}

void StormCompiler::reset_session_stats() {
    fastmem_.reset_counters();
    simd_frames_.store(0, std::memory_order_relaxed);
    zero_copy_frames_.store(0, std::memory_order_relaxed);
    rewind_blocks_.store(0, std::memory_order_relaxed);
    avg_frame_time_us_ = 0.0;
}

void StormCompiler::record_frame_time_us(double us) {
    if (us <= 0.0 || us > 2000000.0) return;
    if (avg_frame_time_us_ <= 0.0) {
        avg_frame_time_us_ = us;
    } else {
        avg_frame_time_us_ = avg_frame_time_us_ * 0.88 + us * 0.12;
    }
}

void StormCompiler::fill_static_capabilities(StormN64CompilerStats* out) {
    if (!out) return;
    std::memset(out, 0, sizeof(*out));
    bool hw_simd = false;
    const char* backend = detect_simd_backend(&hw_simd);
    out->enabled = 1;
    out->mode = STORM_COMPILER_MAXIMUM;
    out->idle_opt_active = 1;
    out->simd_enabled = hw_simd ? 1 : 0;
    std::snprintf(out->compiler_name, sizeof(out->compiler_name), "%s", STORM_COMPILER_BRAND_NAME);
    std::snprintf(out->core_name, sizeof(out->core_name), "%s", STORM_CORE_BRAND_NAME);
    std::snprintf(out->simd_backend, sizeof(out->simd_backend), "%s", backend);
}

void StormCompiler::fill_stats(StormN64CompilerStats* out, bool idle_opt_active) const {
    if (!out) return;
    std::memset(out, 0, sizeof(*out));
    out->enabled = enabled_ ? 1 : 0;
    out->mode = mode_;
    out->idle_opt_active = (enabled_ && idle_opt_active) ? 1 : 0;
    out->simd_enabled = simd_active() ? 1 : 0;
    out->fastmem_hits = fastmem_.hits();
    out->fastmem_misses = fastmem_.misses();
    out->simd_frames_processed = simd_frames_.load(std::memory_order_relaxed);
    out->simd_rewind_blocks_scanned = rewind_blocks_.load(std::memory_order_relaxed);
    out->zero_copy_frames = zero_copy_frames_.load(std::memory_order_relaxed);
    out->avg_frame_time_us = avg_frame_time_us_;
    std::snprintf(out->compiler_name, sizeof(out->compiler_name), "%s", STORM_COMPILER_BRAND_NAME);
    std::snprintf(out->core_name, sizeof(out->core_name), "%s", STORM_CORE_BRAND_NAME);
    const char* simd_name = simd_active() ? detect_simd_backend(nullptr) : "Scalar";
#if defined(__aarch64__)
    std::snprintf(out->simd_backend, sizeof(out->simd_backend), "%s + R4300i Dynarec", simd_name);
#else
    std::snprintf(out->simd_backend, sizeof(out->simd_backend), "%s + R4300i Profile", simd_name);
#endif
}

void StormCompiler::swizzle_rgba_to_bgra_scalar(const uint32_t* src, uint32_t* dst, int count) {
    for (int x = 0; x < count; ++x) {
        const uint32_t c = src[x];
        dst[x] = 0xFF000000u | ((c & 0x00FF0000u) >> 16) | (c & 0x0000FF00u) | ((c & 0x000000FFu) << 16);
    }
}

void StormCompiler::swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, bool use_simd) {
    if (!src || !dst || count <= 0) return;
    int x = 0;
    if (use_simd) {
#if defined(__AVX2__)
        const __m256i shuf = _mm256_setr_epi8(
            2, 1, 0, 3,  6, 5, 4, 7,  10, 9, 8, 11,  14, 13, 12, 15,
            2, 1, 0, 3,  6, 5, 4, 7,  10, 9, 8, 11,  14, 13, 12, 15);
        const __m256i mask_a = _mm256_set1_epi32(static_cast<int>(0xFF000000u));
        for (; x + 8 <= count; x += 8) {
            const __m256i v = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(src + x));
            const __m256i out = _mm256_or_si256(_mm256_shuffle_epi8(v, shuf), mask_a);
            _mm256_storeu_si256(reinterpret_cast<__m256i*>(dst + x), out);
        }
#elif defined(__ARM_NEON) || defined(__aarch64__)
        const uint8x16_t opaque = vdupq_n_u8(0xFFu);
        for (; x + 16 <= count; x += 16) {
            uint8x16x4_t px = vld4q_u8(reinterpret_cast<const uint8_t*>(src + x));
            uint8x16_t tmp = px.val[0];
            px.val[0] = px.val[2];
            px.val[2] = tmp;
            px.val[3] = opaque;
            vst4q_u8(reinterpret_cast<uint8_t*>(dst + x), px);
        }
#elif defined(STORM_HAS_SSE2)
        const __m128i mask_r = _mm_set1_epi32(0x000000FF);
        const __m128i mask_g = _mm_set1_epi32(0x0000FF00);
        const __m128i mask_b = _mm_set1_epi32(0x00FF0000);
        const __m128i mask_a = _mm_set1_epi32(static_cast<int>(0xFF000000u));
        for (; x + 4 <= count; x += 4) {
            const __m128i v = _mm_loadu_si128(reinterpret_cast<const __m128i*>(src + x));
            const __m128i r_to_b = _mm_slli_epi32(_mm_and_si128(v, mask_r), 16);
            const __m128i b_to_r = _mm_srli_epi32(_mm_and_si128(v, mask_b), 16);
            const __m128i g_keep = _mm_and_si128(v, mask_g);
            const __m128i out = _mm_or_si128(_mm_or_si128(mask_a, g_keep), _mm_or_si128(r_to_b, b_to_r));
            _mm_storeu_si128(reinterpret_cast<__m128i*>(dst + x), out);
        }
#endif
    }
    if (x < count) {
        swizzle_rgba_to_bgra_scalar(src + x, dst + x, count - x);
    }
}

void StormCompiler::blit_xrgb8888_to_rgba_scalar(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h) {
    if (!src || !dst || w <= 0 || h <= 0) return;
    for (int y = 0; y < h; ++y) {
        const uint32_t* row = reinterpret_cast<const uint32_t*>(src + static_cast<size_t>(y) * pitch);
        swizzle_rgba_to_bgra_scalar(row, dst + static_cast<size_t>(y) * w, w);
    }
}

void StormCompiler::blit_xrgb8888_to_rgba(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h, bool use_simd) {
    if (!src || !dst || w <= 0 || h <= 0) return;
    if (!use_simd) {
        blit_xrgb8888_to_rgba_scalar(src, pitch, dst, w, h);
        return;
    }
    for (int y = 0; y < h; ++y) {
        const uint32_t* row = reinterpret_cast<const uint32_t*>(src + static_cast<size_t>(y) * pitch);
        swizzle_rgba_to_bgra(row, dst + static_cast<size_t>(y) * w, w, true);
    }
}

void StormCompiler::apply_rgb555_lut_row(const uint32_t* src, uint32_t* dst, int count,
                                         const uint32_t* lut, bool use_simd) {
    if (!src || !dst || !lut || count <= 0) return;
    auto key555 = [](uint32_t px) -> size_t {
        return static_cast<size_t>(((px & 0xF8u) >> 3) | (((px >> 8) & 0xF8u) << 2) | (((px >> 16) & 0xF8u) << 7));
    };
    int x = 0;
    if (use_simd) {
        for (; x + 4 <= count; x += 4) {
#if defined(__clang__) || defined(__GNUC__)
            if (x + 16 < count) {
                __builtin_prefetch(src + x + 16, 0, 1);
            }
#elif defined(_MSC_VER)
            if (x + 16 < count) {
                _mm_prefetch(reinterpret_cast<const char*>(src + x + 16), _MM_HINT_T0);
            }
#endif
            const uint32_t p0 = src[x + 0];
            const uint32_t p1 = src[x + 1];
            const uint32_t p2 = src[x + 2];
            const uint32_t p3 = src[x + 3];
            dst[x + 0] = lut[key555(p0)];
            dst[x + 1] = lut[key555(p1)];
            dst[x + 2] = lut[key555(p2)];
            dst[x + 3] = lut[key555(p3)];
        }
    }
    for (; x < count; ++x) {
        dst[x] = lut[key555(src[x])];
    }
}

void StormCompiler::blend_ghosting_row_scalar(const uint32_t* cur, uint32_t* prev_io, uint32_t* dst,
                                              int count, int ghost_alpha, bool bgra_out) {
    const int cur_w = 256 - ghost_alpha;
    for (int x = 0; x < count; ++x) {
        const uint32_t c = cur[x];
        const uint32_t p = prev_io[x];
        const uint32_t r = (((c & 0xFFu) * cur_w + (p & 0xFFu) * ghost_alpha) >> 8) & 0xFFu;
        const uint32_t g = ((((c >> 8) & 0xFFu) * cur_w + ((p >> 8) & 0xFFu) * ghost_alpha) >> 8) & 0xFFu;
        const uint32_t b = ((((c >> 16) & 0xFFu) * cur_w + ((p >> 16) & 0xFFu) * ghost_alpha) >> 8) & 0xFFu;
        const uint32_t rgba = 0xFF000000u | (b << 16) | (g << 8) | r;
        prev_io[x] = rgba;
        if (bgra_out) {
            dst[x] = 0xFF000000u | (r << 16) | (g << 8) | b;
        } else {
            dst[x] = rgba;
        }
    }
}

void StormCompiler::blend_ghosting_row(const uint32_t* cur, uint32_t* prev_io, uint32_t* dst,
                                       int count, int ghost_alpha, bool bgra_out, bool use_simd) {
    if (!cur || !prev_io || !dst || count <= 0) return;
    int x = 0;
    if (use_simd && ghost_alpha > 0 && ghost_alpha < 256) {
        const uint16_t inv_a = static_cast<uint16_t>(256 - ghost_alpha);
        const uint16_t a16 = static_cast<uint16_t>(ghost_alpha);
#if defined(STORM_HAS_NEON)
        const uint16x8_t v_cur_w = vdupq_n_u16(inv_a);
        const uint16x8_t v_prv_w = vdupq_n_u16(a16);
        const uint8x16_t v_alpha_mask = vreinterpretq_u8_u32(vdupq_n_u32(0xFF000000u));
        const uint8x16_t v_rgb_mask = vreinterpretq_u8_u32(vdupq_n_u32(0x00FFFFFFu));
        for (; x + 4 <= count; x += 4) {
            const uint8x16_t vc = vld1q_u8(reinterpret_cast<const uint8_t*>(cur + x));
            const uint8x16_t vp = vld1q_u8(reinterpret_cast<const uint8_t*>(prev_io + x));
            uint16x8_t lo = vmlaq_u16(vmulq_u16(vmovl_u8(vget_low_u8(vc)), v_cur_w),
                                      vmovl_u8(vget_low_u8(vp)), v_prv_w);
            uint16x8_t hi = vmlaq_u16(vmulq_u16(vmovl_u8(vget_high_u8(vc)), v_cur_w),
                                      vmovl_u8(vget_high_u8(vp)), v_prv_w);
            uint8x16_t blended = vcombine_u8(vshrn_n_u16(lo, 8), vshrn_n_u16(hi, 8));
            uint8x16_t rgba = vorrq_u8(vandq_u8(blended, v_rgb_mask), v_alpha_mask);
            vst1q_u8(reinterpret_cast<uint8_t*>(prev_io + x), rgba);
            if (!bgra_out) {
                vst1q_u8(reinterpret_cast<uint8_t*>(dst + x), rgba);
            } else {
                uint32x4_t u = vreinterpretq_u32_u8(rgba);
                uint32x4_t r_to_b = vshlq_n_u32(vandq_u32(u, vdupq_n_u32(0x000000FFu)), 16);
                uint32x4_t b_to_r = vshrq_n_u32(vandq_u32(u, vdupq_n_u32(0x00FF0000u)), 16);
                uint32x4_t ga = vandq_u32(u, vdupq_n_u32(0xFF00FF00u));
                vst1q_u32(dst + x, vorrq_u32(ga, vorrq_u32(r_to_b, b_to_r)));
            }
        }
#elif defined(STORM_HAS_SSE2)
        const __m128i zero = _mm_setzero_si128();
        const __m128i v_cur_w = _mm_set1_epi16(static_cast<short>(inv_a));
        const __m128i v_prv_w = _mm_set1_epi16(static_cast<short>(a16));
        const __m128i v_alpha_mask = _mm_set1_epi32(static_cast<int>(0xFF000000u));
        const __m128i v_rgb_mask = _mm_set1_epi32(0x00FFFFFF);
        const __m128i mask_r = _mm_set1_epi32(0x000000FF);
        const __m128i mask_ga = _mm_set1_epi32(static_cast<int>(0xFF00FF00u));
        const __m128i mask_b = _mm_set1_epi32(0x00FF0000);
        for (; x + 4 <= count; x += 4) {
            const __m128i vc = _mm_loadu_si128(reinterpret_cast<const __m128i*>(cur + x));
            const __m128i vp = _mm_loadu_si128(reinterpret_cast<const __m128i*>(prev_io + x));
            const __m128i c_lo = _mm_unpacklo_epi8(vc, zero);
            const __m128i p_lo = _mm_unpacklo_epi8(vp, zero);
            const __m128i c_hi = _mm_unpackhi_epi8(vc, zero);
            const __m128i p_hi = _mm_unpackhi_epi8(vp, zero);
            const __m128i res_lo = _mm_srli_epi16(
                _mm_add_epi16(_mm_mullo_epi16(c_lo, v_cur_w), _mm_mullo_epi16(p_lo, v_prv_w)), 8);
            const __m128i res_hi = _mm_srli_epi16(
                _mm_add_epi16(_mm_mullo_epi16(c_hi, v_cur_w), _mm_mullo_epi16(p_hi, v_prv_w)), 8);
            const __m128i blended = _mm_packus_epi16(res_lo, res_hi);
            const __m128i rgba = _mm_or_si128(_mm_and_si128(blended, v_rgb_mask), v_alpha_mask);
            _mm_storeu_si128(reinterpret_cast<__m128i*>(prev_io + x), rgba);
            if (!bgra_out) {
                _mm_storeu_si128(reinterpret_cast<__m128i*>(dst + x), rgba);
            } else {
                const __m128i r_to_b = _mm_slli_epi32(_mm_and_si128(rgba, mask_r), 16);
                const __m128i b_to_r = _mm_srli_epi32(_mm_and_si128(rgba, mask_b), 16);
                const __m128i ga = _mm_and_si128(rgba, mask_ga);
                _mm_storeu_si128(reinterpret_cast<__m128i*>(dst + x),
                                 _mm_or_si128(ga, _mm_or_si128(r_to_b, b_to_r)));
            }
        }
#endif
    }
    if (x < count) {
        blend_ghosting_row_scalar(cur + x, prev_io + x, dst + x, count - x, ghost_alpha, bgra_out);
    }
}

bool StormCompiler::diff_segment_64_scalar(const uint8_t* a, const uint8_t* b) {
    uint64_t a_blk[8];
    uint64_t b_blk[8];
    std::memcpy(a_blk, a, 64);
    std::memcpy(b_blk, b, 64);
    const uint64_t diff =
        (a_blk[0] ^ b_blk[0]) | (a_blk[1] ^ b_blk[1]) |
        (a_blk[2] ^ b_blk[2]) | (a_blk[3] ^ b_blk[3]) |
        (a_blk[4] ^ b_blk[4]) | (a_blk[5] ^ b_blk[5]) |
        (a_blk[6] ^ b_blk[6]) | (a_blk[7] ^ b_blk[7]);
    return diff != 0;
}

bool StormCompiler::diff_segment_64(const uint8_t* a, const uint8_t* b, bool use_simd) {
    if (use_simd) {
#if defined(__AVX2__)
        const __m256i d0 = _mm256_xor_si256(_mm256_loadu_si256(reinterpret_cast<const __m256i*>(a + 0)),
                                            _mm256_loadu_si256(reinterpret_cast<const __m256i*>(b + 0)));
        const __m256i d1 = _mm256_xor_si256(_mm256_loadu_si256(reinterpret_cast<const __m256i*>(a + 32)),
                                            _mm256_loadu_si256(reinterpret_cast<const __m256i*>(b + 32)));
        return _mm256_testz_si256(_mm256_or_si256(d0, d1), _mm256_or_si256(d0, d1)) == 0;
#elif defined(STORM_HAS_NEON)
        const uint8x16_t d0 = veorq_u8(vld1q_u8(a + 0), vld1q_u8(b + 0));
        const uint8x16_t d1 = veorq_u8(vld1q_u8(a + 16), vld1q_u8(b + 16));
        const uint8x16_t d2 = veorq_u8(vld1q_u8(a + 32), vld1q_u8(b + 32));
        const uint8x16_t d3 = veorq_u8(vld1q_u8(a + 48), vld1q_u8(b + 48));
        #if defined(__aarch64__)
        return vmaxvq_u32(vreinterpretq_u32_u8(vorrq_u8(vorrq_u8(d0, d1), vorrq_u8(d2, d3)))) != 0;
#else
        const uint64x2_t acc = vreinterpretq_u64_u8(vorrq_u8(vorrq_u8(d0, d1), vorrq_u8(d2, d3)));
        return (vgetq_lane_u64(acc, 0) | vgetq_lane_u64(acc, 1)) != 0;
#endif
#elif defined(STORM_HAS_SSE2)
        const __m128i d0 = _mm_xor_si128(_mm_loadu_si128(reinterpret_cast<const __m128i*>(a + 0)),
                                         _mm_loadu_si128(reinterpret_cast<const __m128i*>(b + 0)));
        const __m128i d1 = _mm_xor_si128(_mm_loadu_si128(reinterpret_cast<const __m128i*>(a + 16)),
                                         _mm_loadu_si128(reinterpret_cast<const __m128i*>(b + 16)));
        const __m128i d2 = _mm_xor_si128(_mm_loadu_si128(reinterpret_cast<const __m128i*>(a + 32)),
                                         _mm_loadu_si128(reinterpret_cast<const __m128i*>(b + 32)));
        const __m128i d3 = _mm_xor_si128(_mm_loadu_si128(reinterpret_cast<const __m128i*>(a + 48)),
                                         _mm_loadu_si128(reinterpret_cast<const __m128i*>(b + 48)));
        const __m128i acc = _mm_or_si128(_mm_or_si128(d0, d1), _mm_or_si128(d2, d3));
        return _mm_movemask_epi8(_mm_cmpeq_epi8(acc, _mm_setzero_si128())) != 0xFFFF;
#endif
    }
    return diff_segment_64_scalar(a, b);
}

void StormCompiler::xor_update_segment_64_scalar(uint64_t* delta_out, uint8_t* old_io, const uint8_t* cur) {
    uint64_t cur_blk[8];
    uint64_t old_blk[8];
    std::memcpy(cur_blk, cur, 64);
    std::memcpy(old_blk, old_io, 64);
    for (int k = 0; k < 8; ++k) {
        delta_out[k] = old_blk[k] ^ cur_blk[k];
    }
    std::memcpy(old_io, cur_blk, 64);
}

void StormCompiler::xor_update_segment_64(uint64_t* delta_out, uint8_t* old_io, const uint8_t* cur, bool use_simd) {
    if (use_simd) {
#if defined(__AVX2__)
        uint8_t* d_bytes = reinterpret_cast<uint8_t*>(delta_out);
        for (int off = 0; off < 64; off += 32) {
            const __m256i vc = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(cur + off));
            const __m256i vo = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(old_io + off));
            _mm256_storeu_si256(reinterpret_cast<__m256i*>(d_bytes + off), _mm256_xor_si256(vo, vc));
            _mm256_storeu_si256(reinterpret_cast<__m256i*>(old_io + off), vc);
        }
        return;
#elif defined(STORM_HAS_NEON)
        uint8_t* d_bytes = reinterpret_cast<uint8_t*>(delta_out);
        for (int off = 0; off < 64; off += 16) {
            const uint8x16_t vc = vld1q_u8(cur + off);
            const uint8x16_t vo = vld1q_u8(old_io + off);
            vst1q_u8(d_bytes + off, veorq_u8(vo, vc));
            vst1q_u8(old_io + off, vc);
        }
        return;
#elif defined(STORM_HAS_SSE2)
        uint8_t* d_bytes = reinterpret_cast<uint8_t*>(delta_out);
        for (int off = 0; off < 64; off += 16) {
            const __m128i vc = _mm_loadu_si128(reinterpret_cast<const __m128i*>(cur + off));
            const __m128i vo = _mm_loadu_si128(reinterpret_cast<const __m128i*>(old_io + off));
            _mm_storeu_si128(reinterpret_cast<__m128i*>(d_bytes + off), _mm_xor_si128(vo, vc));
            _mm_storeu_si128(reinterpret_cast<__m128i*>(old_io + off), vc);
        }
        return;
#endif
    }
    xor_update_segment_64_scalar(delta_out, old_io, cur);
}

void StormCompiler::xor_restore_segment_64_scalar(uint8_t* cur_io, const uint64_t* delta_in) {
    uint64_t cur_blk[8];
    std::memcpy(cur_blk, cur_io, 64);
    for (int k = 0; k < 8; ++k) {
        cur_blk[k] ^= delta_in[k];
    }
    std::memcpy(cur_io, cur_blk, 64);
}

void StormCompiler::xor_restore_segment_64(uint8_t* cur_io, const uint64_t* delta_in, bool use_simd) {
    if (use_simd) {
#if defined(__AVX2__)
        const uint8_t* d_bytes = reinterpret_cast<const uint8_t*>(delta_in);
        for (int off = 0; off < 64; off += 32) {
            const __m256i vc = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(cur_io + off));
            const __m256i vd = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(d_bytes + off));
            _mm256_storeu_si256(reinterpret_cast<__m256i*>(cur_io + off), _mm256_xor_si256(vc, vd));
        }
        return;
#elif defined(STORM_HAS_NEON)
        const uint8_t* d_bytes = reinterpret_cast<const uint8_t*>(delta_in);
        for (int off = 0; off < 64; off += 16) {
            const uint8x16_t vc = vld1q_u8(cur_io + off);
            const uint8x16_t vd = vld1q_u8(d_bytes + off);
            vst1q_u8(cur_io + off, veorq_u8(vc, vd));
        }
        return;
#elif defined(STORM_HAS_SSE2)
        const uint8_t* d_bytes = reinterpret_cast<const uint8_t*>(delta_in);
        for (int off = 0; off < 64; off += 16) {
            const __m128i vc = _mm_loadu_si128(reinterpret_cast<const __m128i*>(cur_io + off));
            const __m128i vd = _mm_loadu_si128(reinterpret_cast<const __m128i*>(d_bytes + off));
            _mm_storeu_si128(reinterpret_cast<__m128i*>(cur_io + off), _mm_xor_si128(vc, vd));
        }
        return;
#endif
    }
    xor_restore_segment_64_scalar(cur_io, delta_in);
}

} // namespace storm
