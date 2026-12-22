// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;

namespace StormN64.Core.Audio;

/// <summary>
/// Aggressive Dual-Tap Haas Stereo Panorama DSP matching core/include/StormAudioStereoPanorama.hpp (E319):
///   - level 0: 100% bit-exact pass-through
///   - level 1..12: concave curve pow(t, 0.68), Stage-1 M/S widener (1.52x..3.80x) with ~125 Hz mono-bass anchor +
///                  Stage-2 dual-tap Haas decorrelator (>150 Hz HP, 86/211 samples @48kHz in 512-sample ring +
///                  2-stage all-pass 0.65/-0.54 + 0.72*ap2 - 0.42*long + equal-opposite side injection) +
///                  soft-knee tanh limiter above 0.85 (-1.4 dBFS).
/// Zero heap allocations per frame.
/// </summary>
public sealed class StormStereoPanoramaDsp
{
    private const int DelayBufferSize = 512;
    private const int DelayBufferMask = DelayBufferSize - 1; // 511
    private const float Ap1Coeff = 0.65f;
    private const float Ap2Coeff = -0.54f;

    private readonly float[] _delayBuf = new float[DelayBufferSize];
    private float _lpSide;
    private float _lpMid;
    private float _ap1X;
    private float _ap1Y;
    private float _ap2X;
    private float _ap2Y;
    private int _delayPos;
    private float _sampleRateHz = 48000.0f;
    private float _lastSampleRateHz = -1.0f;
    private float _cachedAlphaBass;
    private float _cachedAlphaMidHp;
    private int _cachedDelaySamples = 86;
    private int _cachedDelayLongSamples = 211;
    private bool _initialized;


    public void Reset()
    {
        _lpSide = 0.0f;
        _lpMid = 0.0f;
        _ap1X = 0.0f;
        _ap1Y = 0.0f;
        _ap2X = 0.0f;
        _ap2Y = 0.0f;
        Array.Clear(_delayBuf, 0, _delayBuf.Length);
        _delayPos = 0;
        _initialized = false;
    }

    public void SetSampleRate(float sampleRateHz)
    {
        float clamped = (sampleRateHz > 8000.0f && sampleRateHz <= 384000.0f) ? sampleRateHz : 48000.0f;
        if (MathF.Abs(clamped - _sampleRateHz) > 1.0f)
        {
            _sampleRateHz = clamped;
            Reset();
        }
        UpdateCachedSr(clamped);
    }

    private void UpdateCachedSr(float sampleRateHz)
    {
        float safeSr = (sampleRateHz > 8000.0f && sampleRateHz <= 384000.0f) ? sampleRateHz : 48000.0f;
        if (MathF.Abs(safeSr - _lastSampleRateHz) > 0.5f)
        {
            _lastSampleRateHz = safeSr;
            _cachedAlphaBass = 1.0f - MathF.Exp(-6.2831853f * 125.0f / safeSr);
            _cachedAlphaMidHp = 1.0f - MathF.Exp(-6.2831853f * 150.0f / safeSr);
            _cachedDelaySamples = Math.Clamp((int)MathF.Round(86.0f * (safeSr / 48000.0f)), 8, 220);
            _cachedDelayLongSamples = Math.Clamp((int)MathF.Round(211.0f * (safeSr / 48000.0f)), 16, 480);
        }
        _sampleRateHz = safeSr;
    }

    private static float CurveE(int level0To12)
    {
        if (level0To12 <= 0) return 0.0f;
        int clamped = Math.Min(level0To12, 12);
        return MathF.Pow(clamped / 12.0f, 0.68f);
    }

    public static float ComputeWidth(int level0To12)
    {
        if (level0To12 <= 0) return 1.0f;
        return 1.0f + 2.80f * CurveE(level0To12);
    }

    public static float ComputePseudoGain(int level0To12)
    {
        if (level0To12 <= 0) return 0.0f;
        return 0.96f * CurveE(level0To12);
    }

    private static float SoftSaturateSample(float x)
    {
        float absX = MathF.Abs(x);
        if (absX <= 0.85f) return x;
        float sign = x < 0.0f ? -1.0f : 1.0f;
        float excess = (absX - 0.85f) / 0.15f;
        float compressed = 0.85f + 0.15f * MathF.Tanh(excess);
        return sign * MathF.Min(compressed, 0.9999f);
    }

    private static short FloatToS16(float x)
    {
        float clamped = Math.Clamp(x, -1.0f, 1.0f);
        int rounded = (int)MathF.Round(clamped * 32767.0f, MidpointRounding.AwayFromZero);
        if (rounded > 32767) return 32767;
        if (rounded < -32767) return -32767;
        return (short)rounded;
    }

    private void ProcessCore(ReadOnlySpan<short> src, Span<short> dst, int frameCount, int level0To12, float sampleRateHz, bool monoBassAnchor)
    {
        int clamped = Math.Min(level0To12, 12);
        UpdateCachedSr(sampleRateHz);

        float e = CurveE(clamped);
        float width = 1.0f + 2.80f * e;
        float pseudoGain = 0.96f * e;
        float alphaBass = _cachedAlphaBass;
        float alphaMidHp = _cachedAlphaMidHp;
        float bassSideScale = 1.0f - 0.45f * e;
        float midScale = 1.0f - 0.08f * e;
        int delaySamples = _cachedDelaySamples;
        int delayLongSamples = _cachedDelayLongSamples;

        if (!_initialized)
        {
            float l0 = src[0] / 32768.0f;
            float r0 = src[1] / 32768.0f;
            _lpSide = 0.5f * (l0 - r0);
            _lpMid = 0.5f * (l0 + r0);
            _initialized = true;
        }

        for (int i = 0; i < frameCount; i++)
        {
            int idx = i * 2;
            float l = src[idx] / 32768.0f;
            float r = src[idx + 1] / 32768.0f;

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
            int rposShort = (wpos + DelayBufferSize - delaySamples) & DelayBufferMask;
            int rposLong = (wpos + DelayBufferSize - delayLongSamples) & DelayBufferMask;
            float delayedShort = _delayBuf[rposShort];
            float delayedLong = _delayBuf[rposLong];
            _delayBuf[wpos] = midHigh;
            _delayPos = (wpos + 1) & DelayBufferMask;

            float ap1Out = -Ap1Coeff * delayedShort + _ap1X + Ap1Coeff * _ap1Y;
            _ap1X = delayedShort;
            _ap1Y = ap1Out;

            float ap2Out = -Ap2Coeff * ap1Out + _ap2X + Ap2Coeff * _ap2Y;
            _ap2X = ap1Out;
            _ap2Y = ap2Out;

            float decorr = 0.72f * ap2Out - 0.42f * delayedLong;
            float midOut = mid * midScale;
            float totalSide = widenedSide + decorr * pseudoGain;

            dst[idx] = FloatToS16(SoftSaturateSample(midOut + totalSide));
            dst[idx + 1] = FloatToS16(SoftSaturateSample(midOut - totalSide));
        }
    }

    public void ProcessS16(ReadOnlySpan<short> srcInterleaved, Span<short> dstInterleaved, int frameCount, int level0To12, float sampleRateHz = 48000.0f, bool monoBassAnchor = true)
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
        ProcessCore(srcInterleaved, dstInterleaved, frameCount, level0To12, sampleRateHz, monoBassAnchor);
    }
}
