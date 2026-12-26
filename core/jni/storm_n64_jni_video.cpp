#ifdef ANDROID

#include "storm_n64_jni_internal.hpp"
#include "storm_slang_previewer.hpp"
#include <android/native_window_jni.h>
#include <algorithm>

using storm::jni::jstring_to_std;
using storm::jni::safe_new_string_utf;

namespace storm { std::string vk_last_driver_info(); }

extern "C" {

JNIEXPORT jfloat JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGetVideoInfo(JNIEnv* env, jclass, jlong handle, jintArray outWH) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return 0.0f;
    int w = 256, h = 240;
    float fps = 60.0f;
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

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeAudioStart(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormN64Context*>(handle);
    if (!ctx) return JNI_FALSE;
    return storm::android_audio_start(ctx, 0, 24) ? JNI_TRUE : JNI_FALSE;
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
Java_ru_stormgames_n64_NativeCore_nativeSetAudioLatencyMs(JNIEnv*, jclass, jlong handle, jint latencyMs) {
    storm_n64_set_audio_latency_ms(reinterpret_cast<StormN64Context*>(handle), latencyMs);
    storm::android_audio_set_latency_ms(latencyMs);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetAudioStereoPanorama(JNIEnv*, jclass, jlong handle, jint level) {
    storm_n64_set_audio_stereo_panorama(reinterpret_cast<StormN64Context*>(handle), level);
}


JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeSetAudioBufferLevel(JNIEnv*, jclass, jlong handle, jfloat fillRatio) {
    storm_n64_set_audio_buffer_level(reinterpret_cast<StormN64Context*>(handle), fillRatio);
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
    const bool gray = (isGrayscale == JNI_TRUE);
    const bool integer = (integerScaling == JNI_TRUE);
    if (!ctx) {
        storm::gles_render(nullptr, 0, 0, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, gray, integer);
        return;
    }

    // Zero-copy HW GL texture sharing path via EGLImageKHR + EGLSyncKHR (N64-016)
    void* egl_img = nullptr;
    int hw_w = 0, hw_h = 0, bl_origin = 1;
    if (storm_n64_acquire_hw_gl_image(ctx, &egl_img, &hw_w, &hw_h, &bl_origin) == 0 && egl_img) {
        const bool ok = storm::gles_render_hw_egl_image(
            egl_img, hw_w, hw_h, bl_origin != 0,
            vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, gray, integer);
        storm_n64_release_hw_gl_image(ctx);
        if (ok) return;
    }

    // Software RDP / pre-frame fallback (zero CPU upscaling; GPU FSR/shaders handle scale cleanly)
    const uint32_t* raw = nullptr;
    int w = 0, h = 0;
    if (storm_n64_get_raw_frame_rgba(ctx, &raw, &w, &h) != 0 || !raw) {
        storm::gles_render(nullptr, 0, 0, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, gray, integer);
        return;
    }
    storm::gles_render(raw, w, h, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, gray, integer);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGlesSetRotation(JNIEnv*, jclass, jint rotDeg) {
    storm::gles_set_rotation(rotDeg);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeGlesDestroy(JNIEnv*, jclass) {
    storm::gles_destroy();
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
    if (!storm::vk_probe_info(dev, dev_ver, inst_ver)) return safe_new_string_utf(env, "|||");
    return safe_new_string_utf(env, (dev + "|" + dev_ver + "|" + inst_ver + "|" + storm::vk_last_driver_info()).c_str());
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
        return safe_new_string_utf(env, "|||");
    }
    return safe_new_string_utf(env, (dev + "|" + dev_ver + "|" + inst_ver + "|" + storm::vk_last_driver_info()).c_str());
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
    st.fsr_quality.store(std::clamp(static_cast<int>(fsrQuality), 0, 5), std::memory_order_relaxed);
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
    storm::jni::g_pin_big_cores.store(pinBigCores == JNI_TRUE, std::memory_order_relaxed);
    storm::jni::g_adpf_enabled.store(adpfEnabled == JNI_TRUE, std::memory_order_relaxed);
    storm::jni::g_thread_policy_gen.fetch_add(1, std::memory_order_relaxed);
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
    const uint32_t* raw = nullptr;
    int w = 0, h = 0;
    if (storm_n64_get_raw_frame_rgba(ctx, &raw, &w, &h) == 0 && raw) {
        return storm::vk_render(raw, w, h, vpX, vpY, vpW, vpH,
                                displayMode, rotDeg, ghosting, ccStrength,
                                isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE)
            ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeVkDestroy(JNIEnv*, jclass) {
    storm::vk_destroy();
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_n64_NativeCore_nativeRenderPostProcessPreview(
    JNIEnv* env, jclass,
    jintArray srcPixels, jint srcW, jint srcH,
    jint displayMode, jint colorCorrectionMode,
    jintArray dstPixels, jint dstW, jint dstH
) {
    if (!srcPixels || !dstPixels || srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) return -1;
    if (env->GetArrayLength(srcPixels) < srcW * srcH || env->GetArrayLength(dstPixels) < dstW * dstH) return -1;
    jint* srcPtr = env->GetIntArrayElements(srcPixels, nullptr);
    jint* dstPtr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!srcPtr || !dstPtr) {
        if (srcPtr) env->ReleaseIntArrayElements(srcPixels, srcPtr, JNI_ABORT);
        if (dstPtr) env->ReleaseIntArrayElements(dstPixels, dstPtr, JNI_ABORT);
        return -1;
    }
    int fsrMode = 0;
    if (displayMode == STORM_VIDEO_FILTER_FSR1) fsrMode = 1;
    else if (displayMode == STORM_VIDEO_FILTER_FSR3) fsrMode = 2;
    const int rc = storm_n64_render_postprocess_preview(
        reinterpret_cast<const int32_t*>(srcPtr), srcW, srcH,
        displayMode, colorCorrectionMode, 1.0f,
        fsrMode, 0.5f, 1, 0, 0.5f,
        reinterpret_cast<int32_t*>(dstPtr), dstW, dstH);
    env->ReleaseIntArrayElements(srcPixels, srcPtr, JNI_ABORT);
    env->ReleaseIntArrayElements(dstPixels, dstPtr, 0);
    return rc;
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_n64_NativeCore_nativeRenderSlangPresetPreview(
    JNIEnv* env, jclass,
    jintArray srcPixels, jint srcW, jint srcH,
    jstring presetPath, jintArray dstPixels, jint dstW, jint dstH,
    jint colorCorrectionMode
) {
    if (!srcPixels || !dstPixels || !presetPath || srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) {
        return JNI_FALSE;
    }
    if (env->GetArrayLength(srcPixels) < srcW * srcH || env->GetArrayLength(dstPixels) < dstW * dstH) {
        return JNI_FALSE;
    }
    jint* srcPtr = env->GetIntArrayElements(srcPixels, nullptr);
    jint* dstPtr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!srcPtr || !dstPtr) {
        if (srcPtr) env->ReleaseIntArrayElements(srcPixels, srcPtr, JNI_ABORT);
        if (dstPtr) env->ReleaseIntArrayElements(dstPixels, dstPtr, JNI_ABORT);
        return JNI_FALSE;
    }
    std::string path = jstring_to_std(env, presetPath);
    const bool ok = storm::StormOffscreenSlangPreviewer::instance().render(
        reinterpret_cast<const int32_t*>(srcPtr), srcW, srcH,
        path, reinterpret_cast<int32_t*>(dstPtr), dstW, dstH, colorCorrectionMode);
    env->ReleaseIntArrayElements(srcPixels, srcPtr, JNI_ABORT);
    env->ReleaseIntArrayElements(dstPixels, dstPtr, ok ? 0 : JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_n64_NativeCore_nativeReleaseSlangPreviewer(JNIEnv*, jclass) {
    storm::StormOffscreenSlangPreviewer::instance().release();
}

} // extern "C"

#endif // ANDROID
