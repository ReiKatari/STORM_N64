#ifndef STORM_N64_JNI_INTERNAL_HPP
#define STORM_N64_JNI_INTERNAL_HPP

#ifdef ANDROID

#include <jni.h>
#include <android/native_window.h>
#include "storm_n64_core.h"
#include "storm_postprocess.hpp"
#include "storm_adpf.hpp"
#include "storm_cpu_policy.hpp"

#include <atomic>
#include <cstdio>
#include <cstring>
#include <string>

namespace storm {

bool android_audio_start(StormN64Context* ctx, int sample_rate = 0, int latency_ms = 24);
void android_audio_stop();
void android_audio_pause(bool paused);
void android_audio_set_latency_ms(int latency_ms);
void android_audio_poll_xrun();

bool gles_init(const std::string& shader_source);
void gles_resize(int w, int h);
void gles_set_rotation(int deg);
bool gles_render_hw_egl_image(void* egl_image, int w, int h, bool bottom_left_origin,
                              int vp_x, int vp_y, int vp_w, int vp_h,
                              int display_mode, float ghosting, float cc_strength,
                              bool is_grayscale, bool integer_scaling);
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

namespace jni {

extern std::atomic<bool> g_pin_big_cores;
extern std::atomic<bool> g_adpf_enabled;
extern std::atomic<uint32_t> g_thread_policy_gen;
extern std::atomic<float> g_fast_forward_mult;

inline jstring safe_new_string_utf(JNIEnv* env, const char* src) {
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

inline std::string sanitize_field(const char* src) {
    if (!src) return {};
    std::string out(src);
    for (char& c : out) {
        if (c == '\t' || c == '\n' || c == '\r') c = ' ';
    }
    return out;
}

inline std::string jstring_to_std(JNIEnv* env, jstring s) {
    if (!s) return {};
    const char* c = env->GetStringUTFChars(s, nullptr);
    if (!c) return {};
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

} // namespace jni
} // namespace storm

#endif // ANDROID
#endif // STORM_N64_JNI_INTERNAL_HPP
