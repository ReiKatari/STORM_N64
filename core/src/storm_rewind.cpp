#include "storm_internal.hpp"
#include <algorithm>
#include <cstring>

namespace storm {

namespace {

// Fast LZ-style + zero-run byte packer for N64 savestate XOR delta streams.
// Token format:
//   0x00..0x7E: copy (token + 1) literal bytes
//   0x7F <len_u16>: copy len literal bytes
//   0x80..0xFE: run of (token - 0x80 + 2) zero bytes
//   0xFF <len_u16>: run of len zero bytes
void compress_delta_stream(const uint8_t* src, size_t src_len, std::vector<uint8_t>& out) {
    out.clear();
    out.reserve(src_len / 4 + 64);
    size_t i = 0;
    while (i < src_len) {
        if (src[i] == 0) {
            size_t run = 1;
            while (i + run < src_len && src[i + run] == 0 && run < 65535u) {
                ++run;
            }
            if (run >= 2) {
                if (run <= 128) {
                    out.push_back(static_cast<uint8_t>(0x80u + (run - 2u)));
                } else {
                    out.push_back(0xFFu);
                    out.push_back(static_cast<uint8_t>(run & 0xFFu));
                    out.push_back(static_cast<uint8_t>((run >> 8) & 0xFFu));
                }
                i += run;
                continue;
            }
        }
        size_t lit = 0;
        while (i + lit < src_len && lit < 65535u) {
            if (src[i + lit] == 0 && i + lit + 2 < src_len &&
                src[i + lit + 1] == 0 && src[i + lit + 2] == 0) {
                break;
            }
            ++lit;
        }
        if (lit == 0) lit = 1;
        if (lit <= 127) {
            out.push_back(static_cast<uint8_t>(lit - 1u));
        } else {
            out.push_back(0x7Fu);
            out.push_back(static_cast<uint8_t>(lit & 0xFFu));
            out.push_back(static_cast<uint8_t>((lit >> 8) & 0xFFu));
        }
        out.insert(out.end(), src + i, src + i + lit);
        i += lit;
    }
}

void decompress_delta_stream(const uint8_t* src, size_t src_len, std::vector<uint8_t>& out, size_t expected_size) {
    out.clear();
    if (expected_size > 0u) {
        out.reserve(expected_size);
    }
    size_t i = 0;
    while (i < src_len) {
        uint8_t tok = src[i++];
        if (tok < 0x7Fu) {
            size_t lit = static_cast<size_t>(tok) + 1u;
            if (i + lit > src_len || out.size() + lit > expected_size) break;
            out.insert(out.end(), src + i, src + i + lit);
            i += lit;
        } else if (tok == 0x7Fu) {
            if (i + 2 > src_len) break;
            size_t lit = static_cast<size_t>(src[i]) | (static_cast<size_t>(src[i + 1]) << 8);
            i += 2;
            if (i + lit > src_len || out.size() + lit > expected_size) break;
            out.insert(out.end(), src + i, src + i + lit);
            i += lit;
        } else if (tok < 0xFFu) {
            size_t run = static_cast<size_t>(tok - 0x80u) + 2u;
            if (out.size() + run > expected_size) break;
            out.insert(out.end(), run, 0);
        } else {
            if (i + 2 > src_len) break;
            size_t run = static_cast<size_t>(src[i]) | (static_cast<size_t>(src[i + 1]) << 8);
            i += 2;
            if (out.size() + run > expected_size) break;
            out.insert(out.end(), run, 0);
        }
    }
}

} // namespace

void RewindRingBuffer::configure(bool enabled, int buffer_mb, int interval) {
    enabled_ = enabled;
    interval_ = std::max(1, interval);
    constexpr int kMaxRewindMb = (sizeof(void*) == 4) ? 16 : 128;
    int mb = std::clamp(buffer_mb, 1, kMaxRewindMb);
    size_t new_cap = static_cast<size_t>(mb) * 1024u * 1024u;
    if (new_cap != capacity_bytes_) {
        capacity_bytes_ = new_cap;
        reset();
    }
}

void RewindRingBuffer::reset() {
    has_first_ = false;
    used_bytes_ = 0;
    frame_divider_ = 0;
    frames_.clear();
    last_state_.clear();
}

bool RewindRingBuffer::should_capture_frame() {
    if (!enabled_) return false;
    if (++frame_divider_ < interval_) return false;
    frame_divider_ = 0;
    return true;
}

void RewindRingBuffer::evict_oldest_frame() {
    if (frames_.empty()) return;
    used_bytes_ -= frames_.front().compressed.size();
    frames_.pop_front();
}

void RewindRingBuffer::push_state(const uint8_t* state, size_t size, bool use_simd, uint64_t* out_blocks_scanned) {
    if (!enabled_ || !state || size == 0) return;
    if (capacity_bytes_ == 0) configure(true, (sizeof(void*) == 4) ? 16 : 32, interval_);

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
        frames_.clear();
        used_bytes_ = 0;
        return;
    }

    uint8_t* old_bytes = last_state_.data();
    raw_delta_scratch_.clear();
    uint32_t seg_count = 0;

    auto append_seg = [&](uint32_t seg_idx, const uint8_t* cur_blk, uint8_t* old_blk) {
        uint64_t xor_words[kSegmentSize / 8];
        StormCompiler::xor_update_segment_64(xor_words, old_blk, cur_blk, use_simd);
        size_t pos = raw_delta_scratch_.size();
        raw_delta_scratch_.resize(pos + 4 + kSegmentSize);
        std::memcpy(raw_delta_scratch_.data() + pos, &seg_idx, 4);
        std::memcpy(raw_delta_scratch_.data() + pos + 4, xor_words, kSegmentSize);
        ++seg_count;
    };

    for (size_t s = 0; s < full_segments; ++s) {
        const size_t byte_off = s * kSegmentSize;
        const uint8_t* cur_blk = state + byte_off;
        uint8_t* old_blk = old_bytes + byte_off;
        if (StormCompiler::diff_segment_64(cur_blk, old_blk, use_simd)) {
            append_seg(static_cast<uint32_t>(s), cur_blk, old_blk);
        }
    }

    if (tail_bytes > 0) {
        uint8_t tail_blk[kSegmentSize] = {};
        std::memcpy(tail_blk, state + full_segments * kSegmentSize, tail_bytes);
        uint8_t* old_blk = old_bytes + full_segments * kSegmentSize;
        if (StormCompiler::diff_segment_64(tail_blk, old_blk, use_simd)) {
            append_seg(static_cast<uint32_t>(full_segments), tail_blk, old_blk);
        }
    }

    if (out_blocks_scanned) {
        *out_blocks_scanned += static_cast<uint64_t>(total_segments);
    }

    CompressedFrame cf;
    cf.segment_count = seg_count;
    if (!raw_delta_scratch_.empty()) {
        compress_delta_stream(raw_delta_scratch_.data(), raw_delta_scratch_.size(), cf.compressed);
    }

    while (!frames_.empty() && used_bytes_ + cf.compressed.size() > capacity_bytes_) {
        evict_oldest_frame();
    }
    if (cf.compressed.size() <= capacity_bytes_) {
        used_bytes_ += cf.compressed.size();
        frames_.push_back(std::move(cf));
    }
}

bool RewindRingBuffer::pop_state(std::vector<uint8_t>& out_state, bool use_simd) {
    if (!enabled_ || !has_first_ || frames_.empty()) return false;

    CompressedFrame cf = std::move(frames_.back());
    frames_.pop_back();
    used_bytes_ -= cf.compressed.size();

    if (cf.segment_count > 0 && !cf.compressed.empty()) {
        const size_t stride = 4 + kSegmentSize;
        const size_t expected_size = static_cast<size_t>(cf.segment_count) * stride;
        decompress_delta_stream(cf.compressed.data(), cf.compressed.size(), raw_delta_scratch_, expected_size);
        const size_t n = std::min<size_t>(cf.segment_count, raw_delta_scratch_.size() / stride);
        uint8_t* cur_bytes = last_state_.data();
        for (size_t i = 0; i < n; ++i) {
            const uint8_t* rec = raw_delta_scratch_.data() + i * stride;
            uint32_t seg_idx = 0;
            uint64_t xor_words[kSegmentSize / 8];
            std::memcpy(&seg_idx, rec, 4);
            std::memcpy(xor_words, rec + 4, kSegmentSize);
            const size_t byte_off = static_cast<size_t>(seg_idx) * kSegmentSize;
            if (byte_off + kSegmentSize <= last_state_.size()) {
                StormCompiler::xor_restore_segment_64(cur_bytes + byte_off, xor_words, use_simd);
            }
        }
    }

    out_state = last_state_;
    return true;
}

} // namespace storm
