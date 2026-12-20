#include "storm_n64_ctx.hpp"

extern "C" {
#include "rc_hash.h"
#include "rc_consoles.h"
}

#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

namespace storm {

void reapply_cheats(StormN64Context* ctx) {
    if (!ctx || !ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return;
    ctx->libretro.cheat_reset();
    if (ctx->hardcore_mode) return;
    unsigned idx = 0;
    for (const auto& ch : ctx->cheats) {
        if (!ch.enabled) continue;
        auto lines = parse_and_normalize_cheat_lines(ch.code.c_str(), ctx->rom_info.platform);
        for (const auto& line : lines) {
            ctx->libretro.cheat_set(idx++, true, line.code.c_str());
        }
    }
}

StormRaState* ra_state_from_ctx(const StormN64Context* ctx) { return ctx ? ctx->ra_state : nullptr; }
std::recursive_mutex& core_mutex_from_ctx(const StormN64Context* ctx) { return const_cast<StormN64Context*>(ctx)->core_mu; }
bool is_hardcore_from_ctx(const StormN64Context* ctx) { return ctx ? ctx->hardcore_mode : false; }

uint32_t ra_peek_core_memory(const StormN64Context* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    if (!ctx || !ctx->rom_loaded || !ctx->libretro.lib.is_loaded() || !buffer || num_bytes == 0) return 0;
    std::memset(buffer, 0, num_bytes);
    const uint8_t* ram = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
    const size_t ram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (!ram || ram_sz == 0) return 0;
    uint32_t off = address & 0x007FFFFFu;
    if (off >= ram_sz) return 0;
    uint32_t n = std::min<uint32_t>(num_bytes, static_cast<uint32_t>(ram_sz - off));
    std::memcpy(buffer, ram + off, n);
    return n;
}

} // namespace storm

extern "C" {

STORM_N64_API int storm_n64_get_video_info(const StormN64Context* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx) return -1;
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    if (out_fps) *out_fps = ctx->fps;
    return 0;
}

STORM_N64_API int storm_n64_copy_frame(StormN64Context* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (!storm::ensure_hw_raw_rgba_ready(ctx) || ctx->video_w <= 0 || ctx->video_h <= 0) return -1;
    int stride = (dst_stride_px > 0) ? dst_stride_px : ctx->video_w;
    ctx->video_pp.process_frame(
        ctx->raw_rgba_buf.data(), ctx->video_w, ctx->video_h,
        ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter, false,
        dst, stride, pixel_format, ctx->compiler.simd_active());
    if (ctx->compiler.simd_active()) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_N64_API int storm_n64_get_raw_frame_rgba(const StormN64Context* ctx_c, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx_c || !out_ptr) return -1;
    auto* ctx = const_cast<StormN64Context*>(ctx_c);
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (!storm::ensure_hw_raw_rgba_ready(ctx)) return -1;
    *out_ptr = ctx->raw_rgba_buf.data();
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    return 0;
}

STORM_N64_API int storm_n64_read_audio(StormN64Context* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_N64_API void storm_n64_set_audio_sample_rate(StormN64Context* ctx, int sample_rate) {
    if (!ctx || sample_rate < 8000 || sample_rate > 192000) return;
    ctx->audio_cfg.target_sample_rate = sample_rate;
}

STORM_N64_API void storm_n64_set_audio_buffer_level(StormN64Context* ctx, float fill_ratio) {
    if (!ctx) return;
    ctx->audio_dsp.set_external_fill_ratio(fill_ratio);
}

STORM_N64_API void storm_n64_set_audio_latency_ms(StormN64Context* ctx, int latency_ms) {
    if (!ctx) return;
    ctx->audio_latency_ms = std::clamp(latency_ms, 6, 250);
}

STORM_N64_API void storm_n64_set_rewind_active(StormN64Context* ctx, int active) {
    if (ctx) ctx->audio_dsp.set_rewind_active(active != 0);
}


STORM_N64_API void storm_n64_set_audio_stereo_panorama(StormN64Context* ctx, int level_0_to_12) {
    if (ctx) ctx->audio_dsp.set_stereo_panorama(level_0_to_12);
}

STORM_N64_API void storm_n64_flush_rewind_audio(StormN64Context* ctx) {
    if (ctx) ctx->audio_dsp.flush_rewind_audio();
}

STORM_N64_API int storm_n64_save_state_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    size_t sz = ctx->libretro.serialize_size();
    if (sz == 0) return -1;
    std::vector<uint8_t> buf(sz);
    storm::g_active_ctx = ctx;
    if (!ctx->libretro.serialize(buf.data(), sz)) return -1;
    return storm::write_file_bytes(path, buf.data(), buf.size()) ? 0 : -1;
}

STORM_N64_API int storm_n64_load_state_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    std::vector<uint8_t> buf;
    if (!storm::read_file_bytes(path, buf)) return -1;
    storm::g_active_ctx = ctx;
    const bool ok = ctx->libretro.unserialize(buf.data(), buf.size());
    if (ok) ctx->audio_dsp.clear_ring();
    return ok ? 0 : -1;
}

STORM_N64_API int storm_n64_save_state_buffer(StormN64Context* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    size_t sz = ctx->libretro.serialize_size();
    if (out_size) *out_size = sz;
    if (sz == 0 || !dst || capacity < sz) return -1;
    storm::g_active_ctx = ctx;
    return ctx->libretro.serialize(dst, sz) ? 0 : -1;
}

STORM_N64_API int storm_n64_load_state_buffer(StormN64Context* ctx, const void* src, size_t size) {
    if (!ctx || !src || size == 0 || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    storm::g_active_ctx = ctx;
    const bool ok = ctx->libretro.unserialize(src, size);
    if (ok) ctx->audio_dsp.clear_ring();
    return ok ? 0 : -1;
}

STORM_N64_API int storm_n64_save_sram_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sz == 0) return 0;
    if (!storm::write_file_bytes(path, sram, sz)) return -1;
    ctx->sram_dirty = false;
    return 0;
}

STORM_N64_API int storm_n64_load_sram_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sz == 0) return 0;
    std::vector<uint8_t> buf;
    if (!storm::read_file_bytes(path, buf)) return -1;
    size_t n = std::min(sz, buf.size());
    std::memcpy(sram, buf.data(), n);
    ctx->last_sram_snapshot.assign(static_cast<const uint8_t*>(sram), static_cast<const uint8_t*>(sram) + sz);
    ctx->sram_dirty = false;
    return 0;
}

STORM_N64_API int storm_n64_is_sram_dirty(const StormN64Context* ctx) { return (ctx && ctx->sram_dirty) ? 1 : 0; }

STORM_N64_API int storm_n64_rewind_step(StormN64Context* ctx) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(storm::g_libretro_mu);
    std::vector<uint8_t> st;
    if (!ctx->rewind.pop_state(st, ctx->compiler.simd_active())) return -1;
    storm::g_active_ctx = ctx;
    if (!ctx->libretro.unserialize(st.data(), st.size())) return -1;
    if (ctx->has_hw_render) ctx->hw_gl.make_current();
    ctx->libretro.run();
    if (ctx->has_hw_render) ctx->hw_gl.clear_current();
    return 0;
}

STORM_N64_API int storm_n64_rewind_available_frames(const StormN64Context* ctx) { return ctx ? ctx->rewind.available_frames() : 0; }

STORM_N64_API void storm_n64_cheats_clear(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->cheats.clear();
    storm::reapply_cheats(ctx);
}

STORM_N64_API int storm_n64_cheat_add(StormN64Context* ctx, const char* name, const char* code, int enabled) {
    if (!ctx || !code) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->cheats.push_back(ActiveCheat{ name ? name : "Cheat", code, enabled != 0 });
    storm::reapply_cheats(ctx);
    return 0;
}

STORM_N64_API int storm_n64_read_memory(const StormN64Context* ctx, int region, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !ctx->rom_loaded || !dst || len == 0) return -1;
    if (region == STORM_MEM_CART_ROM) {
        if (addr >= ctx->rom_data.size()) return -1;
        size_t n = std::min(len, ctx->rom_data.size() - addr);
        std::memcpy(dst, ctx->rom_data.data() + addr, n);
        return static_cast<int>(n);
    }
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* ptr = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - addr);
    std::memcpy(dst, ptr + addr, n);
    return static_cast<int>(n);
}

STORM_N64_API int storm_n64_write_memory(StormN64Context* ctx, int region, uint32_t addr, const uint8_t* src, size_t len) {
    if (!ctx || !ctx->rom_loaded || !src || len == 0) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    uint8_t* ptr = static_cast<uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - addr);
    std::memcpy(ptr + addr, src, n);
    return static_cast<int>(n);
}

STORM_N64_API int storm_n64_compute_ra_hash(const char* rom_path, int platform, char out_md5_33[33]) {
    if (!rom_path || !out_md5_33) return -1;
    std::vector<uint8_t> buf;
    std::string vname;
    if (!storm::load_rom_from_path(rom_path, buf, vname, nullptr, nullptr)) return -1;
    return storm_n64_compute_ra_hash_buffer(buf.data(), buf.size(), platform, out_md5_33);
}

STORM_N64_API int storm_n64_compute_ra_hash_buffer(const void* data, size_t size, int /*platform*/, char out_md5_33[33]) {
    if (!data || size == 0 || !out_md5_33) return -1;
    std::memset(out_md5_33, 0, 33);
    const auto* bytes = static_cast<const uint8_t*>(data);
    int fmt = storm::detect_rom_format(bytes, size, "rom.z64");
    if (fmt == 1 || fmt == 2) {
        std::vector<uint8_t> z64(bytes, bytes + size);
        storm::normalize_to_z64(z64, fmt);
        return rc_hash_generate_from_buffer(out_md5_33, RC_CONSOLE_NINTENDO_64, z64.data(), z64.size()) ? 0 : -1;
    }
    return rc_hash_generate_from_buffer(out_md5_33, RC_CONSOLE_NINTENDO_64, bytes, size) ? 0 : -1;
}

STORM_N64_API int storm_n64_get_loaded_ra_hash(const StormN64Context* ctx, char out_md5_33[33]) {
    if (!ctx || !out_md5_33 || !ctx->loaded_ra_hash[0]) return -1;
    std::memcpy(out_md5_33, ctx->loaded_ra_hash, 33);
    return 0;
}

STORM_N64_API void storm_n64_set_upscale(StormN64Context* ctx, int scale, int mode) {
    if (!ctx) return;
    // Note: when HW GLideN64 is active, resolution_scale drives RDP internal resolution directly; never double-upscale on CPU.
    ctx->upscale_scale = std::clamp(scale, 1, 4);
    ctx->upscale_mode = mode;
}

STORM_N64_API int storm_n64_get_upscaled_size(const StormN64Context* ctx, int* out_w, int* out_h) {
    if (!ctx) return -1;
    const bool allow_cpu_upscale = !ctx->has_hw_render && (ctx->upscale_mode != STORM_UPSCALE_NONE);
    int s = allow_cpu_upscale ? std::clamp(ctx->upscale_scale, 1, 4) : 1;
    if (out_w) *out_w = ctx->video_w * s;
    if (out_h) *out_h = ctx->video_h * s;
    return 0;
}

STORM_N64_API int storm_n64_copy_upscaled_frame(StormN64Context* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (!storm::ensure_hw_raw_rgba_ready(ctx) || ctx->video_w <= 0 || ctx->video_h <= 0) return -1;
    if (ctx->has_hw_render || ctx->upscale_mode == STORM_UPSCALE_NONE) {
        return storm_n64_copy_frame(ctx, dst, dst_stride_px, pixel_format);
    }
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    int out_w = ctx->video_w * s;
    int stride = (dst_stride_px > 0) ? dst_stride_px : out_w;
    ctx->pp_rgba_buf.resize(static_cast<size_t>(ctx->video_w) * static_cast<size_t>(ctx->video_h));
    ctx->video_pp.process_frame(ctx->raw_rgba_buf.data(), ctx->video_w, ctx->video_h,
                                ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter, false,
                                ctx->pp_rgba_buf.data(), ctx->video_w, STORM_PIXEL_FORMAT_RGBA8888,
                                ctx->compiler.simd_active());
    storm::upscale_rgba_frame_to(ctx->pp_rgba_buf.data(), ctx->video_w, ctx->video_h,
                                 s, ctx->upscale_mode, dst, stride, pixel_format,
                                 ctx->compiler.simd_active(), ctx->upscaled_rgba_buf);
    return 0;
}

STORM_N64_API void storm_n64_set_performance(StormN64Context* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    ctx->cpu_overclock_pct = ctx->hardcore_mode ? 100 : std::clamp(cpu_overclock_pct, 50, 300);
    ctx->frame_skip = std::clamp(frame_skip, 0, 8);
    ctx->vars_dirty = true;
}

STORM_N64_API int storm_n64_mem_search_reset(StormN64Context* ctx, int region, int value_size) {
    if (!ctx || !ctx->rom_loaded) return -1;
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!mem || sz == 0) return -1;
    ctx->mem_search.reset(region, value_size, mem, sz);
    return ctx->mem_search.count();
}

STORM_N64_API int storm_n64_mem_search_filter(StormN64Context* ctx, int op, uint32_t target_value) {
    if (!ctx || !ctx->rom_loaded) return -1;
    unsigned lib_id = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!mem || sz == 0) return -1;
    return ctx->mem_search.filter(op, target_value, mem, sz);
}

STORM_N64_API int storm_n64_mem_search_get_results(const StormN64Context* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx || !ctx->rom_loaded) return 0;
    unsigned lib_id = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, mem, sz);
}

STORM_N64_API void storm_n64_set_optimization_profile(StormN64Context* ctx, int profile) {
    if (!ctx) return;
    ctx->optimization_profile = std::clamp(profile, 0, 3);
    ctx->vars_dirty = true;
}

STORM_N64_API int storm_n64_set_compiler_config(StormN64Context* ctx, int enabled, int mode) {
    if (!ctx) return -1;
    int resolved = storm_n64_resolve_compiler_mode(mode);
    ctx->cfg.compiler_mode = resolved;
    ctx->compiler.configure(enabled != 0, resolved);
    ctx->vars_dirty = true;
    return resolved;
}

STORM_N64_API int storm_n64_get_compiler_stats(const StormN64Context* ctx, StormN64CompilerStats* out_stats) {
    if (!ctx || !out_stats) return -1;
    ctx->compiler.fill_stats(out_stats, false);
    return 0;
}

STORM_N64_API int storm_n64_resolve_compiler_mode(int requested_mode) {
    if (requested_mode == STORM_COMPILER_AUTO) return STORM_COMPILER_BALANCED;
    return std::clamp<int>(requested_mode, STORM_COMPILER_LOW_LATENCY, STORM_COMPILER_ACCURACY);
}

STORM_N64_API int storm_n64_set_hardcore_mode(StormN64Context* ctx, int enabled) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->hardcore_mode = (enabled != 0);
    if (ctx->hardcore_mode) {
        ctx->rewind.configure(false, 0, 1);
        ctx->cpu_overclock_pct = 100;
        if (ctx->rom_loaded) {
            storm::reapply_cheats(ctx);
            storm_n64_ra_reset(ctx);
        }
    } else {
        ctx->rewind.configure(ctx->cfg.rewind_enabled != 0, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    }
    return 0;
}

STORM_N64_API int storm_n64_get_hardcore_mode(const StormN64Context* ctx) { return (ctx && ctx->hardcore_mode) ? 1 : 0; }

static void reset_netplay_remote_state(StormN64Context* ctx) {
    if (!ctx) return;
    for (int i = 0; i < 4; ++i) {
        ctx->remote_keys[i] = 0;
        ctx->remote_stick_x[i] = 0;
        ctx->remote_stick_y[i] = 0;
        ctx->remote_active[i] = false;
    }
    ctx->netplay_remote_session = false;
    ctx->netplay_local_slot = 0;
}

STORM_N64_API int storm_n64_netplay_start_local(StormN64Context* ctx, const char* game_title) {
    reset_netplay_remote_state(ctx);
    return ctx && ctx->netplay.start_local_loopback("STORM N64", game_title ? game_title : "") ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_start_lan_host(StormN64Context* ctx, const char* game_title, const char* room_name, uint16_t tcp_port) {
    if (!ctx) return -1;
    reset_netplay_remote_state(ctx);
    return ctx->netplay.start_lan_host("STORM N64", game_title ? game_title : "", room_name ? room_name : "",
                                       tcp_port == 0 ? 54326 : tcp_port) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_start_lan_client(StormN64Context* ctx, const char* host_ip, uint16_t tcp_port) {
    if (!ctx) return -1;
    reset_netplay_remote_state(ctx);
    return ctx->netplay.start_lan_client(host_ip ? host_ip : "127.0.0.1", tcp_port == 0 ? 54326 : tcp_port) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_start_internet(StormN64Context* ctx, int mode, const char* room_code, int player_slot,
                                                   const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data) {
    if (!ctx) return -1;
    reset_netplay_remote_state(ctx);
    storm::StormNetplayTransport::RelaySendFn fn = nullptr;
    if (relay_cb) {
        fn = [relay_cb, user_data](const std::string& code, const storm::StormMpPacket& pkt) -> bool {
            const uint8_t* ptr = pkt.payload.empty() ? nullptr : pkt.payload.data();
            const uint16_t len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), 60000u));
            return relay_cb(code.c_str(), pkt.frame, pkt.channel, pkt.player_slot, pkt.flags, ptr, len, user_data) != 0;
        };
    }
    return ctx->netplay.start_internet_room(mode, room_code ? room_code : "", player_slot,
                                            "STORM N64", game_title ? game_title : "", std::move(fn)) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    if (!out_rooms || max_rooms <= 0) return 0;
    auto rooms = storm::StormNetplayTransport::discover_lan_rooms(timeout_ms);
    const int n = static_cast<int>(std::min<size_t>(rooms.size(), static_cast<size_t>(max_rooms)));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_rooms[i], 0, sizeof(StormNetplayLanRoom));
        std::snprintf(out_rooms[i].host_ip, sizeof(out_rooms[i].host_ip), "%s", rooms[i].host_ip.c_str());
        out_rooms[i].port = rooms[i].port;
        std::snprintf(out_rooms[i].room_name, sizeof(out_rooms[i].room_name), "%s", rooms[i].room_name.c_str());
        std::snprintf(out_rooms[i].emulator, sizeof(out_rooms[i].emulator), "%s", rooms[i].emulator.c_str());
        std::snprintf(out_rooms[i].game_title, sizeof(out_rooms[i].game_title), "%s", rooms[i].game_title.c_str());
        out_rooms[i].player_count = rooms[i].player_count;
    }
    return n;
}

STORM_N64_API int storm_n64_netplay_push_relay_packet(StormN64Context* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                                      uint8_t flags, const uint8_t* payload, uint16_t payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{ frame, channel, player_slot, flags, {} };
    if (payload && payload_len > 0) pkt.payload.assign(payload, payload + payload_len);
    ctx->netplay.push_incoming_relay_packet(pkt);
    return 0;
}

STORM_N64_API int storm_n64_netplay_get_status(const StormN64Context* ctx, StormNetplayStatus* out_status) {
    if (!ctx || !out_status) return -1;
    storm::StormMpStatus st = ctx->netplay.get_status();
    std::memset(out_status, 0, sizeof(StormNetplayStatus));
    out_status->mode = st.mode;
    out_status->active = st.active ? 1 : 0;
    out_status->connected = st.connected ? 1 : 0;
    out_status->player_slot = st.player_slot;
    out_status->player_count = st.player_count;
    out_status->ping_ms = st.ping_ms;
    out_status->tx_packets = st.tx_packets;
    out_status->rx_packets = st.rx_packets;
    std::snprintf(out_status->room_code, sizeof(out_status->room_code), "%s", st.room_code.c_str());
    std::snprintf(out_status->status_text, sizeof(out_status->status_text), "%s", st.status_text.c_str());
    return 0;
}

STORM_N64_API void storm_n64_netplay_stop(StormN64Context* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
    reset_netplay_remote_state(ctx);
}

STORM_N64_API int storm_n64_netplay_send_input(StormN64Context* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    return ctx && ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_poll_input(StormN64Context* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx) return 0;
    uint32_t f = 0, m = 0;
    uint8_t s = 0;
    if (!ctx->netplay.poll_remote_input(f, s, m)) return 0;
    if (out_frame) *out_frame = f;
    if (out_player_slot) *out_player_slot = s;
    if (out_pad_mask) *out_pad_mask = m;
    return 1;
}

STORM_N64_API int storm_n64_netplay_set_relay_info(StormN64Context* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_N64_API int storm_n64_netplay_poll_outbound(StormN64Context* ctx, uint32_t* out_frame, uint16_t* out_channel,
                                                  uint8_t* out_player_slot, uint8_t* out_flags,
                                                  uint8_t* out_payload, uint16_t max_len, uint16_t* out_len) {
    if (!ctx) return 0;
    storm::StormMpPacket pkt{};
    if (!ctx->netplay.poll_outbound_packet(pkt)) return 0;
    if (out_frame) *out_frame = pkt.frame;
    if (out_channel) *out_channel = pkt.channel;
    if (out_player_slot) *out_player_slot = pkt.player_slot;
    if (out_flags) *out_flags = pkt.flags;
    const uint16_t copy_len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), max_len));
    if (out_payload && copy_len > 0) std::memcpy(out_payload, pkt.payload.data(), copy_len);
    if (out_len) *out_len = copy_len;
    return 1;
}

STORM_N64_API const char* storm_n64_b2_detect_simd(int* out_hw_simd) {
    bool hw = false;
    const char* name = storm::StormCompiler::detect_simd_backend(&hw);
    if (out_hw_simd) *out_hw_simd = hw ? 1 : 0;
    return name;
}

STORM_N64_API void storm_n64_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd) {
    storm::StormCompiler::swizzle_rgba_to_bgra(src, dst, count, use_simd != 0);
}

STORM_N64_API void storm_n64_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd) {
    std::vector<uint32_t> scratch;
    storm::upscale_rgba_frame_to(src, sw, sh, scale, STORM_UPSCALE_NONE, dst, dst_stride_px,
                                 STORM_PIXEL_FORMAT_RGBA8888, use_simd != 0, scratch);
}

} // extern "C"
