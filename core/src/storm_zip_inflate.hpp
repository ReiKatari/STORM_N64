#ifndef STORM_ZIP_INFLATE_HPP
#define STORM_ZIP_INFLATE_HPP

#include <array>
#include <cstdint>
#include <cstring>
#include <vector>

namespace storm::zip {

struct BitReader {
    const uint8_t* data = nullptr;
    size_t size = 0;
    size_t bytePos = 0;
    uint32_t bitBuf = 0;
    uint32_t bitCount = 0;

    bool ensure(uint32_t n) {
        while (bitCount < n) {
            if (bytePos >= size) return false;
            bitBuf |= static_cast<uint32_t>(data[bytePos++]) << bitCount;
            bitCount += 8u;
        }
        return true;
    }

    bool readBits(uint32_t n, uint32_t& out) {
        if (n == 0) { out = 0; return true; }
        if (!ensure(n)) return false;
        out = bitBuf & ((1u << n) - 1u);
        bitBuf >>= n;
        bitCount -= n;
        return true;
    }

    void alignByte() {
        uint32_t skip = bitCount & 7u;
        bitBuf >>= skip;
        bitCount -= skip;
    }

    bool readAlignedBytes(uint8_t* dst, size_t n) {
        alignByte();
        for (size_t i = 0; i < n; ++i) {
            uint32_t b = 0;
            if (!readBits(8u, b)) return false;
            dst[i] = static_cast<uint8_t>(b);
        }
        return true;
    }
};

struct HuffTable {
    static constexpr int kMaxBits = 15;
    std::array<int, kMaxBits + 1> count{};
    std::vector<int> symbols;

    bool build(const int* lengths, int numSyms) {
        count.fill(0);
        for (int i = 0; i < numSyms; ++i) {
            if (lengths[i] < 0 || lengths[i] > kMaxBits) return false;
            if (lengths[i] > 0) count[lengths[i]]++;
        }
        int left = 1;
        for (int len = 1; len <= kMaxBits; ++len) {
            left = (left << 1) - count[len];
            if (left < 0) return false;
        }
        std::array<int, kMaxBits + 1> offs{};
        for (int len = 1; len < kMaxBits; ++len) offs[len + 1] = offs[len] + count[len];
        symbols.assign(numSyms, 0);
        for (int sym = 0; sym < numSyms; ++sym) {
            if (lengths[sym] != 0) symbols[offs[lengths[sym]]++] = sym;
        }
        return true;
    }

    bool decode(BitReader& br, int& outSym) const {
        int code = 0, first = 0, index = 0;
        for (int len = 1; len <= kMaxBits; ++len) {
            uint32_t bit = 0;
            if (!br.readBits(1u, bit)) return false;
            code |= static_cast<int>(bit);
            int cnt = count[len];
            if (code - cnt < first) {
                outSym = symbols[index + (code - first)];
                return true;
            }
            index += cnt;
            first = (first + cnt) << 1;
            code <<= 1;
        }
        return false;
    }
};

inline bool decodeBlock(BitReader& br, const HuffTable& litLen, const HuffTable& distTbl, std::vector<uint8_t>& out) {
    static constexpr int kLenBase[29] = {3,4,5,6,7,8,9,10,11,13,15,17,19,23,27,31,35,43,51,59,67,83,99,115,131,163,195,227,258};
    static constexpr uint32_t kLenEx[29] = {0,0,0,0,0,0,0,0,1,1,1,1,2,2,2,2,3,3,3,3,4,4,4,4,5,5,5,5,0};
    static constexpr int kDistBase[30] = {1,2,3,4,5,7,9,13,17,25,33,49,65,97,129,193,257,385,513,769,1025,1537,2049,3073,4097,6145,8193,12289,16385,24577};
    static constexpr uint32_t kDistEx[30] = {0,0,0,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,13};

    for (;;) {
        int sym = 0;
        if (!litLen.decode(br, sym)) return false;
        if (sym < 256) {
            out.push_back(static_cast<uint8_t>(sym));
        } else if (sym == 256) {
            return true;
        } else {
            int li = sym - 257;
            if (li < 0 || li >= 29) return false;
            uint32_t ex = 0;
            if (!br.readBits(kLenEx[li], ex)) return false;
            size_t mlen = static_cast<size_t>(kLenBase[li] + ex);
            int ds = 0;
            if (!distTbl.decode(br, ds) || ds < 0 || ds >= 30) return false;
            uint32_t dex = 0;
            if (!br.readBits(kDistEx[ds], dex)) return false;
            size_t dist = static_cast<size_t>(kDistBase[ds] + dex);
            if (dist == 0 || dist > out.size()) return false;
            for (size_t i = 0; i < mlen; ++i) out.push_back(out[out.size() - dist]);
        }
    }
}

inline bool inflate_raw(const uint8_t* src, size_t src_len, size_t expected_len, std::vector<uint8_t>& out) {
    out.clear();
    if (expected_len > 0) out.reserve(expected_len);
    BitReader br{src, src_len, 0, 0, 0};
    uint32_t bfinal = 0;
    do {
        uint32_t btype = 0;
        if (!br.readBits(1u, bfinal) || !br.readBits(2u, btype)) return false;
        if (btype == 0) {
            uint8_t hdr[4] = {};
            if (!br.readAlignedBytes(hdr, 4)) return false;
            uint16_t len = static_cast<uint16_t>(hdr[0]) | (static_cast<uint16_t>(hdr[1]) << 8);
            uint16_t nlen = static_cast<uint16_t>(hdr[2]) | (static_cast<uint16_t>(hdr[3]) << 8);
            if (static_cast<uint16_t>(len ^ 0xFFFFu) != nlen) return false;
            size_t prev = out.size();
            out.resize(prev + len);
            if (len > 0 && !br.readAlignedBytes(out.data() + prev, len)) return false;
        } else if (btype == 1) {
            HuffTable ll, dt;
            std::array<int, 288> l{};
            for (int i = 0; i <= 143; ++i) l[i] = 8;
            for (int i = 144; i <= 255; ++i) l[i] = 9;
            for (int i = 256; i <= 279; ++i) l[i] = 7;
            for (int i = 280; i <= 287; ++i) l[i] = 8;
            ll.build(l.data(), 288);
            std::array<int, 32> d{}; d.fill(5);
            dt.build(d.data(), 32);
            if (!decodeBlock(br, ll, dt, out)) return false;
        } else if (btype == 2) {
            static constexpr int kOrd[19] = {16,17,18,0,8,7,9,6,10,5,11,4,12,3,13,2,14,1,15};
            uint32_t hl = 0, hd = 0, hc = 0;
            if (!br.readBits(5u, hl) || !br.readBits(5u, hd) || !br.readBits(4u, hc)) return false;
            int nLit = static_cast<int>(hl) + 257, nDist = static_cast<int>(hd) + 1, nCL = static_cast<int>(hc) + 4;
            if (nLit > 286 || nDist > 30) return false;
            std::array<int, 19> cl{};
            for (int i = 0; i < nCL; ++i) {
                uint32_t v = 0;
                if (!br.readBits(3u, v)) return false;
                cl[kOrd[i]] = static_cast<int>(v);
            }
            HuffTable clt;
            if (!clt.build(cl.data(), 19)) return false;
            std::vector<int> all(static_cast<size_t>(nLit + nDist), 0);
            int idx = 0;
            while (idx < nLit + nDist) {
                int sym = 0;
                if (!clt.decode(br, sym)) return false;
                if (sym < 16) all[idx++] = sym;
                else {
                    int rep = 0, val = 0; uint32_t ex = 0;
                    if (sym == 16) { if (idx == 0 || !br.readBits(2u, ex)) return false; val = all[idx - 1]; rep = 3 + static_cast<int>(ex); }
                    else if (sym == 17) { if (!br.readBits(3u, ex)) return false; rep = 3 + static_cast<int>(ex); }
                    else if (sym == 18) { if (!br.readBits(7u, ex)) return false; rep = 11 + static_cast<int>(ex); }
                    else return false;
                    if (idx + rep > nLit + nDist) return false;
                    for (int r = 0; r < rep; ++r) all[idx++] = val;
                }
            }
            HuffTable ll, dt;
            if (!ll.build(all.data(), nLit) || !dt.build(all.data() + nLit, nDist)) return false;
            if (!decodeBlock(br, ll, dt, out)) return false;
        } else {
            return false;
        }
    } while (bfinal == 0);
    return !out.empty();
}

} // namespace storm::zip

#endif // STORM_ZIP_INFLATE_HPP
