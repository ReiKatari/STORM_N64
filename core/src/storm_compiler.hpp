#ifndef STORM_COMPILER_HPP
#define STORM_COMPILER_HPP

#include "storm_n64_core.h"
#include <array>
#include <atomic>
#include <cstddef>
#include <cstdint>

namespace storm {

enum FastMemSlot {
    FASTMEM_SLOT_0 = 0,  // N64 RDRAM (4 MiB / 8 MiB Expansion Pak)
    FASTMEM_SLOT_1 = 1,  // N64 Save RAM (EEPROM / SRAM / FlashRAM / MemPak)
    FASTMEM_SLOT_2 = 2,  // 64DD Disk RAM / RTC buffer
    FASTMEM_SLOT_3 = 3,  // RDP Color / Depth staging
    FASTMEM_SLOT_4 = 4,  // RSP DMEM / IMEM
    FASTMEM_SLOT_5 = 5,  // Cartridge ROM Bank 0
    FASTMEM_SLOT_6 = 6,  // Cartridge ROM Bank 1
    FASTMEM_SLOT_7 = 7,  // 64DD IPL ROM
    FASTMEM_SLOT_8 = 8,
    FASTMEM_SLOT_9 = 9,
    FASTMEM_SLOT_10 = 10,
    FASTMEM_SLOT_11 = 11, // PIF / CIC BootROM
    FASTMEM_SLOT_12 = 12,
    FASTMEM_SLOT_13 = 13,
    FASTMEM_SLOT_14 = 14, // Rewind ring scratch
    FASTMEM_SLOT_15 = 15, // Shader / LUT scratch
    FASTMEM_SLOT_COUNT = 16
};

struct R4300Profile {
    const char* count_per_op = "0";
    const char* count_per_op_denom_pot = "0";
    const char* framerate = "Original";
    const char* vi_refresh = "1500";
    const char* copy_color_to_rdram = "Async";
    bool dynarec_active = false;
};

class FastMemCache {
public:
    struct Region {
        const uint8_t* ptr = nullptr;
        size_t size = 0;
    };

    void invalidate() {
        for (auto& r : regions_) {
            r.ptr = nullptr;
            r.size = 0;
        }
    }

    void bind(int slot, const void* ptr, size_t size) {
        if (slot < 0 || slot >= FASTMEM_SLOT_COUNT) return;
        regions_[slot].ptr = static_cast<const uint8_t*>(ptr);
        regions_[slot].size = ptr ? size : 0;
    }

    const Region& region(int slot) const {
        return regions_[slot];
    }

    bool try_read(int slot, uint32_t offset, uint8_t* dst, size_t len, size_t* out_copied) const;

    void record_hit() const { hits_.fetch_add(1, std::memory_order_relaxed); }
    void record_miss() const { misses_.fetch_add(1, std::memory_order_relaxed); }
    uint64_t hits() const { return hits_.load(std::memory_order_relaxed); }
    uint64_t misses() const { return misses_.load(std::memory_order_relaxed); }
    void reset_counters() {
        hits_.store(0, std::memory_order_relaxed);
        misses_.store(0, std::memory_order_relaxed);
    }

private:
    std::array<Region, FASTMEM_SLOT_COUNT> regions_{};
    mutable std::atomic<uint64_t> hits_{0};
    mutable std::atomic<uint64_t> misses_{0};
};

class StormCompiler {
public:
    StormCompiler();
    ~StormCompiler() = default;

    void configure(bool enabled, int mode);
    bool enabled() const { return enabled_; }
    int mode() const { return mode_; }
    bool simd_active() const { return enabled_ && has_hw_simd_; }
    const char* idle_opt_policy() const;
    R4300Profile r4300_profile(int cpu_core, int cpu_overclock_pct, int opt_profile) const;

    FastMemCache& fastmem() { return fastmem_; }
    const FastMemCache& fastmem() const { return fastmem_; }

    void reset_session_stats();
    void record_frame_time_us(double us);
    double avg_frame_time_us() const { return avg_frame_time_us_; }
    void record_simd_frame() const { simd_frames_.fetch_add(1, std::memory_order_relaxed); }
    void record_zero_copy_frame() const { zero_copy_frames_.fetch_add(1, std::memory_order_relaxed); }
    void record_rewind_blocks(uint64_t n) const { rewind_blocks_.fetch_add(n, std::memory_order_relaxed); }

    void fill_stats(StormN64CompilerStats* out, bool idle_opt_active) const;
    static void fill_static_capabilities(StormN64CompilerStats* out);
    static const char* detect_simd_backend(bool* out_hw_simd = nullptr);

    static void swizzle_rgba_to_bgra_scalar(const uint32_t* src, uint32_t* dst, int count);
    static void swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, bool use_simd);

    static void blit_xrgb8888_to_rgba_scalar(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h);
    static void blit_xrgb8888_to_rgba(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h, bool use_simd);

    static void apply_rgb555_lut_row(const uint32_t* src, uint32_t* dst, int count,
                                     const uint32_t* lut, bool use_simd);

    static void blend_ghosting_row_scalar(const uint32_t* cur, uint32_t* prev_io, uint32_t* dst,
                                          int count, int ghost_alpha, bool bgra_out);
    static void blend_ghosting_row(const uint32_t* cur, uint32_t* prev_io, uint32_t* dst,
                                   int count, int ghost_alpha, bool bgra_out, bool use_simd);

    static bool diff_segment_64_scalar(const uint8_t* a, const uint8_t* b);
    static bool diff_segment_64(const uint8_t* a, const uint8_t* b, bool use_simd);

    static void xor_update_segment_64_scalar(uint64_t* delta_out, uint8_t* old_io, const uint8_t* cur);
    static void xor_update_segment_64(uint64_t* delta_out, uint8_t* old_io, const uint8_t* cur, bool use_simd);

    static void xor_restore_segment_64_scalar(uint8_t* cur_io, const uint64_t* delta_in);
    static void xor_restore_segment_64(uint8_t* cur_io, const uint64_t* delta_in, bool use_simd);

private:
    bool enabled_ = true;
    int mode_ = STORM_COMPILER_MAXIMUM;
    bool has_hw_simd_ = false;
    FastMemCache fastmem_;
    mutable std::atomic<uint64_t> simd_frames_{0};
    mutable std::atomic<uint64_t> zero_copy_frames_{0};
    mutable std::atomic<uint64_t> rewind_blocks_{0};
    double avg_frame_time_us_ = 0.0;
};

} // namespace storm

#endif // STORM_COMPILER_HPP
