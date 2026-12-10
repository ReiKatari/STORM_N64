#include "storm_internal.hpp"
#include <algorithm>
#include <cstring>

namespace storm {

void RewindRingBuffer::configure(bool enabled, int buffer_mb, int interval) {
    enabled_ = enabled;
    interval_ = std::max(1, interval);
    int mb = std::clamp(buffer_mb, 1, 128);
    size_t target_bytes = static_cast<size_t>(mb) * 1024u * 1024u;
    size_t new_cap = std::max<size_t>(4096, target_bytes / sizeof(DeltaSegment));
    if (new_cap != capacity_deltas_) {
        capacity_deltas_ = new_cap;
        deltas_.resize(capacity_deltas_);
        reset();
    }
}

void RewindRingBuffer::reset() {
    has_first_ = false;
    write_idx_ = 0;
    tail_idx_ = 0;
    delta_count_ = 0;
    frame_count_ = 0;
    frame_divider_ = 0;
    last_state_.clear();
}

bool RewindRingBuffer::should_capture_frame() {
    if (!enabled_) return false;
    if (++frame_divider_ < interval_) return false;
    frame_divider_ = 0;
    return true;
}

void RewindRingBuffer::evict_oldest_transaction() {
    if (delta_count_ == 0 || capacity_deltas_ == 0) return;
    // Every transaction's first pushed segment has kLastDeltaFlag set; subsequent segments have it clear.
    // Advance tail_idx_ past the initial flagged segment and any following unflagged segments of that frame.
    tail_idx_ = (tail_idx_ + 1) % capacity_deltas_;
    --delta_count_;
    while (delta_count_ > 0 && (deltas_[tail_idx_].offset_and_flag & kLastDeltaFlag) == 0) {
        tail_idx_ = (tail_idx_ + 1) % capacity_deltas_;
        --delta_count_;
    }
    if (frame_count_ > 0) {
        --frame_count_;
    }
}

void RewindRingBuffer::push_state(const uint8_t* state, size_t size, bool use_simd, uint64_t* out_blocks_scanned) {
    if (!enabled_ || !state || size == 0) return;
    if (capacity_deltas_ == 0) configure(true, 16, interval_);

    const size_t full_segments = size / kSegmentSize;
    const size_t tail_bytes = size % kSegmentSize;
    const size_t total_segments = full_segments + (tail_bytes > 0 ? 1u : 0u);
    const size_t padded_size = total_segments * kSegmentSize;

    if (!has_first_ || last_state_.size() != padded_size) {
        has_first_ = true;
        last_state_.resize(padded_size);
        std::memcpy(last_state_.data(), state, size);
        if (padded_size > size) {
            std::memset(last_state_.data() + size, 0, padded_size - size);
        }
        write_idx_ = 0;
        tail_idx_ = 0;
        delta_count_ = 0;
        frame_count_ = 0;
        return;
    }

    uint8_t* old_bytes = last_state_.data();
    size_t total_deltas = 0;

    // Zero-copy 64-byte SIMD diff over full segments without stack copying unchanged blocks
    for (size_t s = 0; s < full_segments; ++s) {
        const size_t byte_off = s * kSegmentSize;
        const uint8_t* cur_blk = state + byte_off;
        uint8_t* old_blk = old_bytes + byte_off;
        if (StormCompiler::diff_segment_64(cur_blk, old_blk, use_simd)) {
            if (delta_count_ >= capacity_deltas_ - 1) {
                evict_oldest_transaction();
            }
            DeltaSegment& seg = deltas_[write_idx_];
            uint32_t off = static_cast<uint32_t>(s);
            if (total_deltas == 0) off |= kLastDeltaFlag;
            StormCompiler::xor_update_segment_64(seg.data, old_blk, cur_blk, use_simd);
            seg.offset_and_flag = off;
            write_idx_ = (write_idx_ + 1) % capacity_deltas_;
            ++delta_count_;
            ++total_deltas;
        }
    }

    if (tail_bytes > 0) {
        uint8_t tail_blk[kSegmentSize] = {};
        std::memcpy(tail_blk, state + full_segments * kSegmentSize, tail_bytes);
        uint8_t* old_blk = old_bytes + full_segments * kSegmentSize;
        if (StormCompiler::diff_segment_64(tail_blk, old_blk, use_simd)) {
            if (delta_count_ >= capacity_deltas_ - 1) {
                evict_oldest_transaction();
            }
            DeltaSegment& seg = deltas_[write_idx_];
            uint32_t off = static_cast<uint32_t>(full_segments);
            if (total_deltas == 0) off |= kLastDeltaFlag;
            StormCompiler::xor_update_segment_64(seg.data, old_blk, tail_blk, use_simd);
            seg.offset_and_flag = off;
            write_idx_ = (write_idx_ + 1) % capacity_deltas_;
            ++delta_count_;
            ++total_deltas;
        }
    }

    if (out_blocks_scanned) {
        *out_blocks_scanned += static_cast<uint64_t>(total_segments);
    }

    // Push one zeroed marker when identical so frame_count stays aligned
    if (total_deltas == 0) {
        if (delta_count_ >= capacity_deltas_ - 1) {
            evict_oldest_transaction();
        }
        DeltaSegment& seg = deltas_[write_idx_];
        seg.offset_and_flag = kLastDeltaFlag;
        std::memset(seg.data, 0, kSegmentSize);
        write_idx_ = (write_idx_ + 1) % capacity_deltas_;
        ++delta_count_;
    }

    ++frame_count_;
}

bool RewindRingBuffer::pop_state(std::vector<uint8_t>& out_state, bool use_simd) {
    if (!enabled_ || !has_first_ || delta_count_ == 0 || frame_count_ <= 0) return false;

    uint8_t* cur_bytes = last_state_.data();
    bool more = true;
    while (delta_count_ > 0 && more) {
        --delta_count_;
        write_idx_ = (write_idx_ + capacity_deltas_ - 1) % capacity_deltas_;
        uint32_t off = deltas_[write_idx_].offset_and_flag;
        if (off & kLastDeltaFlag) {
            more = false;
            off &= ~kLastDeltaFlag;
        }
        const size_t byte_off = static_cast<size_t>(off) * kSegmentSize;
        if (byte_off + kSegmentSize <= last_state_.size()) {
            StormCompiler::xor_restore_segment_64(cur_bytes + byte_off, deltas_[write_idx_].data, use_simd);
        }
    }
    --frame_count_;
    out_state = last_state_;
    return true;
}

} // namespace storm
