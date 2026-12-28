#include "storm_n64_ctx.hpp"

#ifndef RETRO_ENVIRONMENT_GET_CLEAR_ALL_THREAD_WAITS_CB
#define RETRO_ENVIRONMENT_GET_CLEAR_ALL_THREAD_WAITS_CB (3u | 0x800000u)
#endif

#include <algorithm>
#include <cstdarg>
#include <cstdio>
#include <cstring>

namespace storm {

static void RETRO_CALLCONV retro_log_cb(enum retro_log_level level, const char* fmt, ...) {
    if (level >= RETRO_LOG_WARN && fmt) {
        va_list ap;
        va_start(ap, fmt);
        std::vfprintf(stderr, fmt, ap);
        va_end(ap);
    }
}

static void RETRO_CALLCONV storm_clear_all_thread_waits_cb(unsigned /*clear_threads*/, void* /*data*/) {
}

static uintptr_t RETRO_CALLCONV storm_hw_get_fbo(void) {
    StormN64Context* ctx = g_active_ctx;
    return ctx ? ctx->hw_gl.fbo_id() : 0;
}

static retro_proc_address_t RETRO_CALLCONV storm_hw_get_proc_address(const char* sym) {
    StormN64Context* ctx = g_active_ctx;
    return ctx ? reinterpret_cast<retro_proc_address_t>(ctx->hw_gl.get_proc_address(sym)) : nullptr;
}

static bool RETRO_CALLCONV storm_set_rumble_state(unsigned port, enum retro_rumble_effect effect, uint16_t strength) {
    StormN64Context* ctx = g_active_ctx;
    if (!ctx || port >= 4) return false;
    (void)effect;
    ctx->rumble_strength[port] = static_cast<float>(strength) / 65535.0f;
    return true;
}

void target_render_size(const StormN64Context* ctx, uint32_t& out_w, uint32_t& out_h) {
    int s = ctx ? std::clamp(ctx->cfg.resolution_scale, 1, 8) : 2;
    if (ctx && ctx->cfg.widescreen_16_9) {
        if (s >= 4) { out_w = 1920u; out_h = 1080u; }
        else if (s == 3) { out_w = 1280u; out_h = 720u; }
        else if (s == 2) { out_w = 960u; out_h = 540u; }
        else { out_w = 640u; out_h = 360u; }
    } else {
        out_w = static_cast<uint32_t>(320 * s);
        out_h = static_cast<uint32_t>(240 * s);
    }
}

bool ensure_hw_raw_rgba_ready(StormN64Context* ctx) {
    if (!ctx) return false;
    if (!ctx->hw_frame_dirty_readback.load(std::memory_order_acquire)) {
        return !ctx->raw_rgba_buf.empty();
    }
    if (!ctx->has_hw_render || !ctx->hw_gl.is_ready()) {
        return !ctx->raw_rgba_buf.empty();
    }
    int w = (ctx->last_hw_w > 0) ? ctx->last_hw_w : ctx->video_w;
    int h = (ctx->last_hw_h > 0) ? ctx->last_hw_h : ctx->video_h;
    if (w <= 0 || h <= 0) return false;
    bool ok = ctx->hw_gl.read_framebuffer_rgba(
        static_cast<uint32_t>(w), static_cast<uint32_t>(h),
        ctx->raw_rgba_buf, ctx->hw_render.bottom_left_origin);
    ctx->hw_gl.clear_current();
    if (ok) {
        ctx->hw_frame_dirty_readback.store(false, std::memory_order_release);
    }
    return ok && !ctx->raw_rgba_buf.empty();
}

static bool get_core_variable(StormN64Context* ctx, struct retro_variable* var) {
    if (!ctx || !var || !var->key) return false;
    const char* k = var->key;
    static thread_local char val_buf[512];

    auto set_val = [&](const char* v) -> bool {
        std::snprintf(val_buf, sizeof(val_buf), "%s", v);
        var->value = val_buf;
        return true;
    };

    const R4300Profile r4300 = ctx->compiler.r4300_profile(
        ctx->cfg.cpu_core, ctx->cpu_overclock_pct, ctx->optimization_profile);

    // Note: ParaLLEl-RDP requires a libretro Vulkan HW context negotiation interface.
    // Until headless VK HW host is bound, route AUTO/PARALLEL cleanly to GLideN64 (with Angrylion available for software fallback).
    const bool want_angrylion = (ctx->cfg.rdp_plugin == STORM_N64_RDP_ANGRYLION);

    if (std::strcmp(k, "mupen64plus-rdp-plugin") == 0) {
        if (want_angrylion) return set_val("angrylion");
        return set_val("gliden64");
    }
    if (std::strcmp(k, "mupen64plus-rsp-plugin") == 0) {
        return set_val(want_angrylion ? "cxd4" : "hle");
    }
    if (std::strcmp(k, "mupen64plus-cpucore") == 0) {
        if (ctx->cfg.cpu_core == STORM_N64_CPU_PURE_INTERP) return set_val("pure_interpreter");
        if (ctx->cfg.cpu_core == STORM_N64_CPU_CACHED_INTERP) return set_val("cached_interpreter");
#if defined(__aarch64__) || defined(__arm__)
        return set_val("dynamic_recompiler");
#else
        return set_val("cached_interpreter");
#endif
    }
    if (std::strcmp(k, "mupen64plus-ForceDisableExtraMem") == 0) {
        return set_val(ctx->cfg.enable_expansion_pak ? "False" : "True");
    }
    if (std::strcmp(k, "mupen64plus-ThreadedRenderer") == 0) {
        // N64-033 / N64-034: keep single-thread deterministic GL rendering so teardown never races
        return set_val("False");
    }
    if (std::strcmp(k, "mupen64plus-EnableFBEmulation") == 0) {
        return set_val(ctx->cfg.enable_fb_emulation ? "True" : "False");
    }
    if (std::strcmp(k, "mupen64plus-EnableCopyColorToRDRAM") == 0) {
        return set_val(r4300.copy_color_to_rdram);
    }
    if (std::strcmp(k, "mupen64plus-EnableNativeResFactor") == 0) {
        return set_val("0");
    }
    if (std::strcmp(k, "mupen64plus-aspect") == 0) {
        return set_val(ctx->cfg.widescreen_16_9 ? "16:9 adjusted" : "4:3");
    }
    if (std::strcmp(k, "mupen64plus-43screensize") == 0) {
        int s = std::clamp(ctx->cfg.resolution_scale, 1, 8);
        if (s >= 8) return set_val("2560x1920");
        if (s == 7) return set_val("2240x1680");
        if (s == 6) return set_val("1920x1440");
        if (s == 5) return set_val("1600x1200");
        if (s == 4) return set_val("1280x960");
        if (s == 3) return set_val("960x720");
        if (s == 2) return set_val("640x480");
        return set_val("320x240");
    }
    if (std::strcmp(k, "mupen64plus-169screensize") == 0) {
        int s = std::clamp(ctx->cfg.resolution_scale, 1, 8);
        if (s >= 4) return set_val("1920x1080");
        if (s == 3) return set_val("1280x720");
        if (s == 2) return set_val("960x540");
        return set_val("640x360");
    }
    if (std::strcmp(k, "mupen64plus-EnableHWLighting") == 0) {
        return set_val(ctx->cfg.enable_hw_lighting ? "True" : "False");
    }
    if (std::strcmp(k, "mupen64plus-HybridFilter") == 0) {
        return set_val(ctx->optimization_profile >= STORM_OPT_BALANCED ? "True" : "False");
    }
    if (std::strcmp(k, "mupen64plus-BilinearMode") == 0) {
        return set_val(ctx->optimization_profile >= STORM_OPT_BALANCED ? "3point" : "standard");
    }
    if (std::strcmp(k, "mupen64plus-alt-map") == 0) {
        // N64 standard layout: D-Pad = D-Pad, LStick = Analog, RStick = C-buttons, L=L, R=R, Z=L2, A=B, B=Y
        return set_val("False");
    }
    if (std::strcmp(k, "mupen64plus-astick-deadzone") == 0) {
        return set_val("0");
    }
    if (std::strcmp(k, "mupen64plus-astick-sensitivity") == 0) {
        return set_val("100");
    }
    if (std::strncmp(k, "mupen64plus-pak", 15) == 0 && k[15] >= '1' && k[15] <= '4' && k[16] == '\0') {
        int p = k[15] - '1';
        switch (ctx->cfg.controller_pak[p]) {
            case STORM_N64_PAK_MEMPAK:   return set_val("memory");
            case STORM_N64_PAK_RUMBLE:   return set_val("rumble");
            case STORM_N64_PAK_TRANSFER: return set_val("transfer");
            default:                     return set_val("none");
        }
    }
    if (std::strncmp(k, "mupen64plus-tpak-rom-", 21) == 0 && k[21] >= '1' && k[21] <= '4') {
        int p = k[21] - '1';
        return set_val(ctx->tpak_rom_path[p].c_str());
    }
    if (std::strncmp(k, "mupen64plus-tpak-ram-", 21) == 0 && k[21] >= '1' && k[21] <= '4') {
        int p = k[21] - '1';
        return set_val(ctx->tpak_ram_path[p].c_str());
    }
    if (std::strcmp(k, "mupen64plus-CountPerOp") == 0) {
        return set_val(r4300.count_per_op);
    }
    if (std::strcmp(k, "mupen64plus-CountPerOpDenomPot") == 0) {
        return set_val(r4300.count_per_op_denom_pot);
    }
    if (std::strcmp(k, "mupen64plus-Framerate") == 0) {
        return set_val(r4300.framerate);
    }
    if (std::strcmp(k, "mupen64plus-FrameDuping") == 0) {
        return set_val((ctx->frame_skip > 0 || sizeof(void*) == 4) ? "True" : "False");
    }
    if (std::strcmp(k, "mupen64plus-virefresh") == 0) {
        return set_val(ctx->compiler.enabled() && ctx->cpu_overclock_pct > 115 ? r4300.vi_refresh : "Auto");
    }
    if (std::strcmp(k, "mupen64plus-MaxTxCacheSize") == 0) {
        return set_val((sizeof(void*) == 4) ? "500" : "4000");
    }
    if (std::strcmp(k, "mupen64plus-EnableTextureCache") == 0) {
        return set_val("True");
    }
    if (std::strcmp(k, "mupen64plus-EnableShadersStorage") == 0) {
        return set_val("True");
    }
    if (std::strcmp(k, "mupen64plus-MaxHiResTxVramLimit") == 0) {
        return set_val("0");
    }
    if (std::strcmp(k, "mupen64plus-angrylion-multithread") == 0) {
        return set_val("4");
    }
    if (std::strcmp(k, "mupen64plus-angrylion-sync") == 0) {
        return set_val("Low");
    }
    auto it = ctx->core_var_defaults.find(k);
    if (it != ctx->core_var_defaults.end() && !it->second.empty()) {
        return set_val(it->second.c_str());
    }
    return false;
}

bool RETRO_CALLCONV storm_environ_cb(unsigned cmd, void* data) {
    StormN64Context* ctx = g_active_ctx;
    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            auto fmt = *static_cast<const enum retro_pixel_format*>(data);
            if (fmt == RETRO_PIXEL_FORMAT_XRGB8888 || fmt == RETRO_PIXEL_FORMAT_RGB565 || fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
                if (ctx) ctx->libretro_pixfmt = fmt;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->system_dir.c_str() : ".";
            return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->save_dir.c_str() : ".";
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:
            if (!data) return false;
            return get_core_variable(ctx, static_cast<struct retro_variable*>(data));
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: {
            if (!data) return false;
            bool dirty = ctx ? ctx->vars_dirty : false;
            if (ctx) ctx->vars_dirty = false;
            *static_cast<bool*>(data) = dirty;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) *static_cast<bool*>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (data) {
                static_cast<struct retro_log_callback*>(data)->log = retro_log_cb;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_CLEAR_ALL_THREAD_WAITS_CB:
            if (data) {
                *static_cast<retro_environment_t*>(data) = reinterpret_cast<retro_environment_t>(storm_clear_all_thread_waits_cb);
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:
            if (!data) return false;
#ifdef __ANDROID__
            *static_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGLES3;
#else
            *static_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGL;
#endif
            return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER: {
            if (!data || !ctx) return false;
            auto* cb = static_cast<struct retro_hw_render_callback*>(data);
            if (!ctx->hw_gl.init(cb->context_type, cb->version_major, cb->version_minor, cb->depth, cb->stencil)) {
                return false;
            }
            uint32_t target_w = 640u, target_h = 480u;
            target_render_size(ctx, target_w, target_h);
            ctx->hw_gl.ensure_fbo(target_w, target_h);
            ctx->hw_gl.clear_current();
            cb->get_current_framebuffer = storm_hw_get_fbo;
            cb->get_proc_address = storm_hw_get_proc_address;
            ctx->hw_render = *cb;
            ctx->has_hw_render = true;
            ctx->hw_context_reset_done = false;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_SUBSYSTEM_INFO: {
            if (data && ctx) {
                const auto* subs = static_cast<const struct retro_subsystem_info*>(data);
                for (const auto* s = subs; s && s->ident; ++s) {
                    if (std::strcmp(s->ident, "ndd") == 0) {
                        ctx->dd_subsystem_id = s->id;
                        break;
                    }
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            if (!data || !ctx) return false;
            const auto* av = static_cast<const struct retro_system_av_info*>(data);
            if (av->geometry.base_width > 0 && av->geometry.base_height > 0) {
                ctx->video_w = static_cast<int>(av->geometry.base_width);
                ctx->video_h = static_cast<int>(av->geometry.base_height);
            }
            if (cmd == RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO) {
                if (av->timing.fps > 1.0) ctx->fps = static_cast<float>(av->timing.fps);
                if (av->timing.sample_rate > 1000.0) ctx->src_sample_rate = av->timing.sample_rate;
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS: {
            if (!data || !ctx) return false;
            const auto* map = static_cast<const struct retro_memory_map*>(data);
            if (map->descriptors && map->num_descriptors > 0) {
                ctx->mem_descs.assign(map->descriptors, map->descriptors + map->num_descriptors);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_GET_GAME_INFO_EXT:
            if (!data || !ctx) return false;
            *static_cast<const struct retro_game_info_ext**>(data) = &ctx->game_info_ext;
            return true;
        case RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE:
            if (!data || !ctx) return false;
            static_cast<struct retro_rumble_interface*>(data)->set_rumble_state = storm_set_rumble_state;
            ctx->has_rumble_if = true;
            return true;
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
            if (data && ctx) {
                ctx->disk_cb = *static_cast<const struct retro_disk_control_callback*>(data);
                ctx->has_disk_cb = true;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
            if (data && ctx) {
                ctx->disk_ext_cb = *static_cast<const struct retro_disk_control_ext_callback*>(data);
                ctx->has_disk_ext_cb = true;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_VARIABLES: {
            if (data && ctx) {
                const auto* vars = static_cast<const struct retro_variable*>(data);
                for (const auto* v = vars; v && v->key; ++v) {
                    if (!v->value) continue;
                    const char* semi = std::strchr(v->value, ';');
                    const char* start = semi ? semi + 1 : v->value;
                    while (*start == ' ' || *start == '\t') ++start;
                    const char* pipe = std::strchr(start, '|');
                    std::string def_val = pipe ? std::string(start, pipe - start) : std::string(start);
                    if (!def_val.empty()) ctx->core_var_defaults[v->key] = def_val;
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL: {
            if (data && ctx) {
                const struct retro_core_option_definition* defs =
                    (cmd == RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL)
                        ? static_cast<const struct retro_core_options_intl*>(data)->us
                        : static_cast<const struct retro_core_option_definition*>(data);
                for (const auto* d = defs; d && d->key; ++d) {
                    const char* def_val = (d->default_value && d->default_value[0]) ? d->default_value : d->values[0].value;
                    if (def_val && def_val[0]) ctx->core_var_defaults[d->key] = def_val;
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL: {
            if (data && ctx) {
                const struct retro_core_options_v2* v2 =
                    (cmd == RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL)
                        ? static_cast<const struct retro_core_options_v2_intl*>(data)->us
                        : static_cast<const struct retro_core_options_v2*>(data);
                const struct retro_core_option_v2_definition* defs = v2 ? v2->definitions : nullptr;
                for (const auto* d = defs; d && d->key; ++d) {
                    const char* def_val = (d->default_value && d->default_value[0]) ? d->default_value : d->values[0].value;
                    if (def_val && def_val[0]) ctx->core_var_defaults[d->key] = def_val;
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CONTENT_INFO_OVERRIDE:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
            return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            if (data) *static_cast<unsigned*>(data) = 2;
            return true;
        default:
            return false;
    }
}


#if defined(__ARM_NEON)
#include <arm_neon.h>
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_IX86)
#include <emmintrin.h>
#endif

static inline void storm_convert_rgb565_row_simd(const uint16_t* p16, uint32_t* dst, unsigned width) {
    unsigned x = 0;
#if defined(__ARM_NEON)
    const uint16x8_t m5 = vdupq_n_u16(0x1Fu);
    const uint16x8_t m6 = vdupq_n_u16(0x3Fu);
    const uint8x8_t a8 = vdup_n_u8(0xFFu);
    for (; x + 8 <= width; x += 8) {
        uint16x8_t v = vld1q_u16(p16 + x);
        uint16x8_t r5 = vshrq_n_u16(v, 11);
        uint16x8_t g6 = vandq_u16(vshrq_n_u16(v, 5), m6);
        uint16x8_t b5 = vandq_u16(v, m5);
        uint8x8x4_t rgba;
        rgba.val[0] = vmovn_u16(vorrq_u16(vshlq_n_u16(r5, 3), vshrq_n_u16(r5, 2)));
        rgba.val[1] = vmovn_u16(vorrq_u16(vshlq_n_u16(g6, 2), vshrq_n_u16(g6, 4)));
        rgba.val[2] = vmovn_u16(vorrq_u16(vshlq_n_u16(b5, 3), vshrq_n_u16(b5, 2)));
        rgba.val[3] = a8;
        vst4_u8(reinterpret_cast<uint8_t*>(dst + x), rgba);
    }
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_IX86)
    const __m128i m5 = _mm_set1_epi32(0x1F);
    const __m128i m6 = _mm_set1_epi32(0x3F);
    const __m128i a_mask = _mm_set1_epi32(static_cast<int>(0xFF000000u));
    const __m128i zero = _mm_setzero_si128();
    for (; x + 4 <= width; x += 4) {
        __m128i v16 = _mm_loadl_epi64(reinterpret_cast<const __m128i*>(p16 + x));
        __m128i v = _mm_unpacklo_epi16(v16, zero);
        __m128i r5 = _mm_srli_epi32(v, 11);
        __m128i g6 = _mm_and_si128(_mm_srli_epi32(v, 5), m6);
        __m128i b5 = _mm_and_si128(v, m5);
        __m128i r = _mm_or_si128(_mm_slli_epi32(r5, 3), _mm_srli_epi32(r5, 2));
        __m128i g = _mm_or_si128(_mm_slli_epi32(g6, 2), _mm_srli_epi32(g6, 4));
        __m128i b = _mm_or_si128(_mm_slli_epi32(b5, 3), _mm_srli_epi32(b5, 2));
        __m128i out = _mm_or_si128(_mm_or_si128(a_mask, _mm_slli_epi32(b, 16)), _mm_or_si128(_mm_slli_epi32(g, 8), r));
        _mm_storeu_si128(reinterpret_cast<__m128i*>(dst + x), out);
    }
#endif
    for (; x < width; ++x) {
        const uint16_t v = p16[x];
        const uint32_t r5 = (v >> 11) & 0x1Fu;
        const uint32_t g6 = (v >> 5) & 0x3Fu;
        const uint32_t b5 = v & 0x1Fu;
        const uint32_t r = (r5 << 3) | (r5 >> 2);
        const uint32_t g = (g6 << 2) | (g6 >> 4);
        const uint32_t b = (b5 << 3) | (b5 >> 2);
        dst[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
    }
}

void RETRO_CALLCONV storm_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch) {
    StormN64Context* ctx = g_active_ctx;
    if (!ctx || !data || width == 0 || height == 0) return;
    if (ctx->skip_this_video_frame) return;
    ctx->video_w = static_cast<int>(width);
    ctx->video_h = static_cast<int>(height);

    if (data == RETRO_HW_FRAME_BUFFER_VALID) {
        if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
            ctx->last_hw_w = static_cast<int>(width);
            ctx->last_hw_h = static_cast<int>(height);
#ifdef __ANDROID__
            // Zero-copy path: flush & create EGLSync fence on GPU, avoid blocking glReadPixels per frame!
            ctx->hw_gl.publish_hw_frame(width, height, ctx->hw_render.bottom_left_origin);
            ctx->hw_frame_dirty_readback.store(true, std::memory_order_release);
            ctx->compiler.record_zero_copy_frame();
#else
            // Desktop / smoke test: mark dirty for lazy readback on get_raw_frame_rgba/copy_frame
            ctx->hw_frame_dirty_readback.store(true, std::memory_order_release);
#endif
        }
        return;
    }

    ctx->hw_frame_dirty_readback.store(false, std::memory_order_release);
    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    ctx->raw_rgba_buf.resize(total);
    uint32_t* dst = ctx->raw_rgba_buf.data();

    if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_XRGB8888) {
        StormCompiler::blit_xrgb8888_to_rgba(
            static_cast<const uint8_t*>(data), pitch, dst,
            static_cast<int>(width), static_cast<int>(height), ctx->compiler.simd_active());
    } else if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_RGB565) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            storm_convert_rgb565_row_simd(
                reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch),
                dst + static_cast<size_t>(y) * width,
                width);
        }
    } else {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = srow[x];
                uint32_t r = ((p >> 10) & 0x1Fu) * 255u / 31u;
                uint32_t g = ((p >> 5) & 0x1Fu) * 255u / 31u;
                uint32_t b = (p & 0x1Fu) * 255u / 31u;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    }
}

size_t RETRO_CALLCONV storm_audio_sample_batch_cb(const int16_t* data, size_t frames) {
    StormN64Context* ctx = g_active_ctx;
    if (ctx && data && frames > 0) {
        ctx->audio_dsp.push_source_frames(data, static_cast<int>(frames), ctx->src_sample_rate, ctx->audio_cfg);
    }
    return frames;
}

void RETRO_CALLCONV storm_audio_sample_cb(int16_t left, int16_t right) {
    int16_t buf[2] = {left, right};
    storm_audio_sample_batch_cb(buf, 1);
}

void RETRO_CALLCONV storm_input_poll_cb(void) {
}

static void resolve_port_input(const StormN64Context* ctx, unsigned port, uint32_t& out_keys, int16_t& out_sx, int16_t& out_sy) {
    if (!ctx || port >= 4) {
        out_keys = 0;
        out_sx = 0;
        out_sy = 0;
        return;
    }
    const int p = static_cast<int>(port);
    if (ctx->netplay_remote_session) {
        if (p != ctx->netplay_local_slot && ctx->remote_active[port]) {
            out_keys = ctx->remote_keys[port];
            out_sx = ctx->remote_stick_x[port];
            out_sy = ctx->remote_stick_y[port];
            return;
        }
        if (p == ctx->netplay_local_slot && p != 0) {
            out_keys = ctx->player_keys[port] != 0 ? ctx->player_keys[port] : ctx->player_keys[0];
            if (ctx->stick_x[port] != 0 || ctx->stick_y[port] != 0) {
                out_sx = ctx->stick_x[port];
                out_sy = ctx->stick_y[port];
            } else {
                out_sx = ctx->stick_x[0];
                out_sy = ctx->stick_y[0];
            }
            return;
        }
    }
    out_keys = ctx->player_keys[port];
    out_sx = ctx->stick_x[port];
    out_sy = ctx->stick_y[port];
}

static uint16_t map_storm_keys_to_retro_mask(const StormN64Context* ctx, unsigned port, uint32_t k) {
    if (!ctx || port >= 4) return 0;
    uint16_t mask = 0;
    // Standard mupen64plus-alt-map=False layout:
    // A->B, B->Y, Z->L2, START->START, L->L, R->R, D-Pad->D-Pad (C-buttons via RIGHT_ANALOG).
    if (k & STORM_KEY_A)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
    if (k & STORM_KEY_B)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_Y);
    if (k & STORM_KEY_Z)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L2);
    if (k & STORM_KEY_START) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
    if (k & STORM_KEY_L)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L);
    if (k & STORM_KEY_R)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R);
    if (k & STORM_KEY_UP)    mask |= (1u << RETRO_DEVICE_ID_JOYPAD_UP);
    if (k & STORM_KEY_DOWN)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_DOWN);
    if (k & STORM_KEY_LEFT)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_LEFT);
    if (k & STORM_KEY_RIGHT) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_RIGHT);

    // Aleck 64 COIN/TEST/SERVICE mapped to unused JOYPAD_SELECT / R3 / L3 (NEVER collide with Z/L2!).
    if (port == 0) {
        if ((k & STORM_KEY_ALECK_COIN) || ctx->coin_frames > 0) {
            mask |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
        }
        if (k & STORM_KEY_ALECK_TEST) {
            mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R3);
        }
        if (k & STORM_KEY_ALECK_SERVICE) {
            mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L3);
        }
    }
    return mask;
}

int16_t RETRO_CALLCONV storm_input_state_cb(unsigned port, unsigned device, unsigned index, unsigned id) {
    StormN64Context* ctx = g_active_ctx;
    if (!ctx || port >= 4) return 0;
    uint32_t k = 0;
    int16_t sx = 0, sy = 0;
    resolve_port_input(ctx, port, k, sx, sy);
    if (device == RETRO_DEVICE_JOYPAD) {
        uint16_t m = map_storm_keys_to_retro_mask(ctx, port, k);
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(m);
        if (id < 16) return (m & (1u << id)) ? 1 : 0;
        return 0;
    }
    if (device == RETRO_DEVICE_ANALOG) {
        if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) {
            if (id == RETRO_DEVICE_ID_ANALOG_X) return sx;
            if (id == RETRO_DEVICE_ID_ANALOG_Y) return sy;
        } else if (index == RETRO_DEVICE_INDEX_ANALOG_RIGHT) {
            if (id == RETRO_DEVICE_ID_ANALOG_X) {
                if (k & STORM_KEY_C_RIGHT) return 32767;
                if (k & STORM_KEY_C_LEFT)  return -32767;
            }
            if (id == RETRO_DEVICE_ID_ANALOG_Y) {
                if (k & STORM_KEY_C_DOWN) return 32767;
                if (k & STORM_KEY_C_UP)   return -32767;
            }
        }
        return 0;
    }
    if (device == RETRO_DEVICE_MOUSE && port < 4) {
        if (id == RETRO_DEVICE_ID_MOUSE_X) {
            if (ctx->mouse_enabled[port] && ctx->mouse_dx[port] != 0) {
                int16_t v = ctx->mouse_dx[port];
                ctx->mouse_dx[port] = 0;
                return static_cast<int16_t>(std::clamp<int>(v, -127, 127));
            }
            int dx = static_cast<int>(sx) / 2400;
            if (k & STORM_KEY_RIGHT) dx += 6;
            if (k & STORM_KEY_LEFT)  dx -= 6;
            return static_cast<int16_t>(std::clamp(dx, -24, 24));
        }
        if (id == RETRO_DEVICE_ID_MOUSE_Y) {
            if (ctx->mouse_enabled[port] && ctx->mouse_dy[port] != 0) {
                int16_t v = ctx->mouse_dy[port];
                ctx->mouse_dy[port] = 0;
                return static_cast<int16_t>(std::clamp<int>(v, -127, 127));
            }
            int dy = static_cast<int>(sy) / 2400;
            if (k & STORM_KEY_DOWN) dy += 6;
            if (k & STORM_KEY_UP)   dy -= 6;
            return static_cast<int16_t>(std::clamp(dy, -24, 24));
        }
        if (id == RETRO_DEVICE_ID_MOUSE_LEFT) {
            return ((ctx->mouse_buttons[port] & 1u) || (k & (STORM_KEY_A | STORM_KEY_Z))) ? 1 : 0;
        }
        if (id == RETRO_DEVICE_ID_MOUSE_RIGHT) {
            return ((ctx->mouse_buttons[port] & 2u) || (k & STORM_KEY_B)) ? 1 : 0;
        }
        return 0;
    }
    return 0;
}

} // namespace storm
