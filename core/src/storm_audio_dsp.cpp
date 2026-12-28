#include "storm_internal.hpp"
#include "StormAudioStereoPanorama.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace storm {

namespace {

inline float hermite4(float y0, float y1, float y2, float y3, float mu) {
    // 4-point Catmull-Rom / cubic Hermite spline (inspired by NanoBoyAdvance MusicPlayer2K HQ interpolation)
    const float mu2 = mu * mu;
    const float a0 = -0.5f * y0 + 1.5f * y1 - 1.5f * y2 + 0.5f * y3;
    const float a1 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3;
    const float a2 = -0.5f * y0 + 0.5f * y2;
    const float a3 = y1;
    return ((a0 * mu + a1) * mu2 + a2 * mu + a3);
}

inline int16_t clamp_s16_fast(float v) {
    if (!(v >= -32768.0f)) return (v == v) ? -32768 : 0; // handles NaN and < -32768
    if (v >= 32767.0f) return 32767;
    return static_cast<int16_t>(v + (v >= 0.0f ? 0.5f : -0.5f));
}

template <int HighpassMode, int InterpMode>
void process_source_specialized(AudioDsp& dsp,
                                const int16_t* src_interleaved,
                                int src_frames,
                                float step,
                                float master) {
    constexpr float hp_alpha = (HighpassMode == STORM_AUDIO_HIGHPASS_ACCURATE) ? 0.9958f : 0.9992f;
    constexpr float one_minus_hp = 1.0f - hp_alpha;

    uint32_t w = dsp.write_pos_.load(std::memory_order_relaxed);
    uint32_t r = dsp.read_pos_.load(std::memory_order_acquire);
    if (dsp.flush_pending_.load(std::memory_order_relaxed)) {
        const uint32_t target = dsp.flush_target_.load(std::memory_order_relaxed);
        if (static_cast<int32_t>(target - r) > 0) {
            r = target;
        }
    }
    const uint32_t cap_limit = static_cast<uint32_t>(AudioDsp::kRingFrames - 512);
    int16_t* ring = dsp.out_ring.data();

    // Direct zero-DSP bulk passthrough when rate is 1:1, unity gain, no highpass, nearest interp
    if constexpr (HighpassMode == STORM_AUDIO_HIGHPASS_OFF && InterpMode == STORM_AUDIO_INTERP_NEAREST) {
        if (std::fabs(step - 1.0f) < 1e-5f && std::fabs(master - 1.0f) < 1e-5f) {
            const uint32_t used = static_cast<uint32_t>(w - r);
            if (used < cap_limit) {
                const uint32_t can_write = std::min(static_cast<uint32_t>(src_frames), cap_limit - used);
                const size_t start_idx = static_cast<size_t>(w & AudioDsp::kRingMask);
                const size_t first = std::min<size_t>(can_write, AudioDsp::kRingFrames - start_idx);
                std::memcpy(ring + start_idx * 2u, src_interleaved, first * 2u * sizeof(int16_t));
                const size_t second = can_write - first;
                if (second > 0) {
                    std::memcpy(ring, src_interleaved + first * 2u, second * 2u * sizeof(int16_t));
                }
                w += can_write;
            }
            if (src_frames > 0) {
                dsp.hist_l[3] = static_cast<float>(src_interleaved[(src_frames - 1) * 2 + 0]);
                dsp.hist_r[3] = static_cast<float>(src_interleaved[(src_frames - 1) * 2 + 1]);
            }
            dsp.write_pos_.store(w, std::memory_order_release);
            return;
        }
    }

    float hp_il = dsp.hp_prev_in_l, hp_ir = dsp.hp_prev_in_r;
    float hp_ol = dsp.hp_prev_out_l, hp_or = dsp.hp_prev_out_r;
    float dc_l = dsp.dc_acc_l, dc_r = dsp.dc_acc_r;
    float hl0 = dsp.hist_l[0], hl1 = dsp.hist_l[1], hl2 = dsp.hist_l[2], hl3 = dsp.hist_l[3];
    float hr0 = dsp.hist_r[0], hr1 = dsp.hist_r[1], hr2 = dsp.hist_r[2], hr3 = dsp.hist_r[3];
    float frac = dsp.frac_pos;

    for (int i = 0; i < src_frames; ++i) {
        float sl = static_cast<float>(src_interleaved[i * 2 + 0]) * master;
        float sr = static_cast<float>(src_interleaved[i * 2 + 1]) * master;

        if constexpr (HighpassMode == STORM_AUDIO_HIGHPASS_ACCURATE) {
            const float out_l = sl - hp_il + hp_alpha * hp_ol;
            const float out_r = sr - hp_ir + hp_alpha * hp_or;
            hp_il = sl; hp_ir = sr;
            hp_ol = out_l; hp_or = out_r;
            sl = out_l; sr = out_r;
        } else if constexpr (HighpassMode == STORM_AUDIO_HIGHPASS_REMOVE_DC) {
            dc_l = dc_l * hp_alpha + sl * one_minus_hp;
            dc_r = dc_r * hp_alpha + sr * one_minus_hp;
            sl -= dc_l;
            sr -= dc_r;
        }

        hl0 = hl1; hl1 = hl2; hl2 = hl3; hl3 = sl;
        hr0 = hr1; hr1 = hr2; hr2 = hr3; hr3 = sr;

        while (frac < 1.0f) {
            float out_l = hl2;
            float out_r = hr2;
            if constexpr (InterpMode == STORM_AUDIO_INTERP_LINEAR) {
                out_l = hl1 + (hl2 - hl1) * frac;
                out_r = hr1 + (hr2 - hr1) * frac;
            } else if constexpr (InterpMode == STORM_AUDIO_INTERP_HERMITE) {
                out_l = hermite4(hl0, hl1, hl2, hl3, frac);
                out_r = hermite4(hr0, hr1, hr2, hr3, frac);
            }

            if (static_cast<uint32_t>(w - r) < cap_limit) {
                const size_t slot = static_cast<size_t>(w & AudioDsp::kRingMask) * 2u;
                ring[slot + 0] = clamp_s16_fast(out_l);
                ring[slot + 1] = clamp_s16_fast(out_r);
                ++w;
            }
            frac += step;
        }
        frac -= 1.0f;
    }

    dsp.hp_prev_in_l = hp_il; dsp.hp_prev_in_r = hp_ir;
    dsp.hp_prev_out_l = hp_ol; dsp.hp_prev_out_r = hp_or;
    dsp.dc_acc_l = dc_l; dsp.dc_acc_r = dc_r;
    dsp.hist_l[0] = hl0; dsp.hist_l[1] = hl1; dsp.hist_l[2] = hl2; dsp.hist_l[3] = hl3;
    dsp.hist_r[0] = hr0; dsp.hist_r[1] = hr1; dsp.hist_r[2] = hr2; dsp.hist_r[3] = hr3;
    dsp.frac_pos = frac;
    dsp.write_pos_.store(w, std::memory_order_release);
}

template <int HighpassMode, int InterpMode>
void resample_to_scratch_specialized(AudioDsp& dsp,
                                     const int16_t* src_interleaved,
                                     int src_frames,
                                     float step,
                                     float master) {
    constexpr float hp_alpha = (HighpassMode == STORM_AUDIO_HIGHPASS_ACCURATE) ? 0.9958f : 0.9992f;
    constexpr float one_minus_hp = 1.0f - hp_alpha;

    dsp.resamp_scratch_.clear();
    const size_t est_out = static_cast<size_t>(static_cast<float>(src_frames) / std::max(step, 0.1f)) + 8u;
    dsp.resamp_scratch_.reserve(est_out * 2u);

    float hp_il = dsp.hp_prev_in_l, hp_ir = dsp.hp_prev_in_r;
    float hp_ol = dsp.hp_prev_out_l, hp_or = dsp.hp_prev_out_r;
    float dc_l = dsp.dc_acc_l, dc_r = dsp.dc_acc_r;
    float hl0 = dsp.hist_l[0], hl1 = dsp.hist_l[1], hl2 = dsp.hist_l[2], hl3 = dsp.hist_l[3];
    float hr0 = dsp.hist_r[0], hr1 = dsp.hist_r[1], hr2 = dsp.hist_r[2], hr3 = dsp.hist_r[3];
    float frac = dsp.frac_pos;

    for (int i = 0; i < src_frames; ++i) {
        float sl = static_cast<float>(src_interleaved[i * 2 + 0]) * master;
        float sr = static_cast<float>(src_interleaved[i * 2 + 1]) * master;

        if constexpr (HighpassMode == STORM_AUDIO_HIGHPASS_ACCURATE) {
            const float out_l = sl - hp_il + hp_alpha * hp_ol;
            const float out_r = sr - hp_ir + hp_alpha * hp_or;
            hp_il = sl; hp_ir = sr;
            hp_ol = out_l; hp_or = out_r;
            sl = out_l; sr = out_r;
        } else if constexpr (HighpassMode == STORM_AUDIO_HIGHPASS_REMOVE_DC) {
            dc_l = dc_l * hp_alpha + sl * one_minus_hp;
            dc_r = dc_r * hp_alpha + sr * one_minus_hp;
            sl -= dc_l;
            sr -= dc_r;
        }

        hl0 = hl1; hl1 = hl2; hl2 = hl3; hl3 = sl;
        hr0 = hr1; hr1 = hr2; hr2 = hr3; hr3 = sr;

        while (frac < 1.0f) {
            float out_l = hl2;
            float out_r = hr2;
            if constexpr (InterpMode == STORM_AUDIO_INTERP_LINEAR) {
                out_l = hl1 + (hl2 - hl1) * frac;
                out_r = hr1 + (hr2 - hr1) * frac;
            } else if constexpr (InterpMode == STORM_AUDIO_INTERP_HERMITE) {
                out_l = hermite4(hl0, hl1, hl2, hl3, frac);
                out_r = hermite4(hr0, hr1, hr2, hr3, frac);
            }
            dsp.resamp_scratch_.push_back(out_l);
            dsp.resamp_scratch_.push_back(out_r);
            frac += step;
        }
        frac -= 1.0f;
    }

    dsp.hp_prev_in_l = hp_il; dsp.hp_prev_in_r = hp_ir;
    dsp.hp_prev_out_l = hp_ol; dsp.hp_prev_out_r = hp_or;
    dsp.dc_acc_l = dc_l; dsp.dc_acc_r = dc_r;
    dsp.hist_l[0] = hl0; dsp.hist_l[1] = hl1; dsp.hist_l[2] = hl2; dsp.hist_l[3] = hl3;
    dsp.hist_r[0] = hr0; dsp.hist_r[1] = hr1; dsp.hist_r[2] = hr2; dsp.hist_r[3] = hr3;
    dsp.frac_pos = frac;
}

template <int HighpassMode>
void dispatch_interp(AudioDsp& dsp,
                     const int16_t* src,
                     int src_frames,
                     float step,
                     float master,
                     int interp_mode,
                     bool to_scratch) {
    if (to_scratch) {
        switch (interp_mode) {
            case STORM_AUDIO_INTERP_NEAREST:
                resample_to_scratch_specialized<HighpassMode, STORM_AUDIO_INTERP_NEAREST>(dsp, src, src_frames, step, master);
                break;
            case STORM_AUDIO_INTERP_LINEAR:
                resample_to_scratch_specialized<HighpassMode, STORM_AUDIO_INTERP_LINEAR>(dsp, src, src_frames, step, master);
                break;
            case STORM_AUDIO_INTERP_HERMITE:
            default:
                resample_to_scratch_specialized<HighpassMode, STORM_AUDIO_INTERP_HERMITE>(dsp, src, src_frames, step, master);
                break;
        }
        return;
    }

    switch (interp_mode) {
        case STORM_AUDIO_INTERP_NEAREST:
            process_source_specialized<HighpassMode, STORM_AUDIO_INTERP_NEAREST>(dsp, src, src_frames, step, master);
            break;
        case STORM_AUDIO_INTERP_LINEAR:
            process_source_specialized<HighpassMode, STORM_AUDIO_INTERP_LINEAR>(dsp, src, src_frames, step, master);
            break;
        case STORM_AUDIO_INTERP_HERMITE:
        default:
            process_source_specialized<HighpassMode, STORM_AUDIO_INTERP_HERMITE>(dsp, src, src_frames, step, master);
            break;
    }
}

} // namespace

AudioDsp::AudioDsp() : out_ring(kRingFrames * 2u, 0) {
    init_wsola_tables();
}

void AudioDsp::init_wsola_tables() {
    wsola_prev_tail_.assign(kWsolaOverlap * 2u, 0.0f);
    wsola_hann_in_.resize(kWsolaOverlap);
    wsola_hann_out_.resize(kWsolaOverlap);
    constexpr float kPi = 3.14159265358979323846f;
    for (size_t i = 0; i < kWsolaOverlap; ++i) {
        const float w = 0.5f * (1.0f - std::cos(kPi * static_cast<float>(i) / static_cast<float>(kWsolaOverlap)));
        wsola_hann_in_[i] = w;
        wsola_hann_out_[i] = 1.0f - w;
    }
    wsola_in_.reserve(8192u * 2u);
    resamp_scratch_.reserve(4096u * 2u);
}

void AudioDsp::reset_wsola_state() {
    wsola_in_.clear();
    std::fill(wsola_prev_tail_.begin(), wsola_prev_tail_.end(), 0.0f);
    wsola_cursor_ = 0;
    wsola_acc_ = 0.0;
    wsola_primed_ = false;
}

void AudioDsp::reset() {
    hp_prev_in_l = hp_prev_in_r = 0.0f;
    hp_prev_out_l = hp_prev_out_r = 0.0f;
    dc_acc_l = dc_acc_r = 0.0f;
    for (int i = 0; i < 4; ++i) {
        hist_l[i] = 0.0f;
        hist_r[i] = 0.0f;
    }
    frac_pos = 0.0f;
    pacer_jitter_ema_ = 0.0;
    pacer_nudge_ = 0.0;
    pacer_prev_fill_ = 0.5;
    ext_fill_ratio_.store(-1.0f, std::memory_order_relaxed);
    rewind_active_.store(false, std::memory_order_release);
    fast_forward_mult_.store(1.0f, std::memory_order_release);
    user_muted_.store(false, std::memory_order_release);
    stereo_panorama_state_.reset();
    wsola_reset_pending_.store(true, std::memory_order_release);
    clear_ring();
}

void AudioDsp::clear_ring() {
    const uint32_t w = write_pos_.load(std::memory_order_relaxed);
    flush_target_.store(w, std::memory_order_relaxed);
    flush_pending_.store(true, std::memory_order_release);
}

void AudioDsp::flush_rewind_audio() {
    wsola_reset_pending_.store(true, std::memory_order_release);
    clear_ring();
}

void AudioDsp::set_rewind_active(bool active) {
    const bool prev = rewind_active_.exchange(active, std::memory_order_acq_rel);
    if (active && !prev) {
        wsola_reset_pending_.store(true, std::memory_order_release);
    }
}

void AudioDsp::flush_on_ff_exit() {
    wsola_reset_pending_.store(true, std::memory_order_release);
    clear_ring();
}

void AudioDsp::set_fast_forward_mult(float mult) {
    if (!std::isfinite(mult)) mult = 1.0f;
    const float clamped = (mult <= 0.01f) ? 16.0f : std::clamp(mult, 0.25f, 16.0f);
    const float prev = fast_forward_mult_.exchange(clamped, std::memory_order_acq_rel);
    const bool was_wsola = (prev <= 0.97f) || (prev >= 1.03f && prev <= 6.25f);
    const bool now_wsola = (clamped <= 0.97f) || (clamped >= 1.03f && clamped <= 6.25f);
    if ((prev >= 1.03f && clamped >= 0.97f && clamped < 1.03f) || (prev <= 0.97f && clamped > 0.97f)) {
        flush_on_ff_exit();
    } else if (was_wsola != now_wsola || (prev > 6.25f && clamped <= 6.25f)) {
        wsola_reset_pending_.store(true, std::memory_order_release);
        if (prev > 6.25f && clamped <= 6.25f) {
            clear_ring();
        }
    }
}

void AudioDsp::set_muted(bool muted) {
    const bool prev = user_muted_.exchange(muted, std::memory_order_acq_rel);
    if (muted && !prev) {
        clear_ring();
    }
}

void AudioDsp::set_stereo_panorama(int level_0_to_12) {
    const int clamped = std::clamp(level_0_to_12, 0, 12);
    stereo_panorama_level_.store(clamped, std::memory_order_release);
}

void AudioDsp::trim_ring_buffer(int sample_rate, int max_latency_ms, int target_latency_ms) {
    const uint32_t w = write_pos_.load(std::memory_order_relaxed);
    uint32_t r = read_pos_.load(std::memory_order_acquire);
    if (flush_pending_.load(std::memory_order_relaxed)) {
        const uint32_t target = flush_target_.load(std::memory_order_relaxed);
        if (static_cast<int32_t>(target - r) > 0) {
            r = target;
        }
    }
    const size_t queued = static_cast<size_t>(w - r);
    if (queued > kMaxBufferedFrames) {
        storm::audio::storm_trim_ring_overrun(
            queued,
            sample_rate,
            max_latency_ms,
            target_latency_ms,
            [&](size_t drop) {
                flush_target_.store(r + static_cast<uint32_t>(drop), std::memory_order_relaxed);
                flush_pending_.store(true, std::memory_order_release);
            }
        );
    }
}

void AudioDsp::set_external_fill_ratio(float ratio) {
    ext_fill_ratio_.store((ratio < 0.0f) ? -1.0f : std::clamp(ratio, 0.0f, 1.0f), std::memory_order_relaxed);
}

void AudioDsp::write_ring_frames_f32(const float* src_interleaved, int frames) {
    if (!src_interleaved || frames <= 0) return;

    uint32_t w = write_pos_.load(std::memory_order_relaxed);
    uint32_t r = read_pos_.load(std::memory_order_acquire);
    if (flush_pending_.load(std::memory_order_relaxed)) {
        const uint32_t target = flush_target_.load(std::memory_order_relaxed);
        if (static_cast<int32_t>(target - r) > 0) {
            r = target;
        }
    }
    const uint32_t cap_limit = static_cast<uint32_t>(kRingFrames - 512);
    const uint32_t used = static_cast<uint32_t>(w - r);
    if (used >= cap_limit) return;

    const uint32_t can_write = std::min(static_cast<uint32_t>(frames), cap_limit - used);
    int16_t* ring = out_ring.data();
    for (uint32_t i = 0; i < can_write; ++i) {
        const size_t slot = static_cast<size_t>((w + i) & kRingMask) * 2u;
        ring[slot + 0] = clamp_s16_fast(src_interleaved[i * 2u + 0]);
        ring[slot + 1] = clamp_s16_fast(src_interleaved[i * 2u + 1]);
    }
    write_pos_.store(w + can_write, std::memory_order_release);
}

void AudioDsp::apply_wsola_stretch(const float* src_48k, int frames, float tempo) {
    if (!src_48k || frames <= 0) return;
    if (wsola_hann_in_.size() != kWsolaOverlap) {
        init_wsola_tables();
    }

    wsola_in_.insert(wsola_in_.end(), src_48k, src_48k + static_cast<size_t>(frames) * 2u);

    // Keep buffered input bounded in case consumer temporarily pauses
    constexpr size_t kMaxWsolaInFrames = 32768u;
    size_t in_frames = wsola_in_.size() / 2u;
    if (in_frames > kMaxWsolaInFrames) {
        const size_t excess = in_frames - kMaxWsolaInFrames;
        wsola_in_.erase(wsola_in_.begin(), wsola_in_.begin() + static_cast<ptrdiff_t>(excess * 2u));
        wsola_cursor_ = (wsola_cursor_ > excess) ? (wsola_cursor_ - excess) : 0u;
        in_frames = wsola_in_.size() / 2u;
    }

    float ola_out[kWsolaHopOut * 2u];
    const float* prev_ptr = wsola_prev_tail_.data();

    while (in_frames >= wsola_cursor_ + kWsolaSeek + kWsolaWin) {
        size_t best_off = wsola_cursor_;

        if (wsola_primed_) {
            double prev_energy = 0.0;
            for (size_t i = 0; i < kWsolaOverlap; i += 4) {
                const float pl = prev_ptr[i * 2u + 0];
                const float pr = prev_ptr[i * 2u + 1];
                prev_energy += static_cast<double>(pl) * pl + static_cast<double>(pr) * pr;
            }

            if (prev_energy > 1e-2) {
                const size_t max_off = (in_frames >= kWsolaWin) ? std::min(wsola_cursor_ + kWsolaSeek, in_frames - kWsolaWin) : 0u;
                const size_t min_off = std::min((wsola_cursor_ > kWsolaSeek) ? (wsola_cursor_ - kWsolaSeek) : 0u, max_off);
                const float* in_ptr = wsola_in_.data();

                auto eval_score = [&](size_t off, size_t stride) -> double {
                    const float* cand = in_ptr + off * 2u;
                    double dot = 0.0;
                    double cand_e = 0.0;
                    for (size_t i = 0; i < kWsolaOverlap; i += stride) {
                        const float pl = prev_ptr[i * 2u + 0];
                        const float pr = prev_ptr[i * 2u + 1];
                        const float cl = cand[i * 2u + 0];
                        const float cr = cand[i * 2u + 1];
                        dot += static_cast<double>(pl) * cl + static_cast<double>(pr) * cr;
                        cand_e += static_cast<double>(cl) * cl + static_cast<double>(cr) * cr;
                    }
                    if (dot <= 0.0 || cand_e < 1e-2) return -1e30;
                    return (dot * dot) / cand_e;
                };

                size_t coarse_best = wsola_cursor_;
                double best_score = -1e31;
                for (size_t off = min_off; off <= max_off; off += 4u) {
                    const double sc = eval_score(off, 4u);
                    if (sc > best_score) {
                        best_score = sc;
                        coarse_best = off;
                    }
                }

                const size_t fine_lo = (coarse_best > min_off + 3u) ? (coarse_best - 3u) : min_off;
                const size_t fine_hi = std::min(max_off, coarse_best + 3u);
                best_off = coarse_best;
                best_score = -1e31;
                for (size_t off = fine_lo; off <= fine_hi; ++off) {
                    const double sc = eval_score(off, 2u);
                    if (sc > best_score) {
                        best_score = sc;
                        best_off = off;
                    }
                }
            }
        }

        if (best_off + kWsolaWin > in_frames) break;
        const float* win_ptr = wsola_in_.data() + best_off * 2u;
        for (size_t i = 0; i < kWsolaOverlap; ++i) {
            const float fi = wsola_hann_in_[i];
            const float fo = wsola_hann_out_[i];
            ola_out[i * 2u + 0] = prev_ptr[i * 2u + 0] * fo + win_ptr[i * 2u + 0] * fi;
            ola_out[i * 2u + 1] = prev_ptr[i * 2u + 1] * fo + win_ptr[i * 2u + 1] * fi;
        }
        write_ring_frames_f32(ola_out, static_cast<int>(kWsolaHopOut));

        // Save natural second half of chosen window as next overlap template
        std::memcpy(wsola_prev_tail_.data(),
                    win_ptr + kWsolaOverlap * 2u,
                    kWsolaOverlap * 2u * sizeof(float));
        wsola_primed_ = true;

        wsola_acc_ += static_cast<double>(kWsolaHopOut) * static_cast<double>(std::clamp(tempo, 0.25f, 6.25f));
        const size_t ha = static_cast<size_t>(wsola_acc_);
        wsola_acc_ -= static_cast<double>(ha);
        wsola_cursor_ += ha;

        if (wsola_cursor_ > kWsolaSeek + 2048u) {
            const size_t desired_drop = wsola_cursor_ - kWsolaSeek;
            const size_t drop = std::min(desired_drop, in_frames);
            if (drop > 0u) {
                wsola_in_.erase(wsola_in_.begin(), wsola_in_.begin() + static_cast<ptrdiff_t>(drop * 2u));
                wsola_cursor_ -= drop;
                in_frames = wsola_in_.size() / 2u;
            }
        }
    }
}

void AudioDsp::push_source_frames(const int16_t* src_interleaved, int src_frames,
                                  double src_rate, const StormN64AudioConfig& cfg) {
    if (!src_interleaved || src_frames <= 0) return;

    if (wsola_reset_pending_.exchange(false, std::memory_order_acq_rel)) {
        reset_wsola_state();
    }

    const float ff = fast_forward_mult_.load(std::memory_order_acquire);
    const bool rw = rewind_active_.load(std::memory_order_acquire);
    const bool muted = user_muted_.load(std::memory_order_acquire) || (cfg.master_volume <= 0.001f);
    if (rw || muted) {
        // Do not overflow ring during rewind or mute
        return;
    }

    const bool is_max_ff = (ff > 6.25f);
    const bool use_wsola = !is_max_ff && ((ff <= 0.97f) || (ff >= 1.03f && ff <= 6.25f));
    const double dst_rate = (cfg.target_sample_rate > 0) ? static_cast<double>(cfg.target_sample_rate) : 48000.0;
    target_sample_rate_.store(static_cast<int>(dst_rate), std::memory_order_relaxed);
    if (is_max_ff) {
        uint32_t eff_r = read_pos_.load(std::memory_order_acquire);
        if (flush_pending_.load(std::memory_order_relaxed)) {
            const uint32_t target = flush_target_.load(std::memory_order_relaxed);
            if (static_cast<int32_t>(target - eff_r) > 0) eff_r = target;
        }
        const uint32_t buffered = write_pos_.load(std::memory_order_relaxed) - eff_r;
        if (buffered < kMaxBufferedFrames) {
            const float max_stride = std::clamp(ff, 6.25f, 12.0f);
            const float max_step = static_cast<float>((src_rate * static_cast<double>(max_stride)) / dst_rate);
            const float att_master = std::clamp(cfg.master_volume, 0.0f, 2.0f) * 0.35f;
            dispatch_interp<STORM_AUDIO_HIGHPASS_OFF>(*this, src_interleaved, src_frames, max_step, att_master, STORM_AUDIO_INTERP_LINEAR, false);
        }
        return;
    }
    double drc_adj = 1.0;
    if (!use_wsola) {
        // OutputPacer: measure ring fill + jitter-adaptive ±0.4% micro-nudge
        uint32_t eff_r = read_pos_.load(std::memory_order_acquire);
        if (flush_pending_.load(std::memory_order_relaxed)) {
            const uint32_t target = flush_target_.load(std::memory_order_relaxed);
            if (static_cast<int32_t>(target - eff_r) > 0) {
                eff_r = target;
            }
        }
        const uint32_t buffered = write_pos_.load(std::memory_order_relaxed) - eff_r;
        const double drc_span = std::max(1024.0, dst_rate * 0.064);
        const double ring_fill = std::clamp(static_cast<double>(buffered) / drc_span, 0.0, 1.0);
        const float ext = ext_fill_ratio_.load(std::memory_order_relaxed);
        const double fill_ratio = (ext >= 0.0f) ? std::min(ring_fill, static_cast<double>(ext)) : ring_fill;

        const double delta_fill = std::abs(fill_ratio - pacer_prev_fill_);
        pacer_prev_fill_ = fill_ratio;
        pacer_jitter_ema_ = pacer_jitter_ema_ * 0.90 + delta_fill * 0.10;
        const double jitter_gain = std::clamp(1.0 + pacer_jitter_ema_ * 6.0, 1.0, 2.0);
        const double err = fill_ratio - 0.5;
        const double target_nudge = std::clamp(err * 0.008 * jitter_gain, -0.004, 0.004);
        pacer_nudge_ = pacer_nudge_ * 0.85 + target_nudge * 0.15;

        if (cfg.dynamic_rate_control) {
            const double max_skew = std::clamp(static_cast<double>(cfg.drc_max_skew), 0.004, 0.05);
            const double drc_skew = std::clamp(err * 2.0 * max_skew + pacer_nudge_, -max_skew, max_skew);
            drc_adj = 1.0 + drc_skew;
        } else {
            drc_adj = 1.0 + std::clamp(pacer_nudge_, -0.004, 0.004);
        }
    }
    const float step = static_cast<float>((src_rate * drc_adj) / dst_rate);
    const float master = std::clamp(cfg.master_volume, 0.0f, 2.0f);

    switch (cfg.highpass_mode) {
        case STORM_AUDIO_HIGHPASS_ACCURATE:
            dispatch_interp<STORM_AUDIO_HIGHPASS_ACCURATE>(*this, src_interleaved, src_frames, step, master, cfg.interp_mode, use_wsola);
            break;
        case STORM_AUDIO_HIGHPASS_REMOVE_DC:
            dispatch_interp<STORM_AUDIO_HIGHPASS_REMOVE_DC>(*this, src_interleaved, src_frames, step, master, cfg.interp_mode, use_wsola);
            break;
        case STORM_AUDIO_HIGHPASS_OFF:
        default:
            dispatch_interp<STORM_AUDIO_HIGHPASS_OFF>(*this, src_interleaved, src_frames, step, master, cfg.interp_mode, use_wsola);
            break;
    }

    if (use_wsola && !resamp_scratch_.empty()) {
        apply_wsola_stretch(resamp_scratch_.data(), static_cast<int>(resamp_scratch_.size() / 2u), ff);
    }
    trim_ring_buffer(static_cast<int>(dst_rate));
}

int AudioDsp::read_frames(int16_t* dst_interleaved, int max_frames) {
    if (!dst_interleaved || max_frames <= 0 || out_ring.empty()) return 0;

    const uint32_t w = write_pos_.load(std::memory_order_acquire);
    uint32_t r = read_pos_.load(std::memory_order_relaxed);
    if (flush_pending_.exchange(false, std::memory_order_acq_rel)) {
        const uint32_t target = flush_target_.load(std::memory_order_relaxed);
        if (static_cast<int32_t>(target - r) > 0) {
            r = target;
            read_pos_.store(r, std::memory_order_release);
        }
        // Keep previous sample for smooth ramp instead of snapping to 0 (avoids overrun pop/click).
        gain_ = std::min(gain_, 0.25f);
    }

    const bool rw = rewind_active_.load(std::memory_order_acquire);
    const bool um = user_muted_.load(std::memory_order_acquire);
    const bool want_mute = rw || um;
    const float target_gain = want_mute ? 0.0f : 1.0f;
    constexpr float kFadeStep = 1.0f / static_cast<float>(kFadeFrames);

    uint32_t avail = w - r;
    if (avail > kMaxBufferedFrames) {
        const int sr = target_sample_rate_.load(std::memory_order_relaxed);
        storm::audio::storm_trim_ring_overrun(
            static_cast<size_t>(avail),
            sr,
            96,
            48,
            [&](size_t drop) {
                r += static_cast<uint32_t>(drop);
                read_pos_.store(r, std::memory_order_release);
            }
        );
        avail = w - r;
    }
    const uint32_t to_read = std::min(static_cast<uint32_t>(max_frames), avail);

    if (to_read > 0) {
        const size_t start_idx = static_cast<size_t>(r & kRingMask);
        const size_t first_chunk = std::min<size_t>(to_read, kRingFrames - start_idx);
        std::memcpy(dst_interleaved,
                    out_ring.data() + start_idx * 2u,
                    first_chunk * 2u * sizeof(int16_t));
        const size_t second_chunk = to_read - first_chunk;
        if (second_chunk > 0) {
            std::memcpy(dst_interleaved + first_chunk * 2u,
                        out_ring.data(),
                        second_chunk * 2u * sizeof(int16_t));
        }
        read_pos_.store(r + to_read, std::memory_order_release);

        if (gain_ < 0.9999f || target_gain < 0.9999f) {
            for (uint32_t i = 0; i < to_read; ++i) {
                if (gain_ < target_gain) {
                    gain_ = std::min(target_gain, gain_ + kFadeStep);
                } else if (gain_ > target_gain) {
                    gain_ = std::max(target_gain, gain_ - kFadeStep);
                }
                dst_interleaved[i * 2u + 0] = static_cast<int16_t>(static_cast<float>(dst_interleaved[i * 2u + 0]) * gain_);
                dst_interleaved[i * 2u + 1] = static_cast<int16_t>(static_cast<float>(dst_interleaved[i * 2u + 1]) * gain_);
            }
        }

        const int pano_level = stereo_panorama_level_.load(std::memory_order_acquire);
        if (pano_level > 0) {
            const int sr = target_sample_rate_.load(std::memory_order_relaxed);
            const float safe_sr = static_cast<float>(sr > 8000 ? sr : 48000);
            stereo_panorama_state_.set_sample_rate(safe_sr);
            storm::audio::storm_apply_stereo_panorama_s16(
                dst_interleaved,
                static_cast<size_t>(to_read),
                pano_level,
                stereo_panorama_state_,
                safe_sr,
                true
            );
        } else {
            stereo_panorama_state_.reset();
        }
        last_out_l_ = dst_interleaved[(to_read - 1) * 2u + 0];
        last_out_r_ = dst_interleaved[(to_read - 1) * 2u + 1];
    } else if (want_mute) {
        gain_ = 0.0f;
    }

    // Smooth 64-sample click-free fade-out on underrun and reset gain_ for smooth fade-in on recovery
    if (to_read < static_cast<uint32_t>(max_frames)) {
        if (last_out_l_ != 0 || last_out_r_ != 0) {
            const int remain = max_frames - static_cast<int>(to_read);
            const int ramp = std::min(remain, kFadeFrames);
            int16_t* tail = dst_interleaved + static_cast<size_t>(to_read) * 2u;
            for (int i = 0; i < ramp; ++i) {
                const float decay = static_cast<float>(ramp - 1 - i) / static_cast<float>(ramp);
                tail[i * 2 + 0] = static_cast<int16_t>(last_out_l_ * decay);
                tail[i * 2 + 1] = static_cast<int16_t>(last_out_r_ * decay);
            }
            if (remain > ramp) {
                std::memset(tail + ramp * 2, 0, static_cast<size_t>(remain - ramp) * 2u * sizeof(int16_t));
            }
            last_out_l_ = 0;
            last_out_r_ = 0;
        }
        gain_ = 0.0f;
    }

    return static_cast<int>(to_read);
}

} // namespace storm
