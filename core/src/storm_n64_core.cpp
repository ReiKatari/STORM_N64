#include "storm_n64_ctx.hpp"

extern "C" {
#include "rc_hash.h"
#include "rc_consoles.h"
}

#include <algorithm>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

bool LibretroApi::load() {
    if (lib.is_loaded() && init && run) return true;
#ifdef _WIN32
    const char* dll_name = "mupen64plus_next_libretro.dll";
#else
    const char* dll_name = "libmupen64plus_next_libretro.so";
#endif
    if (!lib.load_near_self(dll_name)) return false;
    bool ok = true;
    ok &= lib.symbol("retro_init", init);
    ok &= lib.symbol("retro_deinit", deinit);
    ok &= lib.symbol("retro_api_version", api_version);
    ok &= lib.symbol("retro_get_system_info", get_system_info);
    ok &= lib.symbol("retro_get_system_av_info", get_system_av_info);
    ok &= lib.symbol("retro_set_environment", set_environment);
    ok &= lib.symbol("retro_set_video_refresh", set_video_refresh);
    ok &= lib.symbol("retro_set_audio_sample", set_audio_sample);
    ok &= lib.symbol("retro_set_audio_sample_batch", set_audio_sample_batch);
    ok &= lib.symbol("retro_set_input_poll", set_input_poll);
    ok &= lib.symbol("retro_set_input_state", set_input_state);
    ok &= lib.symbol("retro_set_controller_port_device", set_controller_port_device);
    ok &= lib.symbol("retro_reset", reset);
    ok &= lib.symbol("retro_run", run);
    ok &= lib.symbol("retro_serialize_size", serialize_size);
    ok &= lib.symbol("retro_serialize", serialize);
    ok &= lib.symbol("retro_unserialize", unserialize);
    ok &= lib.symbol("retro_cheat_reset", cheat_reset);
    ok &= lib.symbol("retro_cheat_set", cheat_set);
    ok &= lib.symbol("retro_load_game", load_game);
    lib.symbol("retro_load_game_special", load_game_special);
    ok &= lib.symbol("retro_unload_game", unload_game);
    ok &= lib.symbol("retro_get_region", get_region);
    ok &= lib.symbol("retro_get_memory_data", get_memory_data);
    ok &= lib.symbol("retro_get_memory_size", get_memory_size);
    if (!ok) {
        lib.unload();
        return false;
    }
    return true;
}

namespace storm {
std::recursive_mutex g_libretro_mu;
StormN64Context* g_active_ctx = nullptr;
StormN64Context* g_loaded_ctx = nullptr;
} // namespace storm

namespace {

using namespace storm;

static void bind_fastmem_regions(StormN64Context* ctx) {
    ctx->compiler.fastmem().invalidate();
    if (!ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return;
    void* ram = ctx->libretro.get_memory_data(RETRO_MEMORY_SYSTEM_RAM);
    size_t ram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (ram && ram_sz > 0) ctx->compiler.fastmem().bind(FASTMEM_SLOT_0, ram, ram_sz);
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0) ctx->compiler.fastmem().bind(FASTMEM_SLOT_1, sram, sram_sz);
    if (!ctx->rom_data.empty()) ctx->compiler.fastmem().bind(FASTMEM_SLOT_5, ctx->rom_data.data(), ctx->rom_data.size());
}

static void cleanup_staged_files(StormN64Context* ctx) {
    if (!ctx) return;
    if (!ctx->staged_dd_disk_path.empty()) {
        std::remove(ctx->staged_dd_disk_path.c_str());
        ctx->staged_dd_disk_path.clear();
    }
    if (!ctx->staged_dd_boot_cart_path.empty()) {
        std::remove(ctx->staged_dd_boot_cart_path.c_str());
        ctx->staged_dd_boot_cart_path.clear();
    }
    if (!ctx->staged_rom_temp_path.empty()) {
        std::remove(ctx->staged_rom_temp_path.c_str());
        ctx->staged_rom_temp_path.clear();
    }
}

static void unload_backend_locked(StormN64Context* ctx) {
    if (!ctx) return;
    if (ctx->rom_loaded && ctx->libretro.lib.is_loaded()) {
        g_active_ctx = ctx;
        const bool hw_bound = (ctx->has_hw_render && ctx->hw_gl.is_ready()) ? ctx->hw_gl.make_current() : false;
        // Keep HW GL context bound across context_destroy() AND unload_game() so GLideN64 romClosed() safely cleans up GL objects
        if (hw_bound && ctx->hw_context_reset_done && ctx->hw_render.context_destroy) {
            ctx->hw_render.context_destroy();
        }
        ctx->libretro.unload_game();
        ctx->hw_gl.clear_current();
        ctx->libretro.deinit();
        if (g_loaded_ctx == ctx) g_loaded_ctx = nullptr;
        if (g_active_ctx == ctx) g_active_ctx = nullptr;
    } else if (g_active_ctx == ctx) {
        g_active_ctx = nullptr;
    }
    ctx->hw_gl.clear_current();
    ctx->hw_gl.destroy();
    cleanup_staged_files(ctx);
    ctx->has_hw_render = false;
    ctx->hw_context_reset_done = false;
    ctx->hw_frame_dirty_readback.store(false, std::memory_order_release);
    ctx->rom_loaded = false;
    ctx->mem_descs.clear();
    ctx->compiler.fastmem().invalidate();
    ctx->rewind.reset();
    ctx->video_pp.reset();
    ctx->audio_dsp.reset();
    ctx->runahead_state.clear();
    ctx->last_sram_snapshot.clear();
    ctx->raw_rgba_buf.clear();
    ctx->sram_dirty = false;
    ctx->loaded_ra_hash[0] = '\0';
}

static int init_backend_with_rom_locked(StormN64Context* ctx, int was_zip = 0) {
    if (!ctx || ctx->rom_data.empty()) return -1;
    if (!ctx->libretro.load()) return -2;

    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (g_loaded_ctx && g_loaded_ctx != ctx) {
        unload_backend_locked(g_loaded_ctx);
    }
    if (ctx->rom_loaded) {
        unload_backend_locked(ctx);
    }

    int mode = storm_n64_resolve_compiler_mode(ctx->cfg.compiler_mode);
    ctx->compiler.configure(true, mode);

    std::string detect_hint = ctx->rom_virtual_name;
    if (!ctx->rom_entry_name.empty()) detect_hint += "/" + ctx->rom_entry_name;

    prepare_rom_payload(ctx->rom_data, !ctx->rom_entry_name.empty() ? ctx->rom_entry_name : ctx->rom_virtual_name);
    fill_rom_info(ctx->rom_data.data(), ctx->rom_data.size(), detect_hint.c_str(), was_zip, &ctx->rom_info);

    if (ctx->cfg.bios_64dd_ipl_path[0]) {
        std::string ipl_p = ctx->cfg.bios_64dd_ipl_path;
        std::string low_p = to_lower_str(ipl_p.c_str());
        for (char& ch : low_p) if (ch == '\\') ch = '/';
        const std::string suffix = "/mupen64plus/ipl.n64";
        if (low_p.size() > suffix.size() &&
            low_p.compare(low_p.size() - suffix.size(), suffix.size(), suffix) == 0) {
            ctx->system_dir = ipl_p.substr(0, ipl_p.size() - suffix.size());
        } else {
            ctx->system_dir = dirname_of(ctx->cfg.bios_64dd_ipl_path);
        }
    } else if (ctx->cfg.bios_aleck64_path[0]) {
        ctx->system_dir = dirname_of(ctx->cfg.bios_aleck64_path);
    } else if (!ctx->rom_virtual_name.empty() && ctx->rom_virtual_name.find_first_of("/\\") != std::string::npos) {
        ctx->system_dir = dirname_of(ctx->rom_virtual_name.c_str());
    }
    stage_dd_ipl_if_needed(ctx);
    stage_aleck64_aux_if_needed(ctx);

    g_active_ctx = ctx;
    ctx->vars_dirty = true;
    ctx->libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    ctx->has_hw_render = false;
    ctx->hw_context_reset_done = false;
    ctx->hw_frame_dirty_readback.store(false, std::memory_order_release);
    ctx->dd_subsystem_id = 0x201;
    ctx->frame_counter = 0;

    ctx->libretro.set_environment(storm_environ_cb);
    ctx->libretro.set_video_refresh(storm_video_refresh_cb);
    ctx->libretro.set_audio_sample(storm_audio_sample_cb);
    ctx->libretro.set_audio_sample_batch(storm_audio_sample_batch_cb);
    ctx->libretro.set_input_poll(storm_input_poll_cb);
    ctx->libretro.set_input_state(storm_input_state_cb);
    ctx->libretro.init();

    ctx->ext_dir = dirname_of(ctx->rom_virtual_name.c_str());
    ctx->ext_name = basename_no_ext(ctx->rom_virtual_name.c_str());
    ctx->ext_ext = to_lower_ext(!ctx->rom_entry_name.empty() ? ctx->rom_entry_name.c_str() : ctx->rom_virtual_name.c_str());
    if (!ctx->ext_ext.empty() && ctx->ext_ext[0] == '.') ctx->ext_ext.erase(0, 1);

    std::memset(&ctx->game_info_ext, 0, sizeof(ctx->game_info_ext));
    ctx->game_info_ext.full_path = ctx->rom_virtual_name.c_str();
    ctx->game_info_ext.dir = ctx->ext_dir.c_str();
    ctx->game_info_ext.name = ctx->ext_name.c_str();
    ctx->game_info_ext.ext = ctx->ext_ext.c_str();
    ctx->game_info_ext.data = ctx->rom_data.data();
    ctx->game_info_ext.size = ctx->rom_data.size();

    struct retro_game_info ginfo{};
    ginfo.path = ctx->rom_virtual_name.c_str();
    ginfo.data = ctx->rom_data.data();
    ginfo.size = ctx->rom_data.size();

    bool loaded = false;
    std::string ext_lower = "." + ctx->ext_ext;
    if (ctx->rom_info.platform == STORM_PLATFORM_N64DD && (ext_lower == ".ndd" || ext_lower == ".d64") &&
        ctx->libretro.load_game_special && ctx->dd_subsystem_id != 0) {
        std::string work_dir = (!ctx->save_dir.empty() && ctx->save_dir != ".") ? ctx->save_dir : ctx->system_dir;
        if (work_dir.empty() || work_dir == ".") work_dir = ctx->ext_dir;
        ensure_dir_recursive(work_dir);

        std::string disk_path = (!was_zip && file_exists_nonempty(ctx->rom_virtual_name.c_str()))
            ? ctx->rom_virtual_name
            : (work_dir + "/storm_dd_active.ndd");
        if (disk_path != ctx->rom_virtual_name) {
            if (write_file_bytes(disk_path.c_str(), ctx->rom_data.data(), ctx->rom_data.size())) {
                ctx->staged_dd_disk_path = disk_path;
            }
        }
        std::string cart_path = find_paired_dd_cart_path(ctx->rom_virtual_name);
        if (!cart_path.empty() && file_exists_nonempty(disk_path.c_str())) {
            struct retro_game_info dd_info[2] = {};
            dd_info[0].path = disk_path.c_str();
            dd_info[1].path = cart_path.c_str();
            loaded = ctx->libretro.load_game_special(ctx->dd_subsystem_id, dd_info, 2);
        } else if (file_exists_nonempty(disk_path.c_str())) {
            // Standalone 64DD disk (e.g. Mario Artist): boot via 64DD IPL + M64CMD_DISK_OPEN
            struct retro_game_info dd_only{};
            dd_only.path = disk_path.c_str();
            loaded = ctx->libretro.load_game_special(ctx->dd_subsystem_id, &dd_only, 1);
            if (!loaded) {
                std::string stub_path = work_dir + "/storm_dd_boot_stub.z64";
                if (build_standalone_dd_boot_stub(ctx, stub_path)) {
                    ctx->staged_dd_boot_cart_path = stub_path;
                    struct retro_game_info dd_info[2] = {};
                    dd_info[0].path = disk_path.c_str();
                    dd_info[1].path = stub_path.c_str();
                    loaded = ctx->libretro.load_game_special(ctx->dd_subsystem_id, dd_info, 2);
                }
            }
        }
    }

    if (!loaded) {
        loaded = ctx->libretro.load_game(&ginfo);
    }

    if (!loaded) {
        ctx->hw_gl.clear_current();
        ctx->libretro.deinit();
        ctx->hw_gl.destroy();
        cleanup_staged_files(ctx);
        g_active_ctx = nullptr;
        return -3;
    }

    struct retro_system_av_info av{};
    ctx->libretro.get_system_av_info(&av);
    if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
        ctx->video_w = static_cast<int>(av.geometry.base_width);
        ctx->video_h = static_cast<int>(av.geometry.base_height);
    } else {
        uint32_t tw = 640u, th = 480u;
        target_render_size(ctx, tw, th);
        ctx->video_w = static_cast<int>(tw);
        ctx->video_h = static_cast<int>(th);
    }
    if (av.timing.fps > 1.0) ctx->fps = static_cast<float>(av.timing.fps);
    if (av.timing.sample_rate > 1000.0) ctx->src_sample_rate = av.timing.sample_rate;

    if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
        ctx->hw_gl.clear_current();
    }

    bool use_dd_mouse = ctx->mouse_enabled[0];
    if (ctx->rom_info.platform == STORM_PLATFORM_N64DD) {
        std::string low = to_lower_str(ctx->rom_virtual_name.c_str());
        if (low.find("mario artist") != std::string::npos || low.find("paint studio") != std::string::npos ||
            low.find("talent studio") != std::string::npos || low.find("polygon studio") != std::string::npos ||
            low.find("communication") != std::string::npos || low.find("simcity") != std::string::npos) {
            use_dd_mouse = true;
            ctx->mouse_enabled[0] = true;
        }
    }
    for (unsigned p = 0; p < 4; ++p) {
        unsigned dev = (p == 0 && use_dd_mouse) ? RETRO_DEVICE_MOUSE
                     : (ctx->mouse_enabled[p] ? RETRO_DEVICE_MOUSE : RETRO_DEVICE_JOYPAD);
        ctx->libretro.set_controller_port_device(p, dev);
    }

    ctx->rom_loaded = true;
    g_loaded_ctx = ctx;

    bind_fastmem_regions(ctx);
    reapply_cheats(ctx);

    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);

    if (ext_lower != ".ndd" && ext_lower != ".d64") {
        rc_hash_generate_from_buffer(ctx->loaded_ra_hash, RC_CONSOLE_NINTENDO_64,
                                     ctx->rom_data.data(), ctx->rom_data.size());
    } else {
        std::snprintf(ctx->loaded_ra_hash, sizeof(ctx->loaded_ra_hash), "%s", ctx->rom_info.md5);
    }

    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0) {
        const auto* sp = static_cast<const uint8_t*>(sram);
        ctx->last_sram_snapshot.assign(sp, sp + sram_sz);
    } else {
        ctx->last_sram_snapshot.clear();
    }
    ctx->sram_dirty = false;
    return 0;
}

} // namespace

extern "C" {

STORM_N64_API const char* storm_n64_version(void) { return STORM_N64_VERSION_STRING; }

STORM_N64_API StormN64Context* storm_n64_create(void) {
    auto* ctx = new StormN64Context();
    storm_n64_get_default_config(&ctx->cfg);
    ctx->audio_cfg.highpass_mode = ctx->cfg.audio_highpass_mode;
    ctx->audio_cfg.interp_mode = ctx->cfg.audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = ctx->cfg.channel_volumes[i];
    ctx->audio_cfg.master_volume = ctx->cfg.master_volume;
    ctx->audio_cfg.dynamic_rate_control = ctx->cfg.dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = ctx->cfg.drc_max_skew;
    ctx->audio_cfg.target_sample_rate = 48000;
    ctx->ra_state = storm::ra_create();
    ctx->compiler.configure(true, storm_n64_resolve_compiler_mode(ctx->cfg.compiler_mode));
    return ctx;
}

STORM_N64_API void storm_n64_destroy(StormN64Context* ctx) {
    if (!ctx) return;
    {
        std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
        std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
        ctx->netplay.stop();
        unload_backend_locked(ctx);
        if (ctx->ra_state) {
            storm::ra_destroy(ctx->ra_state);
            ctx->ra_state = nullptr;
        }
    }
    delete ctx;
}

STORM_N64_API void storm_n64_reset(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return;
    storm::g_active_ctx = ctx;
    if (ctx->has_hw_render) ctx->hw_gl.make_current();
    ctx->libretro.reset();
    ctx->hw_gl.clear_current();
    ctx->rewind.reset();
    ctx->audio_dsp.reset();
    ctx->video_pp.reset();
}

STORM_N64_API void storm_n64_get_default_config(StormN64Config* out_cfg) {
    if (!out_cfg) return;
    std::memset(out_cfg, 0, sizeof(*out_cfg));
    out_cfg->compiler_mode = STORM_COMPILER_BALANCED;
    out_cfg->region_mode = STORM_REGION_AUTO;
    out_cfg->rdp_plugin = STORM_N64_RDP_GLIDEN64;
    out_cfg->cpu_core = STORM_N64_CPU_AUTO;
    out_cfg->resolution_scale = (sizeof(void*) == 4) ? 1 : 2;
    out_cfg->enable_expansion_pak = 1;
    out_cfg->controller_pak[0] = STORM_N64_PAK_MEMPAK;
    out_cfg->controller_pak[1] = STORM_N64_PAK_NONE;
    out_cfg->controller_pak[2] = STORM_N64_PAK_NONE;
    out_cfg->controller_pak[3] = STORM_N64_PAK_NONE;
    out_cfg->widescreen_16_9 = 0;
    out_cfg->threaded_renderer = 0;
    out_cfg->fsr_mode = 2;
    out_cfg->fsr_quality = STORM_FSR_SUPER_QUALITY;
    out_cfg->color_correction_mode = STORM_COLOR_CORRECTION_DISABLED;
    out_cfg->video_filter = STORM_VIDEO_FILTER_FSR3;
    out_cfg->audio_highpass_mode = STORM_AUDIO_HIGHPASS_ACCURATE;
    out_cfg->audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
    for (int i = 0; i < 6; ++i) out_cfg->channel_volumes[i] = 1.0f;
    out_cfg->master_volume = 1.0f;
    out_cfg->run_ahead_frames = 0;
    out_cfg->rewind_enabled = 1;
    out_cfg->rewind_buffer_mb = (sizeof(void*) == 4) ? 16 : 32;
    out_cfg->rewind_interval = 2;
    out_cfg->dynamic_rate_control = 1;
    out_cfg->drc_max_skew = 0.005f;
    out_cfg->optimization_profile = STORM_OPT_BALANCED;
    out_cfg->enable_fb_emulation = 1;
    out_cfg->enable_hw_lighting = 0;
}

STORM_N64_API int storm_n64_set_config(StormN64Context* ctx, const StormN64Config* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->cfg = *cfg;
    ctx->vars_dirty = true;
    ctx->optimization_profile = std::clamp(cfg->optimization_profile, 0, 3);
    ctx->audio_cfg.highpass_mode = cfg->audio_highpass_mode;
    ctx->audio_cfg.interp_mode = cfg->audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = cfg->channel_volumes[i];
    ctx->audio_cfg.master_volume = cfg->master_volume;
    ctx->audio_cfg.dynamic_rate_control = cfg->dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = cfg->drc_max_skew;
    ctx->compiler.configure(true, storm_n64_resolve_compiler_mode(cfg->compiler_mode));
    if (!ctx->user_rewind_custom) {
        ctx->rewind.configure(cfg->rewind_enabled != 0 && !ctx->hardcore_mode, cfg->rewind_buffer_mb, cfg->rewind_interval);
    }
    return 0;
}

STORM_N64_API int storm_n64_set_audio_config(StormN64Context* ctx, const StormN64AudioConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->audio_cfg = *cfg;
    if (ctx->audio_cfg.target_sample_rate <= 0) ctx->audio_cfg.target_sample_rate = 48000;
    return 0;
}

STORM_N64_API int storm_n64_load_rom_file(StormN64Context* ctx, const char* rom_path) {
    if (!ctx || !rom_path) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::vector<uint8_t> buf;
    std::string vname;
    int was_zip = 0;
    ctx->extracted_aux_files.clear();
    if (!storm::load_rom_from_path(rom_path, buf, vname, &was_zip, &ctx->extracted_aux_files)) return -1;
    ctx->rom_data = std::move(buf);
    ctx->rom_virtual_name = rom_path;
    ctx->rom_entry_name = vname;
    return init_backend_with_rom_locked(ctx, was_zip);
}

STORM_N64_API int storm_n64_load_rom_buffer(StormN64Context* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    const auto* bytes = static_cast<const uint8_t*>(data);
    int was_zip = 0;
    ctx->extracted_aux_files.clear();
    if (size >= 4 && bytes[0] == 0x50 && bytes[1] == 0x4B && bytes[2] == 0x03 && bytes[3] == 0x04) {
        std::vector<uint8_t> raw(bytes, bytes + size);
        std::string ename;
        if (storm::extract_n64_from_zip(raw, ctx->rom_data, ename, &ctx->extracted_aux_files)) {
            was_zip = 1;
            ctx->rom_virtual_name = (virtual_name && virtual_name[0]) ? virtual_name : ename;
            ctx->rom_entry_name = ename;
            return init_backend_with_rom_locked(ctx, was_zip);
        }
    }
    ctx->rom_data.assign(bytes, bytes + size);
    ctx->rom_virtual_name = (virtual_name && virtual_name[0]) ? virtual_name : "game.z64";
    ctx->rom_entry_name = ctx->rom_virtual_name;
    return init_backend_with_rom_locked(ctx, was_zip);
}

STORM_N64_API void storm_n64_unload_rom(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    unload_backend_locked(ctx);
}

STORM_N64_API int storm_n64_inspect_rom_file(const char* rom_path, StormN64RomInfo* out_info) {
    if (!rom_path || !out_info) return -1;
    std::vector<uint8_t> buf;
    std::string vname;
    int was_zip = 0;
    if (!storm::load_rom_from_path(rom_path, buf, vname, &was_zip, nullptr)) return -1;
    std::string hint = std::string(rom_path) + (vname.empty() ? std::string() : ("/" + vname));
    storm::fill_rom_info(buf.data(), buf.size(), hint.c_str(), was_zip, out_info);
    return 0;
}

STORM_N64_API int storm_n64_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormN64RomInfo* out_info) {
    if (!data || size == 0 || !out_info) return -1;
    const auto* bytes = static_cast<const uint8_t*>(data);
    int was_zip = 0;
    if (size >= 4 && bytes[0] == 0x50 && bytes[1] == 0x4B && bytes[2] == 0x03 && bytes[3] == 0x04) {
        std::vector<uint8_t> raw(bytes, bytes + size);
        std::vector<uint8_t> extracted;
        std::string ename;
        if (storm::extract_n64_from_zip(raw, extracted, ename, nullptr)) {
            std::string hint = (virtual_name && virtual_name[0]) ? (std::string(virtual_name) + "/" + ename) : ename;
            storm::fill_rom_info(extracted.data(), extracted.size(), hint.c_str(), 1, out_info);
            return 0;
        }
    }
    std::string hint = (virtual_name && virtual_name[0]) ? virtual_name : "game.z64";
    storm::fill_rom_info(bytes, size, hint.c_str(), was_zip, out_info);
    return 0;
}

STORM_N64_API int storm_n64_get_rom_info(const StormN64Context* ctx, StormN64RomInfo* out_info) {
    if (!ctx || !out_info || !ctx->rom_loaded) return -1;
    *out_info = ctx->rom_info;
    return 0;
}

STORM_N64_API int storm_n64_apply_patch_file(StormN64Context* ctx, const char* patch_path) {
    if (!ctx || !patch_path || ctx->rom_data.empty()) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::vector<uint8_t> patch;
    if (!storm::read_file_bytes(patch_path, patch)) return -1;
    std::vector<uint8_t> out_rom;
    if (!storm::apply_soft_patch(ctx->rom_data.data(), ctx->rom_data.size(), patch.data(), patch.size(), out_rom)) return -1;
    ctx->rom_data = std::move(out_rom);
    return init_backend_with_rom_locked(ctx);
}

STORM_N64_API int storm_n64_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                               const void* patch_data, size_t patch_size,
                                               uint8_t** out_patched, size_t* out_size) {
    if (!rom_data || !patch_data || !out_patched || !out_size) return -1;
    std::vector<uint8_t> out_rom;
    if (!storm::apply_soft_patch(static_cast<const uint8_t*>(rom_data), rom_size,
                                 static_cast<const uint8_t*>(patch_data), patch_size, out_rom)) return -1;
    uint8_t* p = static_cast<uint8_t*>(std::malloc(out_rom.size()));
    if (!p) return -1;
    std::memcpy(p, out_rom.data(), out_rom.size());
    *out_patched = p;
    *out_size = out_rom.size();
    return 0;
}

STORM_N64_API void storm_n64_free_buffer(void* ptr) { std::free(ptr); }

STORM_N64_API void storm_n64_set_keys(StormN64Context* ctx, uint32_t mask) {
    if (!ctx) return;
    ctx->player_keys[0] = mask;
    if (mask & STORM_KEY_POWER) storm_n64_reset(ctx);
}

STORM_N64_API void storm_n64_set_player_keys(StormN64Context* ctx, int player_0_to_3, uint32_t mask) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->player_keys[player_0_to_3] = mask;
}

STORM_N64_API void storm_n64_set_player_analog(StormN64Context* ctx, int player_0_to_3, int16_t stick_x, int16_t stick_y) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->stick_x[player_0_to_3] = stick_x;
    ctx->stick_y[player_0_to_3] = stick_y;
}

STORM_N64_API void storm_n64_set_player_pak(StormN64Context* ctx, int player_0_to_3, int pak_mode) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->cfg.controller_pak[player_0_to_3] = pak_mode;
    ctx->vars_dirty = true;
}

STORM_N64_API void storm_n64_set_transfer_pak_rom(StormN64Context* ctx, int player_0_to_3, const char* gb_rom_path, const char* gb_save_path) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->tpak_rom_path[player_0_to_3] = gb_rom_path ? gb_rom_path : "";
    ctx->tpak_ram_path[player_0_to_3] = gb_save_path ? gb_save_path : "";
    if (!ctx->tpak_rom_path[player_0_to_3].empty()) {
        ctx->cfg.controller_pak[player_0_to_3] = STORM_N64_PAK_TRANSFER;
    }
    ctx->vars_dirty = true;
}

STORM_N64_API void storm_n64_set_mouse_state(StormN64Context* ctx, int player_0_to_3, int16_t delta_x, int16_t delta_y, int left_btn, int right_btn, int enabled) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->mouse_dx[player_0_to_3] = static_cast<int16_t>(std::clamp<int>(ctx->mouse_dx[player_0_to_3] + delta_x, -127, 127));
    ctx->mouse_dy[player_0_to_3] = static_cast<int16_t>(std::clamp<int>(ctx->mouse_dy[player_0_to_3] + delta_y, -127, 127));
    ctx->mouse_buttons[player_0_to_3] = static_cast<uint8_t>((left_btn ? 1u : 0u) | (right_btn ? 2u : 0u));
    const bool en = (enabled != 0);
    if (ctx->mouse_enabled[player_0_to_3] != en) {
        ctx->mouse_enabled[player_0_to_3] = en;
        if (ctx->rom_loaded && ctx->libretro.lib.is_loaded() && ctx->libretro.set_controller_port_device) {
            ctx->libretro.set_controller_port_device(static_cast<unsigned>(player_0_to_3),
                                                     en ? RETRO_DEVICE_MOUSE : RETRO_DEVICE_JOYPAD);
        }
    }
}

STORM_N64_API float storm_n64_get_rumble_strength(const StormN64Context* ctx, int player_0_to_3) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return 0.0f;
    return ctx->rumble_strength[player_0_to_3];
}

STORM_N64_API int storm_n64_acquire_hw_gl_image(StormN64Context* ctx, void** out_egl_image, int* out_w, int* out_h, int* out_bottom_left_origin) {
    if (!ctx || !ctx->has_hw_render || !ctx->hw_gl.is_ready()) return -1;
    uint32_t w = 0, h = 0;
    bool bl = true;
    if (!ctx->hw_gl.acquire_egl_image(out_egl_image, &w, &h, &bl)) return -1;
    if (out_w) *out_w = static_cast<int>(w);
    if (out_h) *out_h = static_cast<int>(h);
    if (out_bottom_left_origin) *out_bottom_left_origin = bl ? 1 : 0;
    return 0;
}

STORM_N64_API void storm_n64_release_hw_gl_image(StormN64Context* ctx) {
    if (ctx) ctx->hw_gl.release_egl_image();
}

STORM_N64_API void storm_n64_dd_flip_side(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->dd_flip_frames = 10;
    ctx->dd_cur_side ^= 1;
    if (ctx->has_disk_cb && ctx->disk_cb.get_num_images && ctx->disk_cb.set_image_index) {
        unsigned n = ctx->disk_cb.get_num_images();
        if (n > 1) {
            unsigned next = (ctx->disk_cb.get_image_index() + 1) % n;
            ctx->disk_cb.set_eject_state(true);
            ctx->disk_cb.set_image_index(next);
            ctx->disk_cb.set_eject_state(false);
            ctx->dd_cur_disk = static_cast<int>(next);
        }
    }
}

STORM_N64_API void storm_n64_dd_eject_insert(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->dd_eject_frames = 10;
    ctx->dd_inserted = ctx->dd_inserted ? 0 : 1;
    if (ctx->has_disk_cb && ctx->disk_cb.set_eject_state) {
        ctx->disk_cb.set_eject_state(ctx->dd_inserted == 0);
    }
}

STORM_N64_API int storm_n64_dd_mount_disk_file(StormN64Context* ctx, const char* ndd_path) {
    if (!ctx || !ndd_path || !ndd_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::snprintf(ctx->cfg.dd_disk_path, sizeof(ctx->cfg.dd_disk_path), "%s", ndd_path);
    if (ctx->has_disk_ext_cb && ctx->disk_ext_cb.replace_image_index) {
        struct retro_game_info info{};
        info.path = ndd_path;
        return ctx->disk_ext_cb.replace_image_index(0, &info) ? 0 : -1;
    }
    return 0;
}

STORM_N64_API int storm_n64_dd_get_status(const StormN64Context* ctx, int* out_disk, int* out_side, int* out_num_disks, int* out_inserted) {
    if (!ctx) return -1;
    if (out_disk) *out_disk = ctx->dd_cur_disk;
    if (out_side) *out_side = ctx->dd_cur_side;
    if (out_num_disks) *out_num_disks = ctx->dd_num_disks;
    if (out_inserted) *out_inserted = ctx->dd_inserted;
    return 0;
}

STORM_N64_API void storm_n64_insert_coin(StormN64Context* ctx, int /*slot*/) {
    if (!ctx) return;
    ctx->coin_frames = 8;
}

STORM_N64_API int storm_n64_run_frame(StormN64Context* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return -1;

    auto t0 = std::chrono::steady_clock::now();
    storm::g_active_ctx = ctx;

    auto np_st = ctx->netplay.get_status();
    const bool is_remote_np = np_st.active && np_st.mode != storm::STORM_MP_LOCAL;
    ctx->netplay_remote_session = is_remote_np;
    if (np_st.active) {
        uint8_t local_slot = static_cast<uint8_t>(std::clamp(np_st.player_slot, 0, 3));
        ctx->netplay_local_slot = static_cast<int>(local_slot);
        uint32_t local_mask = ctx->player_keys[local_slot];
        int16_t local_sx = ctx->stick_x[local_slot];
        int16_t local_sy = ctx->stick_y[local_slot];
        if (is_remote_np && local_slot != 0) {
            if (local_mask == 0) local_mask = ctx->player_keys[0];
            if (local_sx == 0 && local_sy == 0) {
                local_sx = ctx->stick_x[0];
                local_sy = ctx->stick_y[0];
            }
        }
        ctx->netplay.send_input_state(ctx->frame_counter, local_slot, local_mask, local_sx, local_sy);
        uint32_t rf = 0;
        uint8_t rslot = 0;
        uint32_t rmask = 0;
        int16_t rsx = 0, rsy = 0;
        while (ctx->netplay.poll_remote_input(rf, rslot, rmask, &rsx, &rsy)) {
            if (rslot < 4 && rslot != local_slot) {
                ctx->remote_keys[rslot] = rmask;
                ctx->remote_stick_x[rslot] = rsx;
                ctx->remote_stick_y[rslot] = rsy;
                ctx->remote_active[rslot] = true;
            }
        }
    }

    if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
        if (!ctx->hw_gl.make_current()) return -1;
        uint32_t target_w = static_cast<uint32_t>(std::max(320, ctx->video_w));
        uint32_t target_h = static_cast<uint32_t>(std::max(240, ctx->video_h));
        storm::target_render_size(ctx, target_w, target_h);
        ctx->hw_gl.ensure_fbo(target_w, target_h);
        if (!ctx->hw_context_reset_done && ctx->hw_render.context_reset) {
            ctx->hw_render.context_reset();
            ctx->hw_context_reset_done = true;
        }
    }

    int ra_frames = ctx->hardcore_mode ? 0 : std::clamp(ctx->cfg.run_ahead_frames, 0, 2);
    if (ra_frames > 0) {
        size_t sz = ctx->libretro.serialize_size();
        if (sz > 0) {
            ctx->runahead_state.resize(sz);
            if (ctx->libretro.serialize(ctx->runahead_state.data(), sz)) {
                for (int i = 0; i < ra_frames; ++i) ctx->libretro.run();
                ctx->libretro.unserialize(ctx->runahead_state.data(), sz);
            }
        }
    }

    bool skip_video = false;
    if (ctx->frame_counter > 2) {
        if (ctx->frame_skip > 0) {
            skip_video = (ctx->frame_skip_counter++ % (ctx->frame_skip + 1)) != 0;
        } else if (sizeof(void*) == 4) {
            const double budget_us = 1000000.0 / std::clamp<double>(ctx->fps, 25.0, 120.0);
            const double avg_us = ctx->compiler.avg_frame_time_us();
            if (avg_us > budget_us * 1.12) {
                skip_video = (ctx->frame_skip_counter++ & 1) != 0;
            } else {
                ctx->frame_skip_counter = 0;
            }
        }
    }
    ctx->skip_this_video_frame = skip_video;

    ctx->libretro.run();
    ctx->skip_this_video_frame = false;
    ++ctx->frame_counter;

    if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
        ctx->hw_gl.clear_current();
    }

    if (ctx->dd_flip_frames > 0) --ctx->dd_flip_frames;
    if (ctx->dd_eject_frames > 0) --ctx->dd_eject_frames;
    if (ctx->coin_frames > 0) --ctx->coin_frames;

    if (!ctx->hardcore_mode && ctx->rewind.enabled() && ctx->rewind.should_capture_frame()) {
        size_t sz = ctx->libretro.serialize_size();
        if (sz > 0) {
            ctx->scratch_state.resize(sz);
            if (ctx->libretro.serialize(ctx->scratch_state.data(), sz)) {
                uint64_t blocks_scanned = 0;
                ctx->rewind.push_state(ctx->scratch_state.data(), sz, ctx->compiler.simd_active(), &blocks_scanned);
                ctx->compiler.record_rewind_blocks(blocks_scanned);
            }
        }
    }

    if (ctx->ra_state) storm::ra_do_frame(ctx->ra_state, ctx);

    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0 && ctx->last_sram_snapshot.size() == sram_sz) {
        if (std::memcmp(sram, ctx->last_sram_snapshot.data(), sram_sz) != 0) {
            ctx->sram_dirty = true;
            const auto* sp = static_cast<const uint8_t*>(sram);
            ctx->last_sram_snapshot.assign(sp, sp + sram_sz);
        }
    }

    auto t1 = std::chrono::steady_clock::now();
    double us = std::chrono::duration<double, std::micro>(t1 - t0).count();
    ctx->compiler.record_frame_time_us(us);
    return 0;
}

STORM_N64_API void storm_n64_set_fast_forward(StormN64Context* ctx, float mult) {
    if (!ctx) return;
    float clamped = (mult <= 0.0f || !(mult == mult)) ? 16.0f : std::clamp(mult, 0.25f, 16.0f);
    ctx->fast_forward.store(clamped, std::memory_order_release);
    ctx->audio_dsp.set_fast_forward_mult(clamped);
}

} // extern "C"
