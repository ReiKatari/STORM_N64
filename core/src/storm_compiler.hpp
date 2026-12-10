#ifndef STORM_COMPILER_HPP
#define STORM_COMPILER_HPP

#include "storm_n64_core.h"
#include <array>
#include <atomic>
#include <cstddef>
#include <cstdint>

namespace storm {

enum FastMemSlot {
    FASTMEM_SLOT_0 = 0, // GBA IWRAM / GB WRAM
    FASTMEM_SLOT_1 = 1, // GBA EWRAM / GB CART_RAM
    FASTMEM_SLOT_2 = 2, // GBA SRAM / GB VRAM
    FASTMEM_SLOT_3 = 3, // GBA VRAM
    FASTMEM_SLOT_4 = 4, // GBA OAM
    FASTMEM_SLOT_5 = 5, // GBA ROM Bank 0
    FASTMEM_SLOT_6 = 6, // GBA ROM Bank 1
    FASTMEM_SLOT_7 = 7, // GBA Palette / Mirror
    FASTMEM_SLOT_8 = 8, // GB/GBC ROM0
    FASTMEM_SLOT_9 = 9, // GB/GBC ROMX
    FASTMEM_SLOT_10 = 10, // GB/GBC WRAMX
    FASTMEM_SLOT_11 = 11, // BIOS / BootROM
    FASTMEM_SLOT_12 = 12, // Flash / EEPROM backing
    FASTMEM_SLOT_13 = 13, // SGB Border / Tile cache
    FASTMEM_SLOT_14 = 14, // Rewind ring scratch
    FASTMEM_SLOT_15 = 15, // Shader / LUT scratch
    FASTMEM_SLOT_COUNT = 16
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

    void configure(bool enabled, int mode);
    bool enabled() const { return enabled_; }
    int mode() const { return mode_; }
    bool jit_arena_ready() const { return jit_arena_ready_.load(std::memory_order_relaxed); }
    bool jit_arena_memfd_wx() const { return jit_arena_memfd_wx_.load(std::memory_order_relaxed); }
    uint64_t jit_blocks_compiled() const { return jit_blocks_compiled_.load(std::memory_order_relaxed); }
    uint64_t jit_blocks_executed() const { return jit_blocks_executed_.load(std::memory_order_relaxed); }

    struct ThumbRegs {
        uint32_t r[16]{};
        uint32_t cpsr = 0x1Fu;
        uint32_t cycles = 0;
    };
    using ThumbBlockFn = uint32_t (*)(ThumbRegs* regs);

    bool init_jit_arena(size_t capacity_bytes = 256u * 1024u);
    void shutdown_jit_arena();
    void reset_jit_arena();
    ThumbBlockFn compile_thumb_alu_block(const uint16_t* insns, size_t count);
    uint32_t run_thumb_alu_block(const uint16_t* insns, size_t count, ThumbRegs* regs);
    bool simd_active() const { return enabled_ && has_hw_simd_; }
    const char* idle_opt_policy() const;

    FastMemCache& fastmem() { return fastmem_; }
    const FastMemCache& fastmem() const { return fastmem_; }

    void reset_session_stats();
    void record_frame_time_us(double us);
    void record_simd_frame() const { simd_frames_.fetch_add(1, std::memory_order_relaxed); }
    void record_zero_copy_frame() const { zero_copy_frames_.fetch_add(1, std::memory_order_relaxed); }
    void record_rewind_blocks(uint64_t n) const { rewind_blocks_.fetch_add(n, std::memory_order_relaxed); }

    void fill_stats(StormN64CompilerStats* out, bool idle_opt_active) const;
    static void fill_static_capabilities(StormN64CompilerStats* out);
    static const char* detect_simd_backend(bool* out_hw_simd = nullptr);

    // Dual SIMD / Scalar reference kernels (bit-exact parity verified by Test 16)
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

    ~StormCompiler();

private:
    bool enabled_ = true;
    int mode_ = STORM_COMPILER_MAXIMUM;
    bool has_hw_simd_ = false;
    FastMemCache fastmem_;
    uint8_t* jit_rw_ = nullptr;
    uint8_t* jit_rx_ = nullptr;
    size_t jit_capacity_ = 0;
    size_t jit_cursor_ = 0;
    int jit_memfd_ = -1;
    std::atomic<bool> jit_arena_ready_{false};
    std::atomic<bool> jit_arena_memfd_wx_{false};
    mutable std::atomic<uint64_t> jit_blocks_compiled_{0};
    mutable std::atomic<uint64_t> jit_blocks_executed_{0};
    mutable std::atomic<uint64_t> simd_frames_{0};
    mutable std::atomic<uint64_t> zero_copy_frames_{0};
    mutable std::atomic<uint64_t> rewind_blocks_{0};
    double avg_frame_time_us_ = 0.0;
};

} // namespace storm

#endif // STORM_COMPILER_HPP
