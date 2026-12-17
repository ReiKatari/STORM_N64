#ifndef STORM_N64_CTX_HPP
#define STORM_N64_CTX_HPP

#include "storm_n64_core.h"
#include "storm_internal.hpp"
#include "storm_dynlib.hpp"
#include "storm_hw_gl.hpp"

extern "C" {
#include "libretro.h"
}

#include <atomic>
#include <cstdio>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>

struct LibretroApi {
    storm::StormDynLib lib;
    void (*init)(void) = nullptr;
    void (*deinit)(void) = nullptr;
    unsigned (*api_version)(void) = nullptr;
    void (*get_system_info)(struct retro_system_info*) = nullptr;
    void (*get_system_av_info)(struct retro_system_av_info*) = nullptr;
    void (*set_environment)(retro_environment_t) = nullptr;
    void (*set_video_refresh)(retro_video_refresh_t) = nullptr;
    void (*set_audio_sample)(retro_audio_sample_t) = nullptr;
    void (*set_audio_sample_batch)(retro_audio_sample_batch_t) = nullptr;
    void (*set_input_poll)(retro_input_poll_t) = nullptr;
    void (*set_input_state)(retro_input_state_t) = nullptr;
    void (*set_controller_port_device)(unsigned, unsigned) = nullptr;
    void (*reset)(void) = nullptr;
    void (*run)(void) = nullptr;
    size_t (*serialize_size)(void) = nullptr;
    bool (*serialize)(void*, size_t) = nullptr;
    bool (*unserialize)(const void*, size_t) = nullptr;
    void (*cheat_reset)(void) = nullptr;
    void (*cheat_set)(unsigned, bool, const char*) = nullptr;
    bool (*load_game)(const struct retro_game_info*) = nullptr;
    bool (*load_game_special)(unsigned, const struct retro_game_info*, size_t) = nullptr;
    void (*unload_game)(void) = nullptr;
    unsigned (*get_region)(void) = nullptr;
    void* (*get_memory_data)(unsigned) = nullptr;
    size_t (*get_memory_size)(unsigned) = nullptr;

    bool load();
};

struct ActiveCheat {
    std::string name;
    std::string code;
    bool enabled = true;
};

struct StormN64Context {
    std::recursive_mutex core_mu;
    StormN64Config cfg{};
    StormN64AudioConfig audio_cfg{};
    StormN64RomInfo rom_info{};

    bool rom_loaded = false;
    LibretroApi libretro{};
    std::vector<uint8_t> rom_data;
    std::string rom_virtual_name;
    std::string rom_entry_name;
    std::string staged_dd_disk_path;
    std::string staged_dd_boot_cart_path;
    std::string staged_rom_temp_path;
    unsigned dd_subsystem_id = 0x201;
    std::string ext_dir;
    std::string ext_name;
    std::string ext_ext;
    retro_game_info_ext game_info_ext{};
    std::string system_dir = ".";
    std::string save_dir = ".";
    bool vars_dirty = true;
    std::unordered_map<std::string, std::string> core_var_defaults;
    std::vector<std::pair<std::string, std::vector<uint8_t>>> extracted_aux_files;

    // HW OpenGL/GLES3 render host for GLideN64
    storm::StormHwGlHost hw_gl;
    retro_hw_render_callback hw_render{};
    bool has_hw_render = false;
    bool hw_context_reset_done = false;
    std::atomic<bool> hw_frame_dirty_readback{false};
    int last_hw_w = 0;
    int last_hw_h = 0;

    retro_rumble_interface rumble_if{};
    bool has_rumble_if = false;
    retro_disk_control_callback disk_cb{};
    retro_disk_control_ext_callback disk_ext_cb{};
    bool has_disk_cb = false;
    bool has_disk_ext_cb = false;

    // Video state
    int video_w = 640;
    int video_h = 480;
    float fps = 60.0f;
    double src_sample_rate = 44100.0;
    unsigned libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    std::vector<uint32_t> raw_rgba_buf;
    std::vector<uint32_t> pp_rgba_buf;
    std::vector<uint32_t> upscaled_rgba_buf;
    storm::VideoPostProcessor video_pp;

    // Audio & timing
    storm::AudioDsp audio_dsp;
    int audio_latency_ms = 24;
    std::atomic<float> fast_forward{1.0f};
    int upscale_scale = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int frame_skip_counter = 0;
    bool skip_this_video_frame = false;
    int optimization_profile = STORM_OPT_BALANCED;
    bool user_rewind_custom = false;

    // Input state (4 players + Analog + Mouse + Transfer Pak + Rumble + 64DD + Aleck 64)
    uint32_t player_keys[4] = {0, 0, 0, 0};
    int16_t stick_x[4] = {0, 0, 0, 0};
    int16_t stick_y[4] = {0, 0, 0, 0};
    uint32_t remote_keys[4] = {0, 0, 0, 0};
    int16_t remote_stick_x[4] = {0, 0, 0, 0};
    int16_t remote_stick_y[4] = {0, 0, 0, 0};
    bool remote_active[4] = {false, false, false, false};
    bool netplay_remote_session = false;
    int netplay_local_slot = 0;
    int16_t mouse_dx[4] = {0, 0, 0, 0};
    int16_t mouse_dy[4] = {0, 0, 0, 0};
    uint8_t mouse_buttons[4] = {0, 0, 0, 0};
    bool mouse_enabled[4] = {false, false, false, false};
    std::string tpak_rom_path[4];
    std::string tpak_ram_path[4];
    float rumble_strength[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    int dd_flip_frames = 0;
    int dd_eject_frames = 0;
    int dd_cur_disk = 0;
    int dd_cur_side = 0;
    int dd_num_disks = 1;
    int dd_inserted = 1;
    int coin_frames = 0;
    uint32_t frame_counter = 0;

    std::vector<retro_memory_descriptor> mem_descs;
    storm::RewindRingBuffer rewind;
    std::vector<uint8_t> scratch_state;
    std::vector<uint8_t> runahead_state;
    std::vector<ActiveCheat> cheats;
    storm::MemSearchSession mem_search;
    storm::StormCompiler compiler;
    storm::StormRaState* ra_state = nullptr;
    bool hardcore_mode = false;
    bool sram_dirty = false;
    std::vector<uint8_t> last_sram_snapshot;
    char loaded_ra_hash[33] = {};
    storm::StormNetplayTransport netplay{};
    storm::StormTripleBuffer<std::vector<uint32_t>> b2_triple_buf{};
};

namespace storm {

extern std::recursive_mutex g_libretro_mu;
extern StormN64Context* g_active_ctx;
extern StormN64Context* g_loaded_ctx;

// Path & file utilities (storm_rom_loader.cpp)
FILE* storm_fopen_utf8(const char* path, const char* mode);
bool read_file_bytes(const char* path, std::vector<uint8_t>& out);
bool write_file_bytes(const char* path, const void* data, size_t size);
std::string to_lower_str(const char* s);
std::string to_lower_ext(const char* path);
std::string dirname_of(const char* path);
std::string basename_no_ext(const char* path);
void ensure_dir_recursive(const std::string& dir_path);
bool file_exists_nonempty(const char* path);

bool load_rom_from_path(const char* path, std::vector<uint8_t>& out, std::string& out_name,
                        int* out_was_zip = nullptr,
                        std::vector<std::pair<std::string, std::vector<uint8_t>>>* out_aux = nullptr);
bool extract_n64_from_zip(const std::vector<uint8_t>& zip_bytes,
                          std::vector<uint8_t>& out_rom,
                          std::string& out_name,
                          std::vector<std::pair<std::string, std::vector<uint8_t>>>* out_aux = nullptr);
int detect_rom_format(const uint8_t* data, size_t size, const char* name_hint);
void normalize_to_z64(std::vector<uint8_t>& buf, int rom_fmt);
void prepare_rom_payload(std::vector<uint8_t>& buf, const std::string& name_hint);
void fill_rom_info(const uint8_t* data, size_t size, const char* name_hint, int was_zip, StormN64RomInfo* out);
void compute_md5_hex(const uint8_t* data, size_t size, char out_hex[33], int rom_fmt = 0);
void stage_dd_ipl_if_needed(StormN64Context* ctx);
void stage_aleck64_aux_if_needed(StormN64Context* ctx);
std::string find_paired_dd_cart_path(const std::string& disk_virtual_path);
bool build_standalone_dd_boot_stub(const StormN64Context* ctx, const std::string& out_stub_path);

// Libretro callbacks & environment (storm_n64_env.cpp)
void target_render_size(const StormN64Context* ctx, uint32_t& out_w, uint32_t& out_h);
bool ensure_hw_raw_rgba_ready(StormN64Context* ctx);
void reapply_cheats(StormN64Context* ctx);
bool RETRO_CALLCONV storm_environ_cb(unsigned cmd, void* data);
void RETRO_CALLCONV storm_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch);
size_t RETRO_CALLCONV storm_audio_sample_batch_cb(const int16_t* data, size_t frames);
void RETRO_CALLCONV storm_audio_sample_cb(int16_t left, int16_t right);
void RETRO_CALLCONV storm_input_poll_cb(void);
int16_t RETRO_CALLCONV storm_input_state_cb(unsigned port, unsigned device, unsigned index, unsigned id);

} // namespace storm

#endif // STORM_N64_CTX_HPP
