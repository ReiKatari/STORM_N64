#ifndef STORM_N64_CORE_H
#define STORM_N64_CORE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#if defined(_WIN32)
  #if defined(STORM_N64_STATIC)
    #define STORM_N64_API
  #elif defined(STORM_N64_EXPORTS)
    #define STORM_N64_API __declspec(dllexport)
  #else
    #define STORM_N64_API __declspec(dllimport)
  #endif
#else
  #define STORM_N64_API __attribute__((visibility("default")))
#endif

#define STORM_N64_VERSION_STRING  "1.3.23"
#define STORM_CORE_BRAND_NAME     "STORM CORE"
#define STORM_COMPILER_BRAND_NAME "STORM COMPILER"

/* N64 / 64DD / iQue / Aleck 64 Key bitmask */
enum {
    STORM_KEY_A             = 1u << 0,
    STORM_KEY_B             = 1u << 1,
    STORM_KEY_Z             = 1u << 2,
    STORM_KEY_START         = 1u << 3,
    STORM_KEY_RIGHT         = 1u << 4,
    STORM_KEY_LEFT          = 1u << 5,
    STORM_KEY_UP            = 1u << 6,
    STORM_KEY_DOWN          = 1u << 7,
    STORM_KEY_C_RIGHT       = 1u << 8,
    STORM_KEY_C_LEFT        = 1u << 9,
    STORM_KEY_C_UP          = 1u << 10,
    STORM_KEY_C_DOWN        = 1u << 11,
    STORM_KEY_L             = 1u << 12,
    STORM_KEY_R             = 1u << 13,
    STORM_KEY_DD_FLIP       = 1u << 14, /* 64DD disk side flip / swap */
    STORM_KEY_DD_EJECT      = 1u << 15, /* 64DD eject / insert */
    STORM_KEY_ALECK_COIN    = 1u << 16, /* Aleck 64 insert coin */
    STORM_KEY_ALECK_TEST    = 1u << 17, /* Aleck 64 test switch */
    STORM_KEY_ALECK_SERVICE = 1u << 18, /* Aleck 64 service switch */
    STORM_KEY_POWER         = 1u << 19, /* Power / Reset */
};

/* 4 Nintendo 64 Family Platform identifiers */
enum {
    STORM_PLATFORM_NONE    = 0,
    STORM_PLATFORM_N64     = 1, /* Nintendo 64 */
    STORM_PLATFORM_N64DD   = 2, /* Nintendo 64DD */
    STORM_PLATFORM_IQUE    = 3, /* Nintendo iQue Player */
    STORM_PLATFORM_ALECK64 = 4, /* Seta Aleck 64 */
};

/* N64 RDP Plugin modes */
enum {
    STORM_N64_RDP_AUTO      = 0,
    STORM_N64_RDP_GLIDEN64  = 1,
    STORM_N64_RDP_ANGRYLION = 2,
    STORM_N64_RDP_PARALLEL  = 3,
};

/* N64 CPU Core modes */
enum {
    STORM_N64_CPU_AUTO          = 0,
    STORM_N64_CPU_DYNAREC       = 1,
    STORM_N64_CPU_CACHED_INTERP = 2,
    STORM_N64_CPU_PURE_INTERP   = 3,
};

/* N64 Controller Pak modes */
enum {
    STORM_N64_PAK_NONE     = 0,
    STORM_N64_PAK_MEMPAK   = 1,
    STORM_N64_PAK_RUMBLE   = 2,
    STORM_N64_PAK_TRANSFER = 3,
};

/* 5-profile STORM COMPILER execution modes */
enum {
    STORM_COMPILER_LOW_LATENCY   = 0,
    STORM_COMPILER_BALANCED      = 1,
    STORM_COMPILER_PERFORMANCE   = 2,
    STORM_COMPILER_MAXIMUM       = 3,
    STORM_COMPILER_ACCURACY      = 4,
    STORM_COMPILER_AUTO          = 5,
    STORM_COMPILER_OFF           = 0,
    STORM_COMPILER_COMPATIBILITY = 0,
    STORM_COMPILER_ULTRA         = 3,
};

/* Device Optimization Profiles */
enum {
    STORM_OPT_LITE          = 0,
    STORM_OPT_BALANCED      = 1,
    STORM_OPT_PERFORMANCE   = 2,
    STORM_OPT_HIGH_ACCURACY = 3,
};

/* Region timing override */
enum {
    STORM_REGION_AUTO = 0,
    STORM_REGION_NTSC = 1, /* 60 Hz */
    STORM_REGION_PAL  = 2, /* 50 Hz */
};

/* Pixel output formats */
enum {
    STORM_PIXEL_FORMAT_RGBA8888 = 0,
    STORM_PIXEL_FORMAT_BGRA8888 = 1,
};

/* Color correction modes */
enum {
    STORM_COLOR_CORRECTION_DISABLED        = 0,
    STORM_COLOR_CORRECTION_CORRECT_CURVES  = 1,
    STORM_COLOR_CORRECTION_MODERN_BALANCED = 2,
    STORM_COLOR_CORRECTION_MODERN_BOOST    = 3,
    STORM_COLOR_CORRECTION_REDUCE_CONTRAST = 4,
    STORM_COLOR_CORRECTION_LOW_CONTRAST    = 5,
    STORM_COLOR_CORRECTION_MODERN_ACCURATE = 6,
    STORM_COLOR_CORRECTION_GBA_AGB_AGS     = 7,
};

/* Video filter modes */
enum {
    STORM_VIDEO_FILTER_NEAREST        = 0,
    STORM_VIDEO_FILTER_BILINEAR       = 1,
    STORM_VIDEO_FILTER_LCD_GRID       = 2,
    STORM_VIDEO_FILTER_RGB_SUBPIXEL   = 3,
    STORM_VIDEO_FILTER_XBRZ_LITE      = 4,
    STORM_VIDEO_FILTER_CRT_SCANLINES  = 5,
    STORM_VIDEO_FILTER_SHARP_BILINEAR = 6,
    STORM_VIDEO_FILTER_FSR1           = 7,
    STORM_VIDEO_FILTER_FSR3           = 8,
};

/* 6-tier AMD FSR 3.1 quality presets (default SUPER_QUALITY = 80%) */
enum {
    STORM_FSR_NATIVE_AA         = 0, /* 100% */
    STORM_FSR_SUPER_QUALITY     = 1, /* 80% default */
    STORM_FSR_QUALITY           = 2, /* 67% */
    STORM_FSR_BALANCED          = 3, /* 59% */
    STORM_FSR_PERFORMANCE       = 4, /* 50% */
    STORM_FSR_ULTRA_PERFORMANCE = 5, /* 33% */
};

/* Audio high-pass filter modes */
enum {
    STORM_AUDIO_HIGHPASS_OFF       = 0,
    STORM_AUDIO_HIGHPASS_ACCURATE  = 1,
    STORM_AUDIO_HIGHPASS_REMOVE_DC = 2,
};

/* Audio interpolation modes */
enum {
    STORM_AUDIO_INTERP_NEAREST = 0,
    STORM_AUDIO_INTERP_LINEAR  = 1,
    STORM_AUDIO_INTERP_HERMITE = 2,
};

/* Hardware capability flags */
enum {
    STORM_HW_BATTERY       = 1u << 0,
    STORM_HW_64DD          = 1u << 1,
    STORM_HW_EXPANSION_PAK = 1u << 2,
    STORM_HW_RUMBLE_PAK    = 1u << 3,
    STORM_HW_TRANSFER_PAK  = 1u << 4,
    STORM_HW_IQUE          = 1u << 5,
    STORM_HW_ALECK64       = 1u << 6,
    STORM_HW_PAL_TIMING    = 1u << 7,
};

/* Memory regions */
enum {
    STORM_MEM_SYSTEM_RAM = 0, /* N64 RDRAM (4-8 MiB) */
    STORM_MEM_SAVE_RAM   = 1, /* EEPROM / SRAM / FlashRAM / MemPak */
    STORM_MEM_CART_ROM   = 2, /* Cartridge ROM */
    STORM_MEM_SYSTEM_BUS = 3, /* Full mapped address space */
};

/* Resolution upscale algorithms */
enum {
    STORM_UPSCALE_NONE      = 0,
    STORM_UPSCALE_XBRZ      = 1,
    STORM_UPSCALE_SCALE_EPX = 2,
    STORM_UPSCALE_MMPX      = 3,
    STORM_UPSCALE_LCD_HD    = 4,
    STORM_UPSCALE_CRT_HD    = 5,
};

/* RAM Cheat Finder comparison operators */
enum {
    STORM_SEARCH_EQ        = 0,
    STORM_SEARCH_NEQ       = 1,
    STORM_SEARCH_GT        = 2,
    STORM_SEARCH_LT        = 3,
    STORM_SEARCH_CHANGED   = 4,
    STORM_SEARCH_UNCHANGED = 5,
    STORM_SEARCH_INCREASED = 6,
    STORM_SEARCH_DECREASED = 7,
};

typedef struct StormN64Context StormN64Context;

typedef struct StormN64RomInfo {
    int      platform;
    char     title[64];
    char     game_code[16];
    char     maker[8];
    char     region[16];
    uint32_t crc32;
    char     md5[33];
    uint32_t rom_size;
    uint32_t hw_flags;
    int      cic_chip;
    int      save_type;
    int      rom_format; /* 0=z64, 1=v64, 2=n64, 3=ndd, 4=wad, 5=zip */
    char     active_core[16];
} StormN64RomInfo;

typedef struct StormN64AudioConfig {
    int   highpass_mode;
    int   interp_mode;
    float channel_volumes[6];
    float master_volume;
    int   dynamic_rate_control;
    float drc_max_skew;
    int   target_sample_rate;
} StormN64AudioConfig;

typedef struct StormN64Config {
    int      compiler_mode;
    int      region_mode;
    int      rdp_plugin;             /* STORM_N64_RDP_* */
    int      cpu_core;               /* STORM_N64_CPU_* */
    int      resolution_scale;       /* 1..4 */
    int      enable_expansion_pak;   /* 0 or 1 (8 MiB RDRAM) */
    int      controller_pak[4];      /* STORM_N64_PAK_* per port */
    int      widescreen_16_9;        /* 0 or 1 */
    int      threaded_renderer;      /* 0 or 1 */
    int      fsr_mode;               /* 0=Off, 1=FSR1, 2=FSR3.1 */
    int      fsr_quality;            /* STORM_FSR_* (default 1 = Super Quality 80%) */
    char     bios_64dd_ipl_path[512];
    char     bios_aleck64_path[512];
    char     dd_disk_path[512];
    int      color_correction_mode;
    int      video_filter;
    int      audio_highpass_mode;
    int      audio_interp_mode;
    float    channel_volumes[6];
    float    master_volume;
    int      run_ahead_frames;
    int      rewind_enabled;
    int      rewind_buffer_mb;
    int      rewind_interval;
    int      dynamic_rate_control;
    float    drc_max_skew;
    int      optimization_profile;
    int      enable_fb_emulation;
    int      enable_hw_lighting;
} StormN64Config;

typedef struct StormN64CompilerStats {
    int      enabled;
    int      mode;
    int      idle_opt_active;
    int      simd_enabled;
    uint64_t fastmem_hits;
    uint64_t fastmem_misses;
    uint64_t simd_frames_processed;
    uint64_t simd_rewind_blocks_scanned;
    uint64_t zero_copy_frames;
    double   avg_frame_time_us;
    char     compiler_name[32];
    char     core_name[32];
    char     simd_backend[32];
} StormN64CompilerStats;

/* Lifecycle */
STORM_N64_API const char* storm_n64_version(void);
STORM_N64_API StormN64Context* storm_n64_create(void);
STORM_N64_API void storm_n64_destroy(StormN64Context* ctx);
STORM_N64_API void storm_n64_reset(StormN64Context* ctx);

/* Configuration */
STORM_N64_API void storm_n64_get_default_config(StormN64Config* out_cfg);
STORM_N64_API int storm_n64_set_config(StormN64Context* ctx, const StormN64Config* cfg);
STORM_N64_API int storm_n64_set_audio_config(StormN64Context* ctx, const StormN64AudioConfig* cfg);

/* ROM loading & inspection */
STORM_N64_API int storm_n64_load_rom_file(StormN64Context* ctx, const char* rom_path);
STORM_N64_API int storm_n64_load_rom_buffer(StormN64Context* ctx, const void* data, size_t size, const char* virtual_name);
STORM_N64_API void storm_n64_unload_rom(StormN64Context* ctx);
STORM_N64_API int storm_n64_inspect_rom_file(const char* rom_path, StormN64RomInfo* out_info);
STORM_N64_API int storm_n64_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormN64RomInfo* out_info);
STORM_N64_API int storm_n64_get_rom_info(const StormN64Context* ctx, StormN64RomInfo* out_info);

/* IPS/UPS/BPS soft patching */
STORM_N64_API int storm_n64_apply_patch_file(StormN64Context* ctx, const char* patch_path);
STORM_N64_API int storm_n64_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                               const void* patch_data, size_t patch_size,
                                               uint8_t** out_patched, size_t* out_size);
STORM_N64_API void storm_n64_free_buffer(void* ptr);

/* Execution & Peripherals */
STORM_N64_API void storm_n64_set_keys(StormN64Context* ctx, uint32_t mask);
STORM_N64_API void storm_n64_set_player_keys(StormN64Context* ctx, int player_0_to_3, uint32_t mask);
STORM_N64_API void storm_n64_set_player_analog(StormN64Context* ctx, int player_0_to_3, int16_t stick_x, int16_t stick_y);
STORM_N64_API void storm_n64_set_player_pak(StormN64Context* ctx, int player_0_to_3, int pak_mode);
STORM_N64_API void storm_n64_set_transfer_pak_rom(StormN64Context* ctx, int player_0_to_3, const char* gb_rom_path, const char* gb_save_path);
STORM_N64_API void storm_n64_set_mouse_state(StormN64Context* ctx, int player_0_to_3, int16_t delta_x, int16_t delta_y, int left_btn, int right_btn, int enabled);
STORM_N64_API float storm_n64_get_rumble_strength(const StormN64Context* ctx, int player_0_to_3);
STORM_N64_API int storm_n64_acquire_hw_gl_image(StormN64Context* ctx, void** out_egl_image, int* out_w, int* out_h, int* out_bottom_left_origin);
STORM_N64_API void storm_n64_release_hw_gl_image(StormN64Context* ctx);
STORM_N64_API void storm_n64_dd_flip_side(StormN64Context* ctx);
STORM_N64_API void storm_n64_dd_eject_insert(StormN64Context* ctx);
STORM_N64_API int storm_n64_dd_mount_disk_file(StormN64Context* ctx, const char* ndd_path);
STORM_N64_API int storm_n64_dd_get_status(const StormN64Context* ctx, int* out_disk, int* out_side, int* out_num_disks, int* out_inserted);
STORM_N64_API void storm_n64_insert_coin(StormN64Context* ctx, int slot);
STORM_N64_API int storm_n64_run_frame(StormN64Context* ctx);
STORM_N64_API void storm_n64_set_fast_forward(StormN64Context* ctx, float mult);

/* Video */
STORM_N64_API int storm_n64_get_video_info(const StormN64Context* ctx, int* out_w, int* out_h, float* out_fps);
STORM_N64_API int storm_n64_copy_frame(StormN64Context* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_N64_API int storm_n64_get_raw_frame_rgba(const StormN64Context* ctx, const uint32_t** out_ptr, int* out_w, int* out_h);
STORM_N64_API int storm_n64_render_postprocess_preview(const int32_t* src_argb, int src_w, int src_h,
                                                       int display_mode, int color_correction_mode, float cc_strength,
                                                       int fsr_mode, float rcas_sharpness, int fsr_quality,
                                                       int depth_3d_mode, float depth_3d_strength,
                                                       int32_t* dst_argb, int dst_w, int dst_h);

/* Audio */
STORM_N64_API int storm_n64_read_audio(StormN64Context* ctx, int16_t* dst_interleaved, int max_frames);
STORM_N64_API void storm_n64_set_audio_sample_rate(StormN64Context* ctx, int sample_rate);
STORM_N64_API void storm_n64_set_audio_buffer_level(StormN64Context* ctx, float fill_ratio);
STORM_N64_API void storm_n64_set_audio_latency_ms(StormN64Context* ctx, int latency_ms);
STORM_N64_API void storm_n64_set_rewind_active(StormN64Context* ctx, int active);
STORM_N64_API void storm_n64_set_audio_stereo_panorama(StormN64Context* ctx, int level_0_to_12);
STORM_N64_API void storm_n64_flush_rewind_audio(StormN64Context* ctx);

/* Savestates & SRAM */
STORM_N64_API int storm_n64_save_state_file(StormN64Context* ctx, const char* path);
STORM_N64_API int storm_n64_load_state_file(StormN64Context* ctx, const char* path);
STORM_N64_API int storm_n64_save_state_buffer(StormN64Context* ctx, void* dst, size_t capacity, size_t* out_size);
STORM_N64_API int storm_n64_load_state_buffer(StormN64Context* ctx, const void* src, size_t size);
STORM_N64_API int storm_n64_save_sram_file(StormN64Context* ctx, const char* path);
STORM_N64_API int storm_n64_load_sram_file(StormN64Context* ctx, const char* path);
STORM_N64_API int storm_n64_is_sram_dirty(const StormN64Context* ctx);

/* Rewind */
STORM_N64_API int storm_n64_rewind_step(StormN64Context* ctx);
STORM_N64_API int storm_n64_rewind_available_frames(const StormN64Context* ctx);

/* Cheats */
STORM_N64_API void storm_n64_cheats_clear(StormN64Context* ctx);
STORM_N64_API int storm_n64_cheat_add(StormN64Context* ctx, const char* name, const char* code, int enabled);

/* Memory & Upscaling & Compiler */
STORM_N64_API int storm_n64_read_memory(const StormN64Context* ctx, int region, uint32_t addr, uint8_t* dst, size_t len);
STORM_N64_API int storm_n64_write_memory(StormN64Context* ctx, int region, uint32_t addr, const uint8_t* src, size_t len);
STORM_N64_API int storm_n64_compute_ra_hash(const char* rom_path, int platform, char out_md5_33[33]);
STORM_N64_API int storm_n64_compute_ra_hash_buffer(const void* data, size_t size, int platform, char out_md5_33[33]);
STORM_N64_API int storm_n64_get_loaded_ra_hash(const StormN64Context* ctx, char out_md5_33[33]);

STORM_N64_API void storm_n64_set_upscale(StormN64Context* ctx, int scale, int mode);
STORM_N64_API int storm_n64_get_upscaled_size(const StormN64Context* ctx, int* out_w, int* out_h);
STORM_N64_API int storm_n64_copy_upscaled_frame(StormN64Context* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_N64_API void storm_n64_set_performance(StormN64Context* ctx, int cpu_overclock_pct, int frame_skip);

STORM_N64_API int storm_n64_mem_search_reset(StormN64Context* ctx, int region, int value_size);
STORM_N64_API int storm_n64_mem_search_filter(StormN64Context* ctx, int op, uint32_t target_value);
STORM_N64_API int storm_n64_mem_search_get_results(const StormN64Context* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count);

STORM_N64_API void storm_n64_set_optimization_profile(StormN64Context* ctx, int profile);
STORM_N64_API int storm_n64_set_compiler_config(StormN64Context* ctx, int enabled, int mode);
STORM_N64_API int storm_n64_get_compiler_stats(const StormN64Context* ctx, StormN64CompilerStats* out_stats);
STORM_N64_API int storm_n64_resolve_compiler_mode(int requested_mode);

/* RetroAchievements Runtime */
enum {
    STORM_ERR_HARDCORE_BLOCKED = -10,
};

enum {
    STORM_RA_EVENT_NONE              = 0,
    STORM_RA_EVENT_ACH_TRIGGERED     = 1,
    STORM_RA_EVENT_ACH_PRIMED        = 2,
    STORM_RA_EVENT_ACH_UNPRIMED      = 3,
    STORM_RA_EVENT_ACH_MEASURED      = 4,
    STORM_RA_EVENT_ACH_RESET         = 5,
    STORM_RA_EVENT_LBOARD_STARTED    = 6,
    STORM_RA_EVENT_LBOARD_UPDATED    = 7,
    STORM_RA_EVENT_LBOARD_CANCELED   = 8,
    STORM_RA_EVENT_LBOARD_TRIGGERED  = 9,
};

typedef struct StormN64RaEvent {
    int32_t  type;
    uint32_t id;
    int32_t  value;
    int32_t  target;
    char     formatted[64];
} StormN64RaEvent;

STORM_N64_API int storm_n64_set_hardcore_mode(StormN64Context* ctx, int enabled);
STORM_N64_API int storm_n64_get_hardcore_mode(const StormN64Context* ctx);
STORM_N64_API void storm_n64_ra_reset(StormN64Context* ctx);
STORM_N64_API void storm_n64_ra_clear_all(StormN64Context* ctx);
STORM_N64_API int storm_n64_ra_activate_achievement(StormN64Context* ctx, uint32_t id, const char* memaddr);
STORM_N64_API void storm_n64_ra_deactivate_achievement(StormN64Context* ctx, uint32_t id);
STORM_N64_API int storm_n64_ra_activate_leaderboard(StormN64Context* ctx, uint32_t id, const char* memaddr, const char* format);
STORM_N64_API void storm_n64_ra_deactivate_leaderboard(StormN64Context* ctx, uint32_t id);
STORM_N64_API int storm_n64_ra_activate_rich_presence(StormN64Context* ctx, const char* script);
STORM_N64_API int storm_n64_ra_poll_event(StormN64Context* ctx, StormN64RaEvent* out_event);
STORM_N64_API int storm_n64_ra_get_rich_presence(StormN64Context* ctx, char* out_buf, int buf_size);
STORM_N64_API int storm_n64_ra_get_achievement_measured(const StormN64Context* ctx, uint32_t id, uint32_t* out_val, uint32_t* out_target);
STORM_N64_API int storm_n64_ra_get_achievement_state(const StormN64Context* ctx, uint32_t id);
STORM_N64_API int storm_n64_ra_serialize_progress(const StormN64Context* ctx, uint8_t* dst, int capacity);
STORM_N64_API int storm_n64_ra_deserialize_progress(StormN64Context* ctx, const uint8_t* src, int size);

STORM_N64_API int storm_n64_ra_build_login_request(const char* user, const char* password, const char* token,
                                                   char* out_url, int url_cap, char* out_post, int post_cap);
STORM_N64_API int storm_n64_ra_build_start_session_request(const char* username, const char* api_token, uint32_t game_id,
                                                           const char* game_hash, int hardcore,
                                                           char* out_url, int url_cap, char* out_post, int post_cap);
STORM_N64_API int storm_n64_ra_build_award_request(const char* user, const char* token, uint32_t ach_id, int hardcore, const char* game_hash,
                                                   char* out_url, int url_cap, char* out_post, int post_cap);
STORM_N64_API int storm_n64_ra_build_lboard_request(const char* user, const char* token, uint32_t lboard_id, int32_t score, const char* game_hash,
                                                    char* out_url, int url_cap, char* out_post, int post_cap);
STORM_N64_API int storm_n64_ra_build_ping_request(const char* username, const char* api_token, uint32_t game_id,
                                                  const char* rich_presence, const char* game_hash, int hardcore,
                                                  char* out_url, int url_cap, char* out_post, int post_cap);

/* Netplay & SIMD */
enum {
    STORM_NETPLAY_MODE_NONE                = 0,
    STORM_NETPLAY_MODE_LOCAL_SAME_DEVICE   = 1,
    STORM_NETPLAY_MODE_LAN_HOST            = 2,
    STORM_NETPLAY_MODE_LAN_CLIENT          = 3,
    STORM_NETPLAY_MODE_INTERNET_HOST       = 4,
    STORM_NETPLAY_MODE_INTERNET_CLIENT     = 5,
    STORM_NETPLAY_MODE_INTERNET_LOCAL_HOST = 6,
    STORM_NETPLAY_MODE_INTERNET_LOCAL_JOIN = 7,
};

typedef struct StormNetplayStatus {
    int      mode;
    int      active;
    int      connected;
    int      player_slot;
    int      player_count;
    int      ping_ms;
    uint64_t tx_packets;
    uint64_t rx_packets;
    char     room_code[16];
    char     status_text[128];
} StormNetplayStatus;

typedef struct StormNetplayLanRoom {
    char     host_ip[64];
    uint16_t port;
    char     room_name[64];
    char     emulator[32];
    char     game_title[64];
    int      player_count;
} StormNetplayLanRoom;

typedef int (*StormNetplayRelaySendCallback)(const char* room_code, uint32_t frame, uint16_t channel,
                                             uint8_t player_slot, uint8_t flags,
                                             const uint8_t* payload, uint16_t payload_len, void* user_data);

STORM_N64_API int storm_n64_netplay_start_local(StormN64Context* ctx, const char* game_title);
STORM_N64_API int storm_n64_netplay_start_lan_host(StormN64Context* ctx, const char* game_title, const char* room_name, uint16_t tcp_port);
STORM_N64_API int storm_n64_netplay_start_lan_client(StormN64Context* ctx, const char* host_ip, uint16_t tcp_port);
STORM_N64_API int storm_n64_netplay_start_internet(StormN64Context* ctx, int mode, const char* room_code, int player_slot,
                                                   const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data);
STORM_N64_API int storm_n64_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms);
STORM_N64_API int storm_n64_netplay_push_relay_packet(StormN64Context* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                                      uint8_t flags, const uint8_t* payload, uint16_t payload_len);
STORM_N64_API int storm_n64_netplay_get_status(const StormN64Context* ctx, StormNetplayStatus* out_status);
STORM_N64_API void storm_n64_netplay_stop(StormN64Context* ctx);
STORM_N64_API int storm_n64_netplay_send_input(StormN64Context* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask);
STORM_N64_API int storm_n64_netplay_poll_input(StormN64Context* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask);
STORM_N64_API int storm_n64_netplay_set_relay_info(StormN64Context* ctx, int player_count, int ping_ms);
STORM_N64_API int storm_n64_netplay_poll_outbound(StormN64Context* ctx, uint32_t* out_frame, uint16_t* out_channel,
                                                  uint8_t* out_player_slot, uint8_t* out_flags,
                                                  uint8_t* out_payload, uint16_t max_len, uint16_t* out_len);

STORM_N64_API const char* storm_n64_b2_detect_simd(int* out_hw_simd);
STORM_N64_API void storm_n64_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd);
STORM_N64_API void storm_n64_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd);

#ifdef __cplusplus
}
#endif

#endif /* STORM_N64_CORE_H */
