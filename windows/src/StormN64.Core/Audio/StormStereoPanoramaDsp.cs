// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;

namespace StormN64.Core.Audio;

/// <summary>
/// Dual-Stage Stereo Panorama DSP matching core/include/StormAudioStereoPanorama.hpp:
/// - Level 0: bit-exact passthrough
/// - Stage 1: True-Stereo M/S widener (1.14x..2.68x) with ~140 Hz mono-bass anchor
/// - Stage 2: Mono-compatible pseudo-stereo decorrelator (>220 Hz HP + 12-sample delay + 2-stage all-pass +x/-x)
/// - Output: Soft-knee tanh limiter above 0.85 (-1.4 dBFS)
/// </summary>
public sealed class StormStereoPanoramaDsp
{
    private const int DelayBufferSize = 64;
    private const int DelayBufferMask = DelayBufferSize - 1;
    private const float Ap1Coeff = 0.62f;
    private const float Ap2Coeff = -0.51f;

    private readonly float[] _delayBuf = new float[DelayBufferSize];
    private float _lpSide;
    private float _lpMid;
    private float _ap1X;
    private float _ap1Y;
    private float _ap2X;
    private float _ap2Y;
    private int _delayPos;
    private float _sampleRateHz = 48000f;
    private bool _initialized;

    public void Reset()
    {
        _lpSide = 0f;
        _lpMid = 0f;
        _ap1X = 0f;
        _ap1Y = 0f;
        _ap2X = 0f;
        _ap2Y = 0f;
        Array.Clear(_delayBuf);
        _delayPos = 0;
        _initialized = false;
    }

    public void SetSampleRate(float sampleRateHz)
    {
        float clamped = (sampleRateHz > 8000f && sampleRateHz <= 384000f) ? sampleRateHz : 48000f;
        if (MathF.Abs(clamped - _sampleRateHz) > 1f)
        {
            _sampleRateHz = clamped;
            Reset();
        }
    }

    public static float ComputeWidth(int level0To12)
    {
        if (level0To12 <= 0) return 1.0f;
        return 1.0f + Math.Min(level0To12, 12) * 0.14f;
    }

    public static float ComputePseudoGain(int level0To12)
    {
        if (level0To12 <= 0) return 0.0f;
        return Math.Min(level0To12, 12) * 0.045f;
    }

    private static float SoftSaturateSample(float x)
    {
        float absX = MathF.Abs(x);
        if (absX <= 0.85f) return x;
        float sign = x < 0f ? -1f : 1f;
        float excess = (absX - 0.85f) / 0.15f;
        float compressed = 0.85f + 0.15f * MathF.Tanh(excess);
        return sign * MathF.Min(compressed, 0.9999f);
    }

    private static short FloatToS16(float x)
    {
        float clamped = Math.Clamp(x, -1f, 1f);
        int rounded = (int)MathF.Round(clamped * 32767f);
        if (rounded > 32767) return 32767;
        if (rounded < -32767) return -32767;
        return (short)rounded;
    }

    private static int ComputeDelaySamples(float sampleRateHz)
    {
        int rounded = (int)MathF.Round(12f * (sampleRateHz / 48000f));
        return Math.Clamp(rounded, 4, DelayBufferSize - 4);
    }

    public void ProcessS16(
        ReadOnlySpan<short> srcInterleaved,
        Span<short> dstInterleaved,
        int frameCount,
        int level0To12,
        float sampleRateHz = 48000f,
        bool monoBassAnchor = true)
    {
        if (frameCount <= 0) return;
        int sampleCount = frameCount * 2;
        if (srcInterleaved.Length < sampleCount || dstInterleaved.Length < sampleCount) return;

        if (level0To12 <= 0)
        {
            if (_initialized) Reset();
            srcInterleaved[..sampleCount].CopyTo(dstInterleaved);
            return;
        }

        int clamped = Math.Min(level0To12, 12);
        SetSampleRate(sampleRateHz);
        float sr = _sampleRateHz;

        float width = ComputeWidth(clamped);
        float pseudoGain = ComputePseudoGain(clamped);
        float alphaBass = 1f - MathF.Exp(-6.2831853f * 140f / sr);
        float alphaMidHp = 1f - MathF.Exp(-6.2831853f * 220f / sr);
        float bassSideScale = 1f - 0.30f * (clamped / 12f);
        int delaySamples = ComputeDelaySamples(sr);

        if (!_initialized)
        {
            float l0 = srcInterleaved[0] / 32768f;
            float r0 = srcInterleaved[1] / 32768f;
            _lpSide = 0.5f * (l0 - r0);
            _lpMid = 0.5f * (l0 + r0);
            _initialized = true;
        }

        for (int i = 0; i < frameCount; i++)
        {
            int idx = i * 2;
            float l = srcInterleaved[idx] / 32768f;
            float r = srcInterleaved[idx + 1] / 32768f;

            float mid = 0.5f * (l + r);
            float side = 0.5f * (l - r);

            float widenedSide;
            if (monoBassAnchor)
            {
                _lpSide += alphaBass * (side - _lpSide);
                float highSide = side - _lpSide;
                widenedSide = _lpSide * bassSideScale + highSide * width;
            }
            else
            {
                widenedSide = side * width;
            }

            _lpMid += alphaMidHp * (mid - _lpMid);
            float midHigh = mid - _lpMid;

            int wpos = _delayPos;
            int rpos = (wpos + DelayBufferSize - delaySamples) & DelayBufferMask;
            float delayed = _delayBuf[rpos];
            _delayBuf[wpos] = midHigh;
            _delayPos = (wpos + 1) & DelayBufferMask;

            float ap1Out = -Ap1Coeff * delayed + _ap1X + Ap1Coeff * _ap1Y;
            _ap1X = delayed;
            _ap1Y = ap1Out;

            float ap2Out = -Ap2Coeff * ap1Out + _ap2X + Ap2Coeff * _ap2Y;
            _ap2X = ap1Out;
            _ap2Y = ap2Out;

            float totalSide = widenedSide + ap2Out * pseudoGain;
            dstInterleaved[idx] = FloatToS16(SoftSaturateSample(mid + totalSide));
            dstInterleaved[idx + 1] = FloatToS16(SoftSaturateSample(mid - totalSide));
        }
    }
}
