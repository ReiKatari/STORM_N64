#ifdef ANDROID

#include <oboe/Oboe.h>
#include <oboe/OboeExtensions.h>
#include "storm_n64_core.h"
#include "StormAudioStereoPanorama.hpp"
#include <sys/system_properties.h>
#include <algorithm>
#include <atomic>
#include <cctype>
#include <cstring>
#include <memory>
#include <mutex>
#include <vector>

namespace storm {

namespace {

inline bool prop_contains_ci(const char* prop_name, const char* needle) {
    char buf[PROP_VALUE_MAX] = {0};
    const int len = __system_property_get(prop_name, buf);
    if (len <= 0) return false;
    for (int i = 0; i < len; ++i) {
        buf[i] = static_cast<char>(std::tolower(static_cast<unsigned char>(buf[i])));
    }
    return std::strstr(buf, needle) != nullptr;
}

inline void detect_device_audio_quirks(bool& out_is_mtk, bool& out_is_mali) {
    out_is_mtk = prop_contains_ci("ro.board.platform", "mt") ||
                 prop_contains_ci("ro.hardware", "mt") ||
                 prop_contains_ci("ro.soc.manufacturer", "mediatek");
    out_is_mali = out_is_mtk ||
                  prop_contains_ci("ro.hardware.egl", "mali") ||
                  prop_contains_ci("ro.board.platform", "exynos");
}

} // namespace

class OboeAudioEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(StormN64Context* ctx, int sample_rate = 0, int latency_ms = 0) {
        std::shared_ptr<oboe::AudioStream> stale;
        {
            std::lock_guard<std::mutex> lock(mu_);
            detach_stream_locked(stale);
        }
        close_detached_stream(stale);

        std::lock_guard<std::mutex> lock(mu_);
        ctx_.store(ctx, std::memory_order_release);
        if (sample_rate > 0) {
            sample_rate_ = std::clamp(sample_rate, 8000, 192000);
        }
        if (latency_ms > 0) {
            latency_ms_ = std::clamp(latency_ms, 6, 250);
        }
        return open_and_start_locked();
    }

    void configure(int sample_rate, int latency_ms) {
        std::lock_guard<std::mutex> lock(mu_);
        const int clamped_sr = (sample_rate > 0) ? std::clamp(sample_rate, 8000, 192000) : 0;
        const int clamped_lat = (latency_ms > 0) ? std::clamp(latency_ms, 6, 250) : 0;
        const bool sr_changed = (clamped_sr != sample_rate_);
        const bool lat_changed = (clamped_lat != latency_ms_);
        sample_rate_ = clamped_sr;
        latency_ms_ = clamped_lat;

        if (stream_ && lat_changed && !sr_changed) {
            apply_latency_locked(stream_.get());
        } else if (stream_ && sr_changed) {
            StormN64Context* ctx = ctx_.load(std::memory_order_acquire);
            if (running_.load(std::memory_order_acquire) && ctx) {
                std::shared_ptr<oboe::AudioStream> old = stream_;
                stream_.reset();
                close_detached_stream(old);
                open_and_start_locked();
            }
        }
    }

    void set_latency_ms(int latency_ms) {
        std::lock_guard<std::mutex> lock(mu_);
        latency_ms_ = (latency_ms > 0) ? std::clamp(latency_ms, 6, 250) : 0;
        if (stream_) {
            apply_latency_locked(stream_.get());
        }
    }

    void stop() {
        std::shared_ptr<oboe::AudioStream> stale;
        {
            std::lock_guard<std::mutex> lock(mu_);
            detach_stream_locked(stale);
        }
        close_detached_stream(stale);
    }

    void set_paused(bool paused) {
        paused_.store(paused, std::memory_order_release);
    }

    void apply_pending_buffer_size_non_rt() {
        const int32_t req = pending_buffer_frames_.exchange(0, std::memory_order_acq_rel);
        if (req <= 0) return;
        std::unique_lock<std::mutex> lock(mu_, std::try_to_lock);
        if (lock.owns_lock() && stream_) {
            stream_->setBufferSizeInFrames(req);
        }
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t numFrames) override {
        auto* dst = static_cast<int16_t*>(audioData);
        StormN64Context* ctx = ctx_.load(std::memory_order_acquire);
        if (!running_.load(std::memory_order_acquire) || paused_.load(std::memory_order_acquire) || !ctx) {
            emit_fade_tail_and_zero(dst, 0, numFrames);
            was_underrun_ = true;
            return oboe::DataCallbackResult::Continue;
        }
        int got = storm_n64_read_audio(ctx, dst, numFrames);
        if (got > 0) was_underrun_ = false;
        if (got > 0) {
            last_out_l_ = dst[(got - 1) * 2];
            last_out_r_ = dst[(got - 1) * 2 + 1];
        }
        if (got == 0) {
            emit_fade_tail_and_zero(dst, 0, numFrames);
            was_underrun_ = true;
        } else if (got < numFrames) {
            last_out_l_ = 0;
            last_out_r_ = 0;
            was_underrun_ = true;
        }

        if (stream) {
            auto xrun_res = stream->getXRunCount();
            const int xruns = xrun_res ? xrun_res.value() : 0;
            const int eff_ms = (latency_ms_ > 0) ? std::clamp(latency_ms_, 6, 250) : 24;
            const int sr = std::max(8000, stream->getSampleRate());
            const int burst = std::max<int>(64, stream->getFramesPerBurst());
            const int target = underrun_guard_.update_and_compute_frames(
                eff_ms, sr, burst, is_low_end_or_mali_, xruns);
            if (xruns > last_xrun_count_ && target > last_buffer_frames_) {
                last_xrun_count_ = xruns;
                const int32_t cap = std::max<int32_t>(burst * 2, stream->getBufferCapacityInFrames());
                const int32_t clamped = std::clamp<int32_t>(target, burst * 2, cap);
                // Defer Binder/AAudio setBufferSizeInFrames off the RT audio callback thread.
                pending_buffer_frames_.store(clamped, std::memory_order_release);
                last_buffer_frames_ = clamped;
            }
        }

        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override {
        (void)stream;
        (void)error;
        std::lock_guard<std::mutex> lock(mu_);
        if (!running_.load(std::memory_order_acquire) || !ctx_.load(std::memory_order_acquire)) {
            return;
        }
        stream_.reset();
        open_and_start_locked();
    }

private:
    void apply_latency_locked(oboe::AudioStream* s) {
        if (!s) return;
        const int eff_ms = (latency_ms_ > 0) ? std::clamp(latency_ms_, 6, 250) : 24;
        const int actual_sr = std::max(8000, s->getSampleRate());
        const int32_t burst = std::max<int32_t>(64, s->getFramesPerBurst());
        const int32_t cap = std::max<int32_t>(burst * 2, s->getBufferCapacityInFrames());
        const int safe_frames = storm::audio::storm_compute_safe_oboe_buffer_frames(
            eff_ms, actual_sr, burst, is_low_end_or_mali_, 0);
        const int32_t desired = std::clamp<int32_t>(safe_frames, burst * 2, cap);
        s->setBufferSizeInFrames(desired);
        last_buffer_frames_ = desired;
    }

    bool try_open_and_start(oboe::AudioApi api, oboe::PerformanceMode perf) {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
               ->setAudioApi(api)
               ->setPerformanceMode(perf)
               ->setSharingMode(oboe::SharingMode::Shared)
               ->setFormat(oboe::AudioFormat::I16)
               ->setChannelCount(oboe::ChannelCount::Stereo)
               ->setDataCallback(this)
               ->setErrorCallback(this);
        if (sample_rate_ > 0) {
            builder.setSampleRate(sample_rate_);
        }
        oboe::Result res = builder.openStream(stream_);
        if (res != oboe::Result::OK || !stream_) {
            stream_.reset();
            return false;
        }
        apply_latency_locked(stream_.get());
        if (StormN64Context* ctx = ctx_.load(std::memory_order_acquire)) {
            const int32_t actual_sr = std::max(8000, stream_->getSampleRate());
            storm_n64_set_audio_sample_rate(ctx, actual_sr);
            storm_n64_set_audio_latency_ms(ctx, latency_ms_ > 0 ? latency_ms_ : 24);
        }

        res = stream_->requestStart();
        if (res != oboe::Result::OK) {
            stream_->close();
            stream_.reset();
            return false;
        }
        return true;
    }

    bool open_and_start_locked() {
        bool is_mtk = false;
        bool is_mali = false;
        detect_device_audio_quirks(is_mtk, is_mali);
        is_low_end_or_mali_ = is_mali;
        if (is_mtk && oboe::OboeExtensions::isMMapSupported()) {
            oboe::OboeExtensions::setMMapEnabled(false);
        }
        underrun_guard_ = storm::audio::StormOboeUnderrunGuard{};
        last_xrun_count_ = 0;

        bool started = try_open_and_start(oboe::AudioApi::Unspecified, oboe::PerformanceMode::LowLatency);
        if (!started) {
            started = try_open_and_start(oboe::AudioApi::Unspecified, oboe::PerformanceMode::None);
        }
        if (!started) {
            started = try_open_and_start(oboe::AudioApi::OpenSLES, oboe::PerformanceMode::LowLatency);
        }
        if (!started) {
            started = try_open_and_start(oboe::AudioApi::OpenSLES, oboe::PerformanceMode::None);
        }
        if (!started) {
            return false;
        }

        was_underrun_ = true;
        paused_.store(false, std::memory_order_release);
        running_.store(true, std::memory_order_release);
        return true;
    }

    void detach_stream_locked(std::shared_ptr<oboe::AudioStream>& out_stream) {
        running_.store(false, std::memory_order_release);
        ctx_.store(nullptr, std::memory_order_release);
        out_stream.swap(stream_);
    }

    static void close_detached_stream(std::shared_ptr<oboe::AudioStream>& s) {
        if (s) {
            s->stop();
            s->close();
            s.reset();
        }
    }

    std::mutex mu_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<StormN64Context*> ctx_{nullptr};
    int sample_rate_ = 0;
    int latency_ms_ = 0;
    bool is_low_end_or_mali_ = false;
    storm::audio::StormOboeUnderrunGuard underrun_guard_{};
    int last_xrun_count_ = 0;
    int last_buffer_frames_ = 0;
    std::atomic<int32_t> pending_buffer_frames_{0};
    std::atomic<bool> running_{false};
    std::atomic<bool> paused_{false};
    int16_t last_out_l_ = 0;
    int16_t last_out_r_ = 0;
    bool was_underrun_ = true;

    void emit_fade_tail_and_zero(int16_t* dst, int32_t offset_frames, int32_t total_frames) {
        const int32_t remain = total_frames - offset_frames;
        if (remain <= 0) return;
        int16_t* out = dst + offset_frames * 2;
        if (last_out_l_ != 0 || last_out_r_ != 0) {
            const int32_t ramp = std::min<int32_t>(remain, 64);
            for (int32_t i = 0; i < ramp; ++i) {
                const float g = static_cast<float>(ramp - 1 - i) / static_cast<float>(ramp);
                out[i * 2 + 0] = static_cast<int16_t>(last_out_l_ * g);
                out[i * 2 + 1] = static_cast<int16_t>(last_out_r_ * g);
            }
            if (remain > ramp) {
                std::fill(out + ramp * 2, out + remain * 2, int16_t(0));
            }
            last_out_l_ = 0;
            last_out_r_ = 0;
        } else {
            std::fill_n(out, remain * 2, int16_t(0));
        }
    }
};

static OboeAudioEngine g_oboe;

bool android_audio_start(StormN64Context* ctx, int sample_rate, int latency_ms) { return g_oboe.start(ctx, sample_rate, latency_ms); }
void android_audio_stop() { g_oboe.stop(); }
void android_audio_pause(bool paused) { g_oboe.set_paused(paused); }
void android_audio_set_latency_ms(int latency_ms) { g_oboe.set_latency_ms(latency_ms); }
void android_audio_poll_xrun() { g_oboe.apply_pending_buffer_size_non_rt(); }

} // namespace storm

#endif // ANDROID
