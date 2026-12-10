#ifdef ANDROID

#include <jni.h>
#include <android/native_window_jni.h>
#include "storm_n64_core.h"
#include "storm_postprocess.hpp"
#include "storm_adpf.hpp"
#include "storm_cpu_policy.hpp"
#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace storm {
bool android_audio_start(StormN64Context* ctx);
void android_audio_stop();
void android_audio_pause(bool paused);

bool gles_init(const std::string& shader_source);
void gles_resize(int w, int h);
void gles_set_rotation(int deg);
void gles_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
                 int display_mode, float ghosting, float cc_strength, bool is_grayscale, bool integer_scaling);
void gles_destroy();
std::string gles_get_version_string();
void gles_set_cache_dir(const std::string& cache_dir);

bool librashader_is_available();
std::string librashader_status();
void librashader_set_preset(const std::string& path);

bool vk_probe_info(std::string& out_device_name,
                   std::string& out_device_api_ver,
                   std::string& out_instance_api_ver,
                   const std::string& custom_driver_path = "",
                   const std::string& native_lib_dir = "",
                   const std::string& tmp_dir = "");
bool vk_probe_support(std::string& device_name);
bool vk_init(ANativeWindow* window,
             const std::string& custom_driver_path,
             const std::string& native_lib_dir,
             const std::string& tmp_dir);
void vk_resize(int w, int h);
bool vk_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
               int display_mode, int rotation_deg,
               float ghosting = 0.0f, float cc_strength = 0.0f,
               bool is_grayscale = false, bool integer_scaling = false);
void vk_destroy();
std::string vk_device_name();
void vk_set_cache_dir(const std::string& cache_dir);
}

static std::atomic<bool> g_pin_big_cores{true};
static std::atomic<bool> g_adpf_enabled{true};
static std::atomic<uint32_t> g_thread_policy_gen{1};

static jstring safe_new_string_utf(JNIEnv* env, const char* src) {
    if (!src) return env->NewStringUTF("");
    std::string clean;
    const unsigned char* s = reinterpret_cast<const unsigned char*>(src);
    clean.reserve(std::strlen(src));
    while (*s) {
        unsigned char c = *s;
        if (c < 0x80u) {
            clean.push_back(static_cast<char>(c));
            ++s;
        } else if ((c & 0xE0u) == 0xC0u) {
            if (c >= 0xC2u && c <= 0xDFu && (s[1] & 0xC0u) == 0x80u) {
                clean.push_back(static_cast<char>(s[0]));
                clean.push_back(static_cast<char>(s[1]));
                s += 2;
            } else {
                clean.push_back('?');
                ++s;
            }
        } else if ((c & 0xF0u) == 0xE0u) {
            bool ok = (s[1] & 0xC0u) == 0x80u && (s[2] & 0xC0u) == 0x80u;
            if (ok && c == 0xE0u && s[1] < 0xA0u) ok = false;
            if (ok && c == 0xEDu && s[1] > 0x9Fu) ok = false;
            if (ok) {
                clean.push_back(static_cast<char>(s[0]));
                clean.push_back(static_cast<char>(s[1]));
                clean.push_back(static_cast<char>(s[2]));
                s += 3;
            } else {
                clean.push_back('?');
                ++s;
            }
        } else if ((c & 0xF8u) == 0xF0u) {
            bool ok = (c <= 0xF4u) &&
                      (s[1] & 0xC0u) == 0x80u &&
                      (s[2] & 0xC0u) == 0x80u &&
                      (s[3] & 0xC0u) == 0x80u;
            if (ok && c == 0xF0u && s[1] < 0x90u) ok = false;
            if (ok && c == 0xF4u && s[1] > 0x8Fu) ok = false;
            if (ok) {
                clean.push_back(static_cast<char>(s[0]));
                clean.push_back(static_cast<char>(s[1]));
                clean.push_back(static_cast<char>(s[2]));
                clean.push_back(static_cast<char>(s[3]));
                s += 4;
            } else {
                clean.push_back('?');
                ++s;
            }
        } else {
            clean.push_back('?');
            ++s;
        }
    }
    return env->NewStringUTF(clean.c_str());
}

static std::string sanitize_field(const char* src) {
    if (!src) return {};
    std::string out(src);
    for (char& c : out) {
        if (c == '\t' || c == '\n' || c == '\r') c = ' ';
    }
    return out;
}

static std::string jstring_to_std(JNIEnv* env, jstring s) {
    if (!s) return {};
    const char* c = env->GetStringUTFChars(s, nullptr);
    if (!c) return {};
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

static jstring format_rom_info(JNIEnv* env, const StormN64RomInfo& info) {
    char buf[512];
    std::string title = sanitize_field(info.title);
    std::string code = sanitize_field(info.game_code);
    std::string maker = sanitize_field(info.maker);
    std::string region = sanitize_field(info.region);
    std::string md5 = sanitize_field(info.md5);
    std::string core = sanitize_field(info.active_core);
    std::snprintf(
        buf, sizeof(buf),
        "%d\t%s\t%s\t%s\t%s\t%u\t%s\t%u\t%u\t%s\t%d\t%d\t%d",
        info.platform,
        title.c_str(),
        code.c_str(),
        maker.c_str(),
        region.c_str(),
        info.crc32,
        md5.c_str(),
        info.rom_size,
        info.hw_flags,
        core.c_str(),
        info.cic_chip,
        info.save_type,
        info.rom_format
    );
    return safe_new_string_utf(env, buf);
}

extern "C" {

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeVersion(JNIEnv* env, jclass) {
    return env->NewStringUTF(storm_n64_version());
}

JNIEXPORT jlong JNICALL
Java_ru_stormgames_n64_NativeCore_nativeCreate(JNIEnv*, jclass) {
    return reinterpret_cast<jlong>(storm_n64_create());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeDestroy(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_stop();
    storm_n64_destroy(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeReset(JNIEnv*, jclass, jlong handle) {
    storm_n64_reset(reinterpret_cast<StormN64Context*>(handle));
    storm::pp_bump_frame_seq();
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeLoadRomFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !path) return -1;
    std::string cpath = jstring_to_std(env, path);
    int rc = storm_n64_load_rom_file(ctx, cpath.c_str());
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeLoadRomBuffer(JNIEnv* env, jclass, jlong handle, jbyteArray data, jstring virtualName) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return -1;
    std::string vname = jstring_to_std(env, virtualName);
    int rc = storm_n64_load_rom_buffer(ctx, bytes, static_cast<size_t>(len), vname.c_str());
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeUnloadRom(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_stop();
    storm_n64_unload_rom(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeInspectRomFile(JNIEnv* env, jclass, jstring path) {
    if (!path) return nullptr;
    std::string cpath = jstring_to_std(env, path);
    StormN64RomInfo info{};
    if (storm_n64_inspect_rom_file(cpath.c_str(), &info) != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeInspectRomBuffer(JNIEnv* env, jclass, jbyteArray data, jstring virtualName) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return nullptr;
    std::string vname = jstring_to_std(env, virtualName);
    StormN64RomInfo info{};
    int rc = storm_n64_inspect_rom_buffer(bytes, static_cast<size_t>(len), vname.c_str(), &info);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    if (rc != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetRomInfo(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    StormN64RomInfo info{};
    if (storm_n64_get_rom_info(ctx, &info) != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeApplyPatchFile(JNIEnv* env, jclass, jlong handle, jstring patchPath) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !patchPath) return -1;
    std::string cpath = jstring_to_std(env, patchPath);
    return storm_n64_apply_patch_file(ctx, cpath.c_str());
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetConfig(
    JNIEnv* env, jclass, jlong handle,
    jint compilerMode, jint regionMode, jint rdpPlugin, jint cpuCore,
    jint resolutionScale, jboolean enableExpansionPak,
    jint pak1, jint pak2, jint pak3, jint pak4,
    jboolean widescreen169, jboolean threadedRenderer,
    jint fsrMode, jint fsrQuality,
    jstring bios64ddIplPath, jstring biosAleck64Path, jstring ddDiskPath,
    jint colorCorrectionMode, jint videoFilter,
    jint audioHighpassMode, jint audioInterpMode,
    jfloatArray channelVolumes, jfloat masterVolume,
    jint runAheadFrames, jboolean rewindEnabled, jint rewindBufferMb, jint rewindInterval,
    jboolean dynamicRateControl, jfloat drcMaxSkew, jint optimizationProfile
) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return -1;
    StormN64Config cfg{};
    storm_n64_get_default_config(&cfg);
    cfg.compiler_mode = compilerMode;
    cfg.region_mode = regionMode;
    cfg.rdp_plugin = rdpPlugin;
    cfg.cpu_core = cpuCore;
    cfg.resolution_scale = resolutionScale;
    cfg.enable_expansion_pak = enableExpansionPak == JNI_TRUE ? 1 : 0;
    cfg.controller_pak[0] = pak1;
    cfg.controller_pak[1] = pak2;
    cfg.controller_pak[2] = pak3;
    cfg.controller_pak[3] = pak4;
    cfg.widescreen_16_9 = widescreen169 == JNI_TRUE ? 1 : 0;
    cfg.threaded_renderer = threadedRenderer == JNI_TRUE ? 1 : 0;
    cfg.fsr_mode = fsrMode;
    cfg.fsr_quality = fsrQuality;
    std::string iplPath = jstring_to_std(env, bios64ddIplPath);
    std::snprintf(cfg.bios_64dd_ipl_path, sizeof(cfg.bios_64dd_ipl_path), "%s", iplPath.c_str());
    std::string aleckPath = jstring_to_std(env, biosAleck64Path);
    std::snprintf(cfg.bios_aleck64_path, sizeof(cfg.bios_aleck64_path), "%s", aleckPath.c_str());
    std::string ddPath = jstring_to_std(env, ddDiskPath);
    std::snprintf(cfg.dd_disk_path, sizeof(cfg.dd_disk_path), "%s", ddPath.c_str());
    cfg.color_correction_mode = colorCorrectionMode;
    cfg.video_filter = videoFilter;
    cfg.audio_highpass_mode = audioHighpassMode;
    cfg.audio_interp_mode = audioInterpMode;
    if (channelVolumes) {
        jsize n = std::min<jsize>(6, env->GetArrayLength(channelVolumes));
        jfloat* cv = env->GetFloatArrayElements(channelVolumes, nullptr);
        if (cv) {
            for (jsize i = 0; i < n; ++i) cfg.channel_volumes[i] = cv[i];
            env->ReleaseFloatArrayElements(channelVolumes, cv, JNI_ABORT);
        }
    }
    cfg.master_volume = masterVolume;
    cfg.run_ahead_frames = runAheadFrames;
    cfg.rewind_enabled = rewindEnabled == JNI_TRUE ? 1 : 0;
    cfg.rewind_buffer_mb = rewindBufferMb;
    cfg.rewind_interval = rewindInterval;
    cfg.dynamic_rate_control = dynamicRateControl == JNI_TRUE ? 1 : 0;
    cfg.drc_max_skew = drcMaxSkew;
    cfg.optimization_profile = optimizationProfile;
    return storm_n64_set_config(ctx, &cfg);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetKeys(JNIEnv*, jclass, jlong handle, jint mask) {
    storm_n64_set_keys(reinterpret_cast<StormN64Context*>(handle), static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetPlayerKeys(JNIEnv*, jclass, jlong handle, jint player, jint mask) {
    storm_n64_set_player_keys(reinterpret_cast<StormN64Context*>(handle), player, static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetPlayerAnalog(JNIEnv*, jclass, jlong handle, jint player, jint stickX, jint stickY) {
    storm_n64_set_player_analog(reinterpret_cast<StormN64Context*>(handle), player, static_cast<int16_t>(stickX), static_cast<int16_t>(stickY));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetPlayerPak(JNIEnv*, jclass, jlong handle, jint player, jint pakMode) {
    storm_n64_set_player_pak(reinterpret_cast<StormN64Context*>(handle), player, pakMode);
}

JNIEXPORT jfloat JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetRumbleStrength(JNIEnv*, jclass, jlong handle, jint player) {
    return storm_n64_get_rumble_strength(reinterpret_cast<StormN64Context*>(handle), player);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeDdFlipSide(JNIEnv*, jclass, jlong handle) {
    storm_n64_dd_flip_side(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeDdEjectInsert(JNIEnv*, jclass, jlong handle) {
    storm_n64_dd_eject_insert(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeDdMountDisk(JNIEnv* env, jclass, jlong handle, jstring nddPath) {
    std::string p = jstring_to_std(env, nddPath);
    return storm_n64_dd_mount_disk_file(reinterpret_cast<StormN64Context*>(handle), p.c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeInsertCoin(JNIEnv*, jclass, jlong handle, jint slot) {
    storm_n64_insert_coin(reinterpret_cast<StormN64Context*>(handle), slot);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeRunFrame(JNIEnv*, jclass, jlong handle) {
    static thread_local uint32_t applied_gen = 0;
    uint32_t cur_gen = g_thread_policy_gen.load(std::memory_order_relaxed);
    if (applied_gen != cur_gen) {
        storm::pin_current_thread_to_big_cores(g_pin_big_cores.load(std::memory_order_relaxed));
        applied_gen = cur_gen;
    }
    int rc = storm_n64_run_frame(reinterpret_cast<StormN64Context*>(handle));
    if (rc == 0) {
        storm::pp_bump_frame_seq();
    }
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetFastForward(JNIEnv*, jclass, jlong handle, jfloat mult) {
    storm_n64_set_fast_forward(reinterpret_cast<StormN64Context*>(handle), mult);
}

JNIEXPORT jfloat JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetVideoInfo(JNIEnv* env, jclass, jlong handle, jintArray outWH) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return 0.0f;
    int w = 256, h = 240;
    float fps = 60.0988f;
    if (storm_n64_get_video_info(ctx, &w, &h, &fps) != 0) return 0.0f;
    if (outWH && env->GetArrayLength(outWH) >= 2) {
        jint buf[2] = {w, h};
        env->SetIntArrayRegion(outWH, 0, 2, buf);
    }
    return fps;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeCopyFrame(JNIEnv* env, jclass, jlong handle, jintArray dstPixels, jint dstStridePx, jint pixelFormat) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !dstPixels) return -1;
    jint* ptr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!ptr) return -1;
    int rc = storm_n64_copy_frame(ctx, reinterpret_cast<uint32_t*>(ptr), dstStridePx, pixelFormat);
    env->ReleaseIntArrayElements(dstPixels, ptr, 0);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeRewindStep(JNIEnv*, jclass, jlong handle) {
    int rc = storm_n64_rewind_step(reinterpret_cast<StormN64Context*>(handle));
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeRewindAvailableFrames(JNIEnv*, jclass, jlong handle) {
    return storm_n64_rewind_available_frames(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSaveStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !path) return -1;
    return storm_n64_save_state_file(ctx, jstring_to_std(env, path).c_str());
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeLoadStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !path) return -1;
    int rc = storm_n64_load_state_file(ctx, jstring_to_std(env, path).c_str());
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSaveSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !path) return -1;
    return storm_n64_save_sram_file(ctx, jstring_to_std(env, path).c_str());
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeLoadSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !path) return -1;
    return storm_n64_load_sram_file(ctx, jstring_to_std(env, path).c_str());
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeIsSramDirty(JNIEnv*, jclass, jlong handle) {
    return storm_n64_is_sram_dirty(reinterpret_cast<StormN64Context*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeCheatsClear(JNIEnv*, jclass, jlong handle) {
    storm_n64_cheats_clear(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeCheatAdd(JNIEnv* env, jclass, jlong handle, jstring name, jstring code, jboolean enabled) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !code) return -1;
    return storm_n64_cheat_add(ctx, jstring_to_std(env, name).c_str(), jstring_to_std(env, code).c_str(), enabled == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeReadMemory(JNIEnv* env, jclass, jlong handle, jint region, jint addr, jbyteArray dst) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !dst) return 0;
    jsize len = env->GetArrayLength(dst);
    if (len <= 0) return 0;
    jbyte* buf = env->GetByteArrayElements(dst, nullptr);
    if (!buf) return 0;
    size_t got = storm_n64_read_memory(ctx, region, static_cast<uint32_t>(addr),
                                       reinterpret_cast<uint8_t*>(buf), static_cast<size_t>(len));
    env->ReleaseByteArrayElements(dst, buf, 0);
    return static_cast<jint>(got);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeComputeRaHash(JNIEnv* env, jclass, jstring path, jint platform) {
    if (!path) return nullptr;
    char hash[33] = {};
    int rc = storm_n64_compute_ra_hash(jstring_to_std(env, path).c_str(), platform, hash);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeComputeRaHashBuffer(JNIEnv* env, jclass, jbyteArray data, jint platform) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return nullptr;
    char hash[33] = {};
    int rc = storm_n64_compute_ra_hash_buffer(bytes, static_cast<size_t>(len), platform, hash);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeAudioStart(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return JNI_FALSE;
    return storm::android_audio_start(ctx) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeAudioStop(JNIEnv*, jclass) {
    storm::android_audio_stop();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeAudioPause(JNIEnv*, jclass, jboolean paused) {
    storm::android_audio_pause(paused == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetRewindActive(JNIEnv*, jclass, jlong handle, jboolean active) {
    storm_n64_set_rewind_active(reinterpret_cast<StormN64Context*>(handle), active == JNI_TRUE ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeFlushRewindAudio(JNIEnv*, jclass, jlong handle) {
    storm_n64_flush_rewind_audio(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGlesInit(JNIEnv* env, jclass, jstring shaderSource) {
    return storm::gles_init(jstring_to_std(env, shaderSource)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGlesResize(JNIEnv*, jclass, jint width, jint height) {
    storm::gles_resize(width, height);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGlesRender(
    JNIEnv*, jclass, jlong handle,
    jint vpX, jint vpY, jint vpW, jint vpH,
    jint displayMode, jfloat ghosting, jfloat ccStrength,
    jboolean isGrayscale, jboolean integerScaling
) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) {
        storm::gles_render(nullptr, 0, 0, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
        return;
    }
    const bool bypass_cpu_upscale = (storm::pp_get_fsr_mode() != 0) || storm::pp_get_frame_gen() ||
                                    (displayMode == STORM_VIDEO_FILTER_FSR1) || (displayMode == STORM_VIDEO_FILTER_FSR3);
    if (!bypass_cpu_upscale) {
        int uw = 0, uh = 0;
        if (storm_n64_get_upscaled_size(ctx, &uw, &uh) == 0 && uw > 0 && uh > 0) {
            int raw_w = 0, raw_h = 0;
            storm_n64_get_video_info(ctx, &raw_w, &raw_h, nullptr);
            if (uw > raw_w || uh > raw_h) {
                static thread_local std::vector<uint32_t> up_buf;
                up_buf.resize(static_cast<size_t>(uw) * static_cast<size_t>(uh));
                int out_w = uw, out_h = uh;
                if (storm_n64_copy_upscaled_frame(ctx, up_buf.data(), uw, STORM_PIXEL_FORMAT_RGBA8888) == 0) {
                    storm::gles_render(up_buf.data(), out_w, out_h, vpX, vpY, vpW, vpH,
                                       displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
                    return;
                }
            }
        }
    }
    const uint32_t* raw = nullptr;
    int w = 0, h = 0;
    if (storm_n64_get_raw_frame_rgba(ctx, &raw, &w, &h) != 0 || !raw) {
        storm::gles_render(nullptr, 0, 0, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
        return;
    }
    storm::gles_render(raw, w, h, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGlesSetRotation(JNIEnv*, jclass, jint rotDeg) {
    storm::gles_set_rotation(rotDeg);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGlesDestroy(JNIEnv*, jclass) {
    storm::gles_destroy();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetUpscale(JNIEnv*, jclass, jlong handle, jint scale, jint mode) {
    storm_n64_set_upscale(reinterpret_cast<StormN64Context*>(handle), scale, mode);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetPerformance(JNIEnv*, jclass, jlong handle, jint cpuOverclockPct, jint frameSkip) {
    storm_n64_set_performance(reinterpret_cast<StormN64Context*>(handle), cpuOverclockPct, frameSkip);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeWriteMemory(JNIEnv*, jclass, jlong handle, jint region, jint addr, jint value, jint sizeBytes) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return -1;
    uint8_t bytes[4] = {
        static_cast<uint8_t>(value & 0xFF),
        static_cast<uint8_t>((value >> 8) & 0xFF),
        static_cast<uint8_t>((value >> 16) & 0xFF),
        static_cast<uint8_t>((value >> 24) & 0xFF),
    };
    size_t n = (sizeBytes == 2 || sizeBytes == 4) ? static_cast<size_t>(sizeBytes) : 1;
    return storm_n64_write_memory(ctx, region, static_cast<uint32_t>(addr), bytes, n);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeMemSearchReset(JNIEnv*, jclass, jlong handle, jint region, jint valueSize) {
    return storm_n64_mem_search_reset(reinterpret_cast<StormN64Context*>(handle), region, valueSize);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeMemSearchFilter(JNIEnv*, jclass, jlong handle, jint cmpOp, jint targetValue) {
    return storm_n64_mem_search_filter(reinterpret_cast<StormN64Context*>(handle), cmpOp, static_cast<uint32_t>(targetValue));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeMemSearchGetResults(JNIEnv* env, jclass, jlong handle, jintArray outAddrs, jintArray outVals) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !outAddrs || !outVals) return 0;
    jsize maxN = std::min(env->GetArrayLength(outAddrs), env->GetArrayLength(outVals));
    if (maxN <= 0) return 0;
    std::vector<uint32_t> addrs(static_cast<size_t>(maxN));
    std::vector<uint32_t> vals(static_cast<size_t>(maxN));
    int got = storm_n64_mem_search_get_results(ctx, addrs.data(), vals.data(), static_cast<int>(maxN));
    if (got > 0) {
        env->SetIntArrayRegion(outAddrs, 0, got, reinterpret_cast<const jint*>(addrs.data()));
        env->SetIntArrayRegion(outVals, 0, got, reinterpret_cast<const jint*>(vals.data()));
    }
    return got;
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeIsLibrashaderAvailable(JNIEnv*, jclass) {
    return storm::librashader_is_available() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetLibrashaderStatus(JNIEnv* env, jclass) {
    return safe_new_string_utf(env, storm::librashader_status().c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetRetroArchShader(JNIEnv* env, jclass, jstring presetPath) {
    storm::librashader_set_preset(jstring_to_std(env, presetPath));
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeIsVulkanSupported(JNIEnv*, jclass) {
    std::string dev;
    return storm::vk_probe_support(dev) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetVulkanDeviceName(JNIEnv* env, jclass) {
    std::string dev;
    storm::vk_probe_support(dev);
    return safe_new_string_utf(env, dev.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetVulkanInfo(JNIEnv* env, jclass) {
    std::string dev, dev_ver, inst_ver;
    if (!storm::vk_probe_info(dev, dev_ver, inst_ver)) return safe_new_string_utf(env, "||");
    std::string out = dev + "|" + dev_ver + "|" + inst_ver;
    return safe_new_string_utf(env, out.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetVulkanInfoWithDriver(
    JNIEnv* env, jclass, jstring customDriverPath, jstring nativeLibDir, jstring tmpDir
) {
    std::string dev, dev_ver, inst_ver;
    if (!storm::vk_probe_info(dev, dev_ver, inst_ver,
                              jstring_to_std(env, customDriverPath),
                              jstring_to_std(env, nativeLibDir),
                              jstring_to_std(env, tmpDir))) {
        return safe_new_string_utf(env, "||");
    }
    std::string out = dev + "|" + dev_ver + "|" + inst_ver;
    return safe_new_string_utf(env, out.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetGlesVersion(JNIEnv* env, jclass) {
    return safe_new_string_utf(env, storm::gles_get_version_string().c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetPostProcess(
    JNIEnv*, jclass, jint fsrMode, jfloat rcasSharpness, jint fsrQuality, jboolean frameGenEnabled
) {
    auto& st = storm::post_process_state();
    st.fsr_mode.store(std::clamp(static_cast<int>(fsrMode), 0, 2), std::memory_order_relaxed);
    st.rcas_sharpness.store(std::clamp(static_cast<float>(rcasSharpness), 0.0f, 1.0f), std::memory_order_relaxed);
    st.fsr_quality.store(std::clamp(static_cast<int>(fsrQuality), 0, 3), std::memory_order_relaxed);
    st.frame_gen_enabled.store(frameGenEnabled == JNI_TRUE, std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetFrameGenAlpha(JNIEnv*, jclass, jfloat alpha) {
    storm::post_process_state().frame_gen_alpha.store(std::clamp(static_cast<float>(alpha), 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetDepth3d(JNIEnv*, jclass, jint mode, jfloat strength) {
    auto& st = storm::post_process_state();
    st.depth_3d_mode.store(std::clamp(static_cast<int>(mode), 0, 3), std::memory_order_relaxed);
    st.depth_3d_strength.store(std::clamp(static_cast<float>(strength), 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetDepth3dTilt(JNIEnv*, jclass, jfloat tiltX, jfloat tiltY) {
    auto& st = storm::post_process_state();
    st.depth_tilt_x.store(std::clamp(static_cast<float>(tiltX), -1.0f, 1.0f), std::memory_order_relaxed);
    st.depth_tilt_y.store(std::clamp(static_cast<float>(tiltY), -1.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetCacheDir(JNIEnv* env, jclass, jstring cacheDir) {
    std::string dir = jstring_to_std(env, cacheDir);
    storm::vk_set_cache_dir(dir);
    storm::gles_set_cache_dir(dir);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetEmulationThreadTuning(JNIEnv*, jclass, jboolean pinBigCores, jboolean adpfEnabled) {
    g_pin_big_cores.store(pinBigCores == JNI_TRUE, std::memory_order_relaxed);
    g_adpf_enabled.store(adpfEnabled == JNI_TRUE, std::memory_order_relaxed);
    g_thread_policy_gen.fetch_add(1, std::memory_order_relaxed);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeVkInit(
    JNIEnv* env, jclass, jobject surface,
    jstring customDriverPath, jstring nativeLibDir, jstring tmpDir
) {
    if (!surface) return JNI_FALSE;
    ANativeWindow* win = ANativeWindow_fromSurface(env, surface);
    if (!win) return JNI_FALSE;
    std::string drv = jstring_to_std(env, customDriverPath);
    std::string natDir = jstring_to_std(env, nativeLibDir);
    std::string tDir = jstring_to_std(env, tmpDir);
    if (!tDir.empty()) {
        storm::vk_set_cache_dir(tDir);
        storm::gles_set_cache_dir(tDir);
    }
    bool ok = storm::vk_init(win, drv, natDir, tDir);
    ANativeWindow_release(win);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeVkResize(JNIEnv*, jclass, jint width, jint height) {
    storm::vk_resize(width, height);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeVkRender(
    JNIEnv*, jclass, jlong handle,
    jint vpX, jint vpY, jint vpW, jint vpH,
    jint displayMode, jint rotDeg,
    jfloat ghosting, jfloat ccStrength,
    jboolean isGrayscale, jboolean integerScaling
) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return JNI_FALSE;
    const bool g_gray = (isGrayscale == JNI_TRUE);
    const bool g_int = (integerScaling == JNI_TRUE);
    const bool bypass_cpu_upscale = (storm::pp_get_fsr_mode() != 0) || storm::pp_get_frame_gen() ||
                                    (displayMode == STORM_VIDEO_FILTER_FSR1) || (displayMode == STORM_VIDEO_FILTER_FSR3);
    if (!bypass_cpu_upscale) {
        int uw = 0, uh = 0;
        if (storm_n64_get_upscaled_size(ctx, &uw, &uh) == 0 && uw > 0 && uh > 0) {
            int raw_w = 0, raw_h = 0;
            storm_n64_get_video_info(ctx, &raw_w, &raw_h, nullptr);
            if (uw > raw_w || uh > raw_h) {
                static thread_local std::vector<uint32_t> vk_buf;
                vk_buf.resize(static_cast<size_t>(uw) * static_cast<size_t>(uh));
                int out_w = uw, out_h = uh;
                if (storm_n64_copy_upscaled_frame(ctx, vk_buf.data(), uw, STORM_PIXEL_FORMAT_RGBA8888) == 0) {
                    return storm::vk_render(vk_buf.data(), out_w, out_h, vpX, vpY, vpW, vpH,
                                            displayMode, rotDeg, ghosting, ccStrength, g_gray, g_int)
                        ? JNI_TRUE : JNI_FALSE;
                }
            }
        }
    }
    const uint32_t* raw = nullptr;
    int w = 0, h = 0;
    if (storm_n64_get_raw_frame_rgba(ctx, &raw, &w, &h) == 0 && raw) {
        return storm::vk_render(raw, w, h, vpX, vpY, vpW, vpH,
                                displayMode, rotDeg, ghosting, ccStrength, g_gray, g_int)
            ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeVkDestroy(JNIEnv*, jclass) {
    storm::vk_destroy();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetOptimizationProfile(JNIEnv*, jclass, jlong handle, jint profile) {
    storm_n64_set_optimization_profile(reinterpret_cast<StormN64Context*>(handle), profile);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetCompilerConfig(JNIEnv*, jclass, jlong handle, jboolean enabled, jint mode) {
    storm_n64_set_compiler_config(reinterpret_cast<StormN64Context*>(handle), enabled == JNI_TRUE ? 1 : 0, mode);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetCompilerStats(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    StormN64CompilerStats st{};
    storm_n64_get_compiler_stats(ctx, &st);
    char buf[512];
    std::snprintf(buf, sizeof(buf), "%d|%d|%d|%d|%llu|%llu|%llu|%llu|%.2f|%s|%s|%s",
                  st.enabled, st.mode, st.idle_opt_active, st.simd_enabled,
                  static_cast<unsigned long long>(st.fastmem_hits),
                  static_cast<unsigned long long>(st.fastmem_misses),
                  static_cast<unsigned long long>(st.simd_frames_processed),
                  static_cast<unsigned long long>(st.zero_copy_frames),
                  st.avg_frame_time_us,
                  sanitize_field(st.simd_backend).c_str(),
                  sanitize_field(st.core_name).c_str(),
                  sanitize_field(st.compiler_name).c_str());
    return safe_new_string_utf(env, buf);
}

// RetroAchievements Runtime & Hardcore Gatekeeper
JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_setHardcoreMode(JNIEnv*, jclass, jlong handle, jboolean enabled) {
    return storm_n64_set_hardcore_mode(reinterpret_cast<StormN64Context*>(handle), enabled == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_isHardcoreMode(JNIEnv*, jclass, jlong handle) {
    return storm_n64_get_hardcore_mode(reinterpret_cast<StormN64Context*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_raGetLoadedRomHash(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    char hash[33] = {};
    if (storm_n64_get_loaded_ra_hash(ctx, hash) != 0) return nullptr;
    return safe_new_string_utf(env, hash);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raReset(JNIEnv*, jclass, jlong handle) {
    storm_n64_ra_reset(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raClearAll(JNIEnv*, jclass, jlong handle) {
    storm_n64_ra_clear_all(reinterpret_cast<StormN64Context*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raActivateAchievement(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !memaddr) return -1;
    return storm_n64_ra_activate_achievement(ctx, static_cast<uint32_t>(id), jstring_to_std(env, memaddr).c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raDeactivateAchievement(JNIEnv*, jclass, jlong handle, jint id) {
    storm_n64_ra_deactivate_achievement(reinterpret_cast<StormN64Context*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raActivateLeaderboard(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr, jstring format) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !memaddr) return -1;
    return storm_n64_ra_activate_leaderboard(ctx, static_cast<uint32_t>(id),
                                             jstring_to_std(env, memaddr).c_str(),
                                             jstring_to_std(env, format).c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_raDeactivateLeaderboard(JNIEnv*, jclass, jlong handle, jint id) {
    storm_n64_ra_deactivate_leaderboard(reinterpret_cast<StormN64Context*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raActivateRichPresence(JNIEnv* env, jclass, jlong handle, jstring script) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return -1;
    return storm_n64_ra_activate_rich_presence(ctx, jstring_to_std(env, script).c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_raPollEvent(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    StormN64RaEvent ev{};
    if (storm_n64_ra_poll_event(ctx, &ev) == 0) return nullptr;
    char buf[256];
    std::snprintf(buf, sizeof(buf), "%d|%u|%d|%d|%s",
                  ev.type, ev.id, ev.value, ev.target, sanitize_field(ev.formatted).c_str());
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_raGetRichPresence(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    char buf[512] = {};
    int len = storm_n64_ra_get_rich_presence(ctx, buf, sizeof(buf));
    if (len < 0) return nullptr;
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jlong JNICALL
Java_ru_stormgames_n64_NativeCore_raGetAchievementMeasured(JNIEnv*, jclass, jlong handle, jint id) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return -1L;
    uint32_t val = 0, target = 0;
    if (storm_n64_ra_get_achievement_measured(ctx, static_cast<uint32_t>(id), &val, &target) != 0) return -1L;
    return (static_cast<jlong>(val) << 32) | static_cast<jlong>(target);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raGetAchievementState(JNIEnv*, jclass, jlong handle, jint id) {
    return storm_n64_ra_get_achievement_state(reinterpret_cast<StormN64Context*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jbyteArray JNICALL
Java_ru_stormgames_n64_NativeCore_raSerializeProgress(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    int needed = storm_n64_ra_serialize_progress(ctx, nullptr, 0);
    if (needed <= 0) return nullptr;
    std::vector<uint8_t> buf(static_cast<size_t>(needed));
    int wrote = storm_n64_ra_serialize_progress(ctx, buf.data(), needed);
    if (wrote <= 0) return nullptr;
    jbyteArray arr = env->NewByteArray(wrote);
    if (arr) env->SetByteArrayRegion(arr, 0, wrote, reinterpret_cast<const jbyte*>(buf.data()));
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_raDeserializeProgress(JNIEnv* env, jclass, jlong handle, jbyteArray data) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return -1;
    int rc = storm_n64_ra_deserialize_progress(ctx, reinterpret_cast<const uint8_t*>(bytes), static_cast<int>(len));
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return rc;
}

static jobjectArray make_url_post_pair(JNIEnv* env, int rc, const char* url, const char* post) {
    if (rc != 0) return nullptr;
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls) return nullptr;
    jobjectArray arr = env->NewObjectArray(2, strCls, nullptr);
    if (!arr) return nullptr;
    jstring jurl = safe_new_string_utf(env, url);
    jstring jpost = safe_new_string_utf(env, post);
    env->SetObjectArrayElement(arr, 0, jurl);
    env->SetObjectArrayElement(arr, 1, jpost);
    return arr;
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildLoginRequest(JNIEnv* env, jclass, jstring username, jstring password, jstring apiToken) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_login_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, password).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildStartSessionRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring gameHash, jboolean hardcore) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_start_session_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(gameId),
        jstring_to_std(env, gameHash).c_str(),
        hardcore == JNI_TRUE ? 1 : 0,
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildAwardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint achievementId, jboolean hardcore, jstring gameHash) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_award_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(achievementId),
        hardcore == JNI_TRUE ? 1 : 0,
        jstring_to_std(env, gameHash).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildLboardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint lboardId, jint score, jstring gameHash) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_lboard_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(lboardId),
        score,
        jstring_to_std(env, gameHash).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_raBuildPingRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring richPresence, jstring gameHash, jboolean hardcore) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_n64_ra_build_ping_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(gameId),
        jstring_to_std(env, richPresence).c_str(),
        jstring_to_std(env, gameHash).c_str(),
        hardcore == JNI_TRUE ? 1 : 0,
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}


static std::string b2_netplay_jstr(JNIEnv* env, jstring s) {
    if (!s) return "";
    const char* c = env->GetStringUTFChars(s, nullptr);
    if (!c) return "";
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartLocal(JNIEnv* env, jclass, jlong handle, jstring gameTitle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    std::string gt = b2_netplay_jstr(env, gameTitle);
    return static_cast<jint>(storm_n64_netplay_start_local(ctx, gt.c_str()));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartLanHost(JNIEnv* env, jclass, jlong handle, jstring gameTitle, jstring roomName, jint tcpPort) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    std::string gt = b2_netplay_jstr(env, gameTitle);
    std::string rn = b2_netplay_jstr(env, roomName);
    return static_cast<jint>(storm_n64_netplay_start_lan_host(ctx, gt.c_str(), rn.c_str(), static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartLanClient(JNIEnv* env, jclass, jlong handle, jstring hostIp, jint tcpPort) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    std::string ip = b2_netplay_jstr(env, hostIp);
    return static_cast<jint>(storm_n64_netplay_start_lan_client(ctx, ip.c_str(), static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStartInternet(JNIEnv* env, jclass, jlong handle, jint mode, jstring roomCode, jint playerSlot, jstring gameTitle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    std::string rc = b2_netplay_jstr(env, roomCode);
    std::string gt = b2_netplay_jstr(env, gameTitle);
    return static_cast<jint>(storm_n64_netplay_start_internet(ctx, static_cast<int>(mode), rc.c_str(),
                                                            static_cast<int>(playerSlot), gt.c_str(), nullptr, nullptr));
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayDiscoverLan(JNIEnv* env, jclass, jint timeoutMs) {
    StormNetplayLanRoom rooms[16]{};
    int n = storm_n64_netplay_discover_lan(rooms, 16, static_cast<int>(timeoutMs));
    jclass strCls = env->FindClass("java/lang/String");
    jobjectArray arr = env->NewObjectArray(n > 0 ? n : 0, strCls, nullptr);
    for (int i = 0; i < n; ++i) {
        char line[512]{};
        std::snprintf(line, sizeof(line), "%s|%u|%s|%s|%s|%d",
                      rooms[i].host_ip, static_cast<unsigned>(rooms[i].port),
                      rooms[i].room_name, rooms[i].emulator, rooms[i].game_title, rooms[i].player_count);
        env->SetObjectArrayElement(arr, i, safe_new_string_utf(env, line));
    }
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayPushRelayPacket(JNIEnv* env, jclass, jlong handle, jint frame, jint channel,
                               jint playerSlot, jint flags, jbyteArray payload) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    jbyte* ptr = nullptr;
    jsize len = 0;
    if (payload) {
        len = env->GetArrayLength(payload);
        if (len > 0) ptr = env->GetByteArrayElements(payload, nullptr);
    }
    int rc = storm_n64_netplay_push_relay_packet(ctx, static_cast<uint32_t>(frame), static_cast<uint16_t>(channel),
                                             static_cast<uint8_t>(playerSlot), static_cast<uint8_t>(flags),
                                             reinterpret_cast<const uint8_t*>(ptr),
                                             static_cast<uint16_t>(len > 0 ? len : 0));
    if (ptr) env->ReleaseByteArrayElements(payload, ptr, JNI_ABORT);
    return static_cast<jint>(rc);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayGetStatus(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    StormNetplayStatus st{};
    if (storm_n64_netplay_get_status(ctx, &st) != 0) return safe_new_string_utf(env, "");
    char buf[384]{};
    std::snprintf(buf, sizeof(buf), "%d|%d|%d|%d|%d|%d|%llu|%llu|%s|%s",
                  st.mode, st.active, st.connected, st.player_slot, st.player_count, st.ping_ms,
                  static_cast<unsigned long long>(st.tx_packets),
                  static_cast<unsigned long long>(st.rx_packets),
                  st.room_code, st.status_text);
    return safe_new_string_utf(env, buf);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeNetplayStop(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    storm_n64_netplay_stop(ctx);
}

} // extern "C"

#endif // ANDROID
