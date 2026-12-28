#ifdef ANDROID

#include "storm_n64_jni_internal.hpp"
#include <algorithm>
#include <chrono>
#include <vector>

namespace storm {
namespace jni {

std::atomic<bool> g_pin_big_cores{true};
std::atomic<bool> g_adpf_enabled{true};
std::atomic<uint32_t> g_thread_policy_gen{1};
std::atomic<float> g_fast_forward_mult{1.0f};
std::atomic<bool> g_enable_fb_emulation{true};
std::atomic<bool> g_enable_hw_lighting{false};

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
        info.platform, title.c_str(), code.c_str(), maker.c_str(),
        region.c_str(), info.crc32, md5.c_str(), info.rom_size,
        info.hw_flags, core.c_str(), info.cic_chip, info.save_type, info.rom_format
    );
    return safe_new_string_utf(env, buf);
}

} // namespace jni
} // namespace storm

using storm::jni::jstring_to_std;
using storm::jni::safe_new_string_utf;
using storm::jni::sanitize_field;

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
    StormN64RomInfo info{};
    if (storm_n64_inspect_rom_file(jstring_to_std(env, path).c_str(), &info) != 0) return nullptr;
    return storm::jni::format_rom_info(env, info);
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
    return storm::jni::format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetRomInfo(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return nullptr;
    StormN64RomInfo info{};
    if (storm_n64_get_rom_info(ctx, &info) != 0) return nullptr;
    return storm::jni::format_rom_info(env, info);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeApplyPatchFile(JNIEnv* env, jclass, jlong handle, jstring patchPath) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx || !patchPath) return -1;
    return storm_n64_apply_patch_file(ctx, jstring_to_std(env, patchPath).c_str());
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
    std::snprintf(cfg.bios_64dd_ipl_path, sizeof(cfg.bios_64dd_ipl_path), "%s", jstring_to_std(env, bios64ddIplPath).c_str());
    std::snprintf(cfg.bios_aleck64_path, sizeof(cfg.bios_aleck64_path), "%s", jstring_to_std(env, biosAleck64Path).c_str());
    std::snprintf(cfg.dd_disk_path, sizeof(cfg.dd_disk_path), "%s", jstring_to_std(env, ddDiskPath).c_str());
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
    cfg.enable_fb_emulation = storm::jni::g_enable_fb_emulation.load(std::memory_order_relaxed) ? 1 : 0;
    cfg.enable_hw_lighting = storm::jni::g_enable_hw_lighting.load(std::memory_order_relaxed) ? 1 : 0;
    return storm_n64_set_config(ctx, &cfg);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetExtraVideoOptions(
    JNIEnv*, jclass, jlong handle, jboolean enableFbEmulation, jboolean enableHwLighting) {
    storm::jni::g_enable_fb_emulation.store(enableFbEmulation == JNI_TRUE, std::memory_order_relaxed);
    storm::jni::g_enable_hw_lighting.store(enableHwLighting == JNI_TRUE, std::memory_order_relaxed);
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

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetTransferPakRom(JNIEnv* env, jclass, jlong handle, jint player, jstring gbRomPath, jstring gbSavePath) {
    storm_n64_set_transfer_pak_rom(
        reinterpret_cast<StormN64Context*>(handle),
        player,
        jstring_to_std(env, gbRomPath).c_str(),
        jstring_to_std(env, gbSavePath).c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetMouseState(
    JNIEnv*, jclass, jlong handle, jint player, jint deltaX, jint deltaY,
    jboolean leftBtn, jboolean rightBtn, jboolean enabled) {
    storm_n64_set_mouse_state(
        reinterpret_cast<StormN64Context*>(handle), player,
        static_cast<int16_t>(deltaX), static_cast<int16_t>(deltaY),
        leftBtn == JNI_TRUE ? 1 : 0, rightBtn == JNI_TRUE ? 1 : 0, enabled == JNI_TRUE ? 1 : 0);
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
    return storm_n64_dd_mount_disk_file(reinterpret_cast<StormN64Context*>(handle), jstring_to_std(env, nddPath).c_str());
}

JNIEXPORT jintArray JNICALL
Java_ru_stormgames_n64_NativeCore_nativeDdGetStatus(JNIEnv* env, jclass, jlong handle) {
    int disk = 0, side = 0, num_disks = 1, inserted = 1;
    if (storm_n64_dd_get_status(reinterpret_cast<StormN64Context*>(handle), &disk, &side, &num_disks, &inserted) != 0) {
        return nullptr;
    }
    jintArray out = env->NewIntArray(4);
    if (!out) return nullptr;
    jint buf[4] = { disk, side, num_disks, inserted };
    env->SetIntArrayRegion(out, 0, 4, buf);
    return out;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeInsertCoin(JNIEnv*, jclass, jlong handle, jint slot) {
    storm_n64_insert_coin(reinterpret_cast<StormN64Context*>(handle), slot);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeRunFrame(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_poll_xrun();
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    static thread_local uint32_t applied_gen = 0;
    static thread_local storm::AdpfHintSession tl_adpf;
    static thread_local int64_t tl_last_target_ns = 16666667LL;

    float fps = 60.0f;
    if (ctx) {
        storm_n64_get_video_info(ctx, nullptr, nullptr, &fps);
        if (fps < 20.0f || fps > 120.0f) fps = 60.0f;
    }
    const float raw_ff = storm::jni::g_fast_forward_mult.load(std::memory_order_relaxed);
    const float ff = (raw_ff <= 0.01f) ? 16.0f : std::max(0.25f, raw_ff);
    const int64_t target_ns = std::clamp<int64_t>(
        static_cast<int64_t>(1000000000.0 / (static_cast<double>(fps) * static_cast<double>(ff))),
        2000000LL, 25000000LL);

    const uint32_t cur_gen = storm::jni::g_thread_policy_gen.load(std::memory_order_relaxed);
    const bool adpf_on = storm::jni::g_adpf_enabled.load(std::memory_order_relaxed);
    if (applied_gen != cur_gen) {
        applied_gen = cur_gen;
        storm::pin_current_thread_to_big_cores(storm::jni::g_pin_big_cores.load(std::memory_order_relaxed));
        if (adpf_on) {
            tl_adpf.begin_session(0, target_ns);
            tl_last_target_ns = target_ns;
        } else {
            tl_adpf.close_session();
        }
    } else if (adpf_on && std::abs(target_ns - tl_last_target_ns) > 50000LL) {
        tl_adpf.update_target_duration(target_ns);
        tl_last_target_ns = target_ns;
    }

    const auto t0 = adpf_on ? std::chrono::steady_clock::now() : std::chrono::steady_clock::time_point{};
    int rc = storm_n64_run_frame(ctx);
    if (rc == 0) {
        storm::pp_bump_frame_seq();
        if (adpf_on) {
            const auto dt = std::chrono::duration_cast<std::chrono::nanoseconds>(
                std::chrono::steady_clock::now() - t0).count();
            tl_adpf.report_actual_duration(dt);
        }
    }
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetFastForward(JNIEnv*, jclass, jlong handle, jfloat mult) {
    storm::jni::g_fast_forward_mult.store(std::max(0.25f, static_cast<float>(mult)), std::memory_order_relaxed);
    storm_n64_set_fast_forward(reinterpret_cast<StormN64Context*>(handle), mult);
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
    int got = storm_n64_read_memory(ctx, region, static_cast<uint32_t>(addr),
                                    reinterpret_cast<uint8_t*>(buf), static_cast<size_t>(len));
    env->ReleaseByteArrayElements(dst, buf, 0);
    return got;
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

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetUpscale(JNIEnv*, jclass, jlong handle, jint scale, jint mode) {
    storm_n64_set_upscale(reinterpret_cast<StormN64Context*>(handle), scale, mode);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetPerformance(JNIEnv*, jclass, jlong handle, jint cpuOverclockPct, jint frameSkip) {
    storm_n64_set_performance(reinterpret_cast<StormN64Context*>(handle), cpuOverclockPct, frameSkip);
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
    StormN64CompilerStats st{};
    storm_n64_get_compiler_stats(reinterpret_cast<StormN64Context*>(handle), &st);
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

} // extern "C"

#endif // ANDROID
