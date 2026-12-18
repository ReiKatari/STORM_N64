#ifdef ANDROID

#include <oboe/Oboe.h>
#include "storm_n64_core.h"
#include <algorithm>
#include <atomic>
#include <mutex>
#include <vector>

namespace storm {

class OboeAudioEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(StormN64Context* ctx, int sample_rate = 0, int latency_ms = 24) {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
        ctx_.store(ctx, std::memory_order_release);
        sample_rate_ = (sample_rate >= 8000 && sample_rate <= 192000) ? sample_rate : 0;
        latency_ms_ = std::clamp(latency_ms, 8, 250);
        return open_and_start_locked();
    }

    void stop() {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
    }

    void set_paused(bool paused) {
        paused_.store(paused, std::memory_order_release);
    }

    void set_latency_ms(int latency_ms) {
        std::lock_guard<std::mutex> lock(mu_);
        latency_ms_ = std::clamp(latency_ms, 8, 250);
        if (stream_) {
            const int32_t actual_sr = std::max(8000, stream_->getSampleRate());
            const int32_t burst = std::max<int32_t>(128, stream_->getFramesPerBurst());
            const int32_t target = std::clamp<int32_t>(
                (actual_sr * latency_ms_) / 1000,
                burst * 2,
                stream_->getBufferCapacityInFrames());
            stream_->setBufferSizeInFrames(target);
        }
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t numFrames) override {
        auto* dst = static_cast<int16_t*>(audioData);
        StormN64Context* ctx = ctx_.load(std::memory_order_acquire);
        if (!running_.load(std::memory_order_acquire) || paused_.load(std::memory_order_acquire) || !ctx) {
            emit_fade_tail_and_zero(dst, 0, numFrames);
            return oboe::DataCallbackResult::Continue;
        }
        (void)stream;
        int got = storm_n64_read_audio(ctx, dst, numFrames);
        if (got > 0) {
            last_out_l_ = dst[(got - 1) * 2];
            last_out_r_ = dst[(got - 1) * 2 + 1];
        }
        if (got == 0) {
            emit_fade_tail_and_zero(dst, 0, numFrames);
        } else if (got < numFrames) {
            // AudioDsp::read_frames already wrote a click-free decay tail and zeroed remainder.
            last_out_l_ = 0;
            last_out_r_ = 0;
        }
        // Closed-loop SPSC ring occupancy in AudioDsp drives DRC directly; never overwrite with Oboe bias.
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
    bool open_and_start_locked() {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
               ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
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
            builder.setPerformanceMode(oboe::PerformanceMode::None);
            res = builder.openStream(stream_);
            if (res != oboe::Result::OK || !stream_) return false;
        }

        const int32_t actual_sr = std::max(8000, stream_->getSampleRate());
        StormN64Context* ctx = ctx_.load(std::memory_order_acquire);
        if (ctx) {
            storm_n64_set_audio_sample_rate(ctx, actual_sr);
            storm_n64_set_audio_latency_ms(ctx, latency_ms_);
        }

        const int32_t burst = std::max<int32_t>(128, stream_->getFramesPerBurst());
        const int32_t desired_buf = std::clamp<int32_t>(
            (actual_sr * latency_ms_) / 1000,
            burst * 2,
            std::max(burst * 2, stream_->getBufferCapacityInFrames()));
        stream_->setBufferSizeInFrames(desired_buf);

        res = stream_->requestStart();
        if (res != oboe::Result::OK) {
            stream_->close();
            stream_.reset();
            return false;
        }
        paused_.store(false, std::memory_order_release);
        running_.store(true, std::memory_order_release);
        return true;
    }

    void stop_locked() {
        running_.store(false, std::memory_order_release);
        ctx_.store(nullptr, std::memory_order_release);
        if (stream_) {
            stream_->stop();
            stream_->close();
            stream_.reset();
        }
    }

    std::mutex mu_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<StormN64Context*> ctx_{nullptr};
    int sample_rate_ = 0;
    int latency_ms_ = 24;
    std::atomic<bool> running_{false};
    std::atomic<bool> paused_{false};
    int16_t last_out_l_ = 0;
    int16_t last_out_r_ = 0;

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

bool android_audio_start(StormN64Context* ctx, int sample_rate, int latency_ms) {
    return g_oboe.start(ctx, sample_rate, latency_ms);
}
void android_audio_stop() { g_oboe.stop(); }
void android_audio_pause(bool paused) { g_oboe.set_paused(paused); }
void android_audio_set_latency_ms(int latency_ms) { g_oboe.set_latency_ms(latency_ms); }

} // namespace storm

#endif // ANDROID
