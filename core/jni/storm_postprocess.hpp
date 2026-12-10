#pragma once

#include <algorithm>
#include <atomic>
#include <cstdint>

namespace storm {

inline std::atomic<uint64_t> g_real_frame_seq{0};

inline void pp_bump_frame_seq() {
    g_real_frame_seq.fetch_add(1, std::memory_order_release);
}

inline uint64_t pp_get_frame_seq() {
    return g_real_frame_seq.load(std::memory_order_acquire);
}

// AMD FidelityFX Super Resolution 3.1 Quality Presets:
// 0 = Native AA (100% / 1.00x)
// 1 = Super Quality (80% / 1.25x) - DEFAULT
// 2 = Quality (67% / 1.50x)
// 3 = Balanced (59% / 1.70x)
// 4 = Performance (50% / 2.00x)
// 5 = Ultra Performance (33% / 3.00x)
constexpr int STORM_FSR31_NATIVE_AA = 0;
constexpr int STORM_FSR31_SUPER_QUALITY = 1;
constexpr int STORM_FSR31_QUALITY = 2;
constexpr int STORM_FSR31_BALANCED = 3;
constexpr int STORM_FSR31_PERFORMANCE = 4;
constexpr int STORM_FSR31_ULTRA_PERFORMANCE = 5;

struct PostProcessParams {
    int   fsr_mode = 0;               // 0=off, 1=FSR1, 2=FSR3.1
    float rcas_sharpness = 0.65f;     // 0.0..1.0
    int   fsr_quality = 1;            // 1 = Super Quality (80%) default
    bool  frame_gen_enabled = false;
    float frame_gen_alpha = 0.0f;     // 0.0=real frame, 0.5=midpoint interpolated frame
    int   depth_3d_mode = 0;          // 0=off, 1=gyro parallax, 2=anaglyph, 3=sbs xr
    float depth_3d_strength = 0.50f;  // 0.25..1.0
    float depth_tilt_x = 0.0f;        // -1.0..1.0
    float depth_tilt_y = 0.0f;        // -1.0..1.0
    bool  storm_compiler_enabled = true;
    float fsr_reactive_strength = 0.85f;
};

struct PostProcessState {
    std::atomic<int>   fsr_mode{0};
    std::atomic<float> rcas_sharpness{0.65f};
    std::atomic<int>   fsr_quality{1};
    std::atomic<bool>  frame_gen_enabled{false};
    std::atomic<float> frame_gen_alpha{0.0f};
    std::atomic<int>   depth_3d_mode{0};
    std::atomic<float> depth_3d_strength{0.50f};
    std::atomic<float> depth_tilt_x{0.0f};
    std::atomic<float> depth_tilt_y{0.0f};
    std::atomic<bool>  storm_compiler_enabled{true};
    std::atomic<float> fsr_reactive_strength{0.85f};
};

inline PostProcessState& post_process_state() {
    static PostProcessState state;
    return state;
}

inline PostProcessParams get_post_process_params() {
    auto& s = post_process_state();
    PostProcessParams p;
    p.fsr_mode = std::clamp(s.fsr_mode.load(std::memory_order_relaxed), 0, 2);
    p.rcas_sharpness = std::clamp(s.rcas_sharpness.load(std::memory_order_relaxed), 0.0f, 1.0f);
    p.fsr_quality = std::clamp(s.fsr_quality.load(std::memory_order_relaxed), 0, 5);
    p.frame_gen_enabled = s.frame_gen_enabled.load(std::memory_order_relaxed);
    p.frame_gen_alpha = std::clamp(s.frame_gen_alpha.load(std::memory_order_relaxed), 0.0f, 1.0f);
    p.depth_3d_mode = std::clamp(s.depth_3d_mode.load(std::memory_order_relaxed), 0, 3);
    p.depth_3d_strength = std::clamp(s.depth_3d_strength.load(std::memory_order_relaxed), 0.0f, 1.0f);
    p.depth_tilt_x = std::clamp(s.depth_tilt_x.load(std::memory_order_relaxed), -1.0f, 1.0f);
    p.depth_tilt_y = std::clamp(s.depth_tilt_y.load(std::memory_order_relaxed), -1.0f, 1.0f);
    p.storm_compiler_enabled = s.storm_compiler_enabled.load(std::memory_order_relaxed);
    p.fsr_reactive_strength = std::clamp(s.fsr_reactive_strength.load(std::memory_order_relaxed), 0.0f, 1.0f);
    return p;
}

inline int pp_get_fsr_mode() {
    return std::clamp(post_process_state().fsr_mode.load(std::memory_order_relaxed), 0, 2);
}

inline bool pp_get_frame_gen() {
    return post_process_state().frame_gen_enabled.load(std::memory_order_relaxed);
}

inline float fsr_quality_scale(int quality) {
    switch (quality) {
        case 0: return 1.00f; // Native AA (100% / 1.00x)
        case 1: return 0.80f; // Super Quality (80% / 1.25x)
        case 2: return 0.67f; // Quality (67% / 1.50x)
        case 3: return 0.59f; // Balanced (59% / 1.70x)
        case 4: return 0.50f; // Performance (50% / 2.00x)
        case 5: return 0.33f; // Ultra Performance (33% / 3.00x)
        default: return 0.80f;
    }
}

inline float fsr_quality_sharpness_bias(int quality) {
    switch (quality) {
        case 0: return -0.05f;
        case 1: return 0.00f;
        case 2: return 0.04f;
        case 3: return 0.08f;
        case 4: return 0.14f;
        case 5: return 0.20f;
        default: return 0.00f;
    }
}

} // namespace storm
