#include "storm_n64_ctx.hpp"
#include "storm_zip_inflate.hpp"

#include <algorithm>
#include <array>
#include <cctype>
#include <cstdio>
#include <cstdlib>
#include <cstring>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#include <direct.h>
#include <io.h>
#else
#include <dirent.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <unistd.h>
#endif

namespace storm {

FILE* storm_fopen_utf8(const char* path, const char* mode) {
    if (!path || !path[0] || !mode) return nullptr;
#ifdef _WIN32
    int wlen = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    int mlen = MultiByteToWideChar(CP_UTF8, 0, mode, -1, nullptr, 0);
    if (wlen > 0 && mlen > 0) {
        std::wstring wpath(static_cast<size_t>(wlen), L'\0');
        std::wstring wmode(static_cast<size_t>(mlen), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wpath[0], wlen);
        MultiByteToWideChar(CP_UTF8, 0, mode, -1, &wmode[0], mlen);
        FILE* f = _wfopen(wpath.c_str(), wmode.c_str());
        if (f) return f;
    }
#endif
    return std::fopen(path, mode);
}

bool read_file_bytes(const char* path, std::vector<uint8_t>& out) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    if (sz <= 0) {
        std::fclose(f);
        return false;
    }
    std::fseek(f, 0, SEEK_SET);
    out.resize(static_cast<size_t>(sz));
    size_t got = std::fread(out.data(), 1, out.size(), f);
    std::fclose(f);
    out.resize(got);
    return got > 0;
}

bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || (!data && size > 0)) return false;
    std::string tmp_path = std::string(path) + ".tmp";
    FILE* f = storm_fopen_utf8(tmp_path.c_str(), "wb");
    if (!f) return false;
    size_t wrote = (size > 0) ? std::fwrite(data, 1, size, f) : 0;
    bool ok = (wrote == size) && (std::fflush(f) == 0);
#ifdef _WIN32
    if (ok) {
        int fd = _fileno(f);
        if (fd >= 0) _commit(fd);
    }
    std::fclose(f);
    if (!ok) {
        std::remove(tmp_path.c_str());
        return false;
    }
    int wtmp = MultiByteToWideChar(CP_UTF8, 0, tmp_path.c_str(), -1, nullptr, 0);
    int wdst = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    if (wtmp > 0 && wdst > 0) {
        std::wstring wt(static_cast<size_t>(wtmp), L'\0');
        std::wstring wd(static_cast<size_t>(wdst), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, tmp_path.c_str(), -1, &wt[0], wtmp);
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wd[0], wdst);
        if (MoveFileExW(wt.c_str(), wd.c_str(), MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH)) {
            return true;
        }
    }
    std::remove(path);
    if (std::rename(tmp_path.c_str(), path) == 0) return true;
    std::remove(tmp_path.c_str());
    return false;
#else
    if (ok) {
        int fd = fileno(f);
        if (fd >= 0) ::fsync(fd);
    }
    std::fclose(f);
    if (!ok) {
        std::remove(tmp_path.c_str());
        return false;
    }
    if (std::rename(tmp_path.c_str(), path) == 0) return true;
    std::remove(tmp_path.c_str());
    return false;
#endif
}

std::string to_lower_str(const char* s) {
    if (!s) return {};
    std::string out(s);
    for (char& c : out) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return out;
}

std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    return to_lower_str(s.substr(dot).c_str());
}

std::string dirname_of(const char* path) {
    if (!path || !path[0]) return ".";
    std::string s(path);
    auto pos = s.find_last_of("/\\");
    if (pos == std::string::npos) return ".";
    if (pos == 0) return s.substr(0, 1);
    return s.substr(0, pos);
}

std::string basename_no_ext(const char* path) {
    if (!path || !path[0]) return "N64";
    std::string s(path);
    auto slash = s.find_last_of("/\\");
    if (slash != std::string::npos) s = s.substr(slash + 1);
    auto dot = s.rfind('.');
    if (dot != std::string::npos) s = s.substr(0, dot);
    return s.empty() ? std::string("N64") : s;
}

void ensure_dir_recursive(const std::string& dir_path) {
    if (dir_path.empty() || dir_path == ".") return;
    std::string cur;
    cur.reserve(dir_path.size());
    for (size_t i = 0; i < dir_path.size(); ++i) {
        char c = dir_path[i];
        cur.push_back(c);
        if (c == '/' || c == '\\' || i + 1 == dir_path.size()) {
#ifdef _WIN32
            if (cur.size() == 2 && cur[1] == ':') continue;
            if (cur.size() == 3 && cur[1] == ':' && (cur[2] == '\\' || cur[2] == '/')) continue;
            int wlen = MultiByteToWideChar(CP_UTF8, 0, cur.c_str(), -1, nullptr, 0);
            if (wlen > 0) {
                std::wstring wcur(static_cast<size_t>(wlen), L'\0');
                MultiByteToWideChar(CP_UTF8, 0, cur.c_str(), -1, &wcur[0], wlen);
                _wmkdir(wcur.c_str());
            }
#else
            mkdir(cur.c_str(), 0755);
#endif
        }
    }
}

bool file_exists_nonempty(const char* path) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    std::fclose(f);
    return sz > 0;
}

namespace {

inline uint16_t rd16_le(const uint8_t* d) {
    return static_cast<uint16_t>(d[0]) | (static_cast<uint16_t>(d[1]) << 8);
}

inline uint32_t rd32_le(const uint8_t* d) {
    return static_cast<uint32_t>(d[0]) | (static_cast<uint32_t>(d[1]) << 8) |
           (static_cast<uint32_t>(d[2]) << 16) | (static_cast<uint32_t>(d[3]) << 24);
}

inline uint32_t rd32_be(const uint8_t* d) {
    return (static_cast<uint32_t>(d[0]) << 24) | (static_cast<uint32_t>(d[1]) << 16) |
           (static_cast<uint32_t>(d[2]) << 8) | static_cast<uint32_t>(d[3]);
}

bool is_aleck_aux_name(const std::string& lower_name) {
    return lower_name.find("pifdata") != std::string::npos ||
           lower_name.find("normpnt") != std::string::npos ||
           lower_name.find("normslp") != std::string::npos;
}

bool is_n64_rom_ext(const std::string& ext) {
    return ext == ".z64" || ext == ".v64" || ext == ".n64" ||
           ext == ".ndd" || ext == ".d64" || ext == ".wad" ||
           ext == ".cmd" || ext == ".app" || ext == ".u1" ||
           ext == ".u2"  || ext == ".u3"  || ext == ".u4" ||
           ext == ".bin" || ext == ".rom";
}

int rom_entry_priority(const std::string& lower_name, const std::string& ext, uint32_t uncomp_sz) {
    if (ext == ".z64" || ext == ".v64" || ext == ".n64") return 100;
    if (ext == ".ndd" || ext == ".d64") return 95;
    if (ext == ".wad" || ext == ".cmd" || ext == ".app") return 90;
    if (is_aleck_aux_name(lower_name) ||
        lower_name.find("64dd_ipl") != std::string::npos ||
        lower_name == "ipl.n64" ||
        (lower_name.size() >= 8 && lower_name.compare(lower_name.size() - 8, 8, "/ipl.n64") == 0)) {
        return 0;
    }
    if (ext == ".u3" || ext == ".u1" || ext == ".u2" || ext == ".u4") return 80;
    if ((ext == ".rom" || ext == ".bin") && uncomp_sz >= 65536u) return 60;
    if (ext == ".rom" || ext == ".bin") return 10;
    return 0;
}

struct ZipEntrySlice {
    std::string name;
    std::string lower_name;
    std::string ext;
    int prio = 0;
    uint16_t method = 0;
    uint32_t comp_sz = 0;
    uint32_t uncomp_sz = 0;
    const uint8_t* data = nullptr;
};

bool parse_zip_entries(const std::vector<uint8_t>& zip_bytes, std::vector<ZipEntrySlice>& entries) {
    const uint8_t* p = zip_bytes.data();
    const size_t n = zip_bytes.size();
    if (n < 30) return false;

    // Prefer Central Directory via EOCD so data-descriptor ZIPs (local comp_sz=0) also work cleanly.
    size_t scan_min = (n > 65560u) ? (n - 65560u) : 0u;
    size_t eocd = std::string::npos;
    for (size_t pos = n - 22; ; --pos) {
        if (p[pos] == 0x50 && p[pos + 1] == 0x4B && p[pos + 2] == 0x05 && p[pos + 3] == 0x06) {
            eocd = pos;
            break;
        }
        if (pos == scan_min) break;
    }

    if (eocd != std::string::npos) {
        uint16_t count = rd16_le(p + eocd + 10);
        uint32_t cd_sz = rd32_le(p + eocd + 12);
        uint32_t cd_off = rd32_le(p + eocd + 16);
        if (static_cast<uint64_t>(cd_off) + cd_sz <= n) {
            size_t off = cd_off;
            for (uint16_t idx = 0; idx < count && off + 46 <= n; ++idx) {
                if (p[off] != 0x50 || p[off + 1] != 0x4B || p[off + 2] != 0x01 || p[off + 3] != 0x02) break;
                uint16_t method = rd16_le(p + off + 10);
                uint32_t comp_sz = rd32_le(p + off + 20);
                uint32_t uncomp_sz = rd32_le(p + off + 24);
                uint16_t name_len = rd16_le(p + off + 28);
                uint16_t extra_len = rd16_le(p + off + 30);
                uint16_t cmt_len = rd16_le(p + off + 32);
                uint32_t lfh_off = rd32_le(p + off + 42);
                if (off + 46 + name_len + extra_len + cmt_len > n) break;
                std::string ename(reinterpret_cast<const char*>(p + off + 46), name_len);
                off += 46 + name_len + extra_len + cmt_len;
                if (lfh_off + 30 > n || p[lfh_off] != 0x50 || p[lfh_off + 1] != 0x4B ||
                    p[lfh_off + 2] != 0x03 || p[lfh_off + 3] != 0x04) {
                    continue;
                }
                uint16_t l_name = rd16_le(p + lfh_off + 26);
                uint16_t l_extra = rd16_le(p + lfh_off + 28);
                size_t data_off = static_cast<size_t>(lfh_off) + 30u + l_name + l_extra;
                if (data_off + comp_sz > n) continue;
                ZipEntrySlice e;
                e.name = ename;
                e.lower_name = to_lower_str(ename.c_str());
                e.ext = to_lower_ext(ename.c_str());
                e.method = method;
                e.comp_sz = comp_sz;
                e.uncomp_sz = uncomp_sz;
                e.data = p + data_off;
                e.prio = rom_entry_priority(e.lower_name, e.ext, e.uncomp_sz);
                entries.push_back(std::move(e));
            }
            if (!entries.empty()) return true;
        }
    }

    size_t off = 0;
    while (off + 30 <= n) {
        if (p[off] != 0x50 || p[off + 1] != 0x4B || p[off + 2] != 0x03 || p[off + 3] != 0x04) break;
        uint16_t method = rd16_le(p + off + 8);
        uint32_t comp_sz = rd32_le(p + off + 18);
        uint32_t uncomp_sz = rd32_le(p + off + 22);
        uint16_t name_len = rd16_le(p + off + 26);
        uint16_t extra_len = rd16_le(p + off + 28);
        size_t hdr_end = off + 30 + name_len + extra_len;
        if (hdr_end > n || hdr_end + comp_sz > n) break;
        ZipEntrySlice e;
        e.name.assign(reinterpret_cast<const char*>(p + off + 30), name_len);
        e.lower_name = to_lower_str(e.name.c_str());
        e.ext = to_lower_ext(e.name.c_str());
        e.method = method;
        e.comp_sz = comp_sz;
        e.uncomp_sz = uncomp_sz;
        e.data = p + hdr_end;
        e.prio = rom_entry_priority(e.lower_name, e.ext, e.uncomp_sz);
        entries.push_back(std::move(e));
        off = hdr_end + comp_sz;
    }
    return !entries.empty();
}

bool decompress_zip_slice(const ZipEntrySlice& e, std::vector<uint8_t>& out) {
    if (!e.data || (e.method != 0 && e.method != 8)) return false;
    if (e.uncomp_sz == 0 || e.uncomp_sz > 128u * 1024u * 1024u) return false;
    if (e.method == 0) {
        out.assign(e.data, e.data + e.comp_sz);
        return !out.empty();
    }
    return zip::inflate_raw(e.data, e.comp_sz, e.uncomp_sz, out);
}

// Compact AES-128-CBC decoder for iQue Player / BroadOn WAD containers (no external OpenSSL needed)
void aes128_cbc_decrypt(const uint8_t key[16], const uint8_t iv[16],
                        const uint8_t* in, uint8_t* out, size_t len) {
    static const uint8_t kInvSbox[256] = {
        0x52,0x09,0x6a,0xd5,0x30,0x36,0xa5,0x38,0xbf,0x40,0xa3,0x9e,0x81,0xf3,0xd7,0xfb,
        0x7c,0xe3,0x39,0x82,0x9b,0x2f,0xff,0x87,0x34,0x8e,0x43,0x44,0xc4,0xde,0xe9,0xcb,
        0x54,0x7b,0x94,0x32,0xa6,0xc2,0x23,0x3d,0xee,0x4c,0x95,0x0b,0x42,0xfa,0xc3,0x4e,
        0x08,0x2e,0xa1,0x66,0x28,0xd9,0x24,0xb2,0x76,0x5b,0xa2,0x49,0x6d,0x8b,0xd1,0x25,
        0x72,0xf8,0xf6,0x64,0x86,0x68,0x98,0x16,0xd4,0xa4,0x5c,0xcc,0x5d,0x65,0xb6,0x92,
        0x6c,0x70,0x48,0x50,0xfd,0xed,0xb9,0xda,0x5e,0x15,0x46,0x57,0xa7,0x8d,0x9d,0x84,
        0x90,0xd8,0xab,0x00,0x8c,0xbc,0xd3,0x0a,0xf7,0xe4,0x58,0x05,0xb8,0xb3,0x45,0x06,
        0xd0,0x2c,0x1e,0x8f,0xca,0x3f,0x0f,0x02,0xc1,0xaf,0xbd,0x03,0x01,0x13,0x8a,0x6b,
        0x3a,0x91,0x11,0x41,0x4f,0x67,0xdc,0xea,0x97,0xf2,0xcf,0xce,0xf0,0xb4,0xe6,0x73,
        0x96,0xac,0x74,0x22,0xe7,0xad,0x35,0x85,0xe2,0xf9,0x37,0xe8,0x1c,0x75,0xdf,0x6e,
        0x47,0xf1,0x1a,0x71,0x1d,0x29,0xc5,0x89,0x6f,0xb7,0x62,0x0e,0xaa,0x18,0xbe,0x1b,
        0xfc,0x56,0x3e,0x4b,0xc6,0xd2,0x79,0x20,0x9a,0xdb,0xc0,0xfe,0x78,0xcd,0x5a,0xf4,
        0x1f,0xdd,0xa8,0x33,0x88,0x07,0xc7,0x31,0xb1,0x12,0x10,0x59,0x27,0x80,0xec,0x5f,
        0x60,0x51,0x7f,0xa9,0x19,0xb5,0x4a,0x0d,0x2d,0xe5,0x7a,0x9f,0x93,0xc9,0x9c,0xef,
        0xa0,0xe0,0x3b,0x4d,0xae,0x2a,0xf5,0xb0,0xc8,0xeb,0xbb,0x3c,0x83,0x53,0x99,0x61,
        0x17,0x2b,0x04,0x7e,0xba,0x77,0xd6,0x26,0xe1,0x69,0x14,0x63,0x55,0x21,0x0c,0x7d
    };
    static const uint8_t kSbox[256] = {
        0x63,0x7c,0x77,0x7b,0xf2,0x6b,0x6f,0xc5,0x30,0x01,0x67,0x2b,0xfe,0xd7,0xab,0x76,
        0xca,0x82,0xc9,0x7d,0xfa,0x59,0x47,0xf0,0xad,0xd4,0xa2,0xaf,0x9c,0xa4,0x72,0xc0,
        0xb7,0xfd,0x93,0x26,0x36,0x3f,0xf7,0xcc,0x34,0xa5,0xe5,0xf1,0x71,0xd8,0x31,0x15,
        0x04,0xc7,0x23,0xc3,0x18,0x96,0x05,0x9a,0x07,0x12,0x80,0xe2,0xeb,0x27,0xb2,0x75,
        0x09,0x83,0x2c,0x1a,0x1b,0x6e,0x5a,0xa0,0x52,0x3b,0xd6,0xb3,0x29,0xe3,0x2f,0x84,
        0x53,0xd1,0x00,0xed,0x20,0xfc,0xb1,0x5b,0x6a,0xcb,0xbe,0x39,0x4a,0x4c,0x58,0xcf,
        0xd0,0xef,0xaa,0xfb,0x43,0x4d,0x33,0x85,0x45,0xf9,0x02,0x7f,0x50,0x3c,0x9f,0xa8,
        0x51,0xa3,0x40,0x8f,0x92,0x9d,0x38,0xf5,0xbc,0xb6,0xda,0x21,0x10,0xff,0xf3,0xd2,
        0xcd,0x0c,0x13,0xec,0x5f,0x97,0x44,0x17,0xc4,0xa7,0x7e,0x3d,0x64,0x5d,0x19,0x73,
        0x60,0x81,0x4f,0xdc,0x22,0x2a,0x90,0x88,0x46,0xee,0xb8,0x14,0xde,0x5e,0x0b,0xdb,
        0xe0,0x32,0x3a,0x0a,0x49,0x06,0x24,0x5c,0xc2,0xd3,0xac,0x62,0x91,0x95,0xe4,0x79,
        0xe7,0xc8,0x37,0x6d,0x8d,0xd5,0x4e,0xa9,0x6c,0x56,0xf4,0xea,0x65,0x7a,0xae,0x08,
        0xba,0x78,0x25,0x2e,0x1c,0xa6,0xb4,0xc6,0xe8,0xdd,0x74,0x1f,0x4b,0xbd,0x8b,0x8a,
        0x70,0x3e,0xb5,0x66,0x48,0x03,0xf6,0x0e,0x61,0x35,0x57,0xb9,0x86,0xc1,0x1d,0x9e,
        0xe1,0xf8,0x98,0x11,0x69,0xd9,0x8e,0x94,0x9b,0x1e,0x87,0xe9,0xce,0x55,0x28,0xdf,
        0x8c,0xa1,0x89,0x0d,0xbf,0xe6,0x42,0x68,0x41,0x99,0x2d,0x0f,0xb0,0x54,0xbb,0x16
    };
    static const uint8_t kRcon[11] = { 0x00,0x01,0x02,0x04,0x08,0x10,0x20,0x40,0x80,0x1b,0x36 };
    uint8_t rk[176];
    std::memcpy(rk, key, 16);
    for (int i = 4; i < 44; ++i) {
        uint8_t t[4];
        std::memcpy(t, rk + (i - 1) * 4, 4);
        if ((i % 4) == 0) {
            uint8_t tmp = t[0];
            t[0] = kSbox[t[1]] ^ kRcon[i / 4];
            t[1] = kSbox[t[2]];
            t[2] = kSbox[t[3]];
            t[3] = kSbox[tmp];
        }
        for (int j = 0; j < 4; ++j) rk[i * 4 + j] = rk[(i - 4) * 4 + j] ^ t[j];
    }

    auto xtime = [](uint8_t x) -> uint8_t { return static_cast<uint8_t>((x << 1) ^ ((x & 0x80u) ? 0x1Bu : 0u)); };
    auto mul = [&](uint8_t a, uint8_t b) -> uint8_t {
        uint8_t r = 0;
        for (int i = 0; i < 8; ++i) {
            if (b & 1u) r ^= a;
            a = xtime(a);
            b >>= 1;
        }
        return r;
    };

    uint8_t prev[16];
    std::memcpy(prev, iv, 16);
    size_t blocks = len / 16;
    for (size_t b = 0; b < blocks; ++b) {
        uint8_t st[16];
        std::memcpy(st, in + b * 16, 16);
        uint8_t next_iv[16];
        std::memcpy(next_iv, st, 16);
        for (int i = 0; i < 16; ++i) st[i] ^= rk[160 + i];
        for (int r = 9; r >= 0; --r) {
            // InvShiftRows
            uint8_t t1 = st[13]; st[13] = st[9]; st[9] = st[5]; st[5] = st[1]; st[1] = t1;
            uint8_t t2 = st[2]; st[2] = st[10]; st[10] = t2; t2 = st[6]; st[6] = st[14]; st[14] = t2;
            uint8_t t3 = st[3]; st[3] = st[7]; st[7] = st[11]; st[11] = st[15]; st[15] = t3;
            for (int i = 0; i < 16; ++i) st[i] = kInvSbox[st[i]] ^ rk[r * 16 + i];
            if (r > 0) {
                for (int c = 0; c < 4; ++c) {
                    uint8_t s0 = st[c * 4 + 0], s1 = st[c * 4 + 1], s2 = st[c * 4 + 2], s3 = st[c * 4 + 3];
                    st[c * 4 + 0] = mul(s0, 14) ^ mul(s1, 11) ^ mul(s2, 13) ^ mul(s3, 9);
                    st[c * 4 + 1] = mul(s0, 9) ^ mul(s1, 14) ^ mul(s2, 11) ^ mul(s3, 13);
                    st[c * 4 + 2] = mul(s0, 13) ^ mul(s1, 9) ^ mul(s2, 14) ^ mul(s3, 11);
                    st[c * 4 + 3] = mul(s0, 11) ^ mul(s1, 13) ^ mul(s2, 9) ^ mul(s3, 14);
                }
            }
        }
        for (int i = 0; i < 16; ++i) out[b * 16 + i] = st[i] ^ prev[i];
        std::memcpy(prev, next_iv, 16);
    }
}

bool has_n64_magic_at(const uint8_t* d, size_t n, size_t off) {
    if (off + 4 > n) return false;
    const uint8_t* q = d + off;
    return (q[0] == 0x80 && q[1] == 0x37 && q[2] == 0x12 && q[3] == 0x40) ||
           (q[0] == 0x37 && q[1] == 0x80 && q[2] == 0x40 && q[3] == 0x12) ||
           (q[0] == 0x40 && q[1] == 0x12 && q[2] == 0x37 && q[3] == 0x80);
}

bool try_unwrap_ique_container(std::vector<uint8_t>& buf, const std::string& name_hint) {
    std::string ext = to_lower_ext(name_hint.c_str());
    if (ext != ".wad" && ext != ".cmd" && ext != ".app") return false;
    if (buf.size() < 0x100) return false;
    if (has_n64_magic_at(buf.data(), buf.size(), 0)) return true;

    // Decrypted iQue .cmd/.app payloads sometimes have a small 4..64B header or trailer before .z64
    for (size_t off = 4; off <= 0x400 && off + 4 <= buf.size(); off += 4) {
        if (has_n64_magic_at(buf.data(), buf.size(), off)) {
            std::vector<uint8_t> trimmed(buf.begin() + static_cast<ptrdiff_t>(off), buf.end());
            buf.swap(trimmed);
            return true;
        }
    }

    // BroadOn WAD container: header_size == 0x20, type == 'Is\0\0' or 'ib\0\0'
    if (ext == ".wad" && rd32_be(buf.data()) == 0x00000020u) {
        uint32_t cert_sz = rd32_be(buf.data() + 0x08);
        uint32_t crl_sz  = rd32_be(buf.data() + 0x0C);
        uint32_t tik_sz  = rd32_be(buf.data() + 0x10);
        uint32_t tmd_sz  = rd32_be(buf.data() + 0x14);
        uint32_t data_sz = rd32_be(buf.data() + 0x18);
        auto align64 = [](uint64_t v) -> size_t { return static_cast<size_t>((v + 63ULL) & ~63ULL); };
        size_t tik_off = 0x40u + align64(cert_sz) + align64(crl_sz);
        size_t tmd_off = tik_off + align64(tik_sz);
        size_t data_off = tmd_off + align64(tmd_sz);
        if (data_off < buf.size() && data_off + data_sz <= buf.size() && tik_sz >= 0x2A4u && data_sz >= 0x1000u) {
            static const uint8_t kWiiCommonKey[16] = {
                0xEB,0xE4,0x2A,0x22,0x5E,0x85,0x93,0xE4,0x48,0xD9,0xC5,0x45,0x73,0x81,0xAA,0xF7
            };
            const uint8_t* tik = buf.data() + tik_off;
            uint8_t tik_iv[16] = {};
            std::memcpy(tik_iv, tik + 0x1DC, 8);
            uint8_t title_key[16] = {};
            aes128_cbc_decrypt(kWiiCommonKey, tik_iv, tik + 0x1BF, title_key, 16);

            // Decrypt content 0 (or find largest N64-sized content >= 4 MiB)
            uint16_t num_contents = (tmd_sz >= 0x1E0u) ? static_cast<uint16_t>((buf[tmd_off + 0x1DE] << 8) | buf[tmd_off + 0x1DF]) : 1;
            size_t cur_c_off = data_off;
            for (uint16_t ci = 0; ci < num_contents && tmd_off + 0x1E4u + ci * 36u + 36u <= tmd_off + tmd_sz; ++ci) {
                const uint8_t* rec = buf.data() + tmd_off + 0x1E4u + ci * 36u;
                uint64_t c_sz = (static_cast<uint64_t>(rd32_be(rec + 8)) << 32) | rd32_be(rec + 12);
                size_t padded_c = align64(c_sz);
                if (cur_c_off + padded_c > buf.size()) break;
                if (c_sz >= 0x100000u && (c_sz % 16u) == 0u) {
                    uint8_t c_iv[16] = {};
                    c_iv[0] = rec[4];
                    c_iv[1] = rec[5];
                    std::vector<uint8_t> dec(static_cast<size_t>(c_sz));
                    aes128_cbc_decrypt(title_key, c_iv, buf.data() + cur_c_off, dec.data(), dec.size());
                    // Scan content for embedded N64 ROM payload (VC ROMs often sit cleanly inside app content 1/5)
                    for (size_t p = 0; p + 0x1000u <= dec.size(); p += 0x100u) {
                        if (has_n64_magic_at(dec.data(), dec.size(), p)) {
                            std::vector<uint8_t> rom(dec.begin() + static_cast<ptrdiff_t>(p), dec.end());
                            buf.swap(rom);
                            return true;
                        }
                    }
                }
                cur_c_off += padded_c;
            }
        }
    }
    return false;
}

} // namespace

bool extract_n64_from_zip(const std::vector<uint8_t>& zip_bytes,
                          std::vector<uint8_t>& out_rom,
                          std::string& out_name,
                          std::vector<std::pair<std::string, std::vector<uint8_t>>>* out_aux) {
    std::vector<ZipEntrySlice> entries;
    if (!parse_zip_entries(zip_bytes, entries)) return false;

    if (out_aux) {
        out_aux->clear();
        for (const auto& e : entries) {
            if (is_aleck_aux_name(e.lower_name)) {
                std::vector<uint8_t> aux_bytes;
                if (decompress_zip_slice(e, aux_bytes)) {
                    auto slash = e.name.find_last_of("/\\");
                    std::string base = (slash != std::string::npos) ? e.name.substr(slash + 1) : e.name;
                    out_aux->emplace_back(base, std::move(aux_bytes));
                }
            }
        }
    }

    int best_prio = 0;
    size_t best_idx = entries.size();
    std::vector<size_t> split_prg;
    for (size_t i = 0; i < entries.size(); ++i) {
        const auto& e = entries[i];
        if (!is_n64_rom_ext(e.ext) || e.prio <= 0) continue;
        if (e.uncomp_sz == 0 || e.uncomp_sz > 128u * 1024u * 1024u) continue;
        if (e.method != 0 && e.method != 8) continue;
        if (e.prio > best_prio ||
            (e.prio == best_prio && best_idx < entries.size() && e.uncomp_sz > entries[best_idx].uncomp_sz)) {
            best_prio = e.prio;
            best_idx = i;
        }
        if (e.prio == 80 && e.uncomp_sz >= 1024u * 1024u) {
            split_prg.push_back(i);
        }
    }

    if (best_prio <= 0 || best_idx >= entries.size()) return false;

    // Handle multi-chip Aleck 64 PRG splits (e.g. .u1 + .u2 or .u3 + .u4 of equal size)
    if (best_prio == 80 && split_prg.size() > 1) {
        std::sort(split_prg.begin(), split_prg.end(), [&](size_t a, size_t b) {
            return entries[a].lower_name < entries[b].lower_name;
        });
        uint32_t chip_sz = entries[split_prg[0]].uncomp_sz;
        bool same_sz = true;
        for (size_t idx : split_prg) {
            if (entries[idx].uncomp_sz != chip_sz) { same_sz = false; break; }
        }
        if (same_sz && split_prg.size() == 2) {
            std::vector<uint8_t> c0, c1;
            if (decompress_zip_slice(entries[split_prg[0]], c0) &&
                decompress_zip_slice(entries[split_prg[1]], c1)) {
                // If chip 0 doesn't start with N64 magic directly, 16-bit interleave if paired chips form .z64
                if (!has_n64_magic_at(c0.data(), c0.size(), 0) && c0.size() == c1.size()) {
                    out_rom.resize(c0.size() * 2);
                    for (size_t i = 0; i < c0.size(); i += 2) {
                        out_rom[i * 2 + 0] = c0[i];
                        out_rom[i * 2 + 1] = (i + 1 < c0.size()) ? c0[i + 1] : 0;
                        out_rom[i * 2 + 2] = c1[i];
                        out_rom[i * 2 + 3] = (i + 1 < c1.size()) ? c1[i + 1] : 0;
                    }
                    if (has_n64_magic_at(out_rom.data(), out_rom.size(), 0)) {
                        out_name = entries[split_prg[0]].name;
                        return true;
                    }
                }
                out_rom = std::move(c0);
                out_rom.insert(out_rom.end(), c1.begin(), c1.end());
                out_name = entries[split_prg[0]].name;
                return true;
            }
        }
    }

    if (!decompress_zip_slice(entries[best_idx], out_rom)) return false;
    out_name = entries[best_idx].name;
    return !out_rom.empty();
}

bool load_rom_from_path(const char* path, std::vector<uint8_t>& out, std::string& out_name,
                        int* out_was_zip,
                        std::vector<std::pair<std::string, std::vector<uint8_t>>>* out_aux) {
    if (out_was_zip) *out_was_zip = 0;
    std::vector<uint8_t> raw;
    if (!read_file_bytes(path, raw)) return false;
    std::string ext = to_lower_ext(path);
    if (ext == ".zip") {
        if (extract_n64_from_zip(raw, out, out_name, out_aux)) {
            if (out_was_zip) *out_was_zip = 1;
            return true;
        }
        return false;
    }
    out = std::move(raw);
    out_name = path;
    return true;
}

int detect_rom_format(const uint8_t* data, size_t size, const char* name_hint) {
    if (size >= 4) {
        if (data[0] == 0x80 && data[1] == 0x37 && data[2] == 0x12 && data[3] == 0x40) return 0; // .z64 BE
        if (data[0] == 0x37 && data[1] == 0x80 && data[2] == 0x40 && data[3] == 0x12) return 1; // .v64 byteswapped
        if (data[0] == 0x40 && data[1] == 0x12 && data[2] == 0x37 && data[3] == 0x80) return 2; // .n64 LE
    }
    std::string ext = to_lower_ext(name_hint);
    if (ext == ".ndd" || ext == ".d64") return 3;
    if (ext == ".wad" || ext == ".cmd" || ext == ".app") return 4;
    if (ext == ".zip") return 5;
    if (ext == ".v64") return 1;
    if (ext == ".n64") return 2;
    return 0;
}

void normalize_to_z64(std::vector<uint8_t>& buf, int rom_fmt) {
    const size_t n = buf.size();
    uint8_t* p = buf.data();
    if (rom_fmt == 1) {
        size_t i = 0;
        for (; i + 8 <= n; i += 8) {
            uint64_t v = 0;
            std::memcpy(&v, p + i, 8);
            v = ((v & 0x00FF00FF00FF00FFULL) << 8) | ((v & 0xFF00FF00FF00FF00ULL) >> 8);
            std::memcpy(p + i, &v, 8);
        }
        for (; i + 1 < n; i += 2) {
            std::swap(p[i], p[i + 1]);
        }
    } else if (rom_fmt == 2) {
        size_t i = 0;
        for (; i + 4 <= n; i += 4) {
            uint32_t v = 0;
            std::memcpy(&v, p + i, 4);
            v = ((v & 0x000000FFu) << 24) | ((v & 0x0000FF00u) << 8) |
                ((v & 0x00FF0000u) >> 8)  | ((v & 0xFF000000u) >> 24);
            std::memcpy(p + i, &v, 4);
        }
    }
}

void prepare_rom_payload(std::vector<uint8_t>& buf, const std::string& name_hint) {
    if (buf.empty()) return;
    std::string ext = to_lower_ext(name_hint.c_str());
    if (ext == ".ndd" || ext == ".d64") return;
    try_unwrap_ique_container(buf, name_hint);
    if ((buf.size() % 4) != 0) {
        buf.resize((buf.size() + 3u) & ~size_t(3u), 0);
    }
    int fmt = detect_rom_format(buf.data(), buf.size(), name_hint.c_str());
    if (fmt == 1 || fmt == 2) {
        normalize_to_z64(buf, fmt);
    }
}

static bool has_aleck64_header_id(const uint8_t* data, size_t size) {
    if (!data || size < 0x3F || data[0] != 0x80 || data[1] != 0x37) return false;
    static const char* const kIds[] = {
        "ZSAJ", "ZSCA", "K11A", "NAAJ", "NMTJ", "NSRJ", "NTWJ", "NHPJ", "NK2J", "NM3J", "NDCJ"
    };
    for (const char* id : kIds) {
        if (std::memcmp(data + 0x3B, id, 4) == 0) return true;
    }
    return false;
}

static int detect_n64_platform(const uint8_t* data, size_t size, const char* name_hint, int /*was_zip*/) {
    std::string lower = to_lower_str(name_hint);
    std::string ext = to_lower_ext(name_hint);
    std::string base_lower = lower;
    auto last_slash = base_lower.find_last_of("/\\");
    if (last_slash != std::string::npos) base_lower = base_lower.substr(last_slash + 1);

    if (ext == ".ndd" || ext == ".d64" || base_lower.find("64dd") != std::string::npos ||
        base_lower.find("nintendo 64dd") != std::string::npos ||
        (size >= 16 && std::memcmp(data, "NINTENDO64DD", 12) == 0)) {
        return STORM_PLATFORM_N64DD;
    }
    if (ext == ".wad" || ext == ".cmd" || ext == ".app" || lower.find("ique") != std::string::npos ||
        lower.find("(china)") != std::string::npos || lower.find("[ique]") != std::string::npos) {
        return STORM_PLATFORM_IQUE;
    }
    if (ext == ".u3" || ext == ".u1" || ext == ".u2" || ext == ".u4" ||
        lower.find("aleck") != std::string::npos || lower.find("aleck64") != std::string::npos ||
        lower.find("aleck 64") != std::string::npos ||
        lower.find("nus-zsaj") != std::string::npos || lower.find("nus-zsca") != std::string::npos ||
        lower.find("nus-k11a") != std::string::npos ||
        lower.find("vivdolls") != std::string::npos || lower.find("srmvs") != std::string::npos ||
        lower.find("mtetrisc") != std::string::npos || lower.find("twrshaft") != std::string::npos ||
        lower.find("11beat") != std::string::npos || lower.find("kuru2") != std::string::npos ||
        lower.find("mayjinsn") != std::string::npos || lower.find("hipai") != std::string::npos ||
        lower.find("twcup98") != std::string::npos || lower.find("starsldr") != std::string::npos ||
        lower.find("kurikint") != std::string::npos || lower.find("donchan") != std::string::npos ||
        lower.find("blitz shogi") != std::string::npos ||
        has_aleck64_header_id(data, size)) {
        return STORM_PLATFORM_ALECK64;
    }
    return STORM_PLATFORM_N64;
}

static uint32_t calc_crc32_canonical(const uint8_t* data, size_t size, int rom_fmt) {
    if (rom_fmt != 1 && rom_fmt != 2) return calc_crc32(data, size);
    uint32_t crc = 0xFFFFFFFFu;
    const size_t step = (rom_fmt == 1) ? 2u : 4u;
    size_t i = 0;
    for (; i + step <= size; i += step) {
        if (rom_fmt == 1) {
            uint8_t b[2] = { data[i + 1], data[i] };
            for (int j = 0; j < 2; ++j) {
                crc ^= b[j];
                for (int bit = 0; bit < 8; ++bit) {
                    crc = (crc >> 1) ^ (0xEDB88320u & static_cast<uint32_t>(-static_cast<int32_t>(crc & 1u)));
                }
            }
        } else {
            uint8_t b[4] = { data[i + 3], data[i + 2], data[i + 1], data[i] };
            for (int j = 0; j < 4; ++j) {
                crc ^= b[j];
                for (int bit = 0; bit < 8; ++bit) {
                    crc = (crc >> 1) ^ (0xEDB88320u & static_cast<uint32_t>(-static_cast<int32_t>(crc & 1u)));
                }
            }
        }
    }
    for (; i < size; ++i) {
        crc ^= data[i];
        for (int bit = 0; bit < 8; ++bit) {
            crc = (crc >> 1) ^ (0xEDB88320u & static_cast<uint32_t>(-static_cast<int32_t>(crc & 1u)));
        }
    }
    return ~crc;
}

static void swap_chunk_to_z64(uint8_t* dst, size_t len, int rom_fmt) {
    if (rom_fmt == 1) {
        for (size_t i = 0; i + 1 < len; i += 2) std::swap(dst[i], dst[i + 1]);
    } else if (rom_fmt == 2) {
        for (size_t i = 0; i + 3 < len; i += 4) {
            std::swap(dst[i], dst[i + 3]);
            std::swap(dst[i + 1], dst[i + 2]);
        }
    }
}

// Streaming MD5: processes 64-byte blocks directly from data with zero large temporary allocations.
void compute_md5_hex(const uint8_t* data, size_t size, char out_hex[33], int rom_fmt) {
    static const uint32_t kS[64] = {
        7,12,17,22,7,12,17,22,7,12,17,22,7,12,17,22,
        5,9,14,20,5,9,14,20,5,9,14,20,5,9,14,20,
        4,11,16,23,4,11,16,23,4,11,16,23,4,11,16,23,
        6,10,15,21,6,10,15,21,6,10,15,21,6,10,15,21
    };
    static const uint32_t kK[64] = {
        0xd76aa478u,0xe8c7b756u,0x242070dbu,0xc1bdceeeu,0xf57c0fafu,0x4787c62au,0xa8304613u,0xfd469501u,
        0x698098d8u,0x8b44f7afu,0xffff5bb1u,0x895cd7beu,0x6b901122u,0xfd987193u,0xa679438eu,0x49b40821u,
        0xf61e2562u,0xc040b340u,0x265e5a51u,0xe9b6c7aau,0xd62f105du,0x02441453u,0xd8a1e681u,0xe7d3fbc8u,
        0x21e1cde6u,0xc33707d6u,0xf4d50d87u,0x455a14edu,0xa9e3e905u,0xfcefa3f8u,0x676f02d9u,0x8d2a4c8au,
        0xfffa3942u,0x8771f681u,0x6d9d6122u,0xfde5380cu,0xa4beea44u,0x4bdecfa9u,0xf6bb4b60u,0xbebfbc70u,
        0x289b7ec6u,0xeaa127fau,0xd4ef3085u,0x04881d05u,0xd9d4d039u,0xe6db99e5u,0x1fa27cf8u,0xc4ac5665u,
        0xf4292244u,0x432aff97u,0xab9423a7u,0xfc93a039u,0x655b59c3u,0x8f0ccc92u,0xffeff47du,0x85845dd1u,
        0x6fa87e4fu,0xfe2ce6e0u,0xa3014314u,0x4e0811a1u,0xf7537e82u,0xbd3af235u,0x2ad7d2bbu,0xeb86d391u
    };

    uint32_t a0 = 0x67452301u, b0 = 0xefcdab89u, c0 = 0x98badcfeu, d0 = 0x10325476u;
    auto process_block = [&](const uint8_t* blk) {
        uint32_t M[16];
        for (int i = 0; i < 16; ++i) {
            M[i] = rd32_le(blk + i * 4);
        }
        uint32_t A = a0, B = b0, C = c0, D = d0;
        for (uint32_t i = 0; i < 64; ++i) {
            uint32_t F = 0, g = 0;
            if (i < 16) { F = (B & C) | ((~B) & D); g = i; }
            else if (i < 32) { F = (D & B) | ((~D) & C); g = (5 * i + 1) % 16; }
            else if (i < 48) { F = B ^ C ^ D; g = (3 * i + 5) % 16; }
            else { F = C ^ (B | (~D)); g = (7 * i) % 16; }
            F = F + A + kK[i] + M[g];
            A = D; D = C; C = B;
            B = B + ((F << kS[i]) | (F >> (32 - kS[i])));
        }
        a0 += A; b0 += B; c0 += C; d0 += D;
    };

    size_t full_blocks = size / 64u;
    uint8_t blk_buf[64];
    for (size_t b = 0; b < full_blocks; ++b) {
        const uint8_t* src_blk = data + b * 64u;
        if (rom_fmt == 1 || rom_fmt == 2) {
            std::memcpy(blk_buf, src_blk, 64);
            swap_chunk_to_z64(blk_buf, 64, rom_fmt);
            process_block(blk_buf);
        } else {
            process_block(src_blk);
        }
    }

    uint8_t tail[128] = {};
    size_t rem = size % 64u;
    if (rem > 0 && data) {
        std::memcpy(tail, data + full_blocks * 64u, rem);
        if (rom_fmt == 1 || rom_fmt == 2) {
            swap_chunk_to_z64(tail, rem, rom_fmt);
        }
    }
    tail[rem] = 0x80u;
    size_t tail_blocks = (rem + 9u <= 64u) ? 64u : 128u;
    uint64_t bit_len = static_cast<uint64_t>(size) * 8ULL;
    for (int i = 0; i < 8; ++i) {
        tail[tail_blocks - 8u + i] = static_cast<uint8_t>((bit_len >> (i * 8)) & 0xFFu);
    }
    process_block(tail);
    if (tail_blocks == 128u) {
        process_block(tail + 64u);
    }

    uint32_t digest[4] = {a0, b0, c0, d0};
    for (int i = 0; i < 16; ++i) {
        uint8_t b = static_cast<uint8_t>((digest[i / 4] >> ((i % 4) * 8)) & 0xFFu);
        std::snprintf(out_hex + i * 2, 3, "%02x", b);
    }
    out_hex[32] = '\0';
}

void fill_rom_info(const uint8_t* data, size_t size, const char* name_hint, int was_zip, StormN64RomInfo* out) {
    std::memset(out, 0, sizeof(*out));
    if (!data || size == 0) return;

    int fmt = detect_rom_format(data, size, name_hint);
    std::vector<uint8_t> hdr_buf(data, data + std::min<size_t>(size, 64));
    normalize_to_z64(hdr_buf, fmt);

    int plat = detect_n64_platform(hdr_buf.data(), hdr_buf.size(), name_hint, was_zip);
    out->platform = plat;
    out->rom_format = fmt;
    out->rom_size = static_cast<uint32_t>(size);
    out->crc32 = calc_crc32_canonical(data, size, fmt);
    compute_md5_hex(data, size, out->md5, fmt);
    std::snprintf(out->active_core, sizeof(out->active_core), "%s", STORM_CORE_BRAND_NAME);

    std::string title = basename_no_ext(name_hint);
    if (hdr_buf.size() >= 0x34 && hdr_buf[0] == 0x80 && hdr_buf[1] == 0x37) {
        char internal_name[21] = {};
        std::memcpy(internal_name, hdr_buf.data() + 0x20, 20);
        int end = 19;
        while (end >= 0 && (internal_name[end] == ' ' || internal_name[end] == '\0')) {
            internal_name[end--] = '\0';
        }
        bool printable = (end >= 1);
        for (int i = 0; i <= end && printable; ++i) {
            unsigned char ch = static_cast<unsigned char>(internal_name[i]);
            if (ch < 0x20 || ch > 0x7E) printable = false;
        }
        if (printable && title == "N64") {
            title = internal_name;
        }
    }
    std::snprintf(out->title, sizeof(out->title), "%s", title.c_str());

    char region_char = (hdr_buf.size() >= 0x3F) ? static_cast<char>(hdr_buf[0x3E]) : 'E';
    std::string lower = to_lower_str(name_hint);
    if (plat == STORM_PLATFORM_IQUE) {
        std::snprintf(out->region, sizeof(out->region), "CHN");
    } else if (region_char == 'P' || region_char == 'D' || region_char == 'F' ||
               region_char == 'I' || region_char == 'S' || region_char == 'X' ||
               lower.find("(europe)") != std::string::npos || lower.find("(pal)") != std::string::npos ||
               lower.find("(e)") != std::string::npos) {
        std::snprintf(out->region, sizeof(out->region), "EUR");
        out->hw_flags |= STORM_HW_PAL_TIMING;
    } else if (region_char == 'J' || plat == STORM_PLATFORM_N64DD ||
               lower.find("(japan)") != std::string::npos || lower.find("(j)") != std::string::npos) {
        std::snprintf(out->region, sizeof(out->region), "JPN");
    } else {
        std::snprintf(out->region, sizeof(out->region), "USA");
    }

    if (hdr_buf.size() >= 0x40 && hdr_buf[0] == 0x80 && hdr_buf[1] == 0x37) {
        char code[5] = {};
        for (int i = 0; i < 4; ++i) {
            char c = static_cast<char>(hdr_buf[0x3B + i]);
            code[i] = std::isalnum(static_cast<unsigned char>(c)) ? c : 'N';
        }
        std::snprintf(out->game_code, sizeof(out->game_code), "%s", code);
        out->maker[0] = code[0];
        out->maker[1] = '\0';
    } else if (plat == STORM_PLATFORM_N64DD) {
        // Retail 64DD disk images store the 4-char disk ID (e.g. EFZJ / DMPJ) at 0x43670.
        if (size >= 0x43674) {
            bool valid_id = (data[0x43670] >= 'A' && data[0x43670] <= 'Z');
            for (int i = 1; i < 4 && valid_id; ++i) {
                unsigned char ch = data[0x43670 + i];
                if (!((ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9'))) valid_id = false;
            }
            if (valid_id) {
                std::memcpy(out->game_code, data + 0x43670, 4);
                out->game_code[4] = '\0';
                out->maker[0] = out->game_code[0];
                out->maker[1] = '\0';
            }
        }
    } else if (plat == STORM_PLATFORM_IQUE) {
        std::snprintf(out->game_code, sizeof(out->game_code), "IQUE");
    } else if (plat == STORM_PLATFORM_ALECK64) {
        std::snprintf(out->game_code, sizeof(out->game_code), "ALECK64");
    } else {
        std::snprintf(out->game_code, sizeof(out->game_code), "N64");
    }

    out->cic_chip = (plat == STORM_PLATFORM_ALECK64) ? 5101 : 6102;
    out->hw_flags |= STORM_HW_BATTERY | STORM_HW_RUMBLE_PAK;
    if (plat == STORM_PLATFORM_N64DD) out->hw_flags |= STORM_HW_64DD | STORM_HW_EXPANSION_PAK;
    if (plat == STORM_PLATFORM_IQUE) out->hw_flags |= STORM_HW_IQUE | STORM_HW_EXPANSION_PAK;
    if (plat == STORM_PLATFORM_ALECK64) out->hw_flags |= STORM_HW_ALECK64;
    if (lower.find("expansion") != std::string::npos || lower.find("majora") != std::string::npos ||
        lower.find("donkey kong 64") != std::string::npos || lower.find("perfect dark") != std::string::npos) {
        out->hw_flags |= STORM_HW_EXPANSION_PAK;
    }
}

void stage_dd_ipl_if_needed(StormN64Context* ctx) {
    if (!ctx || ctx->system_dir.empty() || ctx->system_dir == ".") return;
    std::string mupen_dir = ctx->system_dir + "/Mupen64plus";
    std::string ipl_dst = mupen_dir + "/IPL.n64";
    if (file_exists_nonempty(ipl_dst.c_str())) return;

    std::string c1 = ctx->system_dir + "/64DD_IPL.bin";
    std::string c2 = ctx->system_dir + "/64dd/64DD_IPL_JPN.bin";
    std::string c3 = ctx->system_dir + "/64dd/64DD_IPL_JPN_v1.2.bin";
    std::string c4 = ctx->system_dir + "/64dd/64DD_IPL_USA.bin";
    std::string c5 = ctx->system_dir + "/64DD_IPL_JPN.bin";
    std::string c6 = ctx->system_dir + "/64DD_IPL_USA.bin";
    const char* candidates[7] = {
        ctx->cfg.bios_64dd_ipl_path[0] ? ctx->cfg.bios_64dd_ipl_path : nullptr,
        c1.c_str(), c2.c_str(), c3.c_str(), c4.c_str(), c5.c_str(), c6.c_str()
    };

    for (const char* src : candidates) {
        if (!src || !src[0]) continue;
        std::vector<uint8_t> ipl_bytes;
        if (read_file_bytes(src, ipl_bytes) && ipl_bytes.size() >= 0x400000u) {
            ensure_dir_recursive(mupen_dir);
            write_file_bytes(ipl_dst.c_str(), ipl_bytes.data(), ipl_bytes.size());
            return;
        }
    }
}

void stage_aleck64_aux_if_needed(StormN64Context* ctx) {
    if (!ctx || ctx->system_dir.empty() || ctx->system_dir == ".") return;
    ensure_dir_recursive(ctx->system_dir);
    for (const auto& kv : ctx->extracted_aux_files) {
        std::string dst = ctx->system_dir + "/" + kv.first;
        if (!file_exists_nonempty(dst.c_str())) {
            write_file_bytes(dst.c_str(), kv.second.data(), kv.second.size());
        }
    }
    if (ctx->cfg.bios_aleck64_path[0]) {
        std::vector<uint8_t> zip_bytes;
        if (read_file_bytes(ctx->cfg.bios_aleck64_path, zip_bytes)) {
            std::vector<ZipEntrySlice> entries;
            if (parse_zip_entries(zip_bytes, entries)) {
                for (const auto& e : entries) {
                    if (is_aleck_aux_name(e.lower_name)) {
                        std::string dst = ctx->system_dir + "/" + e.name;
                        std::vector<uint8_t> aux;
                        if (!file_exists_nonempty(dst.c_str()) && decompress_zip_slice(e, aux)) {
                            write_file_bytes(dst.c_str(), aux.data(), aux.size());
                        }
                    }
                }
            }
        }
    }
}

std::string find_paired_dd_cart_path(const std::string& disk_virtual_path) {
    if (disk_virtual_path.empty()) return {};
    std::string dir = dirname_of(disk_virtual_path.c_str());
    std::string stem = basename_no_ext(disk_virtual_path.c_str());
    const char* suffixes[] = { ".z64", ".n64", ".v64" };
    for (const char* ext : suffixes) {
        std::string cand = dir + "/" + stem + ext;
        if (file_exists_nonempty(cand.c_str())) return cand;
    }
    if (disk_virtual_path.size() > 4) {
        std::string without_ndd = disk_virtual_path.substr(0, disk_virtual_path.size() - 4);
        if (file_exists_nonempty(without_ndd.c_str())) return without_ndd;
    }

    // Case-insensitive expansion-kit / disk suffix stripping:
    // "F-Zero X - Expansion Kit (Japan)" -> "F-Zero X (Japan)" / "F-Zero X"
    auto strip_tokens_ci = [](std::string s) -> std::string {
        const char* pats[] = {
            " - expansion kit", " expansion kit",
            " - disk 1", " - disk 2", " (disk 1)", " (disk 2)",
            " - disk", " (64dd)", " [64dd]"
        };
        std::string low = to_lower_str(s.c_str());
        for (const char* pat : pats) {
            size_t plen = std::strlen(pat);
            auto p = low.find(pat);
            while (p != std::string::npos) {
                s.erase(p, plen);
                low.erase(p, plen);
                p = low.find(pat);
            }
        }
        while (!s.empty() && s.back() == ' ') s.pop_back();
        return s;
    };
    auto normalize_stem = [&](const std::string& raw_stem) -> std::string {
        std::string cleaned = strip_tokens_ci(raw_stem);
        std::string no_tags;
        no_tags.reserve(cleaned.size());
        int depth_p = 0, depth_b = 0;
        for (char ch : cleaned) {
            if (ch == '(') { ++depth_p; continue; }
            if (ch == ')' && depth_p > 0) { --depth_p; continue; }
            if (ch == '[') { ++depth_b; continue; }
            if (ch == ']' && depth_b > 0) { --depth_b; continue; }
            if (depth_p == 0 && depth_b == 0) no_tags.push_back(ch);
        }
        std::string norm;
        for (unsigned char ch : no_tags) {
            if (std::isalnum(ch)) norm.push_back(static_cast<char>(std::tolower(ch)));
        }
        return norm;
    };

    std::string stripped = strip_tokens_ci(stem);
    if (!stripped.empty() && stripped != stem) {
        for (const char* ext : suffixes) {
            std::string cand = dir + "/" + stripped + ext;
            if (file_exists_nonempty(cand.c_str())) return cand;
        }
    }

    // Fallback: case-insensitive stem / title / prefix match across directory entries
    std::string low_stripped = to_lower_str(stripped.c_str());
    std::string base_title = stripped;
    auto paren = base_title.find('(');
    if (paren != std::string::npos) {
        base_title = base_title.substr(0, paren);
        while (!base_title.empty() && base_title.back() == ' ') base_title.pop_back();
    }
    std::string low_base = to_lower_str(base_title.c_str());
    std::string norm_disk = normalize_stem(stem);

    std::string best_path;
    int best_score = 0;
    auto eval_candidate = [&](const std::string& fname) {
        std::string ext = to_lower_ext(fname.c_str());
        if (ext != ".z64" && ext != ".n64" && ext != ".v64") return;
        std::string fstem = basename_no_ext(fname.c_str());
        std::string low_fstem = to_lower_str(fstem.c_str());
        std::string norm_cart = normalize_stem(fstem);
        int score = 0;
        if (!low_stripped.empty() && low_fstem == low_stripped) {
            score = 100;
        } else if (!norm_disk.empty() && norm_disk == norm_cart) {
            score = 90;
        } else if (low_base.size() >= 4 && low_fstem.rfind(low_base, 0) == 0) {
            score = 70;
        } else if (norm_disk.size() >= 4 && norm_cart.size() >= 4 &&
                   (norm_disk.rfind(norm_cart, 0) == 0 || norm_cart.rfind(norm_disk, 0) == 0)) {
            score = 60;
        }
        if (score > best_score) {
            best_score = score;
            best_path = dir + "/" + fname;
        }
    };

    if (low_base.size() >= 3 || norm_disk.size() >= 3) {
#ifdef _WIN32
        std::string pattern = dir + "/*.*";
        int wlen = MultiByteToWideChar(CP_UTF8, 0, pattern.c_str(), -1, nullptr, 0);
        if (wlen > 0) {
            std::wstring wpat(static_cast<size_t>(wlen), L'\0');
            MultiByteToWideChar(CP_UTF8, 0, pattern.c_str(), -1, &wpat[0], wlen);
            WIN32_FIND_DATAW fd{};
            HANDLE h = FindFirstFileW(wpat.c_str(), &fd);
            if (h != INVALID_HANDLE_VALUE) {
                do {
                    if (fd.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY) continue;
                    int ulen = WideCharToMultiByte(CP_UTF8, 0, fd.cFileName, -1, nullptr, 0, nullptr, nullptr);
                    if (ulen <= 0) continue;
                    std::string fname(static_cast<size_t>(ulen - 1), '\0');
                    WideCharToMultiByte(CP_UTF8, 0, fd.cFileName, -1, &fname[0], ulen, nullptr, nullptr);
                    eval_candidate(fname);
                } while (FindNextFileW(h, &fd));
                FindClose(h);
            }
        }
#else
        if (DIR* d = opendir(dir.c_str())) {
            while (struct dirent* ent = readdir(d)) {
                eval_candidate(ent->d_name);
            }
            closedir(d);
        }
#endif
    }
    return best_path;
}

bool build_standalone_dd_boot_stub(const StormN64Context* ctx, const std::string& out_stub_path) {
    if (!ctx || out_stub_path.empty()) return false;
    std::string ipl_path = ctx->system_dir + "/Mupen64plus/IPL.n64";
    std::vector<uint8_t> ipl;
    if (!read_file_bytes(ipl_path.c_str(), ipl) || ipl.size() < 0x1000u) {
        if (!ctx->cfg.bios_64dd_ipl_path[0] || !read_file_bytes(ctx->cfg.bios_64dd_ipl_path, ipl) || ipl.size() < 0x1000u) {
            return false;
        }
    }
    if (ipl[0] == 0x27 && ipl[1] == 0x80 && ipl[2] == 0x40 && ipl[3] == 0x07) {
        for (size_t i = 0; i + 1 < 0x1000u; i += 2) std::swap(ipl[i], ipl[i + 1]);
    } else if (ipl[0] == 0x40 && ipl[1] == 0x07 && ipl[2] == 0x27 && ipl[3] == 0x80) {
        for (size_t i = 0; i + 3 < 0x1000u; i += 4) {
            std::swap(ipl[i], ipl[i + 3]);
            std::swap(ipl[i + 1], ipl[i + 2]);
        }
    }
    std::vector<uint8_t> stub(64u * 1024u, 0);
    std::memcpy(stub.data(), ipl.data(), 0x1000u);
    stub[0] = 0x80;
    stub[1] = 0x37;
    stub[2] = 0x12;
    stub[3] = 0x40;
    return write_file_bytes(out_stub_path.c_str(), stub.data(), stub.size());
}

} // namespace storm
