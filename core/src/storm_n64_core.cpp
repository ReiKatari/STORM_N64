#include "storm_n64_core.h"
#include "storm_internal.hpp"
#include "storm_dynlib.hpp"
#include "storm_hw_gl.hpp"

#include "storm_zip_inflate.hpp"

extern "C" {
#include "libretro.h"
#include "rc_hash.h"
#include "rc_consoles.h"
}

#include <algorithm>
#include <array>
#include <atomic>
#include <cctype>
#include <chrono>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#include <direct.h>
#else
#include <sys/stat.h>
#include <sys/types.h>
#endif

namespace {

struct LibretroApi {
    storm::StormDynLib lib;
    void (*init)(void) = nullptr;
    void (*deinit)(void) = nullptr;
    unsigned (*api_version)(void) = nullptr;
    void (*get_system_info)(struct retro_system_info*) = nullptr;
    void (*get_system_av_info)(struct retro_system_av_info*) = nullptr;
    void (*set_environment)(retro_environment_t) = nullptr;
    void (*set_video_refresh)(retro_video_refresh_t) = nullptr;
    void (*set_audio_sample)(retro_audio_sample_t) = nullptr;
    void (*set_audio_sample_batch)(retro_audio_sample_batch_t) = nullptr;
    void (*set_input_poll)(retro_input_poll_t) = nullptr;
    void (*set_input_state)(retro_input_state_t) = nullptr;
    void (*set_controller_port_device)(unsigned, unsigned) = nullptr;
    void (*reset)(void) = nullptr;
    void (*run)(void) = nullptr;
    size_t (*serialize_size)(void) = nullptr;
    bool (*serialize)(void*, size_t) = nullptr;
    bool (*unserialize)(const void*, size_t) = nullptr;
    void (*cheat_reset)(void) = nullptr;
    void (*cheat_set)(unsigned, bool, const char*) = nullptr;
    bool (*load_game)(const struct retro_game_info*) = nullptr;
    bool (*load_game_special)(unsigned, const struct retro_game_info*, size_t) = nullptr;
    void (*unload_game)(void) = nullptr;
    unsigned (*get_region)(void) = nullptr;
    void* (*get_memory_data)(unsigned) = nullptr;
    size_t (*get_memory_size)(unsigned) = nullptr;

    bool load() {
        if (lib.is_loaded() && init && run) return true;
#ifdef _WIN32
        const char* dll_name = "mupen64plus_next_libretro.dll";
#else
        const char* dll_name = "libmupen64plus_next_libretro.so";
#endif
        if (!lib.load_near_self(dll_name)) return false;
        bool ok = true;
        ok &= lib.symbol("retro_init", init);
        ok &= lib.symbol("retro_deinit", deinit);
        ok &= lib.symbol("retro_api_version", api_version);
        ok &= lib.symbol("retro_get_system_info", get_system_info);
        ok &= lib.symbol("retro_get_system_av_info", get_system_av_info);
        ok &= lib.symbol("retro_set_environment", set_environment);
        ok &= lib.symbol("retro_set_video_refresh", set_video_refresh);
        ok &= lib.symbol("retro_set_audio_sample", set_audio_sample);
        ok &= lib.symbol("retro_set_audio_sample_batch", set_audio_sample_batch);
        ok &= lib.symbol("retro_set_input_poll", set_input_poll);
        ok &= lib.symbol("retro_set_input_state", set_input_state);
        ok &= lib.symbol("retro_set_controller_port_device", set_controller_port_device);
        ok &= lib.symbol("retro_reset", reset);
        ok &= lib.symbol("retro_run", run);
        ok &= lib.symbol("retro_serialize_size", serialize_size);
        ok &= lib.symbol("retro_serialize", serialize);
        ok &= lib.symbol("retro_unserialize", unserialize);
        ok &= lib.symbol("retro_cheat_reset", cheat_reset);
        ok &= lib.symbol("retro_cheat_set", cheat_set);
        ok &= lib.symbol("retro_load_game", load_game);
        lib.symbol("retro_load_game_special", load_game_special);
        ok &= lib.symbol("retro_unload_game", unload_game);
        ok &= lib.symbol("retro_get_region", get_region);
        ok &= lib.symbol("retro_get_memory_data", get_memory_data);
        ok &= lib.symbol("retro_get_memory_size", get_memory_size);
        if (!ok) {
            lib.unload();
            return false;
        }
        return true;
    }
};

static FILE* storm_fopen_utf8(const char* path, const char* mode) {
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

static bool read_file_bytes(const char* path, std::vector<uint8_t>& out) {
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

static bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data) return false;
    FILE* f = storm_fopen_utf8(path, "wb");
    if (!f) return false;
    size_t wrote = std::fwrite(data, 1, size, f);
    std::fclose(f);
    return wrote == size;
}

static std::string to_lower_str(const char* s) {
    if (!s) return {};
    std::string out(s);
    for (char& c : out) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return out;
}

static std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    return to_lower_str(s.substr(dot).c_str());
}

static std::string dirname_of(const char* path) {
    if (!path || !path[0]) return ".";
    std::string s(path);
    auto pos = s.find_last_of("/\\");
    if (pos == std::string::npos) return ".";
    if (pos == 0) return s.substr(0, 1);
    return s.substr(0, pos);
}

static std::string basename_no_ext(const char* path) {
    if (!path || !path[0]) return "N64";
    std::string s(path);
    auto slash = s.find_last_of("/\\");
    if (slash != std::string::npos) s = s.substr(slash + 1);
    auto dot = s.rfind('.');
    if (dot != std::string::npos) s = s.substr(0, dot);
    return s.empty() ? std::string("N64") : s;
}

static void ensure_dir_recursive(const std::string& dir_path) {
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

static bool file_exists_nonempty(const char* path) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    std::fclose(f);
    return sz > 0;
}

static bool is_n64_rom_ext(const std::string& ext) {
    return ext == ".z64" || ext == ".v64" || ext == ".n64" ||
           ext == ".ndd" || ext == ".d64" || ext == ".wad" ||
           ext == ".cmd" || ext == ".u3"  || ext == ".u1"  ||
           ext == ".bin" || ext == ".rom";
}

static int rom_entry_priority(const std::string& lower_name, const std::string& ext, uint32_t uncomp_sz) {
    if (ext == ".z64" || ext == ".v64" || ext == ".n64") return 100;
    if (ext == ".ndd" || ext == ".d64") return 95;
    if (ext == ".wad" || ext == ".cmd") return 90;
    if (lower_name.find("pifdata") != std::string::npos ||
        lower_name.find("normpnt") != std::string::npos ||
        lower_name.find("normslp") != std::string::npos ||
        lower_name.find("64dd_ipl") != std::string::npos ||
        lower_name == "ipl.n64" ||
        (lower_name.size() >= 8 && lower_name.compare(lower_name.size() - 8, 8, "/ipl.n64") == 0)) {
        return 0;
    }
    if (ext == ".u3" || ext == ".u1") return 80;
    if ((ext == ".rom" || ext == ".bin") && uncomp_sz >= 65536u) return 60;
    if (ext == ".rom" || ext == ".bin") return 10;
    return 0;
}

static bool extract_n64_from_zip(const std::vector<uint8_t>& zip_bytes,
                                 std::vector<uint8_t>& out_rom,
                                 std::string& out_name) {
    const uint8_t* p = zip_bytes.data();
    const size_t n = zip_bytes.size();
    size_t off = 0;
    auto rd16 = [](const uint8_t* d) -> uint16_t {
        return static_cast<uint16_t>(d[0]) | (static_cast<uint16_t>(d[1]) << 8);
    };
    auto rd32 = [](const uint8_t* d) -> uint32_t {
        return static_cast<uint32_t>(d[0]) | (static_cast<uint32_t>(d[1]) << 8) |
               (static_cast<uint32_t>(d[2]) << 16) | (static_cast<uint32_t>(d[3]) << 24);
    };

    int best_prio = 0;
    uint32_t best_size = 0;
    uint16_t best_method = 0;
    const uint8_t* best_src = nullptr;
    uint32_t best_comp_sz = 0;
    std::string best_name;

    while (off + 30 <= n) {
        if (p[off] != 0x50 || p[off + 1] != 0x4B || p[off + 2] != 0x03 || p[off + 3] != 0x04) break;
        uint16_t method = rd16(p + off + 8);
        uint32_t comp_sz = rd32(p + off + 18);
        uint32_t uncomp_sz = rd32(p + off + 22);
        uint16_t name_len = rd16(p + off + 26);
        uint16_t extra_len = rd16(p + off + 28);
        size_t hdr_end = off + 30 + name_len + extra_len;
        if (hdr_end > n || hdr_end + comp_sz > n) break;

        std::string ename(reinterpret_cast<const char*>(p + off + 30), name_len);
        std::string elower = to_lower_str(ename.c_str());
        std::string eext = to_lower_ext(ename.c_str());
        if (is_n64_rom_ext(eext) && uncomp_sz > 0 && uncomp_sz <= 128u * 1024u * 1024u &&
            (method == 0 || method == 8)) {
            int prio = rom_entry_priority(elower, eext, uncomp_sz);
            if (prio > best_prio || (prio == best_prio && prio > 0 && uncomp_sz > best_size)) {
                best_prio = prio;
                best_size = uncomp_sz;
                best_method = method;
                best_src = p + hdr_end;
                best_comp_sz = comp_sz;
                best_name = ename;
            }
        }
        off = hdr_end + comp_sz;
    }

    if (best_prio <= 0 || !best_src) return false;
    if (best_method == 0) {
        out_rom.assign(best_src, best_src + best_comp_sz);
    } else if (!storm::zip::inflate_raw(best_src, best_comp_sz, best_size, out_rom)) {
        return false;
    }
    out_name = best_name;
    return !out_rom.empty();
}

static bool load_rom_from_path(const char* path, std::vector<uint8_t>& out, std::string& out_name, int* out_was_zip = nullptr) {
    if (out_was_zip) *out_was_zip = 0;
    std::vector<uint8_t> raw;
    if (!read_file_bytes(path, raw)) return false;
    std::string ext = to_lower_ext(path);
    if (ext == ".zip") {
        if (extract_n64_from_zip(raw, out, out_name)) {
            if (out_was_zip) *out_was_zip = 1;
            return true;
        }
        return false;
    }
    out = std::move(raw);
    out_name = path;
    return true;
}

static int detect_rom_format(const uint8_t* data, size_t size, const char* name_hint) {
    if (size >= 4) {
        if (data[0] == 0x80 && data[1] == 0x37 && data[2] == 0x12 && data[3] == 0x40) return 0; // .z64 BE
        if (data[0] == 0x37 && data[1] == 0x80 && data[2] == 0x40 && data[3] == 0x12) return 1; // .v64 byteswapped
        if (data[0] == 0x40 && data[1] == 0x12 && data[2] == 0x37 && data[3] == 0x80) return 2; // .n64 LE
    }
    std::string ext = to_lower_ext(name_hint);
    if (ext == ".ndd" || ext == ".d64") return 3;
    if (ext == ".wad" || ext == ".cmd") return 4;
    if (ext == ".zip") return 5;
    if (ext == ".v64") return 1;
    if (ext == ".n64") return 2;
    return 0;
}

static void normalize_to_z64(std::vector<uint8_t>& buf, int rom_fmt) {
    if (rom_fmt == 1) {
        for (size_t i = 0; i + 1 < buf.size(); i += 2) {
            std::swap(buf[i], buf[i + 1]);
        }
    } else if (rom_fmt == 2) {
        for (size_t i = 0; i + 3 < buf.size(); i += 4) {
            std::swap(buf[i], buf[i + 3]);
            std::swap(buf[i + 1], buf[i + 2]);
        }
    }
}

static void prepare_rom_payload(std::vector<uint8_t>& buf, const std::string& name_hint) {
    if (buf.empty()) return;
    std::string ext = to_lower_ext(name_hint.c_str());
    if (ext == ".ndd" || ext == ".d64") return;
    if ((buf.size() % 4) != 0) {
        buf.resize((buf.size() + 3u) & ~size_t(3u), 0);
    }
    int fmt = detect_rom_format(buf.data(), buf.size(), name_hint.c_str());
    if (fmt == 1 || fmt == 2) {
        normalize_to_z64(buf, fmt);
    }
}

static int detect_n64_platform(const uint8_t* data, size_t size, const char* name_hint, int was_zip) {
    (void)was_zip;
    std::string lower = to_lower_str(name_hint);
    std::string ext = to_lower_ext(name_hint);

    if (ext == ".ndd" || ext == ".d64" || lower.find("64dd") != std::string::npos ||
        lower.find("nintendo 64dd") != std::string::npos ||
        (size >= 16 && std::memcmp(data, "NINTENDO64DD", 12) == 0)) {
        return STORM_PLATFORM_N64DD;
    }
    if (ext == ".wad" || ext == ".cmd" || lower.find("ique") != std::string::npos ||
        lower.find("(china)") != std::string::npos || lower.find("[ique]") != std::string::npos) {
        return STORM_PLATFORM_IQUE;
    }
    if (ext == ".u3" || ext == ".u1" || lower.find("aleck") != std::string::npos ||
        lower.find("aleck64") != std::string::npos || lower.find("nus-") != std::string::npos ||
        lower.find("k11a") != std::string::npos || lower.find("mtetrisc") != std::string::npos ||
        lower.find("twins") != std::string::npos || lower.find("vivdolls") != std::string::npos ||
        lower.find("srmvs") != std::string::npos || lower.find("11beat") != std::string::npos ||
        lower.find("twcup98") != std::string::npos || lower.find("starsldr") != std::string::npos ||
        lower.find("kurikint") != std::string::npos || lower.find("revolt") != std::string::npos) {
        return STORM_PLATFORM_ALECK64;
    }
    return STORM_PLATFORM_N64;
}

static void compute_md5_hex(const uint8_t* data, size_t size, char out_hex[33]) {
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
    uint64_t bit_len = static_cast<uint64_t>(size) * 8ULL;
    size_t padded = ((size + 8) / 64 + 1) * 64;
    std::vector<uint8_t> msg(padded, 0);
    if (size > 0) std::memcpy(msg.data(), data, size);
    msg[size] = 0x80;
    for (int i = 0; i < 8; ++i) {
        msg[padded - 8 + i] = static_cast<uint8_t>((bit_len >> (i * 8)) & 0xFFu);
    }
    for (size_t off = 0; off < padded; off += 64) {
        uint32_t M[16];
        for (int i = 0; i < 16; ++i) {
            const uint8_t* q = msg.data() + off + i * 4;
            M[i] = static_cast<uint32_t>(q[0]) | (static_cast<uint32_t>(q[1]) << 8) |
                   (static_cast<uint32_t>(q[2]) << 16) | (static_cast<uint32_t>(q[3]) << 24);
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
    }
    uint32_t digest[4] = {a0, b0, c0, d0};
    for (int i = 0; i < 16; ++i) {
        uint8_t b = static_cast<uint8_t>((digest[i / 4] >> ((i % 4) * 8)) & 0xFFu);
        std::snprintf(out_hex + i * 2, 3, "%02x", b);
    }
    out_hex[32] = '\0';
}

static void fill_rom_info(const uint8_t* data, size_t size, const char* name_hint, int was_zip, StormN64RomInfo* out) {
    std::memset(out, 0, sizeof(*out));
    if (!data || size == 0) return;

    int fmt = detect_rom_format(data, size, name_hint);
    std::vector<uint8_t> hdr_buf(data, data + std::min<size_t>(size, 64));
    normalize_to_z64(hdr_buf, fmt);

    int plat = detect_n64_platform(hdr_buf.data(), hdr_buf.size(), name_hint, was_zip);
    out->platform = plat;
    out->rom_format = fmt;
    out->rom_size = static_cast<uint32_t>(size);
    out->crc32 = storm::calc_crc32(data, size);
    compute_md5_hex(data, size, out->md5);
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
        std::snprintf(out->game_code, sizeof(out->game_code), "N64DD");
    } else if (plat == STORM_PLATFORM_IQUE) {
        std::snprintf(out->game_code, sizeof(out->game_code), "IQUE");
    } else if (plat == STORM_PLATFORM_ALECK64) {
        std::snprintf(out->game_code, sizeof(out->game_code), "ALECK64");
    } else {
        std::snprintf(out->game_code, sizeof(out->game_code), "N64");
    }

    out->cic_chip = 6102;
    out->hw_flags |= STORM_HW_BATTERY | STORM_HW_RUMBLE_PAK;
    if (plat == STORM_PLATFORM_N64DD) out->hw_flags |= STORM_HW_64DD | STORM_HW_EXPANSION_PAK;
    if (plat == STORM_PLATFORM_IQUE) out->hw_flags |= STORM_HW_IQUE | STORM_HW_EXPANSION_PAK;
    if (plat == STORM_PLATFORM_ALECK64) out->hw_flags |= STORM_HW_ALECK64;
    if (lower.find("expansion") != std::string::npos || lower.find("majora") != std::string::npos ||
        lower.find("donkey kong 64") != std::string::npos || lower.find("perfect dark") != std::string::npos) {
        out->hw_flags |= STORM_HW_EXPANSION_PAK;
    }
}

struct ActiveCheat {
    std::string name;
    std::string code;
    bool enabled = true;
};

} // namespace

struct StormN64Context {
    std::recursive_mutex core_mu;
    StormN64Config cfg{};
    StormN64AudioConfig audio_cfg{};
    StormN64RomInfo rom_info{};

    bool rom_loaded = false;
    LibretroApi libretro{};
    std::vector<uint8_t> rom_data;
    std::string rom_virtual_name;
    std::string rom_entry_name;
    std::string staged_dd_disk_path;
    std::string staged_dd_boot_cart_path;
    unsigned dd_subsystem_id = 0x201;
    std::string ext_dir;
    std::string ext_name;
    std::string ext_ext;
    retro_game_info_ext game_info_ext{};
    std::string system_dir = ".";
    std::string save_dir = ".";
    bool vars_dirty = true;
    std::unordered_map<std::string, std::string> core_var_defaults;

    // HW OpenGL/GLES3 render host for GLideN64
    storm::StormHwGlHost hw_gl;
    retro_hw_render_callback hw_render{};
    bool has_hw_render = false;
    bool hw_context_reset_done = false;
    retro_rumble_interface rumble_if{};
    bool has_rumble_if = false;
    retro_disk_control_callback disk_cb{};
    retro_disk_control_ext_callback disk_ext_cb{};
    bool has_disk_cb = false;
    bool has_disk_ext_cb = false;

    // Video state
    int video_w = 640;
    int video_h = 480;
    float fps = 60.0f;
    double src_sample_rate = 44100.0;
    unsigned libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    std::vector<uint32_t> raw_rgba_buf;
    std::vector<uint32_t> pp_rgba_buf;
    std::vector<uint32_t> upscaled_rgba_buf;
    storm::VideoPostProcessor video_pp;

    // Audio & timing
    storm::AudioDsp audio_dsp;
    std::atomic<float> fast_forward{1.0f};
    int upscale_scale = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int frame_skip_counter = 0;
    int optimization_profile = STORM_OPT_BALANCED;
    bool user_rewind_custom = false;

    // Input state (4 players + Analog + Rumble + 64DD + Aleck 64)
    uint32_t player_keys[4] = {0, 0, 0, 0};
    int16_t stick_x[4] = {0, 0, 0, 0};
    int16_t stick_y[4] = {0, 0, 0, 0};
    float rumble_strength[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    int dd_flip_frames = 0;
    int dd_eject_frames = 0;
    int dd_cur_disk = 0;
    int dd_cur_side = 0;
    int dd_num_disks = 1;
    int dd_inserted = 1;
    int coin_frames = 0;

    std::vector<retro_memory_descriptor> mem_descs;
    storm::RewindRingBuffer rewind;
    std::vector<uint8_t> scratch_state;
    std::vector<uint8_t> runahead_state;
    std::vector<ActiveCheat> cheats;
    storm::MemSearchSession mem_search;
    storm::StormCompiler compiler;
    storm::StormRaState* ra_state = nullptr;
    bool hardcore_mode = false;
    bool sram_dirty = false;
    std::vector<uint8_t> last_sram_snapshot;
    char loaded_ra_hash[33] = {};
    storm::StormNetplayTransport netplay{};
    storm::StormTripleBuffer<std::vector<uint32_t>> b2_triple_buf{};
};

namespace {

static std::recursive_mutex g_libretro_mu;
static StormN64Context* g_active_ctx = nullptr;
static StormN64Context* g_loaded_ctx = nullptr;

static void retro_log_cb(enum retro_log_level /*level*/, const char* /*fmt*/, ...) {
}

static uintptr_t RETRO_CALLCONV storm_hw_get_fbo(void) {
    StormN64Context* ctx = g_active_ctx;
    return ctx ? ctx->hw_gl.fbo_id() : 0;
}

static retro_proc_address_t RETRO_CALLCONV storm_hw_get_proc_address(const char* sym) {
    StormN64Context* ctx = g_active_ctx;
    return ctx ? reinterpret_cast<retro_proc_address_t>(ctx->hw_gl.get_proc_address(sym)) : nullptr;
}

static bool RETRO_CALLCONV storm_set_rumble_state(unsigned port, enum retro_rumble_effect effect, uint16_t strength) {
    StormN64Context* ctx = g_active_ctx;
    if (!ctx || port >= 4) return false;
    (void)effect;
    ctx->rumble_strength[port] = static_cast<float>(strength) / 65535.0f;
    return true;
}

static void target_render_size(const StormN64Context* ctx, uint32_t& out_w, uint32_t& out_h) {
    int s = ctx ? std::clamp(ctx->cfg.resolution_scale, 1, 8) : 2;
    if (ctx && ctx->cfg.widescreen_16_9) {
        if (s >= 4) { out_w = 1920u; out_h = 1080u; }
        else if (s == 3) { out_w = 1280u; out_h = 720u; }
        else if (s == 2) { out_w = 960u; out_h = 540u; }
        else { out_w = 640u; out_h = 360u; }
    } else {
        out_w = static_cast<uint32_t>(320 * s);
        out_h = static_cast<uint32_t>(240 * s);
    }
}

static bool get_core_variable(StormN64Context* ctx, struct retro_variable* var) {
    if (!ctx || !var || !var->key) return false;
    const char* k = var->key;
    static thread_local char val_buf[256];

    auto set_val = [&](const char* v) -> bool {
        std::snprintf(val_buf, sizeof(val_buf), "%s", v);
        var->value = val_buf;
        return true;
    };

    if (std::strcmp(k, "mupen64plus-rdp-plugin") == 0) {
        return set_val("gliden64");
    }
    if (std::strcmp(k, "mupen64plus-rsp-plugin") == 0) {
        return set_val("hle");
    }
    if (std::strcmp(k, "mupen64plus-cpucore") == 0) {
        if (ctx->cfg.cpu_core == STORM_N64_CPU_PURE_INTERP) return set_val("pure_interpreter");
        if (ctx->cfg.cpu_core == STORM_N64_CPU_CACHED_INTERP) return set_val("cached_interpreter");
        return set_val("dynamic_recompiler");
    }
    if (std::strcmp(k, "mupen64plus-ThreadedRenderer") == 0) {
        return set_val("True");
    }
    if (std::strcmp(k, "mupen64plus-EnableFBEmulation") == 0) {
        return set_val("False");
    }
    if (std::strcmp(k, "mupen64plus-EnableNativeResFactor") == 0) {
        return set_val("0");
    }
    if (std::strcmp(k, "mupen64plus-aspect") == 0) {
        return set_val(ctx->cfg.widescreen_16_9 ? "16:9 adjusted" : "4:3");
    }
    if (std::strcmp(k, "mupen64plus-43screensize") == 0) {
        int s = std::clamp(ctx->cfg.resolution_scale, 1, 8);
        if (s >= 8) return set_val("2560x1920");
        if (s == 7) return set_val("2240x1680");
        if (s == 6) return set_val("1920x1440");
        if (s == 5) return set_val("1600x1200");
        if (s == 4) return set_val("1280x960");
        if (s == 3) return set_val("960x720");
        if (s == 2) return set_val("640x480");
        return set_val("320x240");
    }
    if (std::strcmp(k, "mupen64plus-169screensize") == 0) {
        int s = std::clamp(ctx->cfg.resolution_scale, 1, 8);
        if (s >= 4) return set_val("1920x1080");
        if (s == 3) return set_val("1280x720");
        if (s == 2) return set_val("960x540");
        return set_val("640x360");
    }
    if (std::strcmp(k, "mupen64plus-EnableHWLighting") == 0) {
        return set_val("False");
    }
    if (std::strcmp(k, "mupen64plus-alt-map") == 0) {
        return set_val("True");
    }
    if (std::strncmp(k, "mupen64plus-pak", 15) == 0 && k[15] >= '1' && k[15] <= '4') {
        int p = k[15] - '1';
        switch (ctx->cfg.controller_pak[p]) {
            case STORM_N64_PAK_MEMPAK:   return set_val("memory");
            case STORM_N64_PAK_RUMBLE:   return set_val("rumble");
            case STORM_N64_PAK_TRANSFER: return set_val("transfer");
            default:                     return set_val("none");
        }
    }
    if (std::strcmp(k, "mupen64plus-CountPerOp") == 0) {
        return set_val(ctx->cpu_overclock_pct > 100 ? "1" : "0");
    }
    if (std::strcmp(k, "mupen64plus-MaxTxCacheSize") == 0) {
        return set_val("1500");
    }
    if (std::strcmp(k, "mupen64plus-EnableTextureCache") == 0) {
        return set_val("True");
    }
    if (std::strcmp(k, "mupen64plus-EnableShadersStorage") == 0) {
        return set_val("True");
    }
    if (std::strcmp(k, "mupen64plus-HybridFilter") == 0) {
        return set_val("False");
    }
    if (std::strcmp(k, "mupen64plus-BilinearMode") == 0) {
        return set_val("standard");
    }
    if (std::strcmp(k, "mupen64plus-EnableCopyColorToRDRAM") == 0) {
        return set_val("Off");
    }
    if (std::strcmp(k, "mupen64plus-MaxHiResTxVramLimit") == 0) {
        return set_val("0");
    }
    auto it = ctx->core_var_defaults.find(k);
    if (it != ctx->core_var_defaults.end() && !it->second.empty()) {
        return set_val(it->second.c_str());
    }
    return false;
}

static bool RETRO_CALLCONV storm_environ_cb(unsigned cmd, void* data) {
    StormN64Context* ctx = g_active_ctx;
    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            auto fmt = *static_cast<const enum retro_pixel_format*>(data);
            if (fmt == RETRO_PIXEL_FORMAT_XRGB8888 || fmt == RETRO_PIXEL_FORMAT_RGB565 || fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
                if (ctx) ctx->libretro_pixfmt = fmt;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->system_dir.c_str() : ".";
            return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->save_dir.c_str() : ".";
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:
            if (!data) return false;
            return get_core_variable(ctx, static_cast<struct retro_variable*>(data));
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: {
            if (!data) return false;
            bool dirty = ctx ? ctx->vars_dirty : false;
            if (ctx) ctx->vars_dirty = false;
            *static_cast<bool*>(data) = dirty;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) *static_cast<bool*>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (data) {
                static_cast<struct retro_log_callback*>(data)->log = retro_log_cb;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:
            if (!data) return false;
#ifdef __ANDROID__
            *static_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGLES3;
#else
            *static_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGL;
#endif
            return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER: {
            if (!data || !ctx) return false;
            auto* cb = static_cast<struct retro_hw_render_callback*>(data);
            if (!ctx->hw_gl.init(cb->context_type, cb->version_major, cb->version_minor, cb->depth, cb->stencil)) {
                return false;
            }
            uint32_t target_w = 640u, target_h = 480u;
            target_render_size(ctx, target_w, target_h);
            ctx->hw_gl.ensure_fbo(target_w, target_h);
            ctx->hw_gl.clear_current();
            cb->get_current_framebuffer = storm_hw_get_fbo;
            cb->get_proc_address = storm_hw_get_proc_address;
            ctx->hw_render = *cb;
            ctx->has_hw_render = true;
            ctx->hw_context_reset_done = false;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_SUBSYSTEM_INFO: {
            if (data && ctx) {
                const auto* subs = static_cast<const struct retro_subsystem_info*>(data);
                for (const auto* s = subs; s && s->ident; ++s) {
                    if (std::strcmp(s->ident, "ndd") == 0) {
                        ctx->dd_subsystem_id = s->id;
                        break;
                    }
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            if (!data || !ctx) return false;
            const auto* av = static_cast<const struct retro_system_av_info*>(data);
            if (av->geometry.base_width > 0 && av->geometry.base_height > 0) {
                ctx->video_w = static_cast<int>(av->geometry.base_width);
                ctx->video_h = static_cast<int>(av->geometry.base_height);
            }
            if (cmd == RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO) {
                if (av->timing.fps > 1.0) ctx->fps = static_cast<float>(av->timing.fps);
                if (av->timing.sample_rate > 1000.0) ctx->src_sample_rate = av->timing.sample_rate;
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS: {
            if (!data || !ctx) return false;
            const auto* map = static_cast<const struct retro_memory_map*>(data);
            if (map->descriptors && map->num_descriptors > 0) {
                ctx->mem_descs.assign(map->descriptors, map->descriptors + map->num_descriptors);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_GET_GAME_INFO_EXT:
            if (!data || !ctx) return false;
            *static_cast<const struct retro_game_info_ext**>(data) = &ctx->game_info_ext;
            return true;
        case RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE:
            if (!data || !ctx) return false;
            static_cast<struct retro_rumble_interface*>(data)->set_rumble_state = storm_set_rumble_state;
            ctx->has_rumble_if = true;
            return true;
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
            if (data && ctx) {
                ctx->disk_cb = *static_cast<const struct retro_disk_control_callback*>(data);
                ctx->has_disk_cb = true;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
            if (data && ctx) {
                ctx->disk_ext_cb = *static_cast<const struct retro_disk_control_ext_callback*>(data);
                ctx->has_disk_ext_cb = true;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_VARIABLES: {
            if (data && ctx) {
                const auto* vars = static_cast<const struct retro_variable*>(data);
                for (const auto* v = vars; v && v->key; ++v) {
                    if (!v->value) continue;
                    const char* semi = std::strchr(v->value, ';');
                    const char* start = semi ? semi + 1 : v->value;
                    while (*start == ' ' || *start == '\t') ++start;
                    const char* pipe = std::strchr(start, '|');
                    std::string def_val = pipe ? std::string(start, pipe - start) : std::string(start);
                    if (!def_val.empty()) {
                        ctx->core_var_defaults[v->key] = def_val;
                    }
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL: {
            if (data && ctx) {
                const struct retro_core_option_definition* defs =
                    (cmd == RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL)
                        ? static_cast<const struct retro_core_options_intl*>(data)->us
                        : static_cast<const struct retro_core_option_definition*>(data);
                for (const auto* d = defs; d && d->key; ++d) {
                    const char* def_val = (d->default_value && d->default_value[0])
                        ? d->default_value
                        : d->values[0].value;
                    if (def_val && def_val[0]) {
                        ctx->core_var_defaults[d->key] = def_val;
                    }
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL: {
            if (data && ctx) {
                const struct retro_core_options_v2* v2 =
                    (cmd == RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL)
                        ? static_cast<const struct retro_core_options_v2_intl*>(data)->us
                        : static_cast<const struct retro_core_options_v2*>(data);
                const struct retro_core_option_v2_definition* defs = v2 ? v2->definitions : nullptr;
                for (const auto* d = defs; d && d->key; ++d) {
                    const char* def_val = (d->default_value && d->default_value[0])
                        ? d->default_value
                        : d->values[0].value;
                    if (def_val && def_val[0]) {
                        ctx->core_var_defaults[d->key] = def_val;
                    }
                }
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CONTENT_INFO_OVERRIDE:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
            return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            if (data) *static_cast<unsigned*>(data) = 2;
            return true;
        default:
            return false;
    }
}

static void RETRO_CALLCONV storm_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch) {
    StormN64Context* ctx = g_active_ctx;
    if (!ctx || !data || width == 0 || height == 0) return;
    ctx->video_w = static_cast<int>(width);
    ctx->video_h = static_cast<int>(height);

    if (data == RETRO_HW_FRAME_BUFFER_VALID) {
        if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
            ctx->hw_gl.read_framebuffer_rgba(width, height, ctx->raw_rgba_buf, ctx->hw_render.bottom_left_origin);
        }
        return;
    }

    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    ctx->raw_rgba_buf.resize(total);
    uint32_t* dst = ctx->raw_rgba_buf.data();

    if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_XRGB8888) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint32_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint32_t p = srow[x];
                drow[x] = 0xFF000000u | ((p & 0xFFu) << 16) | (p & 0x0000FF00u) | ((p >> 16) & 0xFFu);
            }
        }
    } else if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_RGB565) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = srow[x];
                uint32_t r = ((p >> 11) & 0x1Fu) * 255u / 31u;
                uint32_t g = ((p >> 5) & 0x3Fu) * 255u / 63u;
                uint32_t b = (p & 0x1Fu) * 255u / 31u;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    } else {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = srow[x];
                uint32_t r = ((p >> 10) & 0x1Fu) * 255u / 31u;
                uint32_t g = ((p >> 5) & 0x1Fu) * 255u / 31u;
                uint32_t b = (p & 0x1Fu) * 255u / 31u;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    }
}

static size_t RETRO_CALLCONV storm_audio_sample_batch_cb(const int16_t* data, size_t frames) {
    StormN64Context* ctx = g_active_ctx;
    if (ctx && data && frames > 0) {
        ctx->audio_dsp.push_source_frames(data, static_cast<int>(frames), ctx->src_sample_rate, ctx->audio_cfg);
    }
    return frames;
}

static void RETRO_CALLCONV storm_audio_sample_cb(int16_t left, int16_t right) {
    int16_t buf[2] = {left, right};
    storm_audio_sample_batch_cb(buf, 1);
}

static void RETRO_CALLCONV storm_input_poll_cb(void) {
}

static uint16_t map_storm_keys_to_retro_mask(const StormN64Context* ctx, unsigned port) {
    if (!ctx || port >= 4) return 0;
    uint32_t k = ctx->player_keys[port];
    uint16_t mask = 0;
    // Matches mupen64plus-alt-map = True (independent C-buttons + L/R/Z)
    if (k & STORM_KEY_A)       mask |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
    if (k & STORM_KEY_B)       mask |= (1u << RETRO_DEVICE_ID_JOYPAD_Y);
    if (k & STORM_KEY_Z)       mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L2);
    if (k & STORM_KEY_START)   mask |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
    if (k & STORM_KEY_L)       mask |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
    if (k & STORM_KEY_R)       mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R2);
    if (k & STORM_KEY_UP)      mask |= (1u << RETRO_DEVICE_ID_JOYPAD_UP);
    if (k & STORM_KEY_DOWN)    mask |= (1u << RETRO_DEVICE_ID_JOYPAD_DOWN);
    if (k & STORM_KEY_LEFT)    mask |= (1u << RETRO_DEVICE_ID_JOYPAD_LEFT);
    if (k & STORM_KEY_RIGHT)   mask |= (1u << RETRO_DEVICE_ID_JOYPAD_RIGHT);
    if (k & STORM_KEY_C_RIGHT) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R);
    if (k & STORM_KEY_C_LEFT)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L);
    if (k & STORM_KEY_C_DOWN)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_A);
    if (k & STORM_KEY_C_UP)    mask |= (1u << RETRO_DEVICE_ID_JOYPAD_X);
    if (port == 0 && ((k & STORM_KEY_ALECK_COIN) || ctx->coin_frames > 0)) {
        if (ctx->rom_info.platform == STORM_PLATFORM_ALECK64) {
            mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L2);
        } else {
            mask |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
        }
    }
    return mask;
}

static int16_t RETRO_CALLCONV storm_input_state_cb(unsigned port, unsigned device, unsigned index, unsigned id) {
    StormN64Context* ctx = g_active_ctx;
    if (!ctx || port >= 4) return 0;
    if (device == RETRO_DEVICE_JOYPAD) {
        uint16_t m = map_storm_keys_to_retro_mask(ctx, port);
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(m);
        if (id < 16) return (m & (1u << id)) ? 1 : 0;
        return 0;
    }
    if (device == RETRO_DEVICE_ANALOG) {
        if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) {
            // Allow D-Pad to drive Analog Stick when stick is neutral (fixes D-Pad responsiveness in N64 & 64DD games)
            if (id == RETRO_DEVICE_ID_ANALOG_X) {
                if (ctx->stick_x[port] != 0) return ctx->stick_x[port];
                if (ctx->player_keys[port] & STORM_KEY_LEFT)  return -28000;
                if (ctx->player_keys[port] & STORM_KEY_RIGHT) return  28000;
                return 0;
            }
            if (id == RETRO_DEVICE_ID_ANALOG_Y) {
                if (ctx->stick_y[port] != 0) return ctx->stick_y[port];
                if (ctx->player_keys[port] & STORM_KEY_UP)   return -28000;
                if (ctx->player_keys[port] & STORM_KEY_DOWN) return  28000;
                return 0;
            }
        } else if (index == RETRO_DEVICE_INDEX_ANALOG_RIGHT) {
            uint32_t k = ctx->player_keys[port];
            if (id == RETRO_DEVICE_ID_ANALOG_X) {
                if (k & STORM_KEY_C_RIGHT) return 32767;
                if (k & STORM_KEY_C_LEFT) return -32767;
            }
            if (id == RETRO_DEVICE_ID_ANALOG_Y) {
                if (k & STORM_KEY_C_DOWN) return 32767;
                if (k & STORM_KEY_C_UP) return -32767;
            }
        }
        return 0;
    }
    if (device == RETRO_DEVICE_MOUSE && port == 0) {
        uint32_t k = ctx->player_keys[0];
        if (id == RETRO_DEVICE_ID_MOUSE_X) {
            int dx = static_cast<int>(ctx->stick_x[0]) / 2400;
            if (k & STORM_KEY_RIGHT) dx += 6;
            if (k & STORM_KEY_LEFT)  dx -= 6;
            return static_cast<int16_t>(std::clamp(dx, -24, 24));
        }
        if (id == RETRO_DEVICE_ID_MOUSE_Y) {
            int dy = static_cast<int>(ctx->stick_y[0]) / 2400;
            if (k & STORM_KEY_DOWN) dy += 6;
            if (k & STORM_KEY_UP)   dy -= 6;
            return static_cast<int16_t>(std::clamp(dy, -24, 24));
        }
        if (id == RETRO_DEVICE_ID_MOUSE_LEFT)  return (k & (STORM_KEY_A | STORM_KEY_Z)) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_RIGHT) return (k & STORM_KEY_B) ? 1 : 0;
        return 0;
    }
    return 0;
}

static void bind_fastmem_regions(StormN64Context* ctx) {
    ctx->compiler.fastmem().invalidate();
    if (!ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return;
    void* ram = ctx->libretro.get_memory_data(RETRO_MEMORY_SYSTEM_RAM);
    size_t ram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (ram && ram_sz > 0) ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_0, ram, ram_sz);
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0) ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_1, sram, sram_sz);
    if (!ctx->rom_data.empty()) ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_5, ctx->rom_data.data(), ctx->rom_data.size());
}

static void reapply_cheats(StormN64Context* ctx) {
    if (!ctx || !ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return;
    ctx->libretro.cheat_reset();
    if (ctx->hardcore_mode) return;
    unsigned idx = 0;
    for (const auto& ch : ctx->cheats) {
        if (!ch.enabled) continue;
        auto lines = storm::parse_and_normalize_cheat_lines(ch.code.c_str(), ctx->rom_info.platform);
        for (const auto& line : lines) {
            ctx->libretro.cheat_set(idx++, true, line.code.c_str());
        }
    }
}

static void stage_dd_ipl_if_needed(StormN64Context* ctx) {
    if (!ctx || ctx->system_dir.empty() || ctx->system_dir == ".") return;
    std::string mupen_dir = ctx->system_dir + "/Mupen64plus";
    std::string ipl_dst = mupen_dir + "/IPL.n64";
    if (file_exists_nonempty(ipl_dst.c_str())) return;

    const char* candidates[4] = {
        ctx->cfg.bios_64dd_ipl_path[0] ? ctx->cfg.bios_64dd_ipl_path : nullptr,
        nullptr,
        nullptr,
        nullptr
    };
    std::string c1 = ctx->system_dir + "/64DD_IPL.bin";
    std::string c2 = ctx->system_dir + "/64dd/64DD_IPL_JPN_v1.2.bin";
    std::string c3 = ctx->system_dir + "/64dd/64DD_IPL_USA.bin";
    candidates[1] = c1.c_str();
    candidates[2] = c2.c_str();
    candidates[3] = c3.c_str();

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

static std::string find_paired_dd_cart_path(const std::string& disk_virtual_path) {
    if (disk_virtual_path.empty()) return {};
    std::string dir = dirname_of(disk_virtual_path.c_str());
    std::string stem = basename_no_ext(disk_virtual_path.c_str());
    const char* suffixes[] = { ".z64", ".n64", ".v64" };
    // Direct cart alongside disk: e.g., game.z64.ndd -> game.z64 or stem.z64
    for (const char* ext : suffixes) {
        std::string cand = dir + "/" + stem + ext;
        if (file_exists_nonempty(cand.c_str())) return cand;
    }
    // Strip ".z64"/".v64"/".n64" if disk was named foo.z64.ndd
    if (disk_virtual_path.size() > 4) {
        std::string without_ndd = disk_virtual_path.substr(0, disk_virtual_path.size() - 4);
        if (file_exists_nonempty(without_ndd.c_str())) return without_ndd;
    }
    return {};
}

static bool build_standalone_dd_boot_stub(const StormN64Context* ctx, const std::string& out_stub_path) {
    if (!ctx || out_stub_path.empty()) return false;
    std::string ipl_path = ctx->system_dir + "/Mupen64plus/IPL.n64";
    std::vector<uint8_t> ipl;
    if (!read_file_bytes(ipl_path.c_str(), ipl) || ipl.size() < 0x1000u) {
        if (!ctx->cfg.bios_64dd_ipl_path[0] || !read_file_bytes(ctx->cfg.bios_64dd_ipl_path, ipl) || ipl.size() < 0x1000u) {
            return false;
        }
    }
    // Normalize IPL header + IPL3 (first 4096 bytes) to big-endian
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
    // Z64 header signature so open_rom() accepts it, while CIC-8303 IPL3 boots MM_DD_ROM
    stub[0] = 0x80;
    stub[1] = 0x37;
    stub[2] = 0x12;
    stub[3] = 0x40;
    return write_file_bytes(out_stub_path.c_str(), stub.data(), stub.size());
}

static void cleanup_staged_dd_files(StormN64Context* ctx) {
    if (!ctx) return;
    if (!ctx->staged_dd_disk_path.empty()) {
        std::remove(ctx->staged_dd_disk_path.c_str());
        ctx->staged_dd_disk_path.clear();
    }
    if (!ctx->staged_dd_boot_cart_path.empty()) {
        std::remove(ctx->staged_dd_boot_cart_path.c_str());
        ctx->staged_dd_boot_cart_path.clear();
    }
}

static void unload_backend_locked(StormN64Context* ctx) {
    if (!ctx) return;
    if (ctx->rom_loaded && ctx->libretro.lib.is_loaded()) {
        g_active_ctx = ctx;
        if (ctx->has_hw_render && ctx->hw_context_reset_done && ctx->hw_render.context_destroy && ctx->hw_gl.is_ready()) {
            if (ctx->hw_gl.make_current()) {
                ctx->hw_render.context_destroy();
            }
            ctx->hw_gl.clear_current();
        }
        ctx->libretro.unload_game();
        ctx->libretro.deinit();
        if (g_loaded_ctx == ctx) g_loaded_ctx = nullptr;
    }
    ctx->hw_gl.clear_current();
    ctx->hw_gl.destroy();
    cleanup_staged_dd_files(ctx);
    ctx->has_hw_render = false;
    ctx->hw_context_reset_done = false;
    ctx->rom_loaded = false;
    ctx->mem_descs.clear();
    ctx->compiler.fastmem().invalidate();
    ctx->rewind.reset();
    ctx->video_pp.reset();
    ctx->audio_dsp.reset();
    ctx->runahead_state.clear();
    ctx->last_sram_snapshot.clear();
    ctx->sram_dirty = false;
    ctx->loaded_ra_hash[0] = '\0';
}

static int init_backend_with_rom_locked(StormN64Context* ctx, int was_zip = 0) {
    if (!ctx || ctx->rom_data.empty()) return -1;
    if (!ctx->libretro.load()) return -2;

    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (g_loaded_ctx && g_loaded_ctx != ctx) {
        unload_backend_locked(g_loaded_ctx);
    }
    if (ctx->rom_loaded) {
        unload_backend_locked(ctx);
    }

    int mode = storm_n64_resolve_compiler_mode(ctx->cfg.compiler_mode);
    ctx->compiler.configure(true, mode);

    std::string detect_hint = ctx->rom_virtual_name;
    if (!ctx->rom_entry_name.empty()) {
        detect_hint += "/" + ctx->rom_entry_name;
    }
    prepare_rom_payload(ctx->rom_data, !ctx->rom_entry_name.empty() ? ctx->rom_entry_name : ctx->rom_virtual_name);
    fill_rom_info(ctx->rom_data.data(), ctx->rom_data.size(), detect_hint.c_str(), was_zip, &ctx->rom_info);
    if (ctx->cfg.bios_64dd_ipl_path[0]) {
        ctx->system_dir = dirname_of(ctx->cfg.bios_64dd_ipl_path);
    } else if (ctx->cfg.bios_aleck64_path[0]) {
        ctx->system_dir = dirname_of(ctx->cfg.bios_aleck64_path);
    } else if (!ctx->rom_virtual_name.empty() && ctx->rom_virtual_name.find_first_of("/\\") != std::string::npos) {
        ctx->system_dir = dirname_of(ctx->rom_virtual_name.c_str());
    }
    stage_dd_ipl_if_needed(ctx);

    g_active_ctx = ctx;
    ctx->vars_dirty = true;
    ctx->libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    ctx->has_hw_render = false;
    ctx->hw_context_reset_done = false;
    ctx->dd_subsystem_id = 0x201;

    ctx->libretro.set_environment(storm_environ_cb);
    ctx->libretro.set_video_refresh(storm_video_refresh_cb);
    ctx->libretro.set_audio_sample(storm_audio_sample_cb);
    ctx->libretro.set_audio_sample_batch(storm_audio_sample_batch_cb);
    ctx->libretro.set_input_poll(storm_input_poll_cb);
    ctx->libretro.set_input_state(storm_input_state_cb);
    ctx->libretro.init();

    ctx->ext_dir = dirname_of(ctx->rom_virtual_name.c_str());
    ctx->ext_name = basename_no_ext(ctx->rom_virtual_name.c_str());
    ctx->ext_ext = to_lower_ext(!ctx->rom_entry_name.empty() ? ctx->rom_entry_name.c_str() : ctx->rom_virtual_name.c_str());
    if (!ctx->ext_ext.empty() && ctx->ext_ext[0] == '.') ctx->ext_ext.erase(0, 1);

    std::memset(&ctx->game_info_ext, 0, sizeof(ctx->game_info_ext));
    ctx->game_info_ext.full_path = ctx->rom_virtual_name.c_str();
    ctx->game_info_ext.dir = ctx->ext_dir.c_str();
    ctx->game_info_ext.name = ctx->ext_name.c_str();
    ctx->game_info_ext.ext = ctx->ext_ext.c_str();
    ctx->game_info_ext.data = ctx->rom_data.data();
    ctx->game_info_ext.size = ctx->rom_data.size();

    struct retro_game_info ginfo{};
    ginfo.path = ctx->rom_virtual_name.c_str();
    ginfo.data = ctx->rom_data.data();
    ginfo.size = ctx->rom_data.size();

    bool loaded = false;
    std::string ext_lower = "." + ctx->ext_ext;
    if (ctx->rom_info.platform == STORM_PLATFORM_N64DD && (ext_lower == ".ndd" || ext_lower == ".d64") &&
        ctx->libretro.load_game_special && ctx->dd_subsystem_id != 0) {
        std::string work_dir = (!ctx->save_dir.empty() && ctx->save_dir != ".") ? ctx->save_dir : ctx->system_dir;
        if (work_dir.empty() || work_dir == ".") work_dir = ctx->ext_dir;
        ensure_dir_recursive(work_dir);

        std::string disk_path = (!was_zip && file_exists_nonempty(ctx->rom_virtual_name.c_str()))
            ? ctx->rom_virtual_name
            : (work_dir + "/storm_dd_active.ndd");
        if (disk_path != ctx->rom_virtual_name) {
            if (write_file_bytes(disk_path.c_str(), ctx->rom_data.data(), ctx->rom_data.size())) {
                ctx->staged_dd_disk_path = disk_path;
            }
        }
        std::string cart_path = find_paired_dd_cart_path(ctx->rom_virtual_name);
        if (cart_path.empty()) {
            std::string stub_path = work_dir + "/storm_dd_boot_stub.z64";
            if (build_standalone_dd_boot_stub(ctx, stub_path)) {
                ctx->staged_dd_boot_cart_path = stub_path;
                cart_path = stub_path;
            }
        }
        if (!cart_path.empty() && file_exists_nonempty(disk_path.c_str())) {
            struct retro_game_info dd_info[2] = {};
            dd_info[0].path = disk_path.c_str();
            dd_info[1].path = cart_path.c_str();
            loaded = ctx->libretro.load_game_special(ctx->dd_subsystem_id, dd_info, 2);
        }
    }

    if (!loaded) {
        loaded = ctx->libretro.load_game(&ginfo);
    }

    if (!loaded) {
        ctx->hw_gl.clear_current();
        ctx->libretro.deinit();
        ctx->hw_gl.destroy();
        cleanup_staged_dd_files(ctx);
        return -3;
    }

    struct retro_system_av_info av{};
    ctx->libretro.get_system_av_info(&av);
    if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
        ctx->video_w = static_cast<int>(av.geometry.base_width);
        ctx->video_h = static_cast<int>(av.geometry.base_height);
    } else {
        uint32_t tw = 640u, th = 480u;
        target_render_size(ctx, tw, th);
        ctx->video_w = static_cast<int>(tw);
        ctx->video_h = static_cast<int>(th);
    }
    if (av.timing.fps > 1.0) ctx->fps = static_cast<float>(av.timing.fps);
    if (av.timing.sample_rate > 1000.0) ctx->src_sample_rate = av.timing.sample_rate;

    // Defer hw_render.context_reset() to first storm_n64_run_frame() on the actual emu thread!
    if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
        ctx->hw_gl.clear_current();
    }

    bool use_dd_mouse = false;
    if (ctx->rom_info.platform == STORM_PLATFORM_N64DD) {
        std::string low = to_lower_str(ctx->rom_virtual_name.c_str());
        if (low.find("mario artist") != std::string::npos || low.find("paint studio") != std::string::npos ||
            low.find("talent studio") != std::string::npos || low.find("polygon studio") != std::string::npos ||
            low.find("communication") != std::string::npos || low.find("simcity") != std::string::npos) {
            use_dd_mouse = true;
        }
    }
    for (unsigned p = 0; p < 4; ++p) {
        ctx->libretro.set_controller_port_device(p, (p == 0 && use_dd_mouse) ? RETRO_DEVICE_MOUSE : RETRO_DEVICE_JOYPAD);
    }

    ctx->rom_loaded = true;
    g_loaded_ctx = ctx;

    bind_fastmem_regions(ctx);
    reapply_cheats(ctx);

    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);

    std::vector<uint8_t> z64_copy = ctx->rom_data;
    normalize_to_z64(z64_copy, ctx->rom_info.rom_format);
    rc_hash_generate_from_buffer(ctx->loaded_ra_hash, RC_CONSOLE_NINTENDO_64, z64_copy.data(), z64_copy.size());

    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0) {
        const auto* sp = static_cast<const uint8_t*>(sram);
        ctx->last_sram_snapshot.assign(sp, sp + sram_sz);
    } else {
        ctx->last_sram_snapshot.clear();
    }
    ctx->sram_dirty = false;
    return 0;
}

} // namespace

extern "C" {

STORM_N64_API const char* storm_n64_version(void) {
    return STORM_N64_VERSION_STRING;
}

STORM_N64_API StormN64Context* storm_n64_create(void) {
    auto* ctx = new StormN64Context();
    storm_n64_get_default_config(&ctx->cfg);
    ctx->audio_cfg.highpass_mode = ctx->cfg.audio_highpass_mode;
    ctx->audio_cfg.interp_mode = ctx->cfg.audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = ctx->cfg.channel_volumes[i];
    ctx->audio_cfg.master_volume = ctx->cfg.master_volume;
    ctx->audio_cfg.dynamic_rate_control = ctx->cfg.dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = ctx->cfg.drc_max_skew;
    ctx->audio_cfg.target_sample_rate = 48000;
    ctx->ra_state = storm::ra_create();
    ctx->compiler.configure(true, storm_n64_resolve_compiler_mode(ctx->cfg.compiler_mode));
    return ctx;
}

STORM_N64_API void storm_n64_destroy(StormN64Context* ctx) {
    if (!ctx) return;
    {
        std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        ctx->netplay.stop();
        unload_backend_locked(ctx);
        if (ctx->ra_state) {
            storm::ra_destroy(ctx->ra_state);
            ctx->ra_state = nullptr;
        }
    }
    delete ctx;
}

STORM_N64_API void storm_n64_reset(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return;
    g_active_ctx = ctx;
    if (ctx->has_hw_render) ctx->hw_gl.make_current();
    ctx->libretro.reset();
    ctx->rewind.reset();
    ctx->audio_dsp.reset();
    ctx->video_pp.reset();
}

STORM_N64_API void storm_n64_get_default_config(StormN64Config* out_cfg) {
    if (!out_cfg) return;
    std::memset(out_cfg, 0, sizeof(*out_cfg));
    out_cfg->compiler_mode = STORM_COMPILER_BALANCED;
    out_cfg->region_mode = STORM_REGION_AUTO;
    out_cfg->rdp_plugin = STORM_N64_RDP_GLIDEN64;
    out_cfg->cpu_core = STORM_N64_CPU_AUTO;
    out_cfg->resolution_scale = 2;
    out_cfg->enable_expansion_pak = 1;
    out_cfg->controller_pak[0] = STORM_N64_PAK_MEMPAK;
    out_cfg->controller_pak[1] = STORM_N64_PAK_NONE;
    out_cfg->controller_pak[2] = STORM_N64_PAK_NONE;
    out_cfg->controller_pak[3] = STORM_N64_PAK_NONE;
    out_cfg->widescreen_16_9 = 0;
    out_cfg->threaded_renderer = 0;
    out_cfg->fsr_mode = 2; // FSR 3.1
    out_cfg->fsr_quality = STORM_FSR_SUPER_QUALITY; // 80% default
    out_cfg->color_correction_mode = STORM_COLOR_CORRECTION_DISABLED;
    out_cfg->video_filter = STORM_VIDEO_FILTER_FSR3;
    out_cfg->audio_highpass_mode = STORM_AUDIO_HIGHPASS_ACCURATE;
    out_cfg->audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
    for (int i = 0; i < 6; ++i) out_cfg->channel_volumes[i] = 1.0f;
    out_cfg->master_volume = 1.0f;
    out_cfg->run_ahead_frames = 0;
    out_cfg->rewind_enabled = 1;
    out_cfg->rewind_buffer_mb = 32;
    out_cfg->rewind_interval = 2;
    out_cfg->dynamic_rate_control = 1;
    out_cfg->drc_max_skew = 0.005f;
    out_cfg->optimization_profile = STORM_OPT_BALANCED;
}

STORM_N64_API int storm_n64_set_config(StormN64Context* ctx, const StormN64Config* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->cfg = *cfg;
    ctx->vars_dirty = true;
    ctx->audio_cfg.highpass_mode = cfg->audio_highpass_mode;
    ctx->audio_cfg.interp_mode = cfg->audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = cfg->channel_volumes[i];
    ctx->audio_cfg.master_volume = cfg->master_volume;
    ctx->audio_cfg.dynamic_rate_control = cfg->dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = cfg->drc_max_skew;
    ctx->compiler.configure(true, storm_n64_resolve_compiler_mode(cfg->compiler_mode));
    if (!ctx->user_rewind_custom) {
        ctx->rewind.configure(cfg->rewind_enabled != 0 && !ctx->hardcore_mode, cfg->rewind_buffer_mb, cfg->rewind_interval);
    }
    return 0;
}

STORM_N64_API int storm_n64_set_audio_config(StormN64Context* ctx, const StormN64AudioConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->audio_cfg = *cfg;
    if (ctx->audio_cfg.target_sample_rate <= 0) ctx->audio_cfg.target_sample_rate = 48000;
    return 0;
}

STORM_N64_API int storm_n64_load_rom_file(StormN64Context* ctx, const char* rom_path) {
    if (!ctx || !rom_path) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::vector<uint8_t> buf;
    std::string vname;
    int was_zip = 0;
    if (!load_rom_from_path(rom_path, buf, vname, &was_zip)) return -1;
    ctx->rom_data = std::move(buf);
    ctx->rom_virtual_name = rom_path;
    ctx->rom_entry_name = vname;
    return init_backend_with_rom_locked(ctx, was_zip);
}

STORM_N64_API int storm_n64_load_rom_buffer(StormN64Context* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    const auto* bytes = static_cast<const uint8_t*>(data);
    int was_zip = 0;
    if (size >= 4 && bytes[0] == 0x50 && bytes[1] == 0x4B && bytes[2] == 0x03 && bytes[3] == 0x04) {
        std::vector<uint8_t> raw(bytes, bytes + size);
        std::string ename;
        if (extract_n64_from_zip(raw, ctx->rom_data, ename)) {
            was_zip = 1;
            ctx->rom_virtual_name = (virtual_name && virtual_name[0]) ? virtual_name : ename;
            ctx->rom_entry_name = ename;
            return init_backend_with_rom_locked(ctx, was_zip);
        }
    }
    ctx->rom_data.assign(bytes, bytes + size);
    ctx->rom_virtual_name = (virtual_name && virtual_name[0]) ? virtual_name : "game.z64";
    ctx->rom_entry_name = ctx->rom_virtual_name;
    return init_backend_with_rom_locked(ctx, was_zip);
}

STORM_N64_API void storm_n64_unload_rom(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    unload_backend_locked(ctx);
}

STORM_N64_API int storm_n64_inspect_rom_file(const char* rom_path, StormN64RomInfo* out_info) {
    if (!rom_path || !out_info) return -1;
    std::vector<uint8_t> buf;
    std::string vname;
    int was_zip = 0;
    if (!load_rom_from_path(rom_path, buf, vname, &was_zip)) return -1;
    std::string hint = std::string(rom_path) + (vname.empty() ? std::string() : ("/" + vname));
    fill_rom_info(buf.data(), buf.size(), hint.c_str(), was_zip, out_info);
    return 0;
}

STORM_N64_API int storm_n64_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormN64RomInfo* out_info) {
    if (!data || size == 0 || !out_info) return -1;
    const auto* bytes = static_cast<const uint8_t*>(data);
    int was_zip = 0;
    if (size >= 4 && bytes[0] == 0x50 && bytes[1] == 0x4B && bytes[2] == 0x03 && bytes[3] == 0x04) {
        std::vector<uint8_t> raw(bytes, bytes + size);
        std::vector<uint8_t> extracted;
        std::string ename;
        if (extract_n64_from_zip(raw, extracted, ename)) {
            std::string hint = (virtual_name && virtual_name[0])
                ? (std::string(virtual_name) + "/" + ename)
                : ename;
            fill_rom_info(extracted.data(), extracted.size(), hint.c_str(), 1, out_info);
            return 0;
        }
    }
    std::string hint = (virtual_name && virtual_name[0]) ? virtual_name : "game.z64";
    fill_rom_info(bytes, size, hint.c_str(), was_zip, out_info);
    return 0;
}

STORM_N64_API int storm_n64_get_rom_info(const StormN64Context* ctx, StormN64RomInfo* out_info) {
    if (!ctx || !out_info || !ctx->rom_loaded) return -1;
    *out_info = ctx->rom_info;
    return 0;
}

STORM_N64_API int storm_n64_apply_patch_file(StormN64Context* ctx, const char* patch_path) {
    if (!ctx || !patch_path || ctx->rom_data.empty()) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::vector<uint8_t> patch;
    if (!read_file_bytes(patch_path, patch)) return -1;
    std::vector<uint8_t> out_rom;
    if (!storm::apply_soft_patch(ctx->rom_data.data(), ctx->rom_data.size(), patch.data(), patch.size(), out_rom)) return -1;
    ctx->rom_data = std::move(out_rom);
    return init_backend_with_rom_locked(ctx);
}

STORM_N64_API int storm_n64_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                               const void* patch_data, size_t patch_size,
                                               uint8_t** out_patched, size_t* out_size) {
    if (!rom_data || !patch_data || !out_patched || !out_size) return -1;
    std::vector<uint8_t> out_rom;
    if (!storm::apply_soft_patch(static_cast<const uint8_t*>(rom_data), rom_size,
                                 static_cast<const uint8_t*>(patch_data), patch_size, out_rom)) {
        return -1;
    }
    uint8_t* p = static_cast<uint8_t*>(std::malloc(out_rom.size()));
    if (!p) return -1;
    std::memcpy(p, out_rom.data(), out_rom.size());
    *out_patched = p;
    *out_size = out_rom.size();
    return 0;
}

STORM_N64_API void storm_n64_free_buffer(void* ptr) {
    std::free(ptr);
}

STORM_N64_API void storm_n64_set_keys(StormN64Context* ctx, uint32_t mask) {
    if (!ctx) return;
    ctx->player_keys[0] = mask;
    if (mask & STORM_KEY_POWER) storm_n64_reset(ctx);
}

STORM_N64_API void storm_n64_set_player_keys(StormN64Context* ctx, int player_0_to_3, uint32_t mask) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->player_keys[player_0_to_3] = mask;
}

STORM_N64_API void storm_n64_set_player_analog(StormN64Context* ctx, int player_0_to_3, int16_t stick_x, int16_t stick_y) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->stick_x[player_0_to_3] = stick_x;
    ctx->stick_y[player_0_to_3] = stick_y;
}

STORM_N64_API void storm_n64_set_player_pak(StormN64Context* ctx, int player_0_to_3, int pak_mode) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->cfg.controller_pak[player_0_to_3] = pak_mode;
    ctx->vars_dirty = true;
}

STORM_N64_API float storm_n64_get_rumble_strength(const StormN64Context* ctx, int player_0_to_3) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return 0.0f;
    return ctx->rumble_strength[player_0_to_3];
}

STORM_N64_API void storm_n64_dd_flip_side(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->dd_flip_frames = 10;
    ctx->dd_cur_side ^= 1;
    if (ctx->has_disk_cb && ctx->disk_cb.get_num_images && ctx->disk_cb.set_image_index) {
        unsigned n = ctx->disk_cb.get_num_images();
        if (n > 1) {
            unsigned next = (ctx->disk_cb.get_image_index() + 1) % n;
            ctx->disk_cb.set_eject_state(true);
            ctx->disk_cb.set_image_index(next);
            ctx->disk_cb.set_eject_state(false);
            ctx->dd_cur_disk = static_cast<int>(next);
        }
    }
}

STORM_N64_API void storm_n64_dd_eject_insert(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->dd_eject_frames = 10;
    ctx->dd_inserted = ctx->dd_inserted ? 0 : 1;
    if (ctx->has_disk_cb && ctx->disk_cb.set_eject_state) {
        ctx->disk_cb.set_eject_state(ctx->dd_inserted == 0);
    }
}

STORM_N64_API int storm_n64_dd_mount_disk_file(StormN64Context* ctx, const char* ndd_path) {
    if (!ctx || !ndd_path || !ndd_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::snprintf(ctx->cfg.dd_disk_path, sizeof(ctx->cfg.dd_disk_path), "%s", ndd_path);
    if (ctx->has_disk_ext_cb && ctx->disk_ext_cb.replace_image_index) {
        struct retro_game_info info{};
        info.path = ndd_path;
        return ctx->disk_ext_cb.replace_image_index(0, &info) ? 0 : -1;
    }
    return 0;
}

STORM_N64_API int storm_n64_dd_get_status(const StormN64Context* ctx, int* out_disk, int* out_side, int* out_num_disks, int* out_inserted) {
    if (!ctx) return -1;
    if (out_disk) *out_disk = ctx->dd_cur_disk;
    if (out_side) *out_side = ctx->dd_cur_side;
    if (out_num_disks) *out_num_disks = ctx->dd_num_disks;
    if (out_inserted) *out_inserted = ctx->dd_inserted;
    return 0;
}

STORM_N64_API void storm_n64_insert_coin(StormN64Context* ctx, int slot) {
    if (!ctx) return;
    (void)slot;
    ctx->coin_frames = 8;
}

STORM_N64_API int storm_n64_run_frame(StormN64Context* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->libretro.lib.is_loaded()) return -1;

    auto t0 = std::chrono::steady_clock::now();
    g_active_ctx = ctx;

    if (ctx->has_hw_render && ctx->hw_gl.is_ready()) {
        if (!ctx->hw_gl.make_current()) return -1;
        uint32_t target_w = static_cast<uint32_t>(std::max(320, ctx->video_w));
        uint32_t target_h = static_cast<uint32_t>(std::max(240, ctx->video_h));
        target_render_size(ctx, target_w, target_h);
        ctx->hw_gl.ensure_fbo(target_w, target_h);
        if (!ctx->hw_context_reset_done && ctx->hw_render.context_reset) {
            ctx->hw_render.context_reset();
            ctx->hw_context_reset_done = true;
        }
    }

    int ra_frames = ctx->hardcore_mode ? 0 : std::clamp(ctx->cfg.run_ahead_frames, 0, 2);
    if (ra_frames > 0) {
        size_t sz = ctx->libretro.serialize_size();
        if (sz > 0) {
            ctx->runahead_state.resize(sz);
            if (ctx->libretro.serialize(ctx->runahead_state.data(), sz)) {
                for (int i = 0; i < ra_frames; ++i) ctx->libretro.run();
                ctx->libretro.unserialize(ctx->runahead_state.data(), sz);
            }
        }
    }

    ctx->libretro.run();

    if (ctx->dd_flip_frames > 0) --ctx->dd_flip_frames;
    if (ctx->dd_eject_frames > 0) --ctx->dd_eject_frames;
    if (ctx->coin_frames > 0) --ctx->coin_frames;

    if (!ctx->hardcore_mode && ctx->rewind.enabled() && ctx->rewind.should_capture_frame()) {
        size_t sz = ctx->libretro.serialize_size();
        if (sz > 0) {
            ctx->scratch_state.resize(sz);
            if (ctx->libretro.serialize(ctx->scratch_state.data(), sz)) {
                uint64_t blocks_scanned = 0;
                ctx->rewind.push_state(ctx->scratch_state.data(), sz, ctx->compiler.simd_active(), &blocks_scanned);
                ctx->compiler.record_rewind_blocks(blocks_scanned);
            }
        }
    }

    if (ctx->ra_state) {
        storm::ra_do_frame(ctx->ra_state, ctx);
    }

    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0 && ctx->last_sram_snapshot.size() == sram_sz) {
        if (std::memcmp(sram, ctx->last_sram_snapshot.data(), sram_sz) != 0) {
            ctx->sram_dirty = true;
            const auto* sp = static_cast<const uint8_t*>(sram);
            ctx->last_sram_snapshot.assign(sp, sp + sram_sz);
        }
    }

    auto t1 = std::chrono::steady_clock::now();
    double us = std::chrono::duration<double, std::micro>(t1 - t0).count();
    ctx->compiler.record_frame_time_us(us);
    return 0;
}

STORM_N64_API void storm_n64_set_fast_forward(StormN64Context* ctx, float mult) {
    if (!ctx) return;
    float clamped = std::clamp(mult, 1.0f, 8.0f);
    ctx->fast_forward.store(clamped, std::memory_order_release);
    ctx->audio_dsp.set_fast_forward_mult(clamped);
}

STORM_N64_API int storm_n64_get_video_info(const StormN64Context* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx) return -1;
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    if (out_fps) *out_fps = ctx->fps;
    return 0;
}

STORM_N64_API int storm_n64_copy_frame(StormN64Context* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst || ctx->raw_rgba_buf.empty() || ctx->video_w <= 0 || ctx->video_h <= 0) return -1;
    int stride = (dst_stride_px > 0) ? dst_stride_px : ctx->video_w;
    ctx->video_pp.process_frame(
        ctx->raw_rgba_buf.data(), ctx->video_w, ctx->video_h,
        ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter, false,
        dst, stride, pixel_format, ctx->compiler.simd_active());
    if (ctx->compiler.simd_active()) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_N64_API int storm_n64_get_raw_frame_rgba(const StormN64Context* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr || ctx->raw_rgba_buf.empty()) return -1;
    *out_ptr = ctx->raw_rgba_buf.data();
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    return 0;
}

STORM_N64_API int storm_n64_read_audio(StormN64Context* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_N64_API void storm_n64_set_audio_buffer_level(StormN64Context* ctx, float fill_ratio) {
    if (!ctx) return;
    ctx->audio_dsp.set_external_fill_ratio(fill_ratio);
}

STORM_N64_API void storm_n64_set_rewind_active(StormN64Context* ctx, int active) {
    if (!ctx) return;
    ctx->audio_dsp.set_rewind_active(active != 0);
}

STORM_N64_API void storm_n64_flush_rewind_audio(StormN64Context* ctx) {
    if (!ctx) return;
    ctx->audio_dsp.flush_rewind_audio();
}

STORM_N64_API int storm_n64_save_state_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    size_t sz = ctx->libretro.serialize_size();
    if (sz == 0) return -1;
    std::vector<uint8_t> buf(sz);
    g_active_ctx = ctx;
    if (!ctx->libretro.serialize(buf.data(), sz)) return -1;
    return write_file_bytes(path, buf.data(), buf.size()) ? 0 : -1;
}

STORM_N64_API int storm_n64_load_state_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    g_active_ctx = ctx;
    return ctx->libretro.unserialize(buf.data(), buf.size()) ? 0 : -1;
}

STORM_N64_API int storm_n64_save_state_buffer(StormN64Context* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    size_t sz = ctx->libretro.serialize_size();
    if (out_size) *out_size = sz;
    if (sz == 0 || !dst || capacity < sz) return -1;
    g_active_ctx = ctx;
    return ctx->libretro.serialize(dst, sz) ? 0 : -1;
}

STORM_N64_API int storm_n64_load_state_buffer(StormN64Context* ctx, const void* src, size_t size) {
    if (!ctx || !src || size == 0 || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    g_active_ctx = ctx;
    return ctx->libretro.unserialize(src, size) ? 0 : -1;
}

STORM_N64_API int storm_n64_save_sram_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sz == 0) return 0;
    if (!write_file_bytes(path, sram, sz)) return -1;
    ctx->sram_dirty = false;
    return 0;
}

STORM_N64_API int storm_n64_load_sram_file(StormN64Context* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    void* sram = ctx->libretro.get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sz == 0) return 0;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    size_t n = std::min(sz, buf.size());
    std::memcpy(sram, buf.data(), n);
    ctx->last_sram_snapshot.assign(static_cast<const uint8_t*>(sram), static_cast<const uint8_t*>(sram) + sz);
    ctx->sram_dirty = false;
    return 0;
}

STORM_N64_API int storm_n64_is_sram_dirty(const StormN64Context* ctx) {
    return (ctx && ctx->sram_dirty) ? 1 : 0;
}

STORM_N64_API int storm_n64_rewind_step(StormN64Context* ctx) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    std::vector<uint8_t> st;
    if (!ctx->rewind.pop_state(st, ctx->compiler.simd_active())) return -1;
    g_active_ctx = ctx;
    if (!ctx->libretro.unserialize(st.data(), st.size())) return -1;
    if (ctx->has_hw_render) ctx->hw_gl.make_current();
    ctx->libretro.run();
    return 0;
}

STORM_N64_API int storm_n64_rewind_available_frames(const StormN64Context* ctx) {
    return ctx ? ctx->rewind.available_frames() : 0;
}

STORM_N64_API void storm_n64_cheats_clear(StormN64Context* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->cheats.clear();
    reapply_cheats(ctx);
}

STORM_N64_API int storm_n64_cheat_add(StormN64Context* ctx, const char* name, const char* code, int enabled) {
    if (!ctx || !code) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ActiveCheat ch;
    ch.name = name ? name : "Cheat";
    ch.code = code;
    ch.enabled = (enabled != 0);
    ctx->cheats.push_back(std::move(ch));
    reapply_cheats(ctx);
    return 0;
}

STORM_N64_API int storm_n64_read_memory(const StormN64Context* ctx, int region, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !ctx->rom_loaded || !dst || len == 0) return -1;
    if (region == STORM_MEM_CART_ROM) {
        if (addr >= ctx->rom_data.size()) return -1;
        size_t n = std::min(len, ctx->rom_data.size() - addr);
        std::memcpy(dst, ctx->rom_data.data() + addr, n);
        return static_cast<int>(n);
    }
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* ptr = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - addr);
    std::memcpy(dst, ptr + addr, n);
    return static_cast<int>(n);
}

STORM_N64_API int storm_n64_write_memory(StormN64Context* ctx, int region, uint32_t addr, const uint8_t* src, size_t len) {
    if (!ctx || !ctx->rom_loaded || !src || len == 0) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    uint8_t* ptr = static_cast<uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - addr);
    std::memcpy(ptr + addr, src, n);
    return static_cast<int>(n);
}

STORM_N64_API int storm_n64_compute_ra_hash(const char* rom_path, int platform, char out_md5_33[33]) {
    if (!rom_path || !out_md5_33) return -1;
    std::vector<uint8_t> buf;
    std::string vname;
    if (!load_rom_from_path(rom_path, buf, vname)) return -1;
    return storm_n64_compute_ra_hash_buffer(buf.data(), buf.size(), platform, out_md5_33);
}

STORM_N64_API int storm_n64_compute_ra_hash_buffer(const void* data, size_t size, int /*platform*/, char out_md5_33[33]) {
    if (!data || size == 0 || !out_md5_33) return -1;
    std::memset(out_md5_33, 0, 33);
    const auto* bytes = static_cast<const uint8_t*>(data);
    int fmt = detect_rom_format(bytes, size, "rom.z64");
    if (fmt == 1 || fmt == 2) {
        std::vector<uint8_t> z64(bytes, bytes + size);
        normalize_to_z64(z64, fmt);
        return rc_hash_generate_from_buffer(out_md5_33, RC_CONSOLE_NINTENDO_64, z64.data(), z64.size()) ? 0 : -1;
    }
    return rc_hash_generate_from_buffer(out_md5_33, RC_CONSOLE_NINTENDO_64, bytes, size) ? 0 : -1;
}

STORM_N64_API int storm_n64_get_loaded_ra_hash(const StormN64Context* ctx, char out_md5_33[33]) {
    if (!ctx || !out_md5_33 || !ctx->loaded_ra_hash[0]) return -1;
    std::memcpy(out_md5_33, ctx->loaded_ra_hash, 33);
    return 0;
}

STORM_N64_API void storm_n64_set_upscale(StormN64Context* ctx, int scale, int mode) {
    if (!ctx) return;
    ctx->upscale_scale = std::clamp(scale, 1, 4);
    ctx->upscale_mode = mode;
}

STORM_N64_API int storm_n64_get_upscaled_size(const StormN64Context* ctx, int* out_w, int* out_h) {
    if (!ctx) return -1;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (out_w) *out_w = ctx->video_w * s;
    if (out_h) *out_h = ctx->video_h * s;
    return 0;
}

STORM_N64_API int storm_n64_copy_upscaled_frame(StormN64Context* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst || ctx->raw_rgba_buf.empty() || ctx->video_w <= 0 || ctx->video_h <= 0) return -1;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    int out_w = ctx->video_w * s;
    int stride = (dst_stride_px > 0) ? dst_stride_px : out_w;
    ctx->pp_rgba_buf.resize(static_cast<size_t>(ctx->video_w) * static_cast<size_t>(ctx->video_h));
    ctx->video_pp.process_frame(ctx->raw_rgba_buf.data(), ctx->video_w, ctx->video_h,
                                ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter, false,
                                ctx->pp_rgba_buf.data(), ctx->video_w, STORM_PIXEL_FORMAT_RGBA8888,
                                ctx->compiler.simd_active());
    storm::upscale_rgba_frame_to(ctx->pp_rgba_buf.data(), ctx->video_w, ctx->video_h,
                                 s, ctx->upscale_mode, dst, stride, pixel_format,
                                 ctx->compiler.simd_active(), ctx->upscaled_rgba_buf);
    return 0;
}

STORM_N64_API void storm_n64_set_performance(StormN64Context* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    ctx->cpu_overclock_pct = ctx->hardcore_mode ? 100 : std::clamp(cpu_overclock_pct, 50, 300);
    ctx->frame_skip = std::clamp(frame_skip, 0, 8);
    ctx->vars_dirty = true;
}

STORM_N64_API int storm_n64_mem_search_reset(StormN64Context* ctx, int region, int value_size) {
    if (!ctx || !ctx->rom_loaded) return -1;
    unsigned lib_id = (region == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!mem || sz == 0) return -1;
    ctx->mem_search.reset(region, value_size, mem, sz);
    return ctx->mem_search.count();
}

STORM_N64_API int storm_n64_mem_search_filter(StormN64Context* ctx, int op, uint32_t target_value) {
    if (!ctx || !ctx->rom_loaded) return -1;
    unsigned lib_id = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    if (!mem || sz == 0) return -1;
    return ctx->mem_search.filter(op, target_value, mem, sz);
}

STORM_N64_API int storm_n64_mem_search_get_results(const StormN64Context* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx || !ctx->rom_loaded) return 0;
    unsigned lib_id = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    const uint8_t* mem = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(lib_id));
    size_t sz = ctx->libretro.get_memory_size(lib_id);
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, mem, sz);
}

STORM_N64_API void storm_n64_set_optimization_profile(StormN64Context* ctx, int profile) {
    if (!ctx) return;
    ctx->optimization_profile = std::clamp(profile, 0, 3);
}

STORM_N64_API int storm_n64_set_compiler_config(StormN64Context* ctx, int enabled, int mode) {
    if (!ctx) return -1;
    int resolved = storm_n64_resolve_compiler_mode(mode);
    ctx->cfg.compiler_mode = resolved;
    ctx->compiler.configure(enabled != 0, resolved);
    return resolved;
}

STORM_N64_API int storm_n64_get_compiler_stats(const StormN64Context* ctx, StormN64CompilerStats* out_stats) {
    if (!ctx || !out_stats) return -1;
    ctx->compiler.fill_stats(out_stats, false);
    return 0;
}

STORM_N64_API int storm_n64_resolve_compiler_mode(int requested_mode) {
    if (requested_mode == STORM_COMPILER_AUTO) return STORM_COMPILER_BALANCED;
    return std::clamp<int>(requested_mode, STORM_COMPILER_LOW_LATENCY, STORM_COMPILER_ACCURACY);
}

STORM_N64_API int storm_n64_set_hardcore_mode(StormN64Context* ctx, int enabled) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->hardcore_mode = (enabled != 0);
    if (ctx->hardcore_mode) {
        ctx->rewind.configure(false, 0, 1);
        ctx->cpu_overclock_pct = 100;
        if (ctx->rom_loaded) {
            reapply_cheats(ctx);
            storm_n64_ra_reset(ctx);
        }
    } else {
        ctx->rewind.configure(ctx->cfg.rewind_enabled != 0, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    }
    return 0;
}

STORM_N64_API int storm_n64_get_hardcore_mode(const StormN64Context* ctx) {
    return (ctx && ctx->hardcore_mode) ? 1 : 0;
}

STORM_N64_API int storm_n64_netplay_start_local(StormN64Context* ctx, const char* game_title) {
    if (!ctx) return -1;
    return ctx->netplay.start_local_loopback("STORM N64", game_title ? game_title : "") ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_start_lan_host(StormN64Context* ctx, const char* game_title, const char* room_name, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54326 : tcp_port;
    return ctx->netplay.start_lan_host("STORM N64", game_title ? game_title : "", room_name ? room_name : "", port) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_start_lan_client(StormN64Context* ctx, const char* host_ip, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54326 : tcp_port;
    return ctx->netplay.start_lan_client(host_ip ? host_ip : "127.0.0.1", port) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_start_internet(StormN64Context* ctx, int mode, const char* room_code, int player_slot,
                                                   const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data) {
    if (!ctx) return -1;
    storm::StormNetplayTransport::RelaySendFn fn = nullptr;
    if (relay_cb) {
        fn = [relay_cb, user_data](const std::string& code, const storm::StormMpPacket& pkt) -> bool {
            const uint8_t* ptr = pkt.payload.empty() ? nullptr : pkt.payload.data();
            const uint16_t len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), 60000u));
            return relay_cb(code.c_str(), pkt.frame, pkt.channel, pkt.player_slot, pkt.flags, ptr, len, user_data) != 0;
        };
    }
    return ctx->netplay.start_internet_room(mode, room_code ? room_code : "", player_slot,
                                            "STORM N64", game_title ? game_title : "", std::move(fn)) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    if (!out_rooms || max_rooms <= 0) return 0;
    auto rooms = storm::StormNetplayTransport::discover_lan_rooms(timeout_ms);
    const int n = static_cast<int>(std::min<size_t>(rooms.size(), static_cast<size_t>(max_rooms)));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_rooms[i], 0, sizeof(StormNetplayLanRoom));
        std::snprintf(out_rooms[i].host_ip, sizeof(out_rooms[i].host_ip), "%s", rooms[i].host_ip.c_str());
        out_rooms[i].port = rooms[i].port;
        std::snprintf(out_rooms[i].room_name, sizeof(out_rooms[i].room_name), "%s", rooms[i].room_name.c_str());
        std::snprintf(out_rooms[i].emulator, sizeof(out_rooms[i].emulator), "%s", rooms[i].emulator.c_str());
        std::snprintf(out_rooms[i].game_title, sizeof(out_rooms[i].game_title), "%s", rooms[i].game_title.c_str());
        out_rooms[i].player_count = rooms[i].player_count;
    }
    return n;
}

STORM_N64_API int storm_n64_netplay_push_relay_packet(StormN64Context* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                                      uint8_t flags, const uint8_t* payload, uint16_t payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{};
    pkt.frame = frame;
    pkt.channel = channel;
    pkt.player_slot = player_slot;
    pkt.flags = flags;
    if (payload && payload_len > 0) pkt.payload.assign(payload, payload + payload_len);
    ctx->netplay.push_incoming_relay_packet(pkt);
    return 0;
}

STORM_N64_API int storm_n64_netplay_get_status(const StormN64Context* ctx, StormNetplayStatus* out_status) {
    if (!ctx || !out_status) return -1;
    storm::StormMpStatus st = ctx->netplay.get_status();
    std::memset(out_status, 0, sizeof(StormNetplayStatus));
    out_status->mode = st.mode;
    out_status->active = st.active ? 1 : 0;
    out_status->connected = st.connected ? 1 : 0;
    out_status->player_slot = st.player_slot;
    out_status->player_count = st.player_count;
    out_status->ping_ms = st.ping_ms;
    out_status->tx_packets = st.tx_packets;
    out_status->rx_packets = st.rx_packets;
    std::snprintf(out_status->room_code, sizeof(out_status->room_code), "%s", st.room_code.c_str());
    std::snprintf(out_status->status_text, sizeof(out_status->status_text), "%s", st.status_text.c_str());
    return 0;
}

STORM_N64_API void storm_n64_netplay_stop(StormN64Context* ctx) {
    if (ctx) ctx->netplay.stop();
}

STORM_N64_API int storm_n64_netplay_send_input(StormN64Context* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    if (!ctx) return -1;
    return ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_N64_API int storm_n64_netplay_poll_input(StormN64Context* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx) return 0;
    uint32_t f = 0;
    uint8_t s = 0;
    uint32_t m = 0;
    if (!ctx->netplay.poll_remote_input(f, s, m)) return 0;
    if (out_frame) *out_frame = f;
    if (out_player_slot) *out_player_slot = s;
    if (out_pad_mask) *out_pad_mask = m;
    return 1;
}

STORM_N64_API int storm_n64_netplay_set_relay_info(StormN64Context* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_N64_API const char* storm_n64_b2_detect_simd(int* out_hw_simd) {
    bool hw = false;
    const char* name = storm::StormCompiler::detect_simd_backend(&hw);
    if (out_hw_simd) *out_hw_simd = hw ? 1 : 0;
    return name;
}

STORM_N64_API void storm_n64_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd) {
    storm::StormCompiler::swizzle_rgba_to_bgra(src, dst, count, use_simd != 0);
}

STORM_N64_API void storm_n64_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd) {
    std::vector<uint32_t> scratch;
    storm::upscale_rgba_frame_to(src, sw, sh, scale, STORM_UPSCALE_NONE, dst, dst_stride_px,
                                 STORM_PIXEL_FORMAT_RGBA8888, use_simd != 0, scratch);
}

} // extern "C"

namespace storm {

StormRaState* ra_state_from_ctx(const StormN64Context* ctx) {
    return ctx ? ctx->ra_state : nullptr;
}

std::recursive_mutex& core_mutex_from_ctx(const StormN64Context* ctx) {
    return const_cast<StormN64Context*>(ctx)->core_mu;
}

bool is_hardcore_from_ctx(const StormN64Context* ctx) {
    return ctx ? ctx->hardcore_mode : false;
}

uint32_t ra_peek_core_memory(const StormN64Context* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    if (!ctx || !ctx->rom_loaded || !ctx->libretro.lib.is_loaded() || !buffer || num_bytes == 0) return 0;
    std::memset(buffer, 0, num_bytes);
    const uint8_t* ram = static_cast<const uint8_t*>(ctx->libretro.get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
    const size_t ram_sz = ctx->libretro.get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (!ram || ram_sz == 0) return 0;
    uint32_t off = address & 0x007FFFFFu;
    if (off >= ram_sz) return 0;
    uint32_t n = std::min<uint32_t>(num_bytes, static_cast<uint32_t>(ram_sz - off));
    std::memcpy(buffer, ram + off, n);
    return n;
}

} // namespace storm
