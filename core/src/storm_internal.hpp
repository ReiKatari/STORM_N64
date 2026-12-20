#ifndef STORM_INTERNAL_HPP
#define STORM_INTERNAL_HPP

#include "storm_n64_core.h"
#include "storm_compiler.hpp"
#include "storm_netplay_transport.hpp"
#include "StormAudioStereoPanorama.hpp"
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <deque>
#include <mutex>
#include <string>
#include <vector>

namespace storm {

// Color LUT (cached 128 KiB RGB555 LUT) + single-pass software video post-processing
struct VideoPostProcessor {
    std::vector<uint32_t> prev_frame;
    std::vector<uint32_t> rgb555_lut;
    int prev_w = 0;
    int prev_h = 0;
    int lut_cc_mode = -1;
    bool lut_is_gba = false;
    int lut_pixel_format = -1;

    void reset();
    void ensure_lut(int color_correction_mode, bool is_gba, int pixel_format);
    void process_frame(const uint32_t* src_rgba, int w, int h,
                       int color_correction_mode,
                       int ghosting_pct,
                       int video_filter,
                       bool is_gba,
                       uint32_t* dst, int dst_stride_px, int pixel_format,
                       bool use_simd = true);
};

// Wait-free lock-free SPSC Audio DSP ring buffer (3-mode high-pass + Hermite interp + auto-DRC + WSOLA FF + anti-pop fade)
struct AudioDsp {
    static constexpr size_t kRingFrames = 65536;
    static constexpr size_t kRingMask = kRingFrames - 1;
    static constexpr size_t kMaxBufferedFrames = 4608;
    static constexpr size_t kWsolaWin = 1024;
    static constexpr size_t kWsolaOverlap = 512;
    static constexpr size_t kWsolaHopOut = 512;
    static constexpr size_t kWsolaSeek = 256;
    static constexpr int kFadeFrames = 64;

    float hp_prev_in_l = 0.0f;
    float hp_prev_in_r = 0.0f;
    float hp_prev_out_l = 0.0f;
    float hp_prev_out_r = 0.0f;
    float dc_acc_l = 0.0f;
    float dc_acc_r = 0.0f;

    float hist_l[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    float hist_r[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    float frac_pos = 0.0f;

    std::atomic<float> ext_fill_ratio_{-1.0f};
    std::atomic<bool> rewind_active_{false};
    std::atomic<float> fast_forward_mult_{1.0f};
    std::atomic<bool> user_muted_{false};
    std::atomic<int> stereo_panorama_level_{0};
    std::atomic<int> target_sample_rate_{48000};
    storm::audio::StormStereoPanoramaState stereo_panorama_state_{};
    std::atomic<bool> wsola_reset_pending_{false};
    std::vector<int16_t> out_ring;
    std::atomic<uint32_t> write_pos_{0};
    std::atomic<uint32_t> read_pos_{0};
    std::atomic<uint32_t> flush_target_{0};
    std::atomic<bool> flush_pending_{false};
    int16_t last_out_l_ = 0;
    int16_t last_out_r_ = 0;
    float gain_ = 1.0f;
    double pacer_jitter_ema_ = 0.0;
    double pacer_nudge_ = 0.0;
    double pacer_prev_fill_ = 0.5;

    std::vector<float> resamp_scratch_;
    std::vector<float> wsola_in_;
    std::vector<float> wsola_prev_tail_;
    std::vector<float> wsola_hann_in_;
    std::vector<float> wsola_hann_out_;
    size_t wsola_cursor_ = 0;
    double wsola_acc_ = 0.0;
    bool wsola_primed_ = false;

    AudioDsp();
    void reset();
    void clear_ring();
    void flush_rewind_audio();
    void set_rewind_active(bool active);
    void set_fast_forward_mult(float mult);
    void set_muted(bool muted);
    void set_stereo_panorama(int level_0_to_12);
    void flush_on_ff_exit();
    void trim_ring_buffer(int sample_rate = 48000, int max_latency_ms = 96, int target_latency_ms = 48);
    void set_external_fill_ratio(float ratio);
    void push_source_frames(const int16_t* src_interleaved, int src_frames,
                            double src_rate, const StormN64AudioConfig& cfg);
    int read_frames(int16_t* dst_interleaved, int max_frames);

private:
    void init_wsola_tables();
    void reset_wsola_state();
    void apply_wsola_stretch(const float* src_48k, int frames, float tempo);
    void write_ring_frames_f32(const float* src_interleaved, int frames);
};

// Rewind ring buffer (64-byte SIMD XOR delta + fast zero-run/literal compression)
class RewindRingBuffer {
public:
    static constexpr size_t kSegmentSize = 64;

    struct CompressedFrame {
        uint32_t segment_count = 0;
        std::vector<uint8_t> compressed;
    };

    void configure(bool enabled, int buffer_mb, int interval);
    void reset();
    bool should_capture_frame();
    bool will_capture_next() const { return enabled_ && (frame_divider_ + 1 >= interval_); }
    void push_state(const uint8_t* state, size_t size, bool use_simd = true, uint64_t* out_blocks_scanned = nullptr);
    bool pop_state(std::vector<uint8_t>& out_state, bool use_simd = true);
    int available_frames() const { return static_cast<int>(frames_.size()); }
    bool enabled() const { return enabled_; }
    int interval() const { return interval_; }

private:
    void evict_oldest_frame();

    bool enabled_ = false;
    int interval_ = 1;
    int frame_divider_ = 0;
    size_t capacity_bytes_ = 0;
    size_t used_bytes_ = 0;
    std::deque<CompressedFrame> frames_;
    std::vector<uint8_t> last_state_;
    std::vector<uint8_t> raw_delta_scratch_;
    bool has_first_ = false;
};

// IPS / UPS / BPS soft-patcher + CRC32
uint32_t calc_crc32(const uint8_t* data, size_t size);
bool apply_soft_patch(const uint8_t* rom, size_t rom_size,
                      const uint8_t* patch, size_t patch_size,
                      std::vector<uint8_t>& out_rom);

// High-resolution pixel upscaler (1x..4x: xBRZ, EPX/Scale2x, MMPX, LCD HD, CRT HD)
void upscale_rgba_frame(const uint32_t* src, int sw, int sh,
                        int scale, int mode,
                        std::vector<uint32_t>& out, int& out_w, int& out_h);
void upscale_rgba_frame_to(const uint32_t* src, int sw, int sh,
                           int scale, int mode,
                           uint32_t* dst, int dst_stride_px, int pixel_format,
                           bool use_simd, std::vector<uint32_t>& scratch);

// Live RAM Cheat Finder session
class MemSearchSession {
public:
    struct Candidate {
        uint32_t offset = 0;
        uint32_t last_val = 0;
    };

    void reset(int region, int value_size, const uint8_t* mem, size_t mem_len);
    int filter(int op, uint32_t target, const uint8_t* mem, size_t mem_len);
    int get_results(uint32_t* out_addrs, uint32_t* out_vals, int max_count,
                    const uint8_t* mem, size_t mem_len) const;
    int region() const { return region_; }
    int value_size() const { return value_size_; }
    int count() const { return static_cast<int>(candidates_.size()); }
    bool initialized() const { return initialized_; }

private:
    int region_ = STORM_MEM_SYSTEM_RAM;
    int value_size_ = 1;
    bool initialized_ = false;
    std::vector<uint8_t> prev_snapshot_;
    std::vector<Candidate> candidates_;
};

// NES Cheat normalization (Game Genie 6/8-char, Pro Action Rocky, Raw ADDR:VAL / ADDR?CMP:VAL)
struct NormalizedCheatLine {
    std::string code;
    int format = 0; // 0=auto/libretro, 1=PAR, 3=GameGenie, 4=Raw
    uint32_t addr = 0;
    uint32_t val = 0;
    uint8_t cmp = 0;
    bool has_cmp = false;
};

std::vector<NormalizedCheatLine> parse_and_normalize_cheat_lines(const char* raw_code, int platform);

// RetroAchievements Runtime & Hardcore helpers
struct StormRaState;
StormRaState* ra_create();
void ra_destroy(StormRaState* st);
void ra_do_frame(StormRaState* st, StormN64Context* ctx);

StormRaState* ra_state_from_ctx(const StormN64Context* ctx);
std::recursive_mutex& core_mutex_from_ctx(const StormN64Context* ctx);
bool is_hardcore_from_ctx(const StormN64Context* ctx);
uint32_t ra_peek_core_memory(const StormN64Context* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes);

} // namespace storm

#endif // STORM_INTERNAL_HPP
